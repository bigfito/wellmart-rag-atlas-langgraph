"""Comparación descriptiva de series completas bajo los contratos de RF-41."""

import csv
import math
from decimal import Decimal
from statistics import mean, median

from .banco import CRITICOS, RAIZ, RECURSOS, cargar, documentales, exigir, leer, por_id


def p95(filas, campo="total"):
    """Devuelve la observación completa que ocupa el rango superior del 95 %."""
    if not filas:
        raise ValueError("No hay turnos verificados")
    return sorted(filas, key=lambda x: x[campo])[math.ceil(95 * len(filas) / 100) - 1]

MODOS = ("texto", "semantica", "hibrida")
MIGRACION = RAIZ / "migration"


def entero(n, minimo=0) -> bool:
    return type(n) is int and n >= minimo


def informe_completo(informe: dict, modo: str, resultado: str) -> dict:
    exigir(informe["modo"] == modo and informe["resultado"] == resultado
           and all(entero(informe[k]) for k in ("evaluadas", "totalPreguntas", "omitidas"))
           and informe["evaluadas"] == informe["totalPreguntas"] == 30
           and informe["omitidas"] == 0, "Modo, resultado o cobertura incompatible.")
    indice = por_id(informe["preguntas"])
    for clave, pregunta in cargar().items():
        fila = indice[clave]
        exigir(fila["grupo"] == pregunta["grupo"] and fila["incompleta"] is False
               and type(fila["acierto"]) is bool, "Caso incompleto o de otro grupo.")
    return indice


def posiciones(filas: list, grupos: list, modos: tuple, limite: int | None = None) -> dict:
    esperadas = {(m, f) for m in modos for grupo in grupos for f in grupo}
    exigir(isinstance(filas, list) and len(filas) == len(esperadas),
           "Cantidad de posiciones incompatible.")
    indice = {(p["modalidad"], p["fuente"]): p["posicion"] for p in filas}
    exigir(indice.keys() == esperadas and all(
        entero(n) and (limite is None or n <= limite) for n in indice.values()
    ), "Posiciones repetidas, incompletas o fuera de rango.")
    return indice


def recuperacion(informe: dict) -> dict:
    """Recalcula Recall@3 y MRR por grupo tal como EvaluacionAplicacion.Metrica."""
    filas = informe_completo(informe, "recuperacion", "medido")
    puntos = {m: {} for m in MODOS}
    for clave, pregunta in cargar().items():
        fila = filas[clave]
        grupos = documentales(pregunta)
        indice = posiciones(fila["posiciones"], grupos, MODOS, 3)
        exigir(fila["estado"] == ("MEDIDA" if grupos else "NO_APLICA"),
               "Estado de recuperación incompatible.")
        if not grupos:
            exigir(not fila["acierto"], "Acierto sin referencia documental.")
            continue
        for modo in MODOS:
            mejores = [min((indice[modo, f] for f in g if indice[modo, f]), default=0)
                       for g in grupos]
            puntos[modo][clave] = mean(1 / n for n in mejores) if all(mejores) else 0
        exigir(fila["acierto"] == all(puntos[m][clave] for m in MODOS),
               "Acierto de recuperación inconsistente.")

    declaradas = informe["recuperacion"]
    exigir(declaradas.keys() == set(MODOS), "Se requieren las tres modalidades.")
    resultado = {}
    for modo, serie in puntos.items():
        metrica = declaradas[modo]
        fuera = [k for k, v in serie.items() if not v]
        n = len(serie)
        aciertos = n - len(fuera)
        recall, mrr = aciertos / n, mean(serie.values())
        exigir(n == metrica["evaluadas"] == 19 and entero(metrica["evaluadas"])
               and isinstance(metrica["fueraDelTop3"], list)
               and sorted(metrica["fueraDelTop3"]) == sorted(fuera)
               and all(type(metrica[k]) in (float, int)
                       and math.isclose(metrica[k], valor, rel_tol=0, abs_tol=1e-12)
                       for k, valor in (("recall3", recall), ("mrr", mrr))),
               "Las posiciones contradicen el resumen de recuperación.")
        resultado[modo] = {"evaluadas": n, "aciertos": aciertos,
                           "recall3": round(recall, 6), "mrr": round(mrr, 4)}
    return resultado


def _serie(filas: list, tarifas: tuple) -> dict:
    """Mismo perímetro por pregunta, sin agregar solicitudes auxiliares."""
    costo = Decimal(0)
    for fila in filas:
        entrada, salida = fila["tokensEntrada"], fila["tokensSalida"]
        exigir(entero(fila["duracionMs"], 1) and entero(entrada) and entero(salida)
               and (entrada > 0 and salida > 0 or
                    entrada == salida == 0 and fila["estado"] == "SIN_INFORMACION"),
               "Faltan tiempos o consumo por pregunta.")
        subtotal = (entrada * tarifas[0] + salida * tarifas[1]) / 1_000_000
        exigir(type(fila["costoUsd"]) in (int, float, Decimal)
               and Decimal(str(fila["costoUsd"])) == subtotal, "Subtotal incompatible.")
        costo += subtotal
    exigir(costo > 0, "Sin consumo comprobable.")
    return {
        "latenciaMs": {"mediana": median(f["duracionMs"] for f in filas),
                       "p95": p95(filas, "duracionMs")["duracionMs"]},
        "consumo": {"tokensEntrada": sum(f["tokensEntrada"] for f in filas),
                    "tokensSalida": sum(f["tokensSalida"] for f in filas),
                    "costoUsd": float(costo)},
    }


def historico() -> dict:
    """Comprueba CSV y agregados publicados. 8H no publicó posiciones por modalidad."""
    with (MIGRACION / "8h-rf41.csv").open(encoding="utf-8-sig", newline="") as archivo:
        filas = por_id(list(csv.DictReader(archivo)), "caso")
    serie = []
    for clave, f in filas.items():
        exigir(f["critico"] == str(int(clave in CRITICOS)) and f["acierto"] == "1"
               and f["citas_no_vigentes"] == "0" and f["respaldados"] == f["dictamenes"]
               and f["estado"] == ("CON_FUENTES" if int(f["dictamenes"]) > 0 else "SIN_INFORMACION"),
               "Fila de 8H incompatible.")
        serie.append(dict(duracionMs=int(f["duracion_ms"]), estado=f["estado"],
                          tokensEntrada=int(f["entrada"]), tokensSalida=int(f["salida"]),
                          costoUsd=Decimal(f["subtotal_usd"])))
    datos = _serie(serie, (Decimal(4), Decimal(20)))
    exigir(sum(int(f["dictamenes"]) for f in filas.values()) == 128
           and datos["latenciaMs"] == {"mediana": 15488.5, "p95": 23872}
           and datos["consumo"] == dict(tokensEntrada=793590, tokensSalida=45140, costoUsd=4.077160),
           "El CSV difiere de los resultados publicados.")
    informe = (MIGRACION / "8H-VERIFICACION.md").read_text(encoding="utf-8")
    exigir(all(s in informe for s in (
        "19 preguntas con referencia acertó 14 por texto, 17 por semántica y 18 por híbrida",
        "0,5132, 0,7982 y 0,7368", "15,49 s y el percentil 95 de 23,87 s",
        "793 590 tokens de entrada, 45 140 de salida y 4,077160 USD",
        "69 de 100 solicitudes**, 823 861 tokens de entrada y 46 002 de salida, por **4,215484 USD",
    )), "Revisar los agregados publicados en 8H.")
    datos["recuperacion"] = {
        m: dict(evaluadas=19, aciertos=n, recall3=round(n / 19, 6), mrr=mrr)
        for m, n, mrr in zip(MODOS, (14, 17, 18), (0.5132, 0.7982, 0.7368))
    }
    datos["contadorConAuxiliares"] = dict(solicitudes=69, tokensEntrada=823861,
                                         tokensSalida=46002, costoUsd=4.215484)
    return datos


def _diferencia(actual: dict, base: dict) -> dict:
    return {k: _diferencia(v, base[k]) if isinstance(v, dict) else round(v - base[k], 6)
            for k, v in actual.items()}


def comparar(real: dict, busqueda: dict, *, incluir_rechazo=False) -> dict:
    """Calcula diferencias agregadas. No acredita aciertos ni revisiones."""
    resultado = "no aprobado" if incluir_rechazo and real.get("resultado") == "no aprobado" else "aprobado"
    filas = informe_completo(real, "real", resultado)
    config = leer(RECURSOS / "configuracion.json")
    tarifas = tuple(Decimal(str(config[k])) for k in (
        "precioEntradaUsdPorMillon", "precioSalidaUsdPorMillon"))
    actual = _serie(list(filas.values()), tarifas)
    exigir(entero(real["tokensEntrada"]) and entero(real["tokensSalida"])
           and type(real["costoUsd"]) in (float, int)
           and all(real[k] == v for k, v in actual["consumo"].items()),
           "Los totales de consumo no coinciden con las 30 filas.")
    actual["recuperacion"] = recuperacion(busqueda)
    base = historico()
    return {"base8H": base, "actual": actual, "actualMenos8H": _diferencia(actual, base),
            "contadorConAuxiliaresComparable": False}
