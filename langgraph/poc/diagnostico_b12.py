"""Recalcula la revisión de los tres cortes históricos de B12 sin acceder a los servicios."""
import csv
import math
import sys
from collections import Counter
from pathlib import Path
from statistics import median

CARPETA = Path(__file__).resolve().parents[1] / "evidencia"
PARTES = ("canal", "admision", "cierre", "resto")


def leer(nombre, vueltas):
    """Exige exactamente una fila por combinación, incluso para los intentos fallidos."""
    with (CARPETA / f"B12-{nombre}.csv").open(encoding="utf-8", newline="") as archivo:
        filas = [
            {k: v if k == "estado" else int(v) for k, v in fila.items()}
            for fila in csv.DictReader(archivo)
        ]
    claves = {(x["iter"], x["pedido"], x["h"], x["r"]) for x in filas}
    esperadas = {(i, p, h, r) for i in vueltas for p in (0, 1)
                 for h in (0, 100) for r in range(4)}
    if claves != esperadas or len(filas) != len(claves):
        raise ValueError(f"{nombre} contiene duplicados o no corresponde al corte previsto")
    for x in filas:
        if x["estado"] != "OK":
            continue
        x["canal"] = x["tls"] + x["espera"]
        x["resto"] = x["total"] - x["canal"] - x["admision"] - x["cierre"]
        if x["total"] <= 0 or any(x[k] < 0 for k in PARTES):
            raise ValueError("Tiempos inconsistentes")
        grafo, reserva = x["r"] % 2, x["r"] >= 2
        if bool(x["canal"]) != bool(grafo) or bool(x["admision"]) != reserva:
            raise ValueError("Etapas incompatibles con la ruta")
        if x["seq"] != (6 + 4*x["pedido"])*grafo or x["renovados"] != (x["h"]+1)*reserva:
            raise ValueError("Secuencia o recuento de ejecuciones incorrectos")
    return filas


def p95(filas, campo="total"):
    """Devuelve la observación completa que ocupa el rango superior del 95 %."""
    if not filas:
        raise ValueError("No hay turnos verificados")
    return sorted(filas, key=lambda x: x[campo])[math.ceil(95*len(filas)/100)-1]


def ms(n):
    return f"{n/1_000_000:.1f}".replace(".", ",")


def tabla(titulos, filas):
    return "\n".join("| " + " | ".join(map(str, fila)) + " |"
                     for fila in (titulos, ["---"] + ["---:"]*(len(titulos)-1), *filas))


def informe():
    aislada = leer("aislado", range(-6, 30))
    directa = leer("interrumpido", range(-6, 4))
    inicio = leer("arranque-directo", [-6])
    bloques = ["# B12 · Diagnóstico de las mediciones archivadas",
               "Tiempos en milisegundos. Las filas con error se cuentan y se excluyen de las latencias. "
               "Los ocho turnos detenidos de la primera serie directa no tienen fila en el CSV. "
               "Se documentan en el [registro del ensayo](../10B.md)."]
    resumen = []
    for nombre, serie in (("Aislada", aislada), ("Directa interrumpida", directa),
                          ("Segundo arranque directo", inicio)):
        for fase, condicion in (("Inicio", lambda i: i == -6),
                                ("Calentamiento", lambda i: -6 < i < 0),
                                ("Medición", lambda i: i >= 0)):
            grupo = [x for x in serie if condicion(x["iter"])]
            if grupo:
                bien = sum(x["estado"] == "OK" for x in grupo)
                resumen.append([nombre, fase, len(grupo), bien, len(grupo)-bien])
    bloques.append(tabla(["Serie", "Fase", "Filas", "Correctas", "Fallos registrados"], resumen))
    datos = [x for x in aislada if x["iter"] >= 0 and x["estado"] == "OK"]
    reales = [x for x in directa if x["iter"] >= 0 and x["estado"] == "OK"]
    filas = []
    for etiqueta, grupo in (("Aislada", datos), ("Directa interrumpida", reales)):
        for k in ("total", *PARTES):
            muestra = [x for x in grupo if x[k] > 0]
            filas.append([etiqueta, k, len(muestra), ms(median(x[k] for x in muestra)),
                          ms(p95(muestra, k)[k]), ms(max(x[k] for x in muestra))])
    bloques.extend(["## Distribución por tramo",
                    "El canal suma apertura WSS y espera acumulada por turno. Admisión solo aplica a R2 y R3. "
                    "Resto es el total menos los otros tres tramos. Para cada tramo se incluyen solo valores "
                    "positivos. La serie interrumpida describe únicamente los turnos que completaron la medición.",
                    tabla(["Serie", "Tramo", "n", "Mediana", "p95", "Máximo"], filas)])
    sensibilidad, detalle = [], []
    for p, etiqueta in enumerate(("FAQ", "Pedido")):
        for h in (0, 100):
            grupo = [x for x in datos if x["pedido"] == p and x["h"] == h]
            rutas = [[x for x in grupo if x["r"] == r] for r in range(4)]
            for r, ruta in enumerate(rutas):
                x = p95(ruta)
                detalle.append([etiqueta, h, f"R{r}", len(ruta), x["iter"],
                                *(ms(x[k]) for k in ("total", *PARTES))])
                if r == 0:
                    continue
                dif = x["total"] - p95(rutas[0])["total"]
                cambios = []
                for i in range(30):
                    base = p95([a for a in rutas[0] if a["iter"] != i])
                    variante = p95([a for a in ruta if a["iter"] != i])
                    cambios.append(variante["total"] - base["total"])
                sensibilidad.append([etiqueta, h, f"R{r} − R0", ms(dif), ms(min(cambios)),
                                     ms(max(cambios)), sum(d > 500_000_000 for d in cambios)])
    bloques.extend(["## Sensibilidad de la serie aislada",
                    "Cada recálculo omite la misma vuelta en ambas rutas. Se muestran los extremos de los "
                    "30 recálculos. El presupuesto de 500 ms se aplica a R3 frente a R0. "
                    "En R1 y R2 la última columna solo sirve de referencia.",
                    tabla(["Caso", "Previos", "Contraste", "Δ p95", "Mínimo", "Máximo", "Veces > 500 ms"],
                          sensibilidad),
                    "## Turnos que fijan el p95 de la serie aislada",
                    "Se toma la fila situada en el rango ⌈0,95 × n⌉ al ordenar por total. Cada fila conserva "
                    "sus propios tiempos. La vuelta identifica la iteración del CSV y comienza en cero.",
                    tabla(["Caso", "Previos", "Ruta", "n", "Vuelta", "Total", "Canal", "Admisión", "Cierre",
                           "Resto"], detalle)])
    corte = p95(datos)["total"]
    lentos = [x for x in datos if x["total"] >= corte]
    dominantes = Counter(max(PARTES, key=x.get) for x in lentos)
    vueltas = Counter(x["iter"] for x in lentos)
    bloques.extend(["## Concentración de demoras",
                    f"El p95 conjunto de la serie aislada es {ms(corte)} ms. "
                    f"Hay {len(lentos)} turnos en ese valor o por encima. "
                    "El conjunto agrupa rutas y sirve para localizar episodios de demora.",
                    tabla(["Mayor tramo en cada turno", "Turnos"], sorted(dominantes.items())),
                    tabla(["Vuelta", "Turnos en el grupo lento"], sorted(vueltas.items()))])
    return "\n\n".join(bloques)+"\n"


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    print(informe(), end="")
