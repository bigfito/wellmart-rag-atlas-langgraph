"""Recorridos del grafo compilado sobre un despachador sintético por turno."""

import asyncio
import json
from pathlib import Path
import unittest
import uuid

from channel import handle, run_turn
from graph import EDGES, GRAPH
from protocol import LimitError, MAX_STEPS
from turn import Turn

HERE = Path(__file__).parent
ORDER = json.loads((HERE / "pedido.json").read_text())
BASE = {m["op"]: m["facts"] for m in ORDER if m["type"] == "RESULT"}


def context(intent="QUERY", customer=False, history=False):
    return dict(intent=intent, customer=customer, history=history)


def search(**changes):
    return BASE["SEARCH"] | dict(dataAllowed=False, toolsAvailable=False) | changes


def model(kind="FINAL", rounds=1, calls=0, pending=()):
    return dict(kind=kind, round=rounds, calls=calls,
                pending=[dict(ref=ref, category=cat) for ref, cat in pending])


def batch(items, calls=0):
    replies = []
    for ref, category in items:
        calls += 1
        replies.extend([dict(ref=ref, category=category, allowed=True),
                        dict(ref=ref, result="EMPTY" if calls == 1 else "OK", calls=calls)])
    return replies


class Channel:
    def __init__(self, facts=(), *, start=None, edit=None, run=None):
        self.run = run or str(uuid.uuid4())
        self.requests = []
        self.inbox = asyncio.Queue(1)
        self.inbox.put_nowait(json.dumps(ORDER[0] | {"run": self.run}) if start is None else start)
        self.facts = iter(facts)
        self.edit = edit
        self.closed = None

    async def recv(self):
        return await self.inbox.get()

    async def send(self, raw):
        step = json.loads(raw)
        self.requests.append(step)
        if step["type"] == "ERROR":
            return
        seq = len(self.requests)
        header = dict(v=2, run=self.run, seq=seq)
        if step["type"] == "FINISH":
            reply = dict(**header, type="ACK", outcome=step["outcome"])
        else:
            reply = dict(**header, type="RESULT", remainingMs=90000 - seq,
                         op=step["op"], facts=next(self.facts))
        if self.edit:
            reply = self.edit(reply)
        await self.inbox.put(json.dumps(reply))

    async def close(self, code):
        self.closed = code

    @property
    def nodes(self):
        return [m.get("op", m["type"]) for m in self.requests]


class GraphTest(unittest.IsolatedAsyncioTestCase):
    async def path(self, facts, expected, outcome="ANSWER", route=None):
        ws = Channel(facts)
        await run_turn(Turn(ws))
        self.assertEqual(ws.nodes, expected.split() + ["FINISH"])
        self.assertEqual(ws.requests[-1]["outcome"], outcome)
        self.assertEqual(next(ws.facts, None), None)
        for seq, request in enumerate(ws.requests, 1):
            self.assertEqual(request["seq"], seq)
            self.assertEqual(request["run"], ws.run)
            if request.get("op") == "CALL_MODEL":
                self.assertEqual(request["route"], route)
            else:
                self.assertNotIn("route", request)
        return ws

    async def test_order_fixture_and_private_trace(self):
        replies = iter(ORDER[2::2])
        ws = Channel([m["facts"] for m in ORDER if "facts" in m],
                     run=ORDER[0]["run"], edit=lambda _: next(replies))
        with self.assertLogs("orquestacion", "INFO") as logs:
            await run_turn(Turn(ws))
        self.assertEqual(ws.requests, ORDER[1::2])
        records = [json.loads(r.getMessage()) for r in logs.records]
        self.assertEqual([e["node"] for e in records], ws.nodes)
        self.assertEqual([e["seq"] for e in records], list(range(1, 11)))
        self.assertEqual(records[-1]["outcome"], "ANSWER")
        self.assertEqual(len({e["alias"] for e in records}), 1)
        for private in (ws.run, "reqA", "FAQ-DEVO-001", "OK", "facts", "pending"):
            self.assertNotIn(private, str(records))

    async def test_local_outside_and_weak(self):
        local = dict(kind="LOCAL")
        await self.path([context("LOCAL"), local], "CONTEXT LOCAL_REPLY", "LOCAL")
        await self.path([context("LOCAL", True), dict(memory="UNAVAILABLE"), local],
                        "CONTEXT MEMORY LOCAL_REPLY", "LOCAL")
        await self.path([context("OUTSIDE", True), dict(memory="USEFUL"), BASE["SEARCH"], local],
                        "CONTEXT MEMORY SEARCH LOCAL_REPLY", "LOCAL")
        for result in (search(evidence=False, toolsAvailable=True),
                       search(evidence=False, empty=True, refs=[])):
            await self.path([context(), result, dict(kind="ABSTAIN")],
                            "CONTEXT SEARCH LOCAL_REPLY", "ABSTAIN")

    async def test_route_priority(self):
        weak = search(evidence=False)
        for memory, intent, result, route in [
            ("USEFUL", "QUERY", BASE["SEARCH"], "DATA"),
            ("USEFUL", "QUERY", search(), "MEMORY"),
            ("UNAVAILABLE", "QUERY", search(), "KNOWLEDGE"),
            ("EMPTY", "QUERY", weak | dict(exact=True), "KNOWLEDGE"),
            ("EMPTY", "RECALL", weak, "KNOWLEDGE"),
            ("EMPTY", "QUERY", weak | dict(empty=True, refs=[], toolsAvailable=True), "KNOWLEDGE"),
        ]:
            with self.subTest(memory=memory, result=result):
                await self.path([context(intent, True, intent == "RECALL"), dict(memory=memory),
                                 result, model(), dict(supported=True, citedRefs=[]),
                                 dict(proposal=True, escalation=True)],
                                "CONTEXT MEMORY SEARCH CALL_MODEL VERIFY REVIEW", route=route)

    async def test_abstention(self):
        for tail in ([model("INSUFFICIENT")], [model("TOOL_LIMIT")],
                     [model(), dict(supported=False, citedRefs=[])]):
            await self.path([context(), search(), *tail],
                            "CONTEXT SEARCH CALL_MODEL" + (" VERIFY" if len(tail) > 1 else ""),
                            "ABSTAIN", "KNOWLEDGE")

    async def test_denials_stop_batch(self):
        for cat in ("OTHER", "ORDER", "PRODUCT"):
            for allowed in ([False] if cat == "OTHER" else [False, True]):
                items = [("a", cat), ("b", "ORDER")]
                facts = [context(), BASE["SEARCH"], model("TOOLS", pending=items),
                         dict(ref="a", category=cat, allowed=allowed)]
                if allowed:
                    facts.append(dict(ref="a", result="DENIED", calls=1))
                await self.path(facts, "CONTEXT SEARCH CALL_MODEL VALIDATE_TOOL"
                                + (" EXECUTE_" + cat if allowed else ""), "ABSTAIN", "DATA")

    async def test_mixed_batch(self):
        items = [("a", "ORDER"), ("b", "PRODUCT"), ("c", "ORDER")]
        ws = await self.path([context(), BASE["SEARCH"], model("TOOLS", pending=items),
                              *batch(items), model(rounds=2, calls=3), BASE["VERIFY"], BASE["REVIEW"]],
                             "CONTEXT SEARCH CALL_MODEL VALIDATE_TOOL EXECUTE_ORDER "
                             "VALIDATE_TOOL EXECUTE_PRODUCT VALIDATE_TOOL EXECUTE_ORDER "
                             "CALL_MODEL VERIFY REVIEW", route="DATA")
        self.assertEqual([m["ref"] for m in ws.requests if "ref" in m], list("aabbcc"))

    async def test_longest_path_and_limits(self):
        facts = [BASE["CONTEXT"], BASE["MEMORY"], BASE["SEARCH"]]
        for i in range(3):
            items = [(str(i), "PRODUCT")]
            facts.extend([model("TOOLS", i+1, i, items), *batch(items, i)])
        facts.extend([model(rounds=4, calls=3), BASE["VERIFY"], BASE["REVIEW"]])
        ws = await self.path(facts, "CONTEXT MEMORY SEARCH "
                             + "CALL_MODEL VALIDATE_TOOL EXECUTE_PRODUCT " * 3
                             + "CALL_MODEL VERIFY REVIEW", route="DATA")
        self.assertEqual(len(ws.requests), MAX_STEPS)
        turn = Turn(ws)
        turn.seq = MAX_STEPS
        with self.assertRaises(LimitError):
            await turn.exchange(dict(type="FINISH", outcome="ANSWER"))

    async def test_concurrent(self):
        cases = [(Channel([context("LOCAL"), dict(kind="LOCAL")]), "LOCAL"),
                 (Channel([context(), search(), model("INSUFFICIENT")]), "ABSTAIN"),
                 (Channel([m["facts"] for m in ORDER if "facts" in m]), "ANSWER")]
        await asyncio.gather(*(handle(ws) for ws, _ in cases))
        for ws, outcome in cases:
            self.assertEqual(ws.requests[-1]["outcome"], outcome)
            self.assertTrue(all(m["run"] == ws.run for m in ws.requests))

    def test_export(self):
        diagram = GRAPH.get_graph().draw_mermaid()
        self.assertEqual((HERE / "graph.mmd").read_text().strip(), diagram.strip())
        for source, targets in EDGES.items():
            for target in targets:
                self.assertIn(f"{source} -.-> {target}", diagram)
