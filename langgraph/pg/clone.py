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


def psql_args(target: bool) -> list[str]:
    """Usa el socket del contenedor, sin credenciales de red del origen."""
    return ['exec', '-i', TARGET if target else SOURCE, 'psql', '-XqAt',
            '-v', 'ON_ERROR_STOP=1', '-U', OWNER if target else 'wellmart',
            '-d', DB if target else 'wellmart']


def target_sql(sql: str) -> str:
    """Ejecuta SQL administrativo exclusivamente en el clon."""
    return docker(*psql_args(True), data=sql.encode()).decode().strip()


def assert_target() -> None:
    """Comprueba proyecto, volumen, publicación y exclusión del origen."""
    require(not docker('ps', '--filter', 'label=com.docker.compose.project=mongodb-search',
                       '--format', '{{.Names}}').strip(), 'El hermano sigue activo')
    mount = json.loads(docker('inspect', '-f', '{{json .Mounts}}', TARGET))
    require(len(mount) == 1 and mount[0].get('Name') == VOLUME and
            mount[0]['Destination'] == '/var/lib/postgresql', 'Volumen incorrecto')
    require(docker('port', TARGET, '5432/tcp').strip() == b'127.0.0.1:55432', 'Puerto incorrecto')
    require(target_sql("SELECT current_database() || ':' || current_user;") == DB + ':' + OWNER,
            'Identidad de destino incorrecta')


def rotate_role() -> str:
    """Entrega al proceso llamador una contraseña aleatoria de uso temporal."""
    assert_target()
    pwd = secrets.token_hex(24)
    grants = (ROOT / 'data-models/postgresql-model/03-rol-solo-lectura.sql').read_text(encoding='utf-8')
    target_sql("\\set copilot_password " + pwd + "\n" + grants + "\n")
    return pwd


def control() -> str:
    """Calcula firmas independientes del orden físico y totales agregados."""
    parts = [
        f"SELECT '{table}', count(*),md5(string_agg(md5(row_to_json(r)::text),'' ORDER BY md5(row_to_json(r)::text))) FROM retail.{table} r;"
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


def export_snapshot() -> tuple[bytes, str]:
    """Comparte la misma instantánea entre pg_dump y los controles SQL."""
    with subprocess.Popen(['docker', *psql_args(False)], stdout=subprocess.PIPE,
                          stdin=subprocess.PIPE, stderr=subprocess.DEVNULL) as proc:
        proc.stdin.write(b"BEGIN ISOLATION LEVEL REPEATABLE READ READ ONLY;\nSELECT pg_export_snapshot();\n")
        proc.stdin.flush()
        try:
            snapshot = proc.stdout.readline().decode().strip()
            require(re.fullmatch('[0-9A-Fa-f-]+', snapshot), 'No se obtuvo instantánea')
            archive = docker('exec', SOURCE, 'pg_dump', '-U', 'wellmart', '-d', 'wellmart',
                             '--format=custom', '--no-acl', '--lock-wait-timeout=5s', '--snapshot='+snapshot)
            require(archive.startswith(b'PGDMP'), 'Archivo incompleto')
            catalog = docker('exec', '-i', SOURCE, 'pg_restore', '--list', data=archive)
            require(catalog.count(b'TABLE DATA retail ') == len(TABLES), 'Catálogo inesperado')
        finally:
            result, _ = proc.communicate((control() + 'ROLLBACK;\n').encode(), timeout=60)
    require(proc.returncode == 0 and b'tablas|12' in result and b'vistas|6|' in result, 'Control incompleto')
    return archive, result.decode().strip()


def clone() -> None:
    """Requiere origen identificado, activo y sin el servicio de actualización."""
    mounts = json.loads(docker('inspect', '-f', '{{json .Mounts}}', SOURCE))
    expected = ROOT.parent / '16 - mongodb-cluster/data/postgres'
    require(len(mounts) == 1 and Path(mounts[0]['Source']).resolve() == expected.resolve(),
            'El montaje del hermano no coincide')
    require(docker('ps', '--filter', 'label=com.docker.compose.project=mongodb-search',
                   '--format', '{{.Names}}').decode().strip() == SOURCE, 'Origen no exclusivo')
    require(TARGET not in docker('ps','-a','--format','{{.Names}}').decode().splitlines()
            and VOLUME not in docker('volume','ls','--format','{{.Name}}').decode().splitlines(),
            'El destino ya existe. Se conserva intacto')
    logging.info('Exportando origen en modo de lectura')
    archive, before = export_snapshot()
    docker('stop', '--time', '45', SOURCE)
    require(docker('inspect','-f','{{.State.Status}}',SOURCE).strip() == b'exited', 'Origen activo')
    logging.info('Origen detenido, iniciando destino vacío')
    docker(*COMPOSE, 'up', '-d', '--wait', '--wait-timeout', '80')
    assert_target()
    require(target_sql("SELECT count(*) FROM pg_namespace WHERE nspname='retail';") == '0', 'Destino ocupado')
    docker('exec','-i',TARGET,'pg_restore','-U',OWNER,'-d',DB,'--no-owner','--no-privileges',
           '--exit-on-error','--single-transaction',data=archive)
    after = target_sql(control())
    if after != before:
        different = {s.split('|')[0] for s in set(after.splitlines()) ^ set(before.splitlines())}
        raise RuntimeError('Diferencias en ' + ', '.join(sorted(different)))
    target_sql("COMMENT ON DATABASE wellmart_ola10 IS 'wellmart-roc-ola10';")
    rotate_role()
    logging.info('Corte comprobado. %d bytes. Firma de control %s',len(archive),
                 hashlib.sha256(after.encode()).hexdigest())
    for row in after.splitlines():
        label, number, *_ = row.split('|')
        if label not in {'ordenes','pagos'}:
            logging.info('%s %s', label, number)


if __name__ == '__main__':
    logging.basicConfig(level=logging.INFO)
    clone()
