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
PUBLIC_ENV = {k:v for k,v in os.environ.items() if not k.startswith(('OLA10_', 'TF_', 'MONGODB_'))}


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
            checks = verificar_indices(dest)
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
    session = {'_id':sid,'metadata':{'principal_name':'ensayo-borrado','customer_id':customer},
               'created_at':now,'expires_at':expiration,'event_version':Int64(1),'last_seq':Int64(1)}
    event = {'_id':str(uuid.uuid4()),'session_id':sid,'seq':Int64(1),'timestamp':now,
             'event_type':'TURN_CANCELLED','metadata':{'turn_id':turn},'payload':{},'expires_at':expiration}
    run = {'_id':str(uuid.uuid4()),'session_id':sid,'turn_id':turn,'engine':'java','status':'CANCELLED',
           'active':False,'outcome':'CANCELLED','idempotency_key':hashlib.sha256(turn.encode()).hexdigest(),
           'version':Int64(2),'created_at':now,'updated_at':now,'expires_at':expiration,
           'deadline_at':now+timedelta(seconds=90)}
    memory = {'_id':str(uuid.uuid4()), 'content':'Resumen sintético de RF-33',
              'memory_embedding':[1.0]+[0.0]*1023,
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
    first = Int64(1 + uuid.uuid4().int % (2**63 - 2))
    own = [_removal_fixture(first), _removal_fixture(first)]
    other = _removal_fixture(Int64(first + 1))
    batches = [*own, other]
    require([name for _, name, _ in plan['deletes']] == list(own[0]), 'RF-33: plan incompleto')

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
            for _, name, template in plan['deletes']:
                query = bind(template, sessions)
                # Fallar antes de borrar si el filtro selecciona cualquier documento
                # diferente del lote sintético, incluso ante una colisión de cliente.
                allowed = {rows[name]['_id']: rows[name] for rows in own} if expected else {}
                matches = list(db[name].find(query, session=tx))
                require(len(matches) == len(allowed)
                        and all(row['_id'] in allowed and BSON.encode(row) == BSON.encode(allowed[row['_id']])
                                for row in matches), 'RF-33: selección inesperada en ' + name)
                count = db[name].delete_many(query, session=tx).deleted_count
                require(count == expected, 'RF-33: recuento incorrecto en ' + name)
                if abort and name == 'agent_execution':
                    raise _AbortRemoval

    with db.client.start_session() as tx:
        with tx.start_transaction():
            for rows in batches:
                for name, row in rows.items():
                    db[name].insert_one(row, session=tx)
        try:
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
                        db[name].delete_one(row, session=tx)
            for rows in batches:
                check(rows, False)


def provision():
    """Cruza el host autorizado con la salida del estado Terraform de esta carpeta."""
    config = json.loads(subprocess.check_output(
        ['terraform','output','-json','destino'],cwd=HERE,stderr=subprocess.PIPE,env=PUBLIC_ENV))
    host = config['host']
    require(config['name']==TARGET and config['project_id']==os.environ['OLA10_PROJECT_ID']
            and config['cluster_id']==os.environ['OLA10_CLUSTER_ID']
            and host==os.environ.get('OLA10_HOST','')
            and re.fullmatch(r'bigcluster-langgraph\.[a-z0-9]+\.mongodb\.net',host),
            'El destino no está autorizado')
    password = os.environ.pop('TF_VAR_setup_password')
    inventario = sys.argv[1:]==['--inventario']
    verify = sys.argv[1:]==['--verificar']
    docs = None if inventario or verify else corpus()
    url = 'mongodb+srv://'+host
    with MongoClient(
            url, username='ola10_setup',
            password=password, authSource='admin',
            # También limitar una lectura de metadatos cuando el servidor ya está seleccionado.
            serverSelectionTimeoutMS=15000,timeoutMS=45000) as dst:
        if verify:
            return verify_existing(dst['wellmart'],manifest())
        if inventario:
            dest=dst['wellmart']
            counts={n:dest[n].count_documents({},hint='_id_',maxTimeMS=30000) for n in manifest()}
            active=dest.agent_execution.count_documents({'active':True},maxTimeMS=30000)
            report={'collections':counts,'active':active}
            (HERE.parents[1]/'target/ola10-inventario.json').write_text(
                json.dumps(report,sort_keys=True,indent=2)+'\n',encoding='ascii')
            return report
        return copy(docs,dst['wellmart'],manifest())


if __name__=='__main__':
    logging.disable(logging.CRITICAL)
    if sys.argv[1:]==['--corpus']:
        docs=corpus()
        for name,rows in docs.items():
            print(name,len(rows),signature(rows).hex())
    elif sys.argv[1:]==['--manifest']:
        models=manifest()
        print('Definiciones:',len(models),'índices ordinarios sin _id:',
              sum(len(v['indexes']) for v in models.values()),
              'de búsqueda:',sum(len(v['search']) for v in models.values()))
    elif sys.argv[1:] in (['--prepare-empty-atlas'],['--inventario'],['--verificar']):
        try:
            print(provision())
        except Exception as exc:
            import traceback
            for frame in traceback.extract_tb(exc.__traceback__):
                print(f'File "{frame.filename}", line {frame.lineno}',file=sys.stderr)
            cause = str(exc).lower()
            tags = [k+'Error' for k in ('disk','storage','scaling','search','atlas','not enabled','permission','unavailable',
                    'support','tier','autoembed','voyage','embedding','cluster','deploy','pending',
                    'configuration','not allowed','initializ','feature','not ready') if k in cause]
            sys.exit(type(exc).__name__+' code='+str(getattr(exc,'code',0))+' '+' '.join(tags))
    else:
        sys.exit('Seleccionar --corpus, --manifest, --inventario, --verificar o --prepare-empty-atlas')
