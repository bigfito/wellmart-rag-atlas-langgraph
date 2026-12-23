"""Servicios de la demo Atlas, independientes del entorno de los ensayos."""
from contextlib import contextmanager
from hashlib import sha256
from pathlib import Path
import stat

import clone as c

PROJECT = 'wellmart-rag-atlas-langgraph'
DATA = c.ROOT / 'data' / 'postgres'
SOCKET = PROJECT + '_socket'
IMAGE = 'postgres:18.7'
SERVICIOS = ('postgres', 'fechas')


def firma(control):
    return sha256(control.encode()).hexdigest()


def compose(*args):
    return c.docker('compose', '--env-file', str(c.ROOT / '.env.example'),
                    '-p', PROJECT, '-f', str(c.ROOT / 'docker-compose.yml'), *args)


def _verificar_clon():
    pgdata = DATA / '18' / 'docker'
    version = pgdata / 'PG_VERSION'
    error = 'Falta el clon de PostgreSQL 18 o su ruta contiene enlaces'
    try:
        for ruta in (DATA.parent, DATA, pgdata.parent, pgdata):
            c.require(stat.S_ISDIR(ruta.lstat().st_mode) and not ruta.is_junction(), error)
        info = version.lstat()
        c.require(stat.S_ISREG(info.st_mode) and info.st_nlink == 1
                  and version.resolve(strict=True) == version
                  and version.read_bytes() in (b'18', b'18\n', b'18\r\n'), error)
    except OSError as exc:
        raise RuntimeError(error) from exc


def _verificar_montajes():
    cid, montajes, imagen = c.inspeccionar(PROJECT + '-postgres-1', c.ROOT)
    destinos = {m.get('Destination'): m for m in montajes}
    datos = destinos.get('/var/lib/postgresql', {})
    socket = destinos.get('/var/run/postgresql', {})
    c.require(imagen == IMAGE and len(montajes) == 2
              and datos.get('Type') == 'bind' and Path(datos.get('Source', '')) == DATA
              and socket.get('Type') == 'volume' and socket.get('Name') == SOCKET,
              'Montajes o versión de PostgreSQL incorrectos')
    return cid


def validar():
    cid = _verificar_montajes()
    _verificar_clon()
    c.require(c.docker('port', cid, '5432/tcp').strip() == b'127.0.0.1:55432', 'Puerto incorrecto')
    marca = c.target_sql("""SELECT current_setting('wellmart.firma_estable', true)
        FROM pg_database WHERE datname=current_database()
        AND current_setting('data_directory')='/var/lib/postgresql/18/docker'
        AND shobj_description(oid,'pg_database')='wellmart-roc-ola10'""", cid)
    c.require(marca == firma(c.target_sql(c.control(estable=True), cid)), 'Copia local modificada')
    return cid


def verificar_pedidos(cid):
    sql = (c.ROOT / 'data-models/postgresql-model/05-verificar-datos.sql').read_text(encoding='utf-8')
    reglas = c.target_sql(sql, cid).splitlines()
    c.require(len(reglas) == 50 and all(fila.endswith('|0') for fila in reglas),
              'Falló la verificación de pedidos del clon')


def estado():
    filas = c.docker('ps', '-a', '--no-trunc', '--filter', 'label=com.docker.compose.project='+PROJECT,
                     '--format', '{{.Names}} {{.ID}} {{.State}}').decode().splitlines()
    resultado = {}
    for fila in filas:
        nombre, cid, estado_actual = fila.split()
        servicio = nombre.removeprefix(PROJECT + '-').removesuffix('-1')
        c.require(servicio in SERVICIOS and nombre == f'{PROJECT}-{servicio}-1'
                  and c.inspeccionar(nombre, c.ROOT)[0] == cid
                  and estado_actual in ('running', 'exited', 'created'), 'Estado inesperado de Compose')
        resultado[servicio] = (cid, estado_actual)
    return resultado


@contextmanager
def servicios():
    _verificar_clon()
    inicial = estado()
    try:
        # Inspeccionar también los contenedores nuevos antes de permitir el arranque.
        if 'postgres' not in inicial:
            compose('create', '--no-recreate', 'postgres')
        cid = _verificar_montajes()
        if 'postgres' in inicial:
            c.require(cid == inicial['postgres'][0], 'Cambió el contenedor de PostgreSQL')
        compose('up', '-d', '--no-recreate', '--wait', '--wait-timeout', '90', *SERVICIOS)
        verificar_pedidos(validar())
        yield
    finally:
        actual = estado()
        if not inicial:
            # El único volumen administrado por Compose es el socket.
            compose('down', '--timeout', '45')
            propios = c.docker('volume', 'ls', '--filter', 'label=com.docker.compose.project='+PROJECT,
                               '--filter', 'label=com.docker.compose.volume=socket', '--format', '{{.Name}}')
            if SOCKET in propios.decode().splitlines():
                c.docker('volume', 'rm', SOCKET)
        else:
            for nombre in reversed(SERVICIOS):
                if nombre not in actual:
                    continue
                cid, estado_actual = actual[nombre]
                if nombre not in inicial:
                    c.docker('stop', '--time', '45', cid)
                    c.docker('rm', cid)
                elif inicial[nombre][0] == cid and inicial[nombre][1] != 'running' and estado_actual == 'running':
                    c.docker('stop', '--time', '45', cid)
