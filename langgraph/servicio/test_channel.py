"""Integración local mTLS sin servicios externos, archivos de claves ni dobles de TLS."""

import asyncio
import base64
import json
import os
import ssl
import sys
import unittest

from cryptography.hazmat.primitives.serialization import Encoding, pkcs12
from cryptography.x509.oid import ExtendedKeyUsageOID
from websockets.asyncio.client import connect
from websockets.exceptions import ConnectionClosed, InvalidMessage, InvalidStatus

from channel import PATH, PROTOCOL, listen
from pipe import issue, load_identity, server_identity
from protocol import MAX_BYTES
from test_graph import HERE, ORDER


def client(ca, identity=None):
    ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
    ctx.load_verify_locations(cadata=ca.public_bytes(Encoding.PEM).decode())
    if identity:
        load_identity(ctx, *identity)
    return ctx


def connection(ctx, port, path=PATH, protocols=(PROTOCOL,), **options):
    return connect(f"wss://127.0.0.1:{port}{path}", ssl=ctx, subprotocols=protocols,
                   proxy=None, open_timeout=3, close_timeout=1, **options)


async def order(test, ws):
    test.assertEqual(ws.subprotocol, PROTOCOL)
    test.assertNotIn("Sec-WebSocket-Extensions", ws.response.headers)
    for message in ORDER:
        if message["type"] in ("STEP", "FINISH"):
            test.assertEqual(json.loads(await asyncio.wait_for(ws.recv(), 2)), message)
        else:
            raw = json.dumps(message)
            await ws.send([raw[:12], raw[12:]])
    await asyncio.wait_for(ws.wait_closed(), 2)
    test.assertEqual(ws.close_code, 1000)


class ServerTest(unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self):
        self.root = issue("root")
        server = await self.enterAsyncContext(listen(server_identity(self.root), 0))
        self.port = server.sockets[0].getsockname()[1]
        self.ctx = client(self.root[1], issue("java", self.root))

    async def test_order_fragmented(self):
        async with connection(self.ctx, self.port) as ws:
            await order(self, ws)

    async def test_tls(self):
        # En modo debug asyncio imprime también los rechazos de TLS esperados.
        loop = asyncio.get_running_loop()
        self.addCleanup(loop.set_debug, loop.get_debug())
        loop.set_debug(False)
        for identity in (None, issue("java", issue("other")),
                         issue("java", self.root, expired=True),
                         issue("java", self.root, usage=ExtendedKeyUsageOID.SERVER_AUTH)):
            ctx = client(self.root[1], identity)
            with self.assertRaises((InvalidMessage, ssl.SSLError, ConnectionResetError, ConnectionClosed)):
                async with connection(ctx, self.port):
                    self.fail("Se aceptó una identidad inválida")
        wrong_uri = client(self.root[1], issue("java", self.root, uri="urn:other"))
        with self.assertRaises(InvalidStatus) as refused:
            async with connection(wrong_uri, self.port):
                self.fail("Se aceptó un SAN URI ajeno")
        self.assertEqual(refused.exception.response.status_code, 403)

    async def test_handshake(self):
        for options in (dict(path="/"), dict(path=PATH + "?x"), dict(origin="https://localhost"),
                        dict(additional_headers={"Cookie": "x"}),
                        dict(additional_headers={"Authorization": "x"}),
                        dict(protocols=None), dict(protocols=["wellmart.turn.v1"])):
            with self.subTest(options=options), self.assertRaises(InvalidStatus) as refused:
                async with connection(self.ctx, self.port, **options):
                    self.fail("Se aceptó una negociación inválida")
            self.assertIn(refused.exception.response.status_code, (400, 403))

    async def test_bad_start(self):
        raw = json.dumps(ORDER[0])
        for payload, code in ((raw.encode(), 1008), (raw + "{}", 1008),
                              (json.dumps(ORDER[2]), 1008),
                              ([raw, " " * MAX_BYTES], 1009)):
            async with connection(self.ctx, self.port) as ws:
                await ws.send(payload)
                with self.assertRaises(ConnectionClosed):
                    await asyncio.wait_for(ws.recv(), 2)
                self.assertEqual(ws.close_code, code)

    async def test_second_start(self):
        async with connection(self.ctx, self.port) as ws:
            await ws.send(json.dumps(ORDER[0]))
            self.assertEqual(json.loads(await ws.recv()), ORDER[1])
            await ws.send(json.dumps(ORDER[0]))
            first = json.loads(await asyncio.wait_for(ws.recv(), 2))
            self.assertEqual(first["type"], "ERROR")
            self.assertEqual(first["code"], "PROTOCOL")

    async def test_cancel_and_disconnect(self):
        async with connection(self.ctx, self.port) as ws:
            await ws.send(json.dumps(ORDER[0]))
            self.assertEqual(json.loads(await ws.recv()), ORDER[1])
            await ws.send(json.dumps(dict(v=2, run=ORDER[0]["run"], type="CANCEL", seq=1)))
            with self.assertRaises(ConnectionClosed):
                await asyncio.wait_for(ws.recv(), 2)
            self.assertEqual(ws.close_code, 1000)
        async with connection(self.ctx, self.port) as ws:
            await ws.send(json.dumps(ORDER[0]))
            self.assertEqual(json.loads(await ws.recv()), ORDER[1])
        async with connection(self.ctx, self.port) as ws:
            await order(self, ws)


class PipeTest(unittest.IsolatedAsyncioTestCase):
    async def test_private_pipe(self):
        process = await asyncio.create_subprocess_exec(
            sys.executable, "-B", str(HERE / "pipe.py"), env={"OLA10_PIPE": "1"},
            stdin=asyncio.subprocess.PIPE, stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE)
        try:
            line = await asyncio.wait_for(process.stdout.readline(), 12)
            self.assertTrue(bool(line), "Lanzador de pruebas no disponible en 8765")
            blob = base64.b64decode(line.strip(), validate=True)
            key, cert, chain = pkcs12.load_key_and_certificates(blob[48:], blob[:48])
            self.assertEqual(len(chain), 1)
            async with connection(client(chain[0], (key, cert)), 8765) as ws:
                await order(self, ws)
        finally:
            process.stdin.close()
            try:
                await asyncio.wait_for(process.wait(), 5)
            except TimeoutError:
                process.kill()
                await process.wait()
                raise
        self.assertEqual(process.returncode, 0)
        self.assertFalse(await process.stdout.read())
        trace = (await process.stderr.read()).decode()
        self.assertNotIn(ORDER[0]["run"], trace)
        self.assertNotIn("reqA", trace)
        self.assertEqual([json.loads(x)["node"] for x in trace.splitlines()],
                         [m.get("op", "FINISH") for m in ORDER[1::2]])
