"""PG1–PG2. Copia lógica en memoria entre los dos entornos excluyentes."""
import hashlib
import json
import logging
import re
import secrets
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
SOURCE = 'mongodb-search-postgres-1'
HERMANO = ROOT.parent / '16 - mongodb-cluster'
MONTAJES = {
    SOURCE: ('data/postgres', '/var/lib/postgresql'),
    'mongodb-search-embeddings-1': ('data/embeddings', '/models'),
    'mongodb-search-fechas-1': ('data-models/postgresql-model/06-actualizar-fechas.sql',
                                '/scripts/06-actualizar-fechas.sql'),
}
TARGET = 'wellmart-roc-ola10-postgres-1'
VOLUME = 'wellmart-roc-ola10_pgdata'
DB = 'wellmart_ola10'
OWNER = 'ola10_owner'
COMPOSE = ['compose', '-f', str(HERE / 'compose.yaml'), '-p', 'wellmart-roc-ola10']
TABLES = 'categoria cliente control_fechas detalle_orden devolucion direccion orden pago pais precio_producto producto tienda'.split()


def require(condition: bool, message: str) -> None:
    """Detiene la preparación si una precondición no se cumple."""
    if not condition:
        raise RuntimeError(message)


def docker(*args: str, data: bytes = b'') -> bytes:
    """Mantiene el archivo binario y las variables sensibles fuera del registro."""
    proc = subprocess.run(['docker', *args], input=data, capture_output=True, timeout=130)
    if proc.returncode:
        logging.error('Docker %s, código %s', args[0], proc.returncode)
        # Evitar que excepciones con SQL o mensajes del servidor divulguen datos.
        raise RuntimeError('Falló una operación sobre el contenedor')
    return proc.stdout


def activos() -> dict[str, str]:
    filas = docker('ps', '--no-trunc', '--filter', 'label=com.docker.compose.project=mongodb-search',
                   '--format', '{{.Names}} {{.ID}}').decode().splitlines()
    ids = dict(fila.split() for fila in filas)
    require(len(filas) == len(ids) == len(set(ids.values())) and
            all(re.fullmatch('[a-f0-9]{64}', cid) for cid in ids.values()), 'Identificadores de origen inválidos')
    return ids


def misma_ruta(valor: str, esperada: Path) -> bool:
    ruta = Path(valor)
    return (ruta.is_absolute() and ruta.anchor.casefold() == esperada.anchor.casefold()
            and ruta.resolve() == esperada.resolve())


def inspeccionar(nombre: str, carpeta: Path):
    # Pedir solo metadatos de identidad. El inspect completo incluye el entorno.
    formato = ('[{{json .Id}},{{json (index .Config.Labels "com.docker.compose.project.working_dir")}},'
               '{{json .Mounts}},{{json .Config.Image}}]')
    cid, directorio, montajes, imagen = json.loads(docker('inspect', '-f', formato, nombre))
    require(re.fullmatch('[a-f0-9]{64}', cid) and directorio and misma_ruta(directorio, carpeta),
            'Identidad de Compose incorrecta')
    return cid, montajes, imagen


def verificar_origen(ids: dict[str, str]) -> None:
    for nombre, esperado in ids.items():
        cid, montajes, _ = inspeccionar(nombre, HERMANO)
        ruta, destino = MONTAJES[nombre]
        # La imagen de fechas también puede crear un volumen anónimo de PostgreSQL.
        if nombre == 'mongodb-search-fechas-1' and len(montajes) == 2:
            volumen = next((m for m in montajes if m.get('Type') == 'volume'
                            and m.get('Destination') == '/var/lib/postgresql'), None)
            require(volumen and re.fullmatch('[0-9a-f]{64}', volumen.get('Name', '')),
                    'Volumen de fechas no reconocido')
            labels = json.loads(docker('volume', 'inspect', '-f', '{{json .Labels}}', volumen['Name']))
            require(isinstance(labels, dict) and 'com.docker.volume.anonymous' in labels,
                    'El volumen de fechas debe ser anónimo')
            montajes = [m for m in montajes if m is not volumen]
        require(cid == esperado and len(montajes) == 1 and montajes[0].get('Type') == 'bind'
                and montajes[0].get('Destination') == destino
                and misma_ruta(montajes[0].get('Source', ''), HERMANO / ruta),
                'El contenedor o montaje del hermano no coincide')
    require(activos() == ids, 'Cambió el origen')


def identificar_clon() -> str:
    cid, montajes, imagen = inspeccionar(TARGET, HERE)
    require(len(montajes) == 1 and montajes[0].get('Type') == 'volume' and montajes[0].get('Name') == VOLUME
            and montajes[0].get('Destination') == '/var/lib/postgresql', 'Volumen incorrecto')
    require(imagen.startswith('postgres:18.'), 'Versión incorrecta')
    return cid


def psql_args(target: bool, cid: str) -> list[str]:
    """Usa el socket del contenedor, sin credenciales de red del origen."""
    return ['exec', '-i', cid, 'psql', '-XqAt',
            '-v', 'ON_ERROR_STOP=1', '-U', OWNER if target else 'wellmart',
            '-d', DB if target else 'wellmart']


def target_sql(sql: str, cid: str) -> str:
    """Ejecuta SQL administrativo exclusivamente en el clon."""
    return docker(*psql_args(True, cid), data=sql.encode()).decode().strip()


def assert_target(cid: str) -> None:
    """Comprueba proyecto, volumen, publicación y exclusión del origen."""
    require(not activos(), 'El hermano sigue activo')
    require(identificar_clon() == cid, 'Cambió el clon')
    require(docker('port', cid, '5432/tcp').strip() == b'127.0.0.1:55432', 'Puerto incorrecto')
    require(target_sql("SELECT current_database() || ':' || current_user;", cid) == DB + ':' + OWNER,
            'Identidad de destino incorrecta')


def rotate_role(cid: str | None = None) -> str:
    """Entrega al proceso llamador una contraseña aleatoria de uso temporal."""
    cid = cid or identificar_clon()
    assert_target(cid)
    return configurar_lector(cid)


def configurar_lector(cid: str) -> str:
    """Solo después de que el llamador compruebe la identidad del destino."""
    pwd = secrets.token_hex(24)
    grants = (ROOT / 'data-models/postgresql-model/03-rol-solo-lectura.sql').read_text(encoding='utf-8')
    target_sql("\\set copilot_password " + pwd + "\n" + grants + "\n", cid)
    return pwd


def control(*, estable=False) -> str:
    """Calcula firmas independientes del orden físico y totales agregados."""
    # Solo el servicio fechas puede mover estos campos. El cotejo de la
    # restauración conserva todos los datos, incluidas las fechas originales.
    moviles = {
        'orden': ['fecha_orden', 'fecha_envio', 'fecha_entrega_estimada', 'fecha_entrega'],
        'pago': ['pagado_en'],
        'devolucion': ['fecha_solicitud', 'fecha_resolucion'],
        'control_fechas': ['fecha_referencia', 'actualizado_en'],
    }
    def fila(tabla):
        if estable and tabla in moviles:
            return "(to_jsonb(r) - ARRAY[" + ",".join(repr(k) for k in moviles[tabla]) + "])::text"
        return "row_to_json(r)::text"

    parts = [
        f"SELECT '{table}', count(*),md5(string_agg(md5({fila(table)}),'' ORDER BY md5({fila(table)}))) FROM retail.{table} r;"
        for table in TABLES
    ]
    return "SET timezone='UTC';\n" + '\n'.join(parts) + """
SELECT 'vistas',count(*),md5(string_agg(viewname||definition,'' ORDER BY viewname))
 FROM pg_views WHERE schemaname='retail';
SELECT 'indices',count(*),md5(string_agg(indexdef,'' ORDER BY indexname))
 FROM pg_indexes WHERE schemaname='retail';
SELECT 'restricciones',count(*),md5(string_agg(conname||pg_get_constraintdef(oid),'' ORDER BY conname,pg_get_constraintdef(oid)))
 FROM pg_constraint WHERE connamespace='retail'::regnamespace;
SELECT 'secuencias',count(*),md5(string_agg(sequencename||coalesce(last_value::text,'-'),'' ORDER BY sequencename))
 FROM pg_sequences WHERE schemaname='retail';
SELECT 'tablas',count(*) FROM pg_tables WHERE schemaname='retail';
SELECT 'ordenes',moneda,sum(total) FROM retail.v_orden_resumen GROUP BY moneda ORDER BY moneda;
SELECT 'pagos',o.moneda,sum(p.monto) FROM retail.v_pago p
 JOIN retail.orden o USING (orden_id) GROUP BY o.moneda ORDER BY o.moneda;
"""


def export_snapshot(cid: str, *, solo_retail=False, local=False) -> tuple[bytes, str]:
    """Comparte la misma instantánea entre pg_dump y los controles SQL."""
    with subprocess.Popen(['docker', *psql_args(local, cid)], stdout=subprocess.PIPE,
                          stdin=subprocess.PIPE, stderr=subprocess.DEVNULL) as proc:
        proc.stdin.write(b"BEGIN ISOLATION LEVEL REPEATABLE READ READ ONLY;\nSELECT pg_export_snapshot();\n")
        proc.stdin.flush()
        try:
            snapshot = proc.stdout.readline().decode().strip()
            require(re.fullmatch('[0-9A-Fa-f-]+', snapshot), 'No se obtuvo instantánea')
            archive = docker('exec', cid, 'pg_dump', '-U', OWNER if local else 'wellmart',
                             '-d', DB if local else 'wellmart',
                             '--format=custom', '--no-acl', '--lock-wait-timeout=5s', '--snapshot='+snapshot,
                             *(['--schema=retail'] if solo_retail else []))
            require(archive.startswith(b'PGDMP'), 'Archivo incompleto')
            catalog = docker('exec', '-i', cid, 'pg_restore', '--list', data=archive)
            require(catalog.count(b'TABLE DATA retail ') == len(TABLES), 'Catálogo inesperado')
        finally:
            result, _ = proc.communicate((control() + 'ROLLBACK;\n').encode(), timeout=60)
    require(proc.returncode == 0 and b'tablas|12' in result and b'vistas|6|' in result, 'Control incompleto')
    return archive, result.decode().strip()


def clone() -> None:
    """Requiere origen identificado, activo y sin el servicio de actualización."""
    origen = activos()
    require(set(origen) == {SOURCE}, 'Origen no exclusivo')
    verificar_origen(origen)
    require(TARGET not in docker('ps','-a','--format','{{.Names}}').decode().splitlines()
            and VOLUME not in docker('volume','ls','--format','{{.Name}}').decode().splitlines(),
            'El destino ya existe. Se conserva intacto')
    logging.info('Exportando origen en modo de lectura')
    archive, before = export_snapshot(origen[SOURCE])
    verificar_origen(origen)
    docker('stop', '--time', '45', origen[SOURCE])
    require(docker('inspect','-f','{{.State.Status}}',origen[SOURCE]).strip() == b'exited'
            and not activos(), 'Origen activo')
    logging.info('Origen detenido, iniciando destino vacío')
    docker(*COMPOSE, 'up', '-d', '--wait', '--wait-timeout', '80')
    cid = identificar_clon()
    assert_target(cid)
    require(target_sql("SELECT count(*) FROM pg_namespace WHERE nspname='retail';", cid) == '0', 'Destino ocupado')
    docker('exec','-i',cid,'pg_restore','-U',OWNER,'-d',DB,'--no-owner','--no-privileges',
           '--exit-on-error','--single-transaction',data=archive)
    after = target_sql(control(), cid)
    if after != before:
        different = {s.split('|')[0] for s in set(after.splitlines()) ^ set(before.splitlines())}
        raise RuntimeError('Diferencias en ' + ', '.join(sorted(different)))
    target_sql("COMMENT ON DATABASE wellmart_ola10 IS 'wellmart-roc-ola10';", cid)
    rotate_role(cid)
    logging.info('Corte comprobado. %d bytes. Firma de control %s',len(archive),
                 hashlib.sha256(after.encode()).hexdigest())
    for row in after.splitlines():
        label, number, *_ = row.split('|')
        if label not in {'ordenes','pagos'}:
            logging.info('%s %s', label, number)


if __name__ == '__main__':
    logging.basicConfig(level=logging.INFO)
    clone()
