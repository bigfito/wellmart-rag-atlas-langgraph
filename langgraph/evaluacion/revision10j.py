"""RF-41 en el M20 persistente, en exclusión con la demo y sin tocar su historial."""
import os
import re
import secrets
import time

from . import ventana as v
from .banco.banco import cargar, exigir, leer, HUELLA
from langgraph.terraform import prepare

ROOT = v.RAIZ
ESTADO = ROOT / "target/ola10-demo-estado.json"
LIMITE = "9.00"


def orden_cierre(pid):
    return ROOT / f"target/ola10-demo-detener-{int(pid)}"


def comprobar_datos(db):
    clientes = sorted({p["clienteId"] for p in cargar().values() if p["clienteId"] is not None})
    exigir(db.agent_execution.count_documents({"active": True}) == 0
           and db.customer_memory.count_documents({"metadata.customer_id": {"$in": clientes}}) == 0,
           "Ejecuciones en curso o memorias previas del banco")
    documentos = {k: list(db[k].find({"_id": {"$ne": "POL-TEST-999#1"}}).sort("_id", 1))
                  for k in prepare.CORTE}
    prepare.validar_corte(documentos)
    exigir(db.policy.count_documents({"_id": "POL-TEST-999#1",
                                       "metadata.expiration_date": "2001-01-01"}) == 1, "Vigencia")
    spec = prepare.manifest()
    exigir(sum(len(list(db[k].list_indexes())) - 1 for k in spec) == 19, "Índices ordinarios")
    prepare.inspect_indexes(db, spec)


def comprobar_sesion():
    datos = leer(ESTADO)
    exigir(datos["estado"] == "LISTA" and datos.get("protocolo") == 2
           and not orden_cierre(datos["pid"]).exists(), "Demo no disponible")
    from langgraph.demo_e2e import servidor
    servidor()
    v.previo()
    cluster = os.environ["OLA10_CLUSTER_ID"]
    exigir(re.fullmatch("[0-9a-f]{24}", cluster) and not v.carpeta_corrida(cluster).exists(),
           "Expediente previo")
    return datos["pid"]


def relevar(pid):
    exigir(leer(ESTADO) == {"estado": "LISTA", "pid": pid, "protocolo": 2}, "Cambió el supervisor")
    orden = orden_cierre(pid)
    orden.touch(exist_ok=False)
    fin = time.monotonic() + 240
    while time.monotonic() < fin:
        estado = leer(ESTADO)
        exigir(estado["pid"] == pid and not estado["estado"].startswith("ERROR"), "Revisar demo")
        if estado["estado"] == "CERRADA" and not orden.exists():
            time.sleep(1)
            return
        time.sleep(1)
    raise TimeoutError("Cierre de la demo")


def evaluar(s, host, app, api, cert, status, cancel):
    exigir(not cancel.is_set(), "Cancelado antes de recuperar")
    carpeta = v.carpeta_corrida(os.environ["OLA10_CLUSTER_ID"])
    carpeta.mkdir(parents=True, exist_ok=False)
    datos = carpeta / "target/evaluacion"
    identificador = secrets.token_hex(16)
    cmd = s.java_cmd("EvaluacionAplicacion", "evaluacion")
    env = v.entorno(s, host, app, local=True)
    env.update(OLA10_RF41_ID=identificador, OLA10_RF41_BANCO=HUELLA)
    status("RECUPERACION", "Comprobando búsqueda de texto, semántica e híbrida…")
    v.lanzar(cmd, carpeta, env, cert, "recuperacion", LIMITE)
    base = leer(datos / "recuperacion.json")
    exigir(base["origen10G"] == dict(ejecucion=identificador, banco=HUELLA,
                                     motor="langgraph", fase="recuperacion")
           and any(m["aciertos"] > 0 for m in v.recuperacion(base).values())
           and s.destino() == host, "Recuperación o destino")
    status("RF41", "Evaluando las 30 preguntas con Anthropic. Al finalizar se reabrirá la demo.")
    exigir(not cancel.is_set(), "Cancelado antes de la inferencia")
    v.lanzar(cmd, carpeta, dict(env, ANTHROPIC_API_KEY=api), cert, "real", LIMITE)
    exigir(leer(datos / "recuperacion.json") == base and s.destino() == host, "Cotejo")
    v.procesar("plantilla", datos)
