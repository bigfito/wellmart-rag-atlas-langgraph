"""Pruebas reales sobre la demo en marcha. No reinicia servicios ni reutiliza usuarios."""
from datetime import datetime, timedelta, timezone
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
from langgraph.integracion import ensayo as s
from langgraph.evaluacion.demo_web import _Demo, _vigente, _linea_local

URL = "http://127.0.0.1:8081"


def contenido(pregunta, directa):
    """Comprobar el plazo y la exclusión del flete en la respuesta principal."""
    texto = " ".join(directa.lower().split())
    if pregunta == "Q01":
        return bool(re.search(r"\b30 días naturales\b", texto) and "entrega" in texto)
    if pregunta != "Q02" or "cambio de opinión" not in texto:
        return False
    negativa = r"\bno (?:se (?:le )?)?(?:reembolsa|reintegra|devuelve)\b"
    envio = r"\b(?:envío|flete)\b"
    return any(re.search(negativa, frase) and re.search(envio, frase)
               for frase in re.split(r"[.!?;]", texto))


def servidor():
    """Exigir la JVM del supervisor activo antes de entregar el acceso temporal."""
    estado = json.loads((ROOT / "target/ola10-demo-estado.json").read_text())
    s.require(estado["estado"] == "LISTA", "Supervisor")
    script = """
    $ErrorActionPreference='Stop'
    $p=Get-NetTCPConnection -State Listen -LocalPort 8081 -LocalAddress 127.0.0.1
    $j=Get-CimInstance Win32_Process -Filter "ProcessId=$($p.OwningProcess)"
    if ($j.Name -ne 'java.exe') {exit 1}
    $parent=Get-CimInstance Win32_Process -Filter "ProcessId=$($j.ParentProcessId)"
    if ($parent.Name -eq 'java.exe') { $parent.ParentProcessId } else { $j.ParentProcessId }
    """
    parent = subprocess.check_output(["powershell.exe", "-NoProfile", "-Command", script], env=s.base_env())
    s.require(int(parent) == estado["pid"], "JVM")


def login(page, cred, r):
    page.set_default_timeout(95000)
    page.goto(URL + "/login")
    s.require(page.url == URL + "/login", "Login")
    page.locator("#login-user").fill(cred[0])
    page.locator("#login-password").fill(cred[1])
    page.locator("#login-form button[type=submit]").click()
    page.wait_for_url(URL + "/home**", timeout=20000)
    r["login"] = True


def prueba(page, db, cred, r):
    login(page, cred, r)
    banco = ROOT / "src/test/resources/evaluacion/preguntas.json"
    preguntas = json.loads(banco.read_text(encoding="utf8"))["preguntas"][:2]
    s.require([p["id"] for p in preguntas] == ["Q01", "Q02"], "Banco")
    demo = _Demo(page, URL, db, r)
    demo.conectar(None, 2)
    filtro = {"session_id": demo.sid}
    sesion = db.session.find_one({"_id": demo.sid, "metadata.principal_name": cred[0]}, {"expires_at": 1})
    s.require(sesion and sesion["expires_at"], "Propietario")
    for i, p in enumerate(preguntas, 1):
        key = p["id"]
        r["etapa"] = key
        inicio = time.monotonic()
        with page.expect_response(lambda res: res.url.startswith(URL + "/home/ejecuciones/")
                                  and "/eventos?" in res.url) as flujo:
            t = demo.preguntar(key, p["texto"])
        r["ms_"+key] = round((time.monotonic() - inicio) * 1000)
        s.require(t.reserva["outcome"] == "ANSWER" and t.reserva["model_rounds"] > 0, "Modelo")
        s.require(flujo.value.status == 200, "Eventos")
        replay = page.request.get(flujo.value.url, headers={"Accept": "text/event-stream"})
        eventos = re.findall(rb"(?m)^event:\s*([A-Z_]+)\s*$", replay.body())
        r["sse_"+key] = replay.status == 200 and eventos.count(b"AGENT_COMPLETED") == 1 and (
            eventos.count(b"RESPONSE_COMPLETED") == 1 and eventos[-1] == b"AGENT_COMPLETED")
        citas = set(t.meta["sources"])
        docs = {f["id"] for f in t.meta["retrieved"]}
        hoy = datetime.now(timezone(timedelta(hours=-6))).date()
        fuente = next((f for f in p["fuentesEsperadas"][0] if f in citas), None)
        r["fuente_"+key] = fuente
        r["recuperadas_"+key] = len(docs)
        r["citadas_"+key] = len(citas)
        r["vigentes_"+key] = bool(fuente and citas <= docs and all(_vigente(db, f, hoy) for f in docs))
        s.require(r["vigentes_"+key], "Fuentes")
        selector = f'[data-turno-respuesta="{i}"]'
        vista = page.locator(selector).inner_text().lower()
        r["visible_"+key] = all(f["texto"].lower() in vista for f in t.frases())
        r["contenido_"+key] = contenido(key, " ".join(f["texto"] for f in t.vista["respuestaDirecta"]))
        clave = fuente.replace("#", "-")
        page.locator(selector + f' .source-list [data-cite="{clave}"]').click()
        page.locator("#source-dialog").wait_for()
        fragmento = page.locator("#source-fragment").inner_text().lower()
        r["dialogo_"+key] = fuente.split("#")[0] in page.locator("#source-identifier").inner_text() and (
            "30" in fragmento if i == 1 else "envío" in fragmento or "flete" in fragmento)
        page.locator("#source-close").click()
    r["etapa"] = "cotejo"
    page.goto(URL + "/home")
    r["recarga"] = page.locator("[data-turno-respuesta]").count() == 2
    demo.cerrar()
    sesion = db.session.find_one({"_id": demo.sid, "metadata.principal_name": cred[0]}, {"expires_at": 1})
    reservas = list(db.agent_execution.find(filtro, {"turn_id": 1, "expires_at": 1, "active": 1}))
    r["ejecuciones"] = len(reservas)
    r["cierres_unicos"] = (len(reservas) == len({a["turn_id"] for a in reservas}) == 2
                          and all(not a["active"] and a["expires_at"] == sesion["expires_at"] for a in reservas))
    r["mensajes"] = db.session_event.count_documents({
        **filtro, "message_type": {"$in": ["USER", "ASSISTANT"]}, "expires_at": sesion["expires_at"]})
    r["etapa"] = "fin"


def main(r, clientes=False):
    pwd = os.environ.pop("TF_VAR_setup_password")
    host = s.destino()
    servidor()
    with s.MongoClient("mongodb+srv://" + host, username="ola10_setup", password=pwd, authSource="admin",
                       tls=True, serverSelectionTimeoutMS=15000, timeoutMS=30000) as cliente:
        db = cliente.wellmart
        s.require(db.faq.count_documents({}) == 87 and db.policy.count_documents({}) == 228, "Corpus")
        if clientes:
            from langgraph.demo_clientes import ejecutar
            ejecutar(db, r, login, URL)
            s.require(s.destino() == host, "Destino")
            r["ok"] = True
            return
        with s.sync_playwright() as pw:
            browser = pw.chromium.launch(executable_path=s.chromium(), headless=True, env=s.base_env())
            try:
                with s.acceso(db) as cred:
                    prueba(browser.new_context().new_page(), db, cred, r)
                r["baja"] = db.USUARIO.count_documents({"username": cred[0]}) == 0
                r["demo"] = db.USUARIO.count_documents({"username": "demo.langgraph"}) == 1
            finally:
                browser.close()
    s.require(s.destino() == host and r["turnos"] == 2 and r["mensajes"] == 4 and r["cierres"] == 1
              and not any(v is False for v in r.values()), "Cotejo")
    r["ok"] = True


if __name__ == "__main__":
    args = sys.argv[1:]
    if args in (["--env"], ["--env", "--clientes"]):
        from langgraph.demo_env import leer, vincular
        try:
            config = leer(ROOT / ".env", pruebas=True)
            vincular(config, s.base_env())
        except ValueError as exc:
            sys.exit(str(exc))
        os.environ["TF_VAR_setup_password"] = config.pop("MONGODB_ATLAS_SETUP_PASSWORD")
        args = args[1:]
    datos = dict(etapa="inicio", saludos=0, rondas=0, llamadas=0, herramientas=0, turnos=0, cierres=0)
    # Una sola ejecución por supervisor. Nunca volver a facturar tras un corte.
    pid = int(json.loads((ROOT / "target/ola10-demo-estado.json").read_text())["pid"])
    clientes = args == ["--clientes"]
    s.require(clientes or not args, "Modo")
    nombre = "clientes" if clientes else "demo"
    with (ROOT / f"target/{nombre}-e2e-{pid}.json").open("x", encoding="ascii") as out:
        try:
            main(datos, clientes)
        except Exception as error:
            datos.update(ok=False, linea_web=_linea_local(error), tipo=type(error).__name__)
            raise
        finally:
            json.dump(datos, out, indent=2)
