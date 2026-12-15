"""Coteja solo metadatos de las sesiones sintéticas de 10F. La salida se limita a contadores."""
from collections import Counter,defaultdict
import json
import os
from pymongo import MongoClient
from ensayo import ROOT,destino,require


def comprobar(db, evaluacion=False):
    patron = r'^(ensayo-f(-[a-f0-9]{8})?|reinicio-f|corte-f|prueba10f-[0-9a-f]{10})$'
    if evaluacion:
        patron = r'^(eval\.calidad|prueba10f-[0-9a-f]{10})$'
    sesiones = {s['_id']:s['expires_at'] for s in db.session.find(
        {'metadata.principal_name':{'$regex':patron}},{'expires_at':1})}
    require(len(sesiones)>0,'Sin sesiones')
    selector={'session_id':{'$in':list(sesiones)}}
    eventos=defaultdict(list)
    for e in db.session_event.find(selector,{'session_id':1,'metadata.turn_id':1,'message_type':1,
                                            'event_type':1,'expires_at':1}):
        turno=e.get('metadata',{}).get('turn_id')
        if turno:
            eventos[(e['session_id'],turno)].append(e)
    motores=Counter()
    estados=Counter()
    motivos=Counter()
    diferencias=Counter()
    pares=vacios=total=0
    for a in db.agent_execution.find(selector,{'session_id':1,'turn_id':1,'active':1,'engine':1,'outcome':1,
                                               'status':1,'reason':1,'expires_at':1}):
        total+=1
        motores[a['engine']]+=1
        estados[a['status']]+=1
        if a.get('reason'):
            motivos[a['reason']]+=1
        sid,turno=a['session_id'],a['turn_id']
        lote=eventos.pop((sid,turno),[])
        if a['active'] or a['status'] in ('RUNNING','RECONCILING'):
            diferencias['activas']+=1
        if a['expires_at']!=sesiones[sid] or any(e['expires_at']!=sesiones[sid] for e in lote):
            diferencias['caducidad']+=1
        if not lote and a.get('reason')=='INTERRUPTED' and a['status']=='FAILED':
            vacios+=1
            continue
        preguntas=[e for e in lote if e.get('message_type')=='USER']
        fin=[e for e in lote if e.get('message_type')=='ASSISTANT' or
             e.get('event_type') in ('TURN_CANCELLED','TURN_FAILED')]
        if (len(preguntas)!=1 or len(fin)!=1 or preguntas[0]['_id']!='question/'+turno
                or fin[0]['_id']!='end/'+turno):
            diferencias['cardinalidad']+=1
            continue
        tipo=fin[0].get('message_type') or fin[0].get('event_type')
        if tipo!={'COMPLETED':'ASSISTANT','FAILED':'TURN_FAILED','CANCELLED':'TURN_CANCELLED'}.get(a['status']):
            diferencias['desenlace']+=1
        else:
            pares+=1
    sin_ejecucion=sum(1 for lote in eventos.values() if any(e['_id'].startswith(('question/','end/')) for e in lote))
    if sin_ejecucion:
        diferencias['sin_ejecucion']=sin_ejecucion
    return dict(sesiones=len(sesiones),ejecuciones=total,motores=motores,estados=estados,motivos=motivos,
                pares=pares,interrumpidas_sin_pregunta=vacios,diferencias=diferencias)


if __name__=='__main__':
    evaluacion = os.environ.get("OLA10_REPETICION") == "1"
    host=destino()
    with MongoClient('mongodb+srv://'+host,username='ola10_setup',password=os.environ.pop('TF_VAR_setup_password'),
                     authSource='admin',serverSelectionTimeoutMS=20000,timeoutMS=40000) as admin:
        datos=comprobar(admin.wellmart, evaluacion)
    nombre = "10g-cotejo.json" if evaluacion else "10f-cotejo.json"
    (ROOT/'target'/nombre).write_text(json.dumps(datos,indent=2,sort_keys=True)+'\n',encoding='ascii')
    require(not datos['diferencias'] and datos['ejecuciones']>0,'Cotejo pendiente')
