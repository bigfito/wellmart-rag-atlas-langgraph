"""Canal efímero WSS de 10B en WSL. Todo el material TLS vive en memoria."""
import asyncio
import base64
import datetime as dt
import ipaddress
import logging
import os
import ssl
import sys

from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization as fmt
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.hazmat.primitives.serialization import pkcs12
from cryptography.x509.oid import ExtendedKeyUsageOID, NameOID
from websockets.asyncio.server import serve

CLIENT = 'urn:wellmart:orquestacion:java'
PROTOCOL = 'wellmart.turn.v2'


def issue(name, parent=None):
    """Emite una identidad para un solo ensayo."""
    key = ec.generate_private_key(ec.SECP256R1())
    subject = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, name)])
    now = dt.datetime.now(dt.UTC)
    cert = (x509.CertificateBuilder().subject_name(subject)
            .issuer_name(parent[1].subject if parent else subject)
            .serial_number(x509.random_serial_number()).public_key(key.public_key())
            .not_valid_before(now - dt.timedelta(minutes=5))
            .not_valid_after(now + dt.timedelta(hours=2))
            .add_extension(x509.BasicConstraints(ca=not parent, path_length=None), True))
    if parent:
        client = name == 'java'
        san = ([x509.UniformResourceIdentifier(CLIENT)] if client else
               [x509.DNSName('localhost'), x509.IPAddress(ipaddress.ip_address('127.0.0.1'))])
        eku = ExtendedKeyUsageOID.CLIENT_AUTH if client else ExtendedKeyUsageOID.SERVER_AUTH
        cert = (cert.add_extension(x509.SubjectAlternativeName(san), False)
                .add_extension(x509.ExtendedKeyUsage([eku]), False))
    return key, cert.sign(parent[0] if parent else key, hashes.SHA256())


def identities():
    """Instala la llave del servidor en un descriptor RAM de Linux."""
    root = issue('ola10')
    key, server = issue('localhost', root)
    client_key, client_cert = issue('java', root)
    ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    ctx.verify_mode = ssl.CERT_REQUIRED
    ctx.load_verify_locations(cadata=root[1].public_bytes(fmt.Encoding.PEM).decode())
    load_identity(ctx, key, server)
    password = os.urandom(24).hex().encode()
    client = pkcs12.serialize_key_and_certificates(b'java', client_key, client_cert,
                                                 [root[1]], fmt.BestAvailableEncryption(password))
    return ctx, password + client, root


def load_identity(ctx, key, cert):
    """Carga una identidad temporal sin escribir la clave en el proyecto."""
    with os.fdopen(os.memfd_create('ola10'), 'wb') as pem:
        pem.write(cert.public_bytes(fmt.Encoding.PEM))
        pem.write(key.private_bytes(fmt.Encoding.PEM, fmt.PrivateFormat.PKCS8, fmt.NoEncryption()))
        pem.flush()
        ctx.load_cert_chain(f'/proc/self/fd/{pem.fileno()}')


async def reject_invalid(root):
    """B4. Probar identidad de otra CA y subprotocolo antiguo antes de iniciar Java."""
    from websockets.asyncio.client import connect
    from websockets.exceptions import InvalidStatus, InvalidMessage, ConnectionClosed
    for old in (False, True):
        context = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
        context.load_verify_locations(cadata=root[1].public_bytes(fmt.Encoding.PEM).decode())
        load_identity(context, *issue('java', root if old else issue('otra-ca')))
        proto = 'wellmart.turn.v1' if old else PROTOCOL
        try:
            async with connect('wss://127.0.0.1:8765/v2/turnos', ssl=context,
                               subprotocols=[proto], proxy=None, open_timeout=3) as ws:
                await ws.send('{"v":2,"type":"START","seq":0,"remainingMs":90000,'
                              '"run":"bee9c555-5566-4be4-8260-a97c170dabe4"}')
                await asyncio.wait_for(ws.recv(), 2)
                raise RuntimeError('Se aceptó una identidad o versión inválida')
        except InvalidStatus as failure:
            if not old or failure.response.status_code != 400:
                raise
        except InvalidMessage as failure:
            # TLS 1.3 puede cerrar el flujo antes de la primera línea HTTP.
            if old or not isinstance(failure.__cause__, EOFError):
                raise
        except (ssl.SSLError, ConnectionResetError, ConnectionClosed):
            if old:
                raise
    print('B4 previo: CA ajena y versión anterior rechazadas', file=sys.stderr)


async def main():
    """El lanzador recibe la identidad de cliente por un pipe privado."""
    if sys.stdout.isatty() or os.environ.get('OLA10_PIPE') != '1':
        raise SystemExit('Se requiere el lanzador de 10B')
    from graph import run_turn

    async def handle(ws):
        cert = ws.transport.get_extra_info('peercert')
        if (not cert or ('URI', CLIENT) not in cert.get('subjectAltName', ())
                or ws.request.path != '/v2/turnos' or ws.subprotocol != PROTOCOL):
            await ws.close(1008)
            return
        try:
            async with asyncio.timeout(90):
                await run_turn(ws)
        except Exception as exc:
            logging.warning('Canal interrumpido: %s', type(exc).__name__)
            await ws.close(1008)

    ctx, client, root = identities()
    async with serve(handle, '127.0.0.1', 8765, ssl=ctx, subprotocols=[PROTOCOL],
                     origins=[None], compression=None, max_size=16384, max_queue=1):
        if os.environ.get('OLA10_CHECK_CHANNEL') == '1':
            await reject_invalid(root)
        sys.stdout.buffer.write(base64.b64encode(client) + b'\n')
        sys.stdout.flush()
        await asyncio.to_thread(sys.stdin.buffer.read, 1)


if __name__ == '__main__':
    asyncio.run(main())
