"""Cotejo del archivo de MetricasEvaluacion con el perímetro del informe por pregunta."""

from collections import defaultdict
from decimal import Decimal

from .banco import RECURSOS, exigir, leer, por_id
from .metricas import entero

MOTOR = "langgraph"


def _consumo(grupo: list) -> dict:
    n = sum(len(t["llamadas"]) for t in grupo)
    return dict(llamadas=n, correctas=n, fallidas=0, sinUsoInformado=0,
                tokensEntrada=sum(t["tokensEntrada"] for t in grupo),
                tokensSalida=sum(t["tokensSalida"] for t in grupo),
                costoUsd=float(sum(Decimal(str(t["costoUsd"])) for t in grupo)))


def _resumen(grupo: list) -> dict:
    tiempos = sorted(t["duracionMs"] for t in grupo)
    etapa = grupo[0]["etapa"]
    return dict(motor=MOTOR, etapa=etapa, turnos=len(grupo), duracionMs=sum(tiempos),
                p50Ms=tiempos[(len(grupo) * 50 - 1) // 100],
                p95Ms=tiempos[(len(grupo) * 95 - 1) // 100],
                rondasPrincipales=sum(t["rondasPrincipales"] for t in grupo),
                herramientasSolicitadas=sum(t["herramientasSolicitadas"] for t in grupo),
                herramientas=sum(t["herramientas"] or 0 for t in grupo),
                turnosSinConteoHerramientas=sum(t["herramientas"] is None for t in grupo)
                if etapa in ("PRINCIPAL", "PREVIO") else 0, **_consumo(grupo))


def _coincide(datos: dict, esperado: dict) -> bool:
    for k, valor in esperado.items():
        if datos[k] != valor:
            return False
        if type(valor) is int and not entero(datos[k]):
            return False
        if k == "costoUsd" and type(datos[k]) not in (int, float):
            return False
    return True


def _detalle(t: dict, numero: int, tarifas: dict) -> None:
    llamadas = t["llamadas"]
    exigir(isinstance(llamadas, list) and entero(t["duracionMs"])
           and (t["herramientas"] is None or entero(t["herramientas"])),
           "Bloque de medición incompleto.")
    for llamada in llamadas:
        exigir(llamada["correcta"] is True and llamada["usoInformado"] is True
               and entero(llamada["entrada"], 1) and entero(llamada["salida"], 1)
               and entero(llamada["duracionMs"]) and entero(llamada["herramientasSolicitadas"]),
               "Llamada fallida o sin uso verificable.")
    entrada = sum(c["entrada"] for c in llamadas)
    salida = sum(c["salida"] for c in llamadas)
    costo = (entrada * Decimal(str(tarifas["precioEntradaUsdPorMillon"]))
             + salida * Decimal(str(tarifas["precioSalidaUsdPorMillon"]))) / 1_000_000
    esperado = dict(numero=numero, motor=MOTOR, correctas=len(llamadas), fallidas=0,
                    sinUsoInformado=0, tokensEntrada=entrada, tokensSalida=salida,
                    costoUsd=float(costo), rondasPrincipales=len(llamadas)
                    if t["etapa"] == "PRINCIPAL" else 0,
                    herramientasSolicitadas=sum(c["herramientasSolicitadas"] for c in llamadas))
    exigir(_coincide(t, esperado), "Las llamadas no cuadran con el detalle.")


def comprobar_motor(real: dict, metricas: dict, base: dict) -> dict:
    """Exige LangGraph real, concilia llamadas y separa el total con auxiliares."""
    exigir(metricas["motor"] == MOTOR and metricas["simulado"] is False
           and isinstance(metricas["turnos"], list), "Faltan mediciones reales de LangGraph.")
    tarifas = leer(RECURSOS / "configuracion.json")
    filas = por_id(real["preguntas"])
    bloques = defaultdict(list)
    casos = defaultdict(dict)
    for numero, turno in enumerate(metricas["turnos"], 1):
        _detalle(turno, numero, tarifas)
        etapa, clave = turno["etapa"], turno["id"]
        bloques[etapa].append(turno)
        if etapa == "AUXILIAR":
            exigir(clave is None and len(turno["llamadas"]) == 1, "Auxiliar incompatible.")
            continue
        exigir(clave in filas and etapa in ("PREVIO", "PRINCIPAL", "JUEZ")
               and etapa not in casos[clave], "Bloque repetido o ajeno al banco.")
        casos[clave][etapa] = turno

    for clave, fila in filas.items():
        etapas = casos[clave]
        esperadas = (["PREVIO"] if clave == "Q19" else []) + ["PRINCIPAL"]
        if fila["veredictos"]:
            esperadas.append("JUEZ")
        exigir(list(etapas) == esperadas, "Faltan etapas del turno.")
        principal = etapas["PRINCIPAL"]
        juez = etapas.get("JUEZ", {})
        exigir(bool(juez.get("llamadas")) == bool(fila["veredictos"])
               and ("PREVIO" not in etapas or etapas["PREVIO"]["llamadas"])
               and (not fila["veredictos"] or principal["llamadas"])
               and principal["duracionMs"] > 0
               and sum(t["duracionMs"] for t in etapas.values()) <= fila["duracionMs"],
               "Falta el modelo, el juez o el tiempo de sus etapas.")
        for k in ("tokensEntrada", "tokensSalida"):
            exigir(principal[k] + juez.get(k, 0) == fila[k],
                   "Consumo por pregunta distinto de principal más juez.")

    resumen = metricas["resumen"]
    exigir(isinstance(resumen, list) and len(resumen) == len(bloques)
           and {r["etapa"] for r in resumen} == bloques.keys()
           and all(_coincide(r, _resumen(bloques[r["etapa"]])) for r in resumen),
           "Resumen por etapa incompatible.")
    consumo = _consumo(metricas["turnos"])
    exigir(_coincide(metricas["consumo"], consumo), "Consumo total incompatible.")
    total = {"solicitudes": consumo["llamadas"],
             **{k: consumo[k] for k in ("tokensEntrada", "tokensSalida", "costoUsd")}}
    antes = base["contadorConAuxiliares"]
    principal = _resumen(bloques["PRINCIPAL"])
    return {"principalSinBase8H": {k: principal[k] for k in ("turnos", "p50Ms", "p95Ms")},
            "contadorConAuxiliaresComparable": True, "contadorConAuxiliares": total,
            "contadorMenos8H": {k: round(v - antes[k], 6) for k, v in total.items()}}
