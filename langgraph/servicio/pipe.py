"""Lanzador exclusivo de pruebas Linux. stdout es un pipe privado hacia Canal.java."""

import asyncio
import base64
import datetime as dt
import ipaddress
import logging
import os
import stat
import sys

from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization as fmt
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.hazmat.primitives.serialization import pkcs12
from cryptography.x509.oid import ExtendedKeyUsageOID, NameOID

from channel import CLIENT, listen, server_context


def issue(name, parent=None, *, uri=CLIENT, expired=False, usage=None):
    """CA y hojas efímeras con propósitos separados."""
    key = ec.generate_private_key(ec.SECP256R1())
    subject = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, name)])
    now = dt.datetime.now(dt.UTC)
    vida = dt.timedelta(days=7) if os.environ.get("OLA10_DEMO_LOCAL") == "1" else dt.timedelta(hours=2)
    end = now + (dt.timedelta(minutes=-1) if expired else vida)
    cert = (x509.CertificateBuilder().subject_name(subject)
            .issuer_name(parent[1].subject if parent else subject)
            .serial_number(x509.random_serial_number()).public_key(key.public_key())
            .not_valid_before(now - dt.timedelta(minutes=5)).not_valid_after(end)
            .add_extension(x509.BasicConstraints(ca=not parent, path_length=None), True))
    if parent:
        client = name == "java"
        san = ([x509.UniformResourceIdentifier(uri)] if client else
               [x509.DNSName("localhost"), x509.IPAddress(ipaddress.ip_address("127.0.0.1"))])
        eku = ExtendedKeyUsageOID.CLIENT_AUTH if client else ExtendedKeyUsageOID.SERVER_AUTH
        cert = (cert.add_extension(x509.SubjectAlternativeName(san), False)
                .add_extension(x509.ExtendedKeyUsage([usage or eku]), False))
    return key, cert.sign(parent[0] if parent else key, hashes.SHA256())


def load_identity(ctx, key, cert):
    """OpenSSL lee el PEM de un descriptor anónimo en RAM."""
    with os.fdopen(os.memfd_create("turno"), "wb") as pem:
        pem.write(cert.public_bytes(fmt.Encoding.PEM))
        pem.write(key.private_bytes(fmt.Encoding.PEM, fmt.PrivateFormat.PKCS8, fmt.NoEncryption()))
        pem.flush()
        ctx.load_cert_chain(f"/proc/self/fd/{pem.fileno()}")


def server_identity(root):
    ctx = server_context(cadata=root[1].public_bytes(fmt.Encoding.PEM).decode())
    load_identity(ctx, *issue("localhost", root))
    return ctx


def client_line(root):
    key, cert = issue("java", root)
    password = os.urandom(24).hex().encode("ascii")
    archive = pkcs12.serialize_key_and_certificates(
        b"java", key, cert, [root[1]], fmt.BestAvailableEncryption(password))
    return base64.b64encode(password + archive) + b"\n"


async def main():
    mode = os.fstat(sys.stdout.fileno()).st_mode
    if (os.environ.get("OLA10_PIPE") != "1" or sys.stdin.isatty()
            or not (stat.S_ISFIFO(mode) or stat.S_ISSOCK(mode))):
        raise SystemExit("Solo se admite el lanzador con pipe privado de pruebas")
    root = issue("prueba")
    async with listen(server_identity(root)):
        sys.stdout.buffer.write(client_line(root))
        sys.stdout.buffer.flush()
        del root
        await asyncio.to_thread(sys.stdin.buffer.read, 1)


if __name__ == "__main__":
    logging.basicConfig(level=logging.INFO, format="%(message)s")
    asyncio.run(main())
