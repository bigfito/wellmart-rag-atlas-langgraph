"""Reloj y receptor de un turno. Nunca comparte referencias entre conexiones."""

import asyncio
import json
import logging
from secrets import token_hex

from protocol import MAX_MS, MAX_STEPS, LimitError, ProtocolError, decode, require

TRACE = logging.getLogger("orquestacion")
DECISION = 2
RESERVE = 5


class Interrupted(Exception):
    """Java canceló el turno o notificó un fallo."""


class Turn:
    def __init__(self, ws):
        self.ws = ws
        self.loop = asyncio.get_running_loop()
        self.started = self.received = self.loop.time()
        self.deadline = self.started + MAX_MS / 1000
        self.remaining = MAX_MS
        self.alias = token_hex(6)
        self.run = None
        self.seq = 0
        self.receiver = None
        self.waiting = None
        self.sent = self.started
        self.node = "START"

    def budget(self, message: dict) -> None:
        self.received = self.loop.time()
        require(message["remainingMs"] <= self.remaining)
        self.remaining = message["remainingMs"]
        self.deadline = min(self.deadline, self.received + self.remaining / 1000)

    async def start(self) -> None:
        async with asyncio.timeout(3):
            message = decode(await self.ws.recv())
        require(message["type"] == "START")
        self.run = message["run"]
        self.budget(message)

    async def listen(self) -> None:
        """Un único receptor también vigila cierres y cancelación entre nodos."""
        while True:
            message = decode(await self.ws.recv())
            require(message["run"] == self.run)
            if message["type"] in ("CANCEL", "ERROR"):
                # El último RESULT puede cruzarse con la nueva petición en tránsito.
                require(self.seq - int(self.waiting is not None) <= message["seq"] <= self.seq)
                raise Interrupted(message.get("code", "CANCEL"))
            require(self.waiting is not None and message["seq"] == self.seq)
            if message["type"] == "RESULT":
                self.budget(message)
            else:
                self.received = self.loop.time()
            self.waiting.set_result(message)
            self.waiting = None
            if message["type"] == "ACK":
                return

    async def exchange(self, fields: dict) -> dict:
        # TaskGroup puede tardar un ciclo en cancelar un nodo ya planificado.
        # Si el receptor terminó, propagar su causa antes de emitir otro paso.
        if self.receiver is not None and self.receiver.done():
            self.receiver.result()
            raise ProtocolError()
        finish = fields["type"] == "FINISH"
        now = self.loop.time()
        send_by = min(self.received + DECISION, self.deadline - (0 if finish else RESERVE))
        if self.seq >= MAX_STEPS or now >= send_by:
            raise LimitError()
        self.seq += 1
        self.node = fields.get("op", "FINISH")
        message = dict(v=2, run=self.run, seq=self.seq, **fields)
        self.waiting = response = self.loop.create_future()
        self.decision_ms = round((now - self.received) * 1000, 3)
        self.sent = now
        async with asyncio.timeout_at(send_by):
            await self.ws.send(json.dumps(message, separators=(",", ":")))
        async with asyncio.timeout_at(self.deadline):
            reply = await response
        if finish:
            require(reply["type"] == "ACK" and reply["outcome"] == fields["outcome"])
            return {}
        require(reply["type"] == "RESULT" and reply["op"] == fields["op"])
        facts = reply["facts"]
        if "ref" in fields:
            require(facts.get("ref") == fields["ref"])
        return facts

    def trace(self, node: str, target: str, reason: str, outcome: str | None) -> None:
        TRACE.info(json.dumps(dict(alias=self.alias, seq=self.seq, node=node,
                                   target=target, reason=reason, outcome=outcome,
                                   decisionMs=self.decision_ms,
                                   exchangeMs=round((self.received - self.sent) * 1000, 3),
                                   elapsedMs=round((self.loop.time() - self.started) * 1000, 3))))

    def stopped(self, reason: str) -> None:
        TRACE.info(json.dumps(dict(alias=self.alias, seq=self.seq, node=self.node,
                                   target="STOP", reason=reason,
                                   elapsedMs=round((self.loop.time() - self.started) * 1000, 3))))
