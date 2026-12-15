"""Servicio WSS v2. Las rutas PEM las proporciona el entorno de ejecución."""

import argparse
import asyncio
import json
import logging
import ssl
from contextlib import suppress
from http import HTTPStatus

from cryptography import x509
from cryptography.x509.oid import ExtendedKeyUsageOID
from websockets.asyncio.server import serve
from websockets.exceptions import ConnectionClosed

from graph import run_graph
from langgraph.errors import GraphRecursionError
from protocol import MAX_BYTES, LimitError, ProtocolError
from turn import Interrupted, Turn

CLIENT = "urn:wellmart:orquestacion:java"
PROTOCOL = "wellmart.turn.v2"
PATH = "/v2/turnos"

# Evitar trazas de cabeceras, fragmentos y motivos de cierre del interlocutor.
WIRE = logging.Logger("canal.wss")
WIRE.addHandler(logging.NullHandler())


def server_context(*, ca=None, cadata=None) -> ssl.SSLContext:
    ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    ctx.verify_mode = ssl.CERT_REQUIRED
    ctx.load_verify_locations(cafile=ca, cadata=cadata)
    return ctx


def authorize(ws, request):
    """Comprueba identidad y destino antes de aceptar el ascenso a WebSocket."""
    tls = ws.transport.get_extra_info("ssl_object")
    valid = False
    if tls and tls.getpeercert(binary_form=True):
        cert = x509.load_der_x509_certificate(tls.getpeercert(binary_form=True))
        with suppress(x509.ExtensionNotFound):
            names = cert.extensions.get_extension_for_class(x509.SubjectAlternativeName).value
            usage = cert.extensions.get_extension_for_class(x509.ExtendedKeyUsage).value
            valid = (CLIENT in names.get_values_for_type(x509.UniformResourceIdentifier)
                     and ExtendedKeyUsageOID.CLIENT_AUTH in usage)
    if (not valid or request.path != PATH
            or any(h in request.headers for h in ("Origin", "Cookie", "Authorization",
                                                   "Proxy-Authorization"))):
        return ws.respond(HTTPStatus.FORBIDDEN, "AUTH\n")
    if request.headers.get_all("Sec-WebSocket-Protocol") != [PROTOCOL]:
        return ws.respond(HTTPStatus.BAD_REQUEST, "PROTOCOL\n")
    return None


async def run_turn(turn: Turn) -> None:
    await turn.start()
    try:
        async with asyncio.TaskGroup() as group:
            turn.receiver = group.create_task(turn.listen())
            await run_graph(turn)
    except ExceptionGroup as failures:
        # Al fallar el receptor TaskGroup cancela también el nodo pendiente.
        raise failures.exceptions[0] from None


async def handle(ws) -> None:
    turn = Turn(ws)
    try:
        await run_turn(turn)
        return
    except Interrupted as stop:
        turn.stopped(stop.args[0])
        return
    except (TimeoutError, LimitError, GraphRecursionError):
        code = "LIMIT"
    except (ConnectionClosed, OSError):
        turn.stopped("TRANSPORT")
        return
    except ProtocolError:
        code = "PROTOCOL"
    except Exception:
        code = "GRAPH"
    turn.stopped(code)
    if turn.run and turn.loop.time() < turn.deadline:
        with suppress(ConnectionClosed, OSError):
            async with asyncio.timeout_at(min(turn.loop.time() + 1, turn.deadline)):
                await ws.send(json.dumps(dict(v=2, run=turn.run, seq=turn.seq,
                                              type="ERROR", code=code)))
    await ws.close(1008)


def listen(ctx: ssl.SSLContext, port: int = 8765):
    return serve(handle, "127.0.0.1", port, ssl=ctx, process_request=authorize,
                 subprotocols=[PROTOCOL], origins=[None], compression=None,
                 max_size=MAX_BYTES, max_queue=1, open_timeout=3, close_timeout=1,
                 server_header=None, logger=WIRE)


async def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ca", required=True)
    parser.add_argument("--cert", required=True)
    parser.add_argument("--key", required=True)
    parser.add_argument("--port", type=int, default=8765)
    args = parser.parse_args()
    ctx = server_context(ca=args.ca)
    ctx.load_cert_chain(args.cert, args.key)
    async with listen(ctx, args.port) as server:
        await server.serve_forever()


if __name__ == "__main__":
    logging.basicConfig(level=logging.INFO, format="%(message)s")
    try:
        asyncio.run(main())
    except (OSError, ValueError):
        raise SystemExit("Servicio WSS no disponible") from None
