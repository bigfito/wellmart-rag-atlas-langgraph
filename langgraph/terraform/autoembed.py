"""Migra únicamente las dos definiciones vectoriales del M20 y el validador de memoria."""
from copy import deepcopy
import json
from pathlib import Path
import time

from migration.verificacion_posterior import verificar_indices

DESTINOS = {'session': 'title_embedding', 'customer_memory': 'memory_embedding'}


def exigir(ok, motivo):
    if not ok:
        raise ValueError(motivo)


def indice(coleccion, nombre):
    items = list(coleccion.list_search_indexes(nombre))
    exigir(len(items) == 1 and items[0]['type'] == 'vectorSearch', 'Falta el índice de origen')
    return items[0]


def plan(db, spec):
    exigir(db.name == 'wellmart' and not db.agent_execution.count_documents({'active': True}),
           'Destino ocupado o incorrecto')
    operaciones = []
    for nombre, ruta in DESTINOS.items():
        modelo, = [i for i in spec[nombre]['search'] if i['type'] == 'vectorSearch']
        actual = indice(db[nombre], modelo['name'])
        nuevo = modelo['definition']
        anterior = deepcopy(nuevo)
        anterior['fields'][0] = dict(type='vector', path=ruta, numDimensions=1024, similarity='cosine')
        exigir(actual['latestDefinition'] in (anterior, nuevo), 'Definición inesperada')
        if actual['latestDefinition'] != nuevo:
            exigir(actual['status'] == 'READY' and actual['queryable'], 'Índice ocupado')
            operaciones.append((nombre, modelo['name'], nuevo))

    validador = spec['customer_memory']['options']['validator']
    previo = deepcopy(validador)
    previo['$jsonSchema']['required'].append('memory_embedding')
    opciones = db.customer_memory.options()
    exigir(opciones.get('validationLevel', 'strict') == 'strict' and
           opciones.get('validationAction', 'error') == 'error' and
           opciones.get('validator') in (previo, validador), 'Validador inesperado')
    return operaciones, validador if opciones['validator'] != validador else None


def migrar(db, spec):
    cambios, validador = plan(db, spec)
    cantidades = {n: db[n].count_documents({}) for n in DESTINOS}
    for nombre, clave, definicion in cambios:
        db[nombre].update_search_index(clave, definicion)
    fin = time.monotonic() + 900
    while True:
        listos = True
        for nombre in DESTINOS:
            esperado, = [i for i in spec[nombre]['search'] if i['type'] == 'vectorSearch']
            actual = indice(db[nombre], esperado['name'])
            exigir(actual['status'] != 'FAILED', 'Error de construcción del índice')
            listos &= (actual['status'] == 'READY' and actual['queryable'] and
                       actual['latestDefinition'] == esperado['definition'])
        if listos:
            break
        exigir(time.monotonic() < fin, 'Índices pendientes')
        time.sleep(5)
    if validador:
        exigir(plan(db, spec) == ([], validador), 'Cambio concurrente')
        db.command('collMod', 'customer_memory', validator=validador,
                   validationLevel='strict', validationAction='error')
    exigir(plan(db, spec) == ([], None), 'Migración incompleta')
    informe = dict(antes=cantidades, despues={n: db[n].count_documents({}) for n in DESTINOS},
                   actualizados=len(cambios), validador=bool(validador),
                   indices=verificar_indices(db, auto_memoria=True))
    (Path(__file__).resolve().parents[2]/'target/atlas-autoembed.json').write_text(
        json.dumps(informe, indent=2), encoding='ascii')
    return informe
