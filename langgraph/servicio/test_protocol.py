"""Casos negativos de gramática, correlación, cancelación y presupuesto."""

import asyncio
import json
import unittest
from unittest.mock import patch

from channel import handle
from protocol import ERRORS, MAX_BYTES, ProtocolError, decode, validate_facts
from test_graph import BASE, ORDER, Channel, context, model, search
from turn import Turn, LimitError


class ContractTest(unittest.TestCase):
    def invalid(self, value):
        with self.subTest(value=str(value)[:100]), self.assertRaises(ProtocolError):
            decode(json.dumps(value) if isinstance(value, dict) else value)

    def test_json(self):
        start = json.dumps(ORDER[0])
        boundary = start.ljust(MAX_BYTES)
        self.assertEqual(decode(boundary), ORDER[0])
        for raw in (None, b"{}", "[]", "null", "1", "{}", "}{", start + "\n{}",
                    boundary + " ", start.replace('"v": 2', '"v":2,"v":2'),
                    json.dumps(ORDER[2]).replace('"customer":', '"customer":false,"customer":'),
                    "[" * 1500 + "]" * 1500, start.replace("90000", "NaN"),
                    start.replace("90000", "Infinity"), "\ufeff" + start, "\udfff"):
            self.invalid(raw)

    def test_envelopes(self):
        for good in ORDER[::2]:
            self.assertEqual(decode(json.dumps(good)), good)
            for field in good:
                self.invalid({k: v for k, v in good.items() if k != field})
                self.invalid(good | {field: None})
            self.invalid(good | dict(extra="x"))
        for step in ORDER[1::2]:
            self.invalid(step)
        run = ORDER[0]["run"]
        for field, values in {
            "run": [run.upper(), run.replace("4be4", "1be4"), run.replace("8260", "7260"), 0],
            "v": [1, 2.0, "2", True], "seq": [True, 0.0, -1, 1, 17],
            "remainingMs": [0, 90001, 1.0, "2", False], "type": ["start", [], "STEP"],
        }.items():
            for value in values:
                self.invalid(ORDER[0] | {field: value})
        for code in ERRORS:
            decode(json.dumps(dict(v=2, run=run, seq=0, type="ERROR", code=code)))
        self.invalid(dict(v=2, run=run, seq=0, type="ERROR", code="OTHER"))
        self.invalid(dict(v=2, run=run, seq=0, type="CANCEL", reason="x"))
        self.invalid(ORDER[-1] | dict(outcome="OK"))

    def test_all_closed_schemas(self):
        samples = BASE | {"EXECUTE_PRODUCT": BASE["EXECUTE_ORDER"],
                          "LOCAL_REPLY": dict(kind="LOCAL")}
        for op, facts in samples.items():
            validate_facts(op, facts)
            self.invalid(ORDER[2] | dict(op=op, facts=facts | dict(extra=True)))
            for field, value in facts.items():
                wrong = {bool: 1, int: True, str: "!", list: {}}[type(value)]
                self.invalid(ORDER[2] | dict(op=op, facts=facts | {field: wrong}))
                self.invalid(ORDER[2] | dict(op=op, facts={k:v for k,v in facts.items() if k != field}))
        self.invalid(ORDER[2] | dict(op="EXECUTE_OTHER"))
        self.invalid(ORDER[2] | dict(facts=context("RECALL")))
        self.invalid(ORDER[6] | dict(facts=search(dataAllowed=True)))
        self.invalid(ORDER[6] | dict(facts=search(empty=True)))
        self.invalid(ORDER[10] | dict(facts=dict(ref="a", allowed=True, category="OTHER")))

    def test_references(self):
        refs = ["a" * 64] + [f"_a-{i}" for i in range(31)]
        validate_facts("SEARCH", search(refs=refs))
        for bad in (refs + ["extra"], ["a", "a"], [None], [0], ["á"], ["a\n"], [""], ["a"*65]):
            self.invalid(ORDER[6] | dict(facts=search(refs=bad)))
            self.invalid(ORDER[16] | dict(facts=dict(citedRefs=bad, supported=True)))

    def test_pending_domain(self):
        first = dict(ref="a", category="ORDER")
        tools = model("TOOLS")
        for bad in ([], [first, first], [None], [{}], [first | dict(args={})],
                    [first | dict(category="x")], [first | dict(ref="")],
                    [first | dict(ref=str(i)) for i in range(4)]):
            self.invalid(ORDER[8] | dict(facts=tools | dict(pending=bad)))
        for bad in (model(rounds=0), model(rounds=5), model(calls=-1), model(calls=4),
                    model(pending=[("x", "ORDER")]), model("TOOLS", 4, 3, [("a", "ORDER")])):
            self.invalid(ORDER[8] | dict(facts=bad))


class CorrelationTest(unittest.IsolatedAsyncioTestCase):
    async def test_out_of_turn(self):
        # Precargar ambos mensajes evita depender del orden de entrega de paquetes TCP.
        cancel = dict(v=2, run=ORDER[0]["run"], seq=0, type="CANCEL")
        for early in (ORDER[2], cancel):
            ws = Channel(run=ORDER[0]["run"])
            ws.inbox = asyncio.Queue(2)
            for message in (ORDER[0], early):
                ws.inbox.put_nowait(json.dumps(message))
            await handle(ws)
            if early == cancel:
                self.assertEqual(ws.nodes, [])
            else:
                self.assertEqual(ws.nodes, ["ERROR"])
                self.assertEqual(ws.requests[0]["code"], "PROTOCOL")

    async def test_wrong_step(self):
        for seq, changes in [
            (1, dict(seq=2)), (1, dict(run=ORDER[0]["run"])), (1, dict(type="START")),
            (2, dict(remainingMs=90000)), (2, dict(op="SEARCH", facts=search())),
            (4, dict(facts=model(rounds=2))), (4, dict(facts=model(calls=1))),
            (5, dict(facts=BASE["VALIDATE_TOOL"] | dict(category="PRODUCT"))),
            (5, dict(facts=BASE["VALIDATE_TOOL"] | dict(ref="reqB"))),
            (6, dict(facts=BASE["EXECUTE_ORDER"] | dict(ref="reqB"))),
            (6, dict(facts=BASE["EXECUTE_ORDER"] | dict(calls=2))),
            (7, dict(facts=model("TOOLS", 2, 1, [("reqA", "ORDER")]))),
            (7, dict(facts=model(rounds=2))),
            (8, dict(facts=dict(supported=True, citedRefs=["unknown"]))),
            (10, dict(outcome="LOCAL")),
        ]:
            with self.subTest(seq=seq, changes=changes):
                ws = Channel([m["facts"] for m in ORDER if "facts" in m],
                             edit=lambda r: r | changes if r["seq"] == seq else r)
                await handle(ws)
                self.assertEqual(ws.requests[-1], dict(v=2, run=ws.run, seq=seq,
                                                       type="ERROR", code="PROTOCOL"))
                self.assertEqual(len(ws.requests), seq+1)
                self.assertEqual(ws.closed, 1008)

    async def test_cancel_error(self):
        for kind, seq in (("CANCEL", 0), ("CANCEL", 1), ("ERROR", 1), ("CANCEL", 2)):
            ws = Channel([context()], edit=lambda r: dict(v=2, run=r["run"], type=kind, seq=seq)
                         | (dict(code="MODEL") if kind == "ERROR" else {}))
            await handle(ws)
            self.assertEqual(ws.nodes, ["CONTEXT"] + (["ERROR"] if seq == 2 else []))

    async def test_deadlines(self):
        for remaining in (1, 5000):
            ws = Channel(start=json.dumps(ORDER[0] | dict(remainingMs=remaining)))
            await handle(ws)
            self.assertNotIn("CONTEXT", ws.nodes)
        ws = Channel([context()], edit=lambda r: r | dict(remainingMs=4999))
        await handle(ws)
        self.assertEqual(ws.nodes, ["CONTEXT", "ERROR"])
        self.assertEqual(ws.requests[-1]["code"], "LIMIT")
        turn = Turn(ws)
        turn.received -= 2
        with self.assertRaises(LimitError):
            await turn.exchange(dict(type="STEP", op="CONTEXT"))

    async def test_graph_error(self):
        ws = Channel()
        with patch("channel.run_graph", side_effect=RuntimeError("private")):
            await asyncio.wait_for(handle(ws), 2)
        self.assertEqual(ws.requests[-1]["code"], "GRAPH")
        self.assertNotIn("private", str(ws.requests))
