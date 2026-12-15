"""Estimación reproducible de 10G sin clientes de red ni credenciales. Importe en USD."""
import argparse
import json
from decimal import Decimal
from pathlib import Path

BASE = Path(__file__).resolve().parents[2]
RECURSOS = BASE / 'src/test/resources/evaluacion'
MILLON = Decimal('1000000')
DEMOS = {'saludos': 2, 'documental': 1, 'sin_evidencia': 1, 'preferencia': 1,
         'pedido_y_resultado': 2, 'aislamiento': 1}


def leer(ruta):
    return json.loads(ruta.read_text(encoding='utf8'), parse_float=Decimal)


def calcular(horas=4, tarifa_m20=Decimal('0.20'), tokens_voyage=1000000, saludos=2):
    if type(saludos) is not int or saludos not in (2, 4):
        raise ValueError("Seleccionar el guion inicial de dos saludos o la demostración web de cuatro")
    demos = dict(DEMOS, saludos=saludos)
    if not (0 < horas <= 48 and tarifa_m20.is_finite() and tarifa_m20 > 0 and tokens_voyage >= 0):
        raise ValueError("Revisar horas, precio por hora y volumen de vectores")
    config = leer(RECURSOS/'configuracion.json')
    preguntas = leer(RECURSOS/'preguntas.json')['preguntas']
    if [p['id'] for p in preguntas] != [f'Q{i:02}' for i in range(1,31)] or config['dependenciasOmitidas']:
        raise ValueError('Se requiere el banco completo Q01–Q30')
    historial = leer(Path(__file__).parent/'banco/ensayo.json')['historico8H']['contadorConAuxiliares']
    def importe(entrada, salida):
        return (entrada*config['precioEntradaUsdPorMillon'] + salida*config['precioSalidaUsdPorMillon']) / MILLON

    base = config['tokensEntradaEstimadosPorLlamada']
    generacion = importe(base, config['tokensSalidaEstimadosPorLlamada'])
    juez = importe(base, config['maxTokensJuez'])
    herramientas = sum(len(p['herramientasEsperadas']) for p in preguntas)
    previos = [p['id'] for p in preguntas for t in p['turnosPrevios'] if t['rol']=='usuario']
    contexto = len(previos) + previos.count('Q19')
    principales = len(preguntas) + herramientas
    revisiones = len(preguntas)
    total = principales + contexto + revisiones
    banco = (principales + contexto)*generacion + revisiones*juez
    demo = sum(demos.values())*generacion
    subtotal = banco+demo
    cluster = tarifa_m20*horas
    vectores = Decimal('0.06')*tokens_voyage/MILLON
    return {
        'moneda':'USD', 'estimacion':True, 'autorizaGasto':False,
        'modelo':config['modelo'], 'limiteActualPorProceso':config['limiteCostoUsd'],
        'tarifasPorMillon':{'entrada':config['precioEntradaUsdPorMillon'],
                            'salida':config['precioSalidaUsdPorMillon']},
        'referencia8H':historial,
        'rf41':{'llamadasPrincipales':principales,'llamadasPrevias':contexto,
                'llamadasJuez':revisiones,'totalLlamadas':total,'costoPorGeneracion':generacion,
                'costoPorJuicio':juez,'subtotal':banco},
        'demostracion':{'llamadas':demos,'subtotal':demo},
        'inferencia':{'llamadas':total+sum(demos.values()),'subtotal':subtotal,
                      'conMargen25':subtotal*Decimal('1.25'),
                      'siDuplicaSalidaGeneracion':subtotal+(principales+contexto+sum(demos.values()))
                              *importe(0,config['tokensSalidaEstimadosPorLlamada'])},
        'infraestructuraIlustrativa':{'horas':horas,'precioHoraM20':tarifa_m20,'computo':cluster,
                                       'tokensVoyage4':tokens_voyage,'vectoresSinCredito':vectores},
        'totalOrientativo':subtotal+cluster+vectores,
        'excluidos':['transferencia','impuestos','almacenamiento adicional','repeticiones']
    }


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--horas',type=int,default=4)
    parser.add_argument('--tarifa-m20',type=Decimal,default=Decimal('0.20'))
    parser.add_argument('--tokens-voyage',type=int,default=1000000)
    parser.add_argument('--saludos',type=int,choices=(2,4),default=2)
    args=parser.parse_args()
    print(json.dumps(calcular(args.horas,args.tarifa_m20,args.tokens_voyage,args.saludos),indent=2,default=str))
