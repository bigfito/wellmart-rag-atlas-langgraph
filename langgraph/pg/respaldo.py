"""Copia de retail de solo lectura y restauración independiente, una sola vez."""
import argparse
from datetime import datetime, timezone
from hashlib import sha256
import json
from pathlib import Path
import secrets
import time

import clone as c
from propio import DATA, IMAGE, PROJECT, firma, validar

CARPETA = c.ROOT / 'data' / 'backups'


def exportar():
    origen = c.activos()
    c.require(c.SOURCE in origen, 'Falta el PostgreSQL original')
    c.verificar_origen(origen)
    archivo, control = c.export_snapshot(origen[c.SOURCE], solo_retail=True)
    c.verificar_origen(origen)
    guardar(archivo, control, 'wellmart')


def exportar_local():
    """El supervisor valida el montaje antes de leer el clon propio."""
    cid = validar()
    archivo, control = c.export_snapshot(cid, solo_retail=True, local=True)
    c.require(validar() == cid, 'Cambió el clon durante la copia')
    guardar(archivo, control, c.DB)


def guardar(archivo, control, base):
    c.require(CARPETA.resolve() == CARPETA, 'Ruta de respaldo redirigida')
    CARPETA.mkdir(parents=True, exist_ok=True)
    prefijo = base.replace('_', '-')
    ruta = CARPETA / datetime.now(timezone.utc).strftime(prefijo+'-%Y%m%dT%H%M%SZ.dump')
    c.require(not ruta.with_suffix('.json').exists(), 'El manifiesto ya existe')
    with ruta.open('xb') as f:
        f.write(archivo)
    with ruta.with_suffix('.json').open('x', encoding='utf-8') as f:
        json.dump(dict(origen=base+'.retail', sha256=sha256(archivo).hexdigest(),
                       control=firma(control)), f, indent=2)
    c.require(leer(ruta) == (archivo, firma(control)), 'No se verificó la copia escrita')
    print(ruta, firma(control))


def leer(ruta):
    ruta = ruta.resolve(strict=True)
    manifiesto = ruta.with_suffix('.json')
    c.require(ruta.parent == CARPETA and ruta.suffix == '.dump' and manifiesto.resolve() == manifiesto,
              'Ruta de respaldo incorrecta')
    meta = json.loads(manifiesto.read_text(encoding='utf-8'))
    archivo = ruta.read_bytes()
    c.require(meta['origen'] in ('wellmart.retail', c.DB+'.retail') and archivo.startswith(b'PGDMP')
              and sha256(archivo).hexdigest() == meta['sha256'], 'Respaldo incorrecto o incompleto')
    return archivo, meta['control']


def restaurar(ruta):
    archivo, esperado = leer(ruta)
    c.require(DATA.resolve() == DATA and not DATA.is_symlink() and not DATA.is_junction(),
              'El destino debe ser el directorio local de PostgreSQL')
    DATA.mkdir(parents=True, exist_ok=True)
    c.require(all(p.name == '.gitkeep' and p.is_file() and not p.is_symlink() for p in DATA.iterdir()),
              'El destino ya existe. Se conserva intacto')
    c.docker('image', 'inspect', '--format', '{{.Id}}', IMAGE)
    etiqueta = secrets.token_hex(12)
    # Reservar el directorio de esta versión de manera exclusiva, sin reutilizar datos.
    (DATA/'18').mkdir()
    cid = c.docker('run','--rm','-d','--network','none','--pull','never',
                   '--name',f'{PROJECT}-restaurar-{etiqueta}',
                   '--mount',f'type=bind,source={DATA},target=/var/lib/postgresql','-e','POSTGRES_DB='+c.DB,
                   '-e','POSTGRES_USER='+c.OWNER,'--entrypoint','/bin/sh',IMAGE,'-ec',
                   'export POSTGRES_PASSWORD="$(openssl rand -hex 32)"; exec docker-entrypoint.sh postgres'
                   ).decode().strip()
    try:
        for _ in range(60):
            if c.docker('exec',cid,'sh','-c',
                        'pg_isready -h 127.0.0.1 -U ola10_owner -d wellmart_ola10 >/dev/null && echo ok || :').strip():
                break
            time.sleep(1)
        else:
            raise RuntimeError('PostgreSQL no inició')
        c.docker('exec','-i',cid,'pg_restore','-U',c.OWNER,'-d',c.DB,'--no-owner',
                 '--no-privileges','--exit-on-error','--single-transaction',data=archivo)
        control = c.target_sql(c.control(), cid)
        c.require(firma(control) == esperado, 'La restauración difiere del origen')
        c.configurar_lector(cid)
        estable = firma(c.target_sql(c.control(estable=True), cid))
        c.target_sql(f"ALTER DATABASE {c.DB} SET wellmart.firma_estable TO '{estable}';"
                     f"COMMENT ON DATABASE {c.DB} IS 'wellmart-roc-ola10';", cid)
        print('Restauración verificada', esperado)
        for row in control.splitlines():
            nombre, total, *_ = row.split('|')
            if nombre not in {'ordenes','pagos'}:
                print(nombre, total)
    finally:
        c.docker('stop','--time','45',cid)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest='accion', required=True)
    sub.add_parser('exportar')
    sub.add_parser('exportar-local')
    sub.add_parser('restaurar').add_argument('ruta', type=Path)
    args = parser.parse_args()
    if args.accion == 'exportar':
        exportar()
    elif args.accion == 'exportar-local':
        exportar_local()
    else:
        restaurar(args.ruta)
