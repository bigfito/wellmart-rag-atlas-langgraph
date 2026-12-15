"""Topología 10C. Un nodo asíncrono por solicitud y estado efímero por turno."""

import os
from typing import TypedDict

# El proceso de orquestación solo emite su propia traza local.
for flag in ("LANGSMITH_TRACING", "LANGSMITH_TRACING_V2", "LANGCHAIN_TRACING_V2", "LANGCHAIN_TRACING"):
    os.environ[flag] = "false"

from langgraph.graph import END, START, StateGraph
from langgraph.runtime import Runtime

from protocol import require
from turn import Turn


class State(TypedDict, total=False):
    target: str
    reason: str
    intent: str
    memory: str
    route: str
    refs: set[str]
    rounds: int
    calls: int
    used: set[str]
    pending: list[dict]
    outcome: str


EDGES = {
    "CONTEXT": ["MEMORY", "LOCAL_REPLY", "SEARCH"],
    "MEMORY": ["LOCAL_REPLY", "SEARCH"],
    "SEARCH": ["CALL_MODEL", "LOCAL_REPLY"],
    "LOCAL_REPLY": ["FINISH"],
    "CALL_MODEL": ["VALIDATE_TOOL", "VERIFY", "FINISH"],
    "VALIDATE_TOOL": ["EXECUTE_ORDER", "EXECUTE_PRODUCT", "FINISH"],
    "EXECUTE_ORDER": ["VALIDATE_TOOL", "CALL_MODEL", "FINISH"],
    "EXECUTE_PRODUCT": ["VALIDATE_TOOL", "CALL_MODEL", "FINISH"],
    "VERIFY": ["REVIEW", "FINISH"],
    "REVIEW": ["FINISH"],
    "FINISH": [END],
}


def finish(reason: str, outcome: str = "ABSTAIN") -> State:
    return State(target="FINISH", reason=reason, outcome=outcome, pending=[])


def search(state: State, facts: dict) -> State:
    """Aplica la precedencia de 10A sin conceder permisos de herramienta."""
    if state["intent"] == "OUTSIDE":
        return State(target="LOCAL_REPLY", reason="OUTSIDE")
    if facts["dataAllowed"]:
        route = "DATA"
    elif state["memory"] == "USEFUL":
        route = "MEMORY"
    elif (facts["evidence"] or facts["exact"] or state["intent"] == "RECALL"
          or (facts["empty"] and facts["toolsAvailable"])):
        route = "KNOWLEDGE"
    else:
        return State(target="LOCAL_REPLY", reason="NO_BASIS")
    return State(target="CALL_MODEL", route=route, reason=route, refs=set(facts["refs"]))


def advance(op: str, state: State, facts: dict) -> State:
    """Devuelve únicamente los cambios de estado derivados de hechos validados."""
    match op:
        case "CONTEXT" | "MEMORY":
            if op == "CONTEXT" and facts["customer"]:
                return State(target="MEMORY", intent=facts["intent"], reason="IDENTIFIED")
            intent = facts.get("intent", state.get("intent"))
            return State(target="LOCAL_REPLY" if intent == "LOCAL" else "SEARCH",
                         intent=intent, memory=facts.get("memory", "EMPTY"), reason=intent)
        case "SEARCH":
            return search(state, facts)
        case "LOCAL_REPLY":
            if state["reason"] == "NO_BASIS":
                require(facts["kind"] == "ABSTAIN")
            return finish("LOCAL_REPLY", facts["kind"])
        case "CALL_MODEL":
            require(facts["round"] == state["rounds"] + 1)
            require(facts["calls"] == state["calls"])
            kind = facts["kind"]
            if kind == "TOOLS":
                pending = facts["pending"]
                refs = {p["ref"] for p in pending}
                require(refs.isdisjoint(state["used"]))
                return State(target="VALIDATE_TOOL", pending=pending, reason="TOOLS",
                             rounds=facts["round"], used=state["used"] | refs)
            if kind == "FINAL":
                return State(target="VERIFY", rounds=facts["round"], reason="FINAL")
            return finish(kind)
        case "VALIDATE_TOOL":
            require(facts["category"] == state["pending"][0]["category"])
            if not facts["allowed"]:
                return finish("NOT_AUTHORIZED")
            return State(target="EXECUTE_" + facts["category"], reason="AUTHORIZED")
        case "EXECUTE_ORDER" | "EXECUTE_PRODUCT":
            require(facts["calls"] == state["calls"] + 1)
            if facts["result"] == "DENIED":
                return finish("ACCESS_DENIED")
            rest = state["pending"][1:]
            return State(target="VALIDATE_TOOL" if rest else "CALL_MODEL",
                         pending=rest, calls=facts["calls"],
                         reason="NEXT_TOOL" if rest else "BATCH_COMPLETE")
        case "VERIFY":
            require(state["refs"].issuperset(facts["citedRefs"]))
            if facts["supported"]:
                return State(target="REVIEW", reason="SUPPORTED")
            return finish("UNSUPPORTED")
        case "REVIEW":
            return finish("REVIEWED", "ANSWER")
        case "FINISH":
            return State(target=END, reason="ACK")
        case _:
            raise RuntimeError("Nodo desconocido")


def action(op: str):
    async def perform(state: State, runtime: Runtime[Turn]) -> State:
        turn = runtime.context
        fields = {"type": "STEP", "op": op}
        if op == "CALL_MODEL":
            fields["route"] = state["route"]
        elif op in ("VALIDATE_TOOL", "EXECUTE_ORDER", "EXECUTE_PRODUCT"):
            fields["ref"] = state["pending"][0]["ref"]
        elif op == "FINISH":
            fields = {"type": "FINISH", "outcome": state["outcome"]}
        facts = await turn.exchange(fields)
        update = advance(op, state, facts)
        turn.trace(op, update["target"], update["reason"], state.get("outcome"))
        return update
    return perform


def build_graph():
    builder = StateGraph(State, context_schema=Turn)
    for node, targets in EDGES.items():
        builder.add_node(node, action(node))
        builder.add_conditional_edges(node, lambda state: state["target"], targets)
    builder.add_edge(START, "CONTEXT")
    return builder.compile()


GRAPH = build_graph()


async def run_graph(turn: Turn) -> None:
    await GRAPH.ainvoke(State(target="CONTEXT", rounds=0, calls=0, used=set()),
                        {"recursion_limit": 24}, context=turn)


if __name__ == "__main__":
    print(GRAPH.get_graph().draw_mermaid().rstrip("\n"))
