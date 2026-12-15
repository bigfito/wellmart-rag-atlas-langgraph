"""Resumen reproducible de los tiempos agregados del banco de 10B."""
from collections import Counter
import csv
import math
from pathlib import Path
import statistics
import sys


def clave(row):
    return tuple(int(row[k]) for k in ('iter', 'r', 'h', 'pedido'))


def detalle(path, rows, esperadas):
    """Un corte de proceso solo proporciona la última marca escrita, nunca una latencia."""
    fin = {clave(r) for r in rows}
    ultimas = {}
    diario = path.with_suffix('.fases')
    if diario.exists():
        with diario.open(encoding='utf-8') as f:
            for r in csv.DictReader(f):
                k = clave(r)
                if k not in esperadas:
                    raise ValueError('Marca fuera de la matriz')
                if k not in fin:
                    ultimas[k] = r['fase']
    fallos = Counter(r['fase'] for r in rows if r['estado'] != 'OK')
    lines = ['', '## Cobertura del banco', '',
             f'Filas finales de las 576 previstas, incluidos arranque y calentamientos: {len(fin)}.',
             f' Intentos con marcas y sin fila final: {len(ultimas)}.',
             f' Combinaciones sin registro: {len(esperadas-fin-ultimas.keys())}.', '']
    for titulo, conteos in [('Fallos', fallos), ('Última marca sin fila final', Counter(ultimas.values()))]:
        for fase, n in sorted(conteos.items()):
            lines.append(f'- {titulo} en {fase} = {n}')
    for valor, n in Counter(r['conciliacion'] for r in rows if r['conciliacion']!='NO_APLICA').items():
        lines.append(f'- Conciliación {valor} = {n}')
    return lines


def presupuesto(rows):
    """Solo después de validar claves únicas y las 576 filas de la matriz."""
    if len(rows)!=576 or any(r['estado']!='OK' or r['conciliacion']!='NO_APLICA' for r in rows):
        return 'Sin aprobación. Hay turnos fallidos, ausentes o conciliados.'
    if any(not (0<int(r['total'])<90_000_000_000 and 0<=int(r['tls'])<3_000_000_000
                and 0<=int(r['maxima'])<2_000_000_000) for r in rows):
        return 'Sin aprobación. Revisar tiempos de conexión, decisión o turno.'
    fuera=[]
    for pedido in (0,1):
        for h in (0,100):
            percentiles=[]
            for ruta in (0,3):
                tiempos=sorted(int(row['total']) for row in rows if int(row['iter'])>=0
                               and clave(row)[1:]==(ruta,h,pedido))
                if len(tiempos)!=30:
                    return 'Sin aprobación. Faltan observaciones por ruta.'
                percentiles.append(tiempos[28])
            if percentiles[1]-percentiles[0]>500_000_000:
                fuera.append(('Pedido' if pedido else 'FAQ')+f' con {h} previos')
    if fuera:
        return 'Revisar el exceso de +500 ms en R3 frente a R0 para '+', '.join(fuera)+'.'
    return 'Las cuatro comparaciones R3 frente a R0 cumplen el presupuesto de +500 ms.'


def resumen(path: Path) -> str:
    with path.open(encoding='utf-8') as file:
        lector = csv.DictReader(file)
        nuevo = 'conciliacion' in (lector.fieldnames or [])
        rows = list(lector)
    keys = {clave(r) for r in rows}
    esperadas = {(i,r,h,p) for i in range(-6,30)
                 for r in range(4) for h in (0,100) for p in (0,1)}
    if len(keys)!=len(rows) or not keys <= esperadas:
        raise ValueError('Serie duplicada o fuera de la matriz')
    if keys != esperadas:
        if not nuevo:
            raise ValueError('Serie incompleta')
        return '\n'.join(['# B12 · Serie incompleta', '',
                          'Se omiten los percentiles hasta completar la matriz.',
                          *detalle(path, rows, esperadas)])+'\n'
    lines = ['# 10B · Mediciones de B12','',
             'R0 usa el ciclo automático de Spring AI, R1 el ciclo explícito de LangGraph, '
             'R2 añade la colección de ejecuciones a R0 y R3 la añade a R1. '
             'Admisión incluye la comprobación de titularidad y la reserva. '
             'El canal mide la apertura WSS y Grafo acumula la espera de decisiones. '
             'Cierre incluye la transacción final. El resto del tiempo incluye el asesor, '
             'el proveedor simulado, las herramientas y, en la serie directa, la búsqueda de Atlas.','',
             'Cada par indica mediana y p95 en milisegundos. Se usa el rango más cercano para p95. '
             'Los tiempos cubren turnos correctos. La preparación del historial y las comprobaciones '
             'posteriores quedan fuera de la medición. El arranque es el primer turno de cada combinación. '
             'Se muestran por separado los fallos en los cinco calentamientos y los treinta intentos medidos.','',
             '| Consulta | Previos | Ruta | Inicio | Fallos cal. | Fallos med. | Total | WSS | Grafo | Admisión | Cierre | Δ p95 vs R0 |',
             '|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|']
    def valores(rs, k):
        xs=sorted(int(r[k])/1e6 for r in rs if r['estado']=='OK')
        if not xs:
            return 0,0
        return statistics.median(xs),xs[math.ceil(0.95*len(xs))-1]
    for p in ('0','1'):
        for h in ('0','100'):
            for route in ('0','1','2','3'):
                part=[r for r in rows if (r['pedido'],r['h'],r['r'])==(p,h,route)]
                init=next(r for r in part if r['iter']=='-6')
                warm=sum(r['estado']!='OK' for r in part if -6<int(r['iter'])<0)
                measured=[r for r in part if int(r['iter'])>=0]
                errors=sum(r['estado']!='OK' for r in measured)
                p95=valores(measured,'total')[1]
                if route=='0':
                    base=p95
                def pair(k):
                    a,b=valores(measured,k)
                    return f'{a:.1f} / {b:.1f}' if b else '—'
                fields=['FAQ' if p=='0' else 'Pedido',h,'R'+route,
                        str(round(int(init['total'])/1e6)) if init['estado']=='OK' else 'Fallo',
                        str(warm),str(errors),*(pair(k) for k in ('total','tls','espera','admision','cierre')),
                        f'{p95-base:+.1f}' if p95 and base else '—']
                lines.append('| '+' | '.join(fields)+' |')
    good=[r for r in rows if int(r['iter'])>=0 and r['estado']=='OK']
    lines.extend(['',f'Se completaron correctamente {len(good)} de 480 turnos medidos.',''])
    for k in ('total','tls','maxima'):
        lines.append(f'- Máximo observado de `{k}` en turnos correctos de la serie medida = '
                     f'{max((int(r[k]) for r in good),default=0)/1e6:.1f} ms.')
    lines.extend(['','## Diferencias de p95 en milisegundos','',
                  '| Consulta | Previos | R1 − R0 | R2 − R0 | R3 − R1 | R3 − R2 | R3 − R0 |',
                  '|---|---:|---:|---:|---:|---:|---:|'])
    for p in ('0','1'):
        for h in ('0','100'):
            series = [valores([r for r in good if (r['pedido'],r['h'],r['r'])==(p,h,str(k))],
                               'total')[1] for k in range(4)]
            fields=['FAQ' if p=='0' else 'Pedido',h]
            fields += [f'{series[i]-series[j]:+.1f}' if series[i] and series[j] else '—'
                       for i,j in ((1,0),(2,0),(3,1),(3,2),(3,0))]
            lines.append('| '+' | '.join(fields)+' |')
    if nuevo:
        lines.extend(['', '## Presupuesto de la serie', '', presupuesto(rows)])
        lines.extend(detalle(path, rows, esperadas))
        lines.extend(['', '## Tiempos adicionales en milisegundos', '',
                      'Se incluyen solo turnos correctos con tiempo positivo en la etapa. '
                      'Las etapas anidadas se solapan y no deben sumarse. El acuse y la verificación '
                      'quedan fuera del total. El cierre incluye los reintentos.',
                      '', '| Tramo | n | Mediana | p95 |', '|---|---:|---:|---:|'])
        for k in ('preparar','busqueda','faq','policy','modelo','herramienta','jdbc','pregunta',
                  'ttl_pregunta','commit_pregunta','leer_sesion','terminal','contar','insertar',
                  'sesion','ttl_eventos','ttl_ejecuciones','commit','pool','ack','verificar'):
            muestras = [r for r in good if int(r[k])>0]
            if muestras:
                a,b = valores(muestras,k)
                lines.append(f'| {k} | {len(muestras)} | {a:.2f} | {b:.2f} |')
        lines.extend(['', '## Renovación por turno verificado', '',
                      'Medianas de documentos modificados en cada actualización de caducidad. '
                      'Los cambios de estado de la ejecución actual se contabilizan por separado.',
                      '', '| Ruta | Previos | Pregunta | Eventos al cerrar | Ejecuciones al cerrar |',
                      '|---|---:|---:|---:|---:|'])
        for r in range(4):
            for h in (0,100):
                grupo = [x for x in good if int(x['r'])==r and int(x['h'])==h]
                if grupo:
                    datos = [str(statistics.median(int(x[k]) for x in grupo))
                             for k in ('previos_mod','eventos_mod','ejec_mod')]
                    lines.append(f'| R{r} | {h} | ' + ' | '.join(datos)+' |')
    return '\n'.join(lines)+'\n'


if __name__=='__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    print(resumen(Path(sys.argv[1])),end='')
