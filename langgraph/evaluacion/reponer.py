"""Retirar únicamente el primer ensayo propio antes de una segunda medición en el mismo M20."""
from decimal import Decimal
import os
import re

from .banco.banco import exigir, leer
from .demostracion import validar_saldo
from .ventana import TARGET


def saldo_anterior(carpeta):
    banco = validar_saldo(carpeta)
    registro = leer(carpeta/"demo/resultado.json")
    demo = registro["consumo"]
    exigir(registro["completa"] is False and registro["controles"]["consumo_confirmado"] is True
           and demo["llamadas"] == registro["controles"]["llamadas"] == 2, "Revisar la primera demostración")
    gasto = Decimal(demo["costoUsd"])
    exigir(gasto == (4*Decimal(demo["tokensEntrada"])+20*Decimal(demo["tokensSalida"]))/1000000
           and gasto > 0 and banco + gasto + Decimal("6.73") + Decimal("0.90") + Decimal("0.50") <= 12,
           "No queda saldo para la segunda corrida")
    return banco + gasto


def seleccion(sesiones, ejecuciones, eventos):
    """Lista cerrada para el lote medido, sin asumir que todo el contenido de la base sea propio."""
    banco = {s["_id"] for s in sesiones if re.fullmatch(r"eval-[0-9a-f-]{36}", s["_id"])
             and s["metadata"]["principal_name"] == "eval.calidad"}
    demo = {s["_id"] for s in sesiones if re.fullmatch(r"prueba10f-[0-9a-f]{10}", s["metadata"]["principal_name"])}
    exigir(len(sesiones) == 31 and len(banco) == 30 and len(demo) == 1 and not banco & demo, "Sesiones ajenas")
    ids = banco | demo
    exigir(len(ejecuciones) == 32 and {e["session_id"] for e in ejecuciones} == ids
           and sum(e["session_id"] in demo for e in ejecuciones) == 1
           and all(e["active"] is False and e["engine"] == "langgraph" and e["status"] == "COMPLETED"
                   for e in ejecuciones), "Reservas ajenas o activas")
    esperados = {(e["session_id"], prefijo+e["turn_id"]) for e in ejecuciones
                 for prefijo in ("question/", "end/")}
    pares = {(e["session_id"], e["_id"]) for e in eventos}
    exigir(len(eventos) == len(pares) == 65 and esperados <= pares and
           sum(e.get("event_type") == "AGENT_CONNECTED" and e["session_id"] in demo for e in eventos) == 1,
           "Eventos ajenos o incompletos")
    return ids


def reponer(db):
    with db.client.start_session() as tx, tx.start_transaction():
        exigir(db.USUARIO.count_documents({}, session=tx) == db.customer_memory.count_documents({}, session=tx) == 0,
               "Operadores o memorias existentes")
        sesiones = list(db.session.find({}, {"metadata.principal_name": 1}, session=tx))
        ejecuciones = list(db.agent_execution.find({}, {"session_id":1, "active":1, "engine":1,
                                                          "turn_id":1, "status":1}, session=tx))
        eventos = list(db.session_event.find({}, {"session_id":1, "event_type":1}, session=tx))
        ids = seleccion(sesiones, ejecuciones, eventos)
        for coleccion, documentos in ((db.agent_execution, ejecuciones), (db.session_event, eventos)):
            filtro = {"_id":{"$in":[e["_id"] for e in documentos]}, "session_id":{"$in":list(ids)}}
            exigir(coleccion.delete_many(filtro, session=tx).deleted_count == len(documentos),
                   "El lote cambió")
        exigir(db.session.delete_many({"_id":{"$in":list(ids)}}, session=tx).deleted_count == len(ids),
               "Cambiaron las sesiones")


if __name__ == "__main__":
    from langgraph.integracion.ensayo import destino, MongoClient
    exigir(os.environ.get("OLA10_REPETICION") == "1", "Sesión de repetición obligatoria")
    host = destino()
    carpeta = TARGET/"10g"/os.environ["OLA10_CLUSTER_ID"]
    saldo_anterior(carpeta)
    exigir(not (carpeta/"segunda").exists(), "Ya hay otra corrida")
    with MongoClient("mongodb+srv://"+host, username="ola10_setup", password=os.environ.pop("TF_VAR_setup_password"),
                     authSource="admin", serverSelectionTimeoutMS=20000, timeoutMS=40000) as cliente:
        reponer(cliente.wellmart)
