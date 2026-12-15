"""Resume la sonda de Atlas bajo un solo cliente. No requiere red ni credenciales."""
import csv
from itertools import product
from pathlib import Path
from statistics import median
import sys

CLAVES = [('BASE', 'PING'), *product(('FAQ', 'POLICY'), ('ID', 'TEXTO', 'VECTOR', 'HIBRIDA'))]


def leer(path):
    with Path(path).open(encoding='utf-8', newline='') as file:
        rows = list(csv.DictReader(file))
    if len(rows) != 36 * len(CLAVES):
        raise ValueError('Se requiere una serie completa de 36 vueltas')
    grupos = {par: [] for par in CLAVES}
    for i in range(0, len(rows), len(CLAVES)):
        vuelta = rows[i:i+len(CLAVES)]
        if {(r['coleccion'], r['operacion']) for r in vuelta} != set(CLAVES):
            raise ValueError('Operación ausente o duplicada')
        for r in vuelta:
            if r['estado'] != 'OK' or int(r['resultados']) < 1 or int(r['ns']) <= 0:
                raise ValueError('Hay errores, resultados vacíos o tiempos inválidos')
            grupos[r['coleccion'], r['operacion']].append(int(r['ns']) / 1_000_000)
    return grupos


def resumen(path):
    lineas = ['# 10B · Sonda secuencial de Atlas', '',
              'Cada fila separa el primer intento y excluye cinco calentamientos. '
              'La mediana, el p95 y el máximo corresponden a los 30 intentos siguientes. '
              'El p95 es la segunda observación más lenta de cada fila. Tiempos en milisegundos.',
              '',
              '| Colección | Operación | Inicio | Mediana | p95 | Máximo |',
              '|---|---|---:|---:|---:|---:|']
    for (coleccion, modo), muestras in leer(path).items():
        valores = sorted(muestras[6:])
        tiempos = (muestras[0], median(valores), valores[-2], valores[-1])
        lineas.append('| '+coleccion+' | '+modo+' | '+
                      ' | '.join(f'{x:.2f}'.replace('.', ',') for x in tiempos)+' |')
    lineas.extend(['', 'La consulta es fija y las llamadas son secuenciales. El orden de las dos '
                   'colecciones alterna en cada vuelta. El primer ping puede incluir la conexión inicial. '
                   'Cada consulta vectorial o híbrida incluye el procesamiento de texto de Atlas. '
                   'Estos tiempos no aíslan el costo del embedding ni representan un turno de conversación.'])
    return '\n'.join(lineas)+'\n'


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    print(resumen(sys.argv[1]), end='')
