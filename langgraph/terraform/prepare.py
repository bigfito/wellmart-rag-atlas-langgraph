"""Preparación de la copia de ensayo en un Atlas nuevo y vacío. Sin URI en disco."""
import hashlib
import json
import logging
import os
from pathlib import Path
import re
import subprocess
import sys
import time
import uuid
from datetime import datetime, timedelta, UTC
from bson.int64 import Int64

from bson import BSON
from pymongo import MongoClient
from pymongo.operations import SearchIndexModel

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1]))
from migration.verificacion_posterior import verificar_indices

TARGET = 'bigcluster-langgraph'
ATLAS_MODES = ('--prepare-empty-atlas', '--inventario', '--verificar', '--rf33', '--autoembed')
PUBLIC_ENV = {k: os.environ[k] for k in (
    'PATH', 'SYSTEMROOT', 'WINDIR', 'TEMP', 'TMP', 'APPDATA', 'LOCALAPPDATA',
    'USERPROFILE', 'PATHEXT', 'SYSTEMDRIVE', 'HOME') if k in os.environ}


def require(value, reason: str):
    if not value:
        raise ValueError(reason)


def execution_model():
    """Usa la definición canónica de agent_execution, exclusiva del destino Atlas de la ola 10."""
    path=HERE.parents[1]/'data-models/mongodb-model/11-ejecuciones-atlas.json'
    return json.loads(path.read_text(encoding='utf8'))


def manifest():
    """Extrae el esquema Atlas del repositorio y añade la colección operativa."""
    data = subprocess.check_output(['node', str(HERE/'modelo.cjs')],env=PUBLIC_ENV)
    spec = json.loads(data)
    spec['agent_execution'] = execution_model()
    return spec


def signature(rows):
    return hashlib.sha256(b''.join(BSON.encode(row) for row in rows)).digest()


CORTE = {
    'faq': (87, 'e3bbb1aaf95cdd5895d2903e0d66bca1ccf5126456bd6bd89d39b26386d3ff23'),
    'policy': (227, 'ad7346c3b998f9a0f5e448e0e84fbea24e18aad9e4f176b59fe6ff25a4faa0e1'),
}


def validar_corte(docs):
    for name, (count, digest) in CORTE.items():
        require(len(docs[name])==count and signature(docs[name]).hex()==digest,
                'El corpus difiere del corte de 10B')


def corpus():
    """Extrae texto de los PDF versionados. Las huellas se validan antes de conectar."""
    sys.path.insert(0, str(HERE.parents[1]/'knowledge-base/carga'))
    from extractor_pdf import extract_all_corpus_from_pdfs
    from generar_pdfs import PDFBOX_JAR
    require(PDFBOX_JAR.is_file(), 'Se requiere la dependencia local PDFBox')
    faqs, politicas, _, _ = extract_all_corpus_from_pdfs()
    docs = {k:sorted(rows, key=lambda row:row['_id'])
            for k,rows in [('faq',faqs),('policy',politicas)]}
    validar_corte(docs)
    return docs


def copy(docs, dest, spec):
    """Admite un destino vacío o una preparación parcial sin datos de usuarios."""
    existing = set(dest.list_collection_names())
    require(existing <= set(spec), 'Destino inesperado')
    complete = existing == set(spec)
    for name in existing:
        require(dest[name].options().get('validator') == spec[name]['options'].get('validator'),
                'Esquema distinto')
        if not complete and name not in ('faq','policy'):
            require(dest[name].find_one({}) is None, 'Hay ejecuciones previas')
    validar_corte(docs)
    expired = 'POL-TEST-999#1'
    for name in existing.intersection(CORTE):
        rows = list(dest[name].find({'_id':{'$ne':expired}}).sort('_id',1))
        require(not rows or signature(rows).hex()==CORTE[name][1], 'El destino tiene otro contenido')
    for name, model in spec.items():
        collection = dest[name] if name in existing else dest.create_collection(name, **model['options'])
        for index in model['indexes']:
            opts = {k:v for k,v in index.items() if k!='key'}
            collection.create_index(list(index['key'].items()), **opts)
        if name in docs:
            if not collection.find_one({}):
                collection.insert_many(docs[name])
            require(signature(collection.find({'_id':{'$ne':expired}}).sort('_id',1)).hex()==CORTE[name][1],
                    'El corpus cambió')
            if name=='policy' and not collection.find_one({'_id':expired}):
                metadata = dict(docs[name][0]['metadata'],policy_id='POL-TEST-999',section_number=1,
                                status='active',effective_date='2000-01-01',expiration_date='2001-01-01')
                collection.insert_one({'_id':expired, 'metadata':metadata,
                    'content':'¿Cuánto tiempo tengo para devolver un producto comprado en Wellmart?'})
    require(set(dest.list_collection_names()) == set(spec),'Inventario inesperado')
    require(sum(len(list(dest[n].list_indexes()))-1 for n in spec)==19,'Índices ordinarios')
    marker = HERE.parents[1]/('target/ola10-copia-'+os.environ['OLA10_CLUSTER_ID']+'.txt')
    if not complete or not marker.exists():
        customer_removal(dest)
    marker.write_text(
        'FAQ=87 POLICY=227 CONTROL=1 COLLECTIONS=7 INDEXES=19 HASH=OK DELETE=OK',encoding='ascii')
    for name,model in spec.items():
        if not model['search']:
            continue
        collection=dest[name]
        indexes = {s['name'] for s in collection.list_search_indexes()}
        for index in model['search']:
            if index['name'] not in indexes:
                collection.create_search_index(SearchIndexModel(**index))
    return inspect_indexes(dest,spec)


def verify_existing(dest,spec):
    """Coteja el corpus y los índices del ensayo sin crear, reemplazar ni eliminar datos."""
    require(set(dest.list_collection_names())==set(spec),'Inventario inesperado')
    require(sum(len(list(dest[n].list_indexes()))-1 for n in spec)==19,'Índices ordinarios')
    control='POL-TEST-999#1'
    docs={name:list(dest[name].find({'_id':{'$ne':control}}).sort('_id',1)) for name in CORTE}
    validar_corte(docs)
    expired=dest['policy'].find_one({'_id':control})
    require(expired and expired['metadata']['expiration_date']=='2001-01-01','Control de vigencia')
    return inspect_indexes(dest,spec,verify=True)


def inspect_indexes(dest,spec,verify=False):
    require(set(dest.list_collection_names()) == set(spec),'Inventario inesperado')
    deadline = time.monotonic()+900
    while time.monotonic()<deadline:
        indexes = [idx for name in spec if spec[name]['search']
                   for idx in dest[name].list_search_indexes()]
        require(not any(idx['status']=='FAILED' for idx in indexes),'Fallo de índice de búsqueda')
        if len(indexes)==7 and all(idx['status']=='READY' and idx['queryable'] for idx in indexes):
            checks = verificar_indices(dest, auto_memoria=True)
            # Solo agregados y nombres de índices, sin mensajes ni identificadores de ejecución.
            counts = {name:dest[name].count_documents({}) for name in spec}
            active = dest.agent_execution.count_documents({'active':True})
            report = {'collections':counts, 'active':active, 'checks':checks,
                      'ready':sorted(idx['name'] for idx in indexes)}
            if verify:
                require(counts=={name:{'faq':87,'policy':228}.get(name,0) for name in spec}
                        and active==0,'El ensayo requiere la misma base inicial')
                report['corte']={k:digest for k,(_,digest) in CORTE.items()}
                report['checks']['ordinarios']=19
            (HERE.parents[1]/'target/ola10-inventario.json').write_text(
                json.dumps(report,sort_keys=True,indent=2)+'\n',encoding='ascii')
            return checks
        time.sleep(10)
    raise TimeoutError('Índices aún no disponibles')


def _removal_fixture(customer):
    """Una conversación sintética con un turno cancelado y una memoria aprobada."""
    sid = str(uuid.uuid4())
    turn = str(uuid.uuid4())
    now = datetime.now(UTC)
    # Respaldo TTL por si la conexión se interrumpe antes de la limpieza explícita.
    expiration = now + timedelta(minutes=30)
    session = {'_id':sid,'metadata':{'principal_name':'ensayo-rf33-'+sid,'customer_id':customer},
               'created_at':now,'expires_at':expiration,'event_version':Int64(1),'last_seq':Int64(1)}
    event = {'_id':str(uuid.uuid4()),'session_id':sid,'seq':Int64(1),'timestamp':now,
             'event_type':'TURN_CANCELLED','metadata':{'turn_id':turn},'payload':{},'expires_at':expiration}
    run = {'_id':str(uuid.uuid4()),'session_id':sid,'turn_id':turn,'engine':'java','status':'CANCELLED',
           'active':False,'outcome':'CANCELLED','idempotency_key':hashlib.sha256(turn.encode()).hexdigest(),
           'version':Int64(2),'created_at':now,'updated_at':now,'expires_at':expiration,
           'deadline_at':now+timedelta(seconds=90)}
    memory = {'_id':str(uuid.uuid4()), 'content':'Resumen sintético de RF-33',
              'metadata':{'customer_id':customer, 'kind':'summary', 'session_id':sid,
                          'approved_by':session['metadata']['principal_name'], 'approved_at':now,
                          'last_used_at':now, 'expires_at':expiration}}
    return {'customer_memory':memory, 'agent_execution':run, 'session_event':event, 'session':session}


class _AbortRemoval(Exception):
    """Fallo inducido después de borrar la memoria y la ejecución dentro de la transacción."""


def customer_removal(db):
    """Probar en el Atlas de ensayo el plan de filtros de eliminarDatosDeCliente."""
    plan = json.loads(subprocess.check_output(
        ['node', str(HERE/'modelo.cjs'), '--rf33'], env=PUBLIC_ENV))
    # Limitar el plan antes de ejecutar siquiera una consulta de selección.
    by_customer = {'metadata.customer_id': '@cliente'}
    by_session = {'session_id': {'$in': '@sesiones'}}
    require(plan == {'select': by_customer, 'deletes': [
        ['memorias', 'customer_memory', by_customer],
        ['ejecuciones', 'agent_execution', by_session],
        ['eventos', 'session_event', by_session],
        ['sesiones', 'session', {'_id': {'$in': '@sesiones'}}],
    ]}, 'RF-33: plan inesperado')
    # Pares disjuntos de enteros BSON positivos en la parte alta de Int64.
    first = Int64(2**62 + 2 * (uuid.uuid4().int % 2**61))
    second = Int64(first + 1)
    own = [_removal_fixture(first), _removal_fixture(first)]
    other = _removal_fixture(second)
    batches = [*own, other]
    ids = {name: [rows[name]['_id'] for rows in batches] for name in own[0]}
    require(len({key for keys in ids.values() for key in keys}) == 12, 'RF-33: UUID repetido')
    sessions = ids['session']
    selectors = [(name, '_id', keys) for name, keys in ids.items()]
    selectors.extend([
        ('session', 'metadata.customer_id', [first, second]),
        ('customer_memory', 'metadata.customer_id', [first, second]),
        ('customer_memory', 'metadata.session_id', sessions),
        ('agent_execution', 'session_id', sessions),
        ('session_event', 'session_id', sessions),
    ])

    def check_unused():
        # También descartar memorias o ejecuciones huérfanas y colisiones del testigo.
        for name, field, values in selectors:
            require(db[name].find_one({field: {'$in': values}}, {'_id': 1}, session=tx) is None,
                    'RF-33: selección inesperada en ' + name)

    def bind(value, sessions):
        if isinstance(value, dict):
            return {k: bind(v, sessions) for k, v in value.items()}
        return {'@cliente': first, '@sesiones': sessions}[value]

    def check(rows, present):
        for name, row in rows.items():
            found = db[name].find_one({'_id':row['_id']}, session=tx)
            if present:
                require(found is not None and BSON.encode(found) == BSON.encode(row),
                        'RF-33: documento ausente o modificado en ' + name)
            else:
                require(found is None, 'RF-33: borrado incompleto en ' + name)

    def remove(expected, abort=False):
        with tx.start_transaction():
            selected = db['session'].find(bind(plan['select'], []), {'_id': 1}, session=tx)
            sessions = [row['_id'] for row in selected]
            require(sorted(sessions) == sorted(ids['session'][:expected]),
                    'RF-33: selección inesperada de sesiones')
            queries = {}
            for _, name, template in plan['deletes']:
                query = bind(template, sessions)
                # Fallar antes de borrar si el filtro selecciona cualquier documento
                # diferente del lote sintético, incluso ante una colisión de cliente.
                allowed = {rows[name]['_id']: rows[name] for rows in own} if expected else {}
                matches = list(db[name].find(query, session=tx))
                require(len(matches) == len(allowed)
                        and all(row['_id'] in allowed and BSON.encode(row) == BSON.encode(allowed[row['_id']])
                                for row in matches), 'RF-33: selección inesperada en ' + name)
                queries[name] = query
            for name, query in queries.items():
                count = db[name].delete_many(query, session=tx).deleted_count
                require(count == expected, 'RF-33: recuento incorrecto en ' + name)
                if abort and name == 'agent_execution':
                    raise _AbortRemoval

    with db.client.start_session() as tx:
        with tx.start_transaction():
            check_unused()
            for rows in batches:
                for name, row in rows.items():
                    db[name].insert_one(row, session=tx)
        try:
            for rows in batches:
                check(rows, True)
            try:
                remove(len(own), abort=True)
            except _AbortRemoval:
                pass
            else:
                raise ValueError('RF-33: faltó el aborto inducido')
            for rows in batches:
                check(rows, True)
            for expected in (len(own), 0):
                remove(expected)
                for rows in own:
                    check(rows, False)
                check(other, True)
        finally:
            # La limpieza de emergencia siempre exige el documento original completo.
            with tx.start_transaction():
                for rows in batches:
                    for name, row in rows.items():
                        # Un filtro con todos los campos también acepta campos adicionales.
                        found = db[name].find_one({'_id': row['_id']}, session=tx)
                        if found is not None and BSON.encode(found) == BSON.encode(row):
                            db[name].delete_one(row, session=tx)
            with tx.start_transaction():
                check_unused()


def _destination(rf33):
    """Cruza el host autorizado con la salida del estado Terraform de esta carpeta."""
    config = json.loads(subprocess.check_output(
        ['terraform','output','-json','destino'],cwd=HERE,stderr=subprocess.PIPE,env=PUBLIC_ENV))
    host = config['host']
    require(config['name']==TARGET and config['project_id']==os.environ['OLA10_PROJECT_ID']
            and config['cluster_id']==os.environ['OLA10_CLUSTER_ID']
            and host==os.environ.get('OLA10_HOST','')
            and re.fullmatch(r'bigcluster-langgraph\.[a-z0-9]+\.mongodb\.net',host),
            'El destino no está autorizado')
    if rf33:
        # Solo el vínculo y el estado locales. No llamar a la API de administración.
        import operator10b as op
        binding = op.read_binding()
        require(binding and all(binding[k] == config[k] for k in
                                ('project_id', 'name', 'cluster_id', 'ensayo')),
                'RF-33: vínculo incorrecto')
        resources = op.local_resources()
        stored = resources[op.ADDRESS]
        op.check_stored(binding, stored)
        require(set(resources) == op.RESOURCES and op.tier(stored) == 'M20',
                'RF-33: se requiere el M20 de ensayo')
    return config


def _rf33_counts(db):
    names = ('faq', 'policy', 'USUARIO', 'customer_memory', 'agent_execution', 'session_event', 'session')
    require(set(db.list_collection_names()) == set(names), 'RF-33: inventario inesperado')
    counts = {name: db[name].count_documents({}, hint='_id_', maxTimeMS=30000) for name in names}
    counts['active'] = db['agent_execution'].count_documents({'active': True}, maxTimeMS=30000)
    return counts


def provision():
    mode, = sys.argv[1:]
    rf33 = mode == '--rf33'
    require(mode in ATLAS_MODES, 'Modo inválido')
    config = _destination(rf33 or mode == "--autoembed")
    password = os.environ.pop('TF_VAR_setup_password')
    if rf33:
        require(password, 'RF-33: falta la credencial de preparación')
    docs = corpus() if mode == '--prepare-empty-atlas' else None
    url = 'mongodb+srv://'+config['host']
    with MongoClient(
            url, username='ola10_setup',
            password=password, authSource='admin',
            # También limitar una lectura de metadatos cuando el servidor ya está seleccionado.
            serverSelectionTimeoutMS=15000,timeoutMS=45000) as dst:
        if mode == '--autoembed':
            from autoembed import migrar
            result = migrar(dst['wellmart'], manifest())
            require(_destination(True) == config, 'Cambio de destino')
            return result
        if rf33:
            db = dst['wellmart']
            before = _rf33_counts(db)
            require(before['active'] == 0, 'RF-33: hay ejecuciones activas')
            customer_removal(db)
            after = _rf33_counts(db)
            require(before == after, 'RF-33: cambió el inventario')
            require(_destination(True) == config, 'RF-33: cambió el destino')
            return {'rf33': 'OK', 'before': before, 'after': after}
        if mode == '--verificar':
            return verify_existing(dst['wellmart'],manifest())
        if mode == '--inventario':
            dest=dst['wellmart']
            counts={n:dest[n].count_documents({},hint='_id_',maxTimeMS=30000) for n in manifest()}
            active=dest.agent_execution.count_documents({'active':True},maxTimeMS=30000)
            report={'collections':counts,'active':active}
            (HERE.parents[1]/'target/ola10-inventario.json').write_text(
                json.dumps(report,sort_keys=True,indent=2)+'\n',encoding='ascii')
            return report
        return copy(docs,dst['wellmart'],manifest())


def main():
    if sys.argv[1:]==['--corpus']:
        docs=corpus()
        for name,rows in docs.items():
            print(name,len(rows),signature(rows).hex())
    elif sys.argv[1:]==['--manifest']:
        models=manifest()
        print('Definiciones:',len(models),'índices ordinarios sin _id:',
              sum(len(v['indexes']) for v in models.values()),
              'de búsqueda:',sum(len(v['search']) for v in models.values()))
    elif len(sys.argv) == 2 and sys.argv[1] in ATLAS_MODES:
        try:
            result = provision()
            print(json.dumps(result, sort_keys=True) if sys.argv[1:] == ['--rf33'] else result)
        except Exception as exc:
            if sys.argv[1:] == ['--rf33']:
                sys.exit('RF-33: fallo de validación o ejecución')
            import traceback
            for frame in traceback.extract_tb(exc.__traceback__):
                print(f'File "{frame.filename}", line {frame.lineno}',file=sys.stderr)
            cause = str(exc).lower()
            tags = [k+'Error' for k in ('disk','storage','scaling','search','atlas','not enabled','permission','unavailable',
                    'support','tier','autoembed','voyage','embedding','cluster','deploy','pending',
                    'configuration','not allowed','initializ','feature','not ready') if k in cause]
            sys.exit(type(exc).__name__+' code='+str(getattr(exc,'code',0))+' '+' '.join(tags))
    else:
        sys.exit('Seleccionar --corpus, --manifest, --inventario, --verificar, --rf33 o --prepare-empty-atlas')


if __name__=='__main__':
    logging.disable(logging.CRITICAL)
    main()
