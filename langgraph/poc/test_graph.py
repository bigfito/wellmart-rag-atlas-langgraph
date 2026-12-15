"""Ejecuta el grafo real con canales en memoria, sin abrir sockets."""
import asyncio
import json
import unittest
import uuid

from graph import run_turn


class CanalPrueba:
    def __init__(self, ruta, error=False):
        self.ruta, self.error = ruta, error
        self.run = str(uuid.uuid4())
        self.ref = str(uuid.uuid4())
        self.traza = []
        self.reply = dict(v=2, run=self.run, type="START", seq=0, remainingMs=90000)

    async def recv(self):
        await asyncio.sleep(0)
        return json.dumps(self.reply)

    async def send(self, raw):
        await asyncio.sleep(0)
        paso = json.loads(raw)
        seq = len(self.traza)+1
        if paso["seq"] != seq or paso["run"] != self.run:
            raise AssertionError("Contador o identidad cruzados")
        cabecera = dict(v=2, run=self.run, seq=seq)
        op = paso.get("op", "FINISH")
        self.traza.append(op)
        if op == "FINISH":
            self.reply = dict(**cabecera, type="ACK", outcome=paso["outcome"])
            return
        if self.error and op == "SEARCH":
            self.reply = dict(**cabecera, type="CANCEL")
            return
        pedido = self.ruta == "pedido"
        inicial = self.traza.count("CALL_MODEL") == 1 and pedido
        facts = {
            "CONTEXT": dict(intent="QUERY", customer=pedido),
            "MEMORY": dict(memory="EMPTY"),
            "SEARCH": dict(dataAllowed=pedido, evidence=self.ruta!="debil",
                           exact=False, empty=False, toolsAvailable=pedido),
            "LOCAL_REPLY": dict(kind="ABSTAIN"),
            "CALL_MODEL": dict(kind="TOOLS" if inicial else "FINAL",
                               round=self.traza.count("CALL_MODEL"), calls=int(pedido and not inicial),
                               pending=[dict(ref=self.ref,category="ORDER")] if inicial else []),
            "VALIDATE_TOOL": dict(ref=self.ref, category="ORDER", allowed=True),
            "EXECUTE_ORDER": dict(ref=self.ref, result="OK"),
            "VERIFY": dict(supported=True),
            "REVIEW": {},
        }[op]
        self.reply = dict(**cabecera, type="RESULT", op=op, facts=facts, remainingMs=90000-seq)


class GrafoTest(unittest.IsolatedAsyncioTestCase):
    async def test_turnos_intercalados(self):
        canales = [CanalPrueba(r) for _ in range(8) for r in ("faq","debil","pedido")]
        await asyncio.gather(*(run_turn(c) for c in canales))
        for c in canales:
            self.assertEqual(len(c.traza), {"faq":6,"debil":4,"pedido":10}[c.ruta])
            self.assertEqual(c.reply["outcome"], "ABSTAIN" if c.ruta=="debil" else "ANSWER")
            self.assertEqual(c.traza.count("EXECUTE_ORDER"), int(c.ruta=="pedido"))

    async def test_cancelacion_y_error_no_contaminan_el_siguiente_turno(self):
        cancelado = CanalPrueba("pedido", True)
        await run_turn(cancelado)
        self.assertEqual(cancelado.traza, ["CONTEXT", "MEMORY", "SEARCH"])
        invalido = CanalPrueba("faq")
        invalido.reply["seq"] = 1
        with self.assertRaises(ValueError):
            await run_turn(invalido)
        normal = CanalPrueba("faq")
        await run_turn(normal)
        self.assertEqual(normal.reply["outcome"], "ANSWER")


if __name__ == "__main__":
    unittest.main()
