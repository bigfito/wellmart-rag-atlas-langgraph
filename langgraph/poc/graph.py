"""LangGraph v2 para el ensayo. Una ejecución, un canal, sin persistencia en Python."""
import json
import os
import uuid
from dataclasses import dataclass
from typing import TypedDict
from langgraph.runtime import Runtime

from langgraph.graph import END, START, StateGraph


class State(TypedDict, total=False):
    """Únicamente señales de control por turno."""
    intent: str
    customer: bool
    memory: str
    route: str
    pending: list[dict]
    outcome: str
    target: str


def require(condition: bool) -> None:
    if not condition:
        raise ValueError('PROTOCOL')


def unique(pairs):
    require(len(dict(pairs)) == len(pairs))
    return dict(pairs)


async def read(ws):
    raw = await ws.recv()
    require(isinstance(raw, str))
    obj = json.loads(raw, object_pairs_hook=unique)
    require(isinstance(obj, dict) and obj.get('v') == 2)
    return obj


def advance(node: str, state: State, facts: dict) -> State:
    """Resuelve las aristas en Python con las señales del despachador."""
    if node in ('CONTEXT', 'MEMORY'):
        if node == 'CONTEXT' and facts['customer']:
            return {'intent': facts['intent'], 'customer': True, 'target': 'MEMORY'}
        intent = state.get('intent', facts.get('intent'))
        return {'target': 'LOCAL_REPLY' if intent == 'LOCAL' else 'SEARCH',
                'intent': intent, 'memory': facts.get('memory', 'EMPTY')}
    if node == 'SEARCH':
        if state['intent'] == 'OUTSIDE':
            return {'target': 'LOCAL_REPLY'}
        if facts['dataAllowed']:
            route = 'DATA'
        elif state['memory'] == 'USEFUL':
            route = 'MEMORY'
        elif (facts['evidence'] or facts['exact'] or state['intent'] == 'RECALL'
              or (facts['empty'] and facts['toolsAvailable'])):
            route = 'KNOWLEDGE'
        else:
            return {'target': 'LOCAL_REPLY'}
        return {'target': 'CALL_MODEL', 'route': route}
    if node == 'LOCAL_REPLY':
        require(facts['kind'] in ('LOCAL', 'ABSTAIN'))
        return {'target': 'FINISH', 'outcome': facts['kind']}
    if node == 'CALL_MODEL':
        kind = facts['kind']
        require(kind in ('FINAL', 'TOOLS', 'INSUFFICIENT', 'TOOL_LIMIT'))
        require(0 < facts['round'] <= 4 and 0 <= facts['calls'] <= 3)
        if kind == 'TOOLS':
            pending = facts['pending']
            require(0 < len(pending) <= 3 - facts['calls'])
            require(len({x['ref'] for x in pending}) == len(pending))
            return {'target': 'VALIDATE_TOOL', 'pending': pending}
        require(facts['pending'] == [])
        if kind == 'FINAL':
            return {'target': 'VERIFY'}
    elif node == 'VALIDATE_TOOL':
        require(facts['category'] == state['pending'][0]['category'])
        if facts['allowed']:
            require(facts['category'] in ('ORDER', 'PRODUCT'))
            return {'target': 'EXECUTE_' + facts['category']}
    elif node in ('EXECUTE_ORDER', 'EXECUTE_PRODUCT'):
        require(facts['result'] in ('OK', 'EMPTY', 'DENIED'))
        if facts['result'] != 'DENIED':
            rest = state['pending'][1:]
            return {'pending': rest, 'target': 'VALIDATE_TOOL' if rest else 'CALL_MODEL'}
    elif node == 'VERIFY' and facts['supported']:
        return {'target': 'REVIEW'}
    elif node == 'REVIEW':
        return {'target': 'FINISH', 'outcome': 'ANSWER'}
    return {'target': 'FINISH', 'outcome': 'ABSTAIN'}


async def run_turn(ws, *, graph=None):
    """Cada nodo espera la respuesta Java antes de elegir la siguiente arista."""
    start = await read(ws)
    run = start['run']
    require(set(start) == {'v','run','type','seq','remainingMs'} and start['type'] == 'START')
    require(start['seq'] == 0 and str(uuid.UUID(run, version=4)) == run)
    remaining = start['remainingMs']
    require(0 < remaining <= 90000)
    compiled = GRAPH if graph is None else graph
    await compiled.ainvoke({'target':'CONTEXT'}, {'recursion_limit':24},
                           context=Turn(ws, run, remaining))


@dataclass
class Turn:
    """Cada invocación recibe su canal, presupuesto y contador exclusivos."""
    ws: object
    run: str
    remaining: int
    seq: int = 0


def build_graph():
    """Comparte la topología compilada, sin compartir estado ni conversaciones."""
    def action(op):
        async def perform(state, runtime: Runtime[Turn]):
            turn = runtime.context
            ws, run = turn.ws, turn.run
            turn.seq += 1
            seq = turn.seq
            require(seq <= 16)
            message = dict(v=2, run=run, seq=seq, type='STEP', op=op)
            if op == 'CALL_MODEL':
                message['route'] = state['route']
            if op in ('VALIDATE_TOOL', 'EXECUTE_ORDER', 'EXECUTE_PRODUCT'):
                message['ref'] = state['pending'][0]['ref']
            if op == 'FINISH':
                if os.environ.get('OLA10_FAULT') == 'corte-antes':
                    os._exit(51)
                message = dict(v=2, run=run, seq=seq, type='FINISH', outcome=state['outcome'])
            await ws.send(json.dumps(message))
            if op == 'FINISH' and os.environ.get('OLA10_FAULT') == 'corte-despues':
                # Prueba de proceso. El cliente recibe FINISH y confirma su cierre en Atlas.
                import asyncio
                await asyncio.sleep(0.15)
                os._exit(52)
            reply = await read(ws)
            require(reply['run'] == run)
            if reply['type'] in ('CANCEL', 'ERROR'):
                return {'target': END}
            require(reply['seq'] == seq)
            if op == 'FINISH':
                require(reply['type'] == 'ACK' and reply['outcome'] == state['outcome'])
                return {'target': END}
            require(set(reply) == {'v','run','seq','type','op','remainingMs','facts'})
            require(reply['type'] == 'RESULT' and reply['op'] == op)
            require(0 < reply['remainingMs'] <= turn.remaining)
            turn.remaining = reply['remainingMs']
            if 'ref' in message:
                require(reply['facts']['ref'] == message['ref'])
            return advance(op, state, reply['facts'])
        return perform

    builder = StateGraph(State, context_schema=Turn)
    for node in ('CONTEXT','MEMORY','SEARCH','LOCAL_REPLY','CALL_MODEL','VALIDATE_TOOL',
                 'EXECUTE_ORDER','EXECUTE_PRODUCT','VERIFY','REVIEW','FINISH'):
        builder.add_node(node, action(node))
        builder.add_conditional_edges(node, lambda state: state['target'])
    builder.add_edge(START,'CONTEXT')
    return builder.compile()


GRAPH = build_graph()
