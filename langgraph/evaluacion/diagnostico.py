"""Contrastar la ejecución web sin imprimir consultas, respuestas ni datos de cliente."""
from datetime import datetime, timezone, timedelta
import json
import os
import re

from langgraph.integracion.ensayo import destino, MongoClient, ROOT, require
from .demo_web import _vigente, _Turno


def comprobar(db):
    resultado = []
    sesiones = db.session.find({"metadata.principal_name":{"$regex":r"^prueba10f-[0-9a-f]{10}$"}},{"_id":1})
    for sesion in sesiones:
        for reserva in db.agent_execution.find({"session_id":sesion["_id"]}):
            fin = db.session_event.find_one({"_id":"end/"+reserva["turn_id"],"session_id":sesion["_id"]})
            require(fin and not reserva["active"], "Sin cierre")
            meta = fin["metadata"]
            turno = _Turno(reserva, meta, json.loads(meta["ui_turn"]), "")
            texto = " ".join(f["texto"] for f in turno.frases()).lower()
            citas = set(meta.get("sources", []))
            fuentes = {f["id"] for f in meta.get("retrieved", [])}
            hoy = datetime.now(timezone(timedelta(hours=-6))).date()
            resultado.append(dict(respondio=reserva["outcome"] == "ANSWER",
                                  esperada=bool(citas & {"POL-DEVO-001#2", "FAQ-DEVO-001"}),
                                  referencias=sorted(f for f in citas if re.fullmatch(r"(FAQ|POL)-[A-Z0-9]+-\d+(#\d+)?", f)),
                                  cantidadCitas=len(citas), recuperadas=len(fuentes),
                                  incluidas=citas <= fuentes,
                                  vigentes=all(_vigente(db, f, hoy) for f in fuentes),
                                  citasVigentes=all(_vigente(db, f, hoy) for f in citas),
                                  dias=bool(re.search(r"\b30 días naturales\b", texto)),
                                  entrega="entrega" in texto, recepcion="recepci" in texto,
                                  recibir="recib" in texto, frases=len(list(turno.frases()))))
    return resultado


if __name__ == "__main__":
    host = destino()
    with MongoClient("mongodb+srv://"+host, username="ola10_setup", password=os.environ.pop("TF_VAR_setup_password"),
                     authSource="admin", serverSelectionTimeoutMS=20000, timeoutMS=40000) as cli:
        salida = comprobar(cli.wellmart)
    (ROOT/"target/diagnostico-web10g.json").write_text(json.dumps(salida), encoding="ascii")
