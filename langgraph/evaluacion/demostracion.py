"""Demostración autorizada una vez por ventana, tras evaluar RF-41. Sin salidas privadas."""
from contextlib import contextmanager
from decimal import Decimal
import json
import os
import queue
import re
import subprocess
import threading

from .banco.banco import exigir, leer, por_id, HUELLA
from .ventana import carpeta_corrida, previo


def validar_saldo(carpeta):
    """No iniciar otra JVM de pago sin consumo confirmado del proceso anterior."""
    datos = carpeta/"target/evaluacion"
    registro = leer(datos/"real-metricas-langgraph.json")
    real = leer(datos/"real.json")
    identificador = registro.get("origen10G", {}).get("ejecucion")
    exigir(isinstance(identificador, str) and re.fullmatch("[0-9a-f]{32}", identificador)
           and real["origen10G"] == registro["origen10G"] == dict(
               ejecucion=identificador, fase="real", motor="langgraph", banco=HUELLA)
           and real["modo"] == "real" and real["evaluadas"] == real["totalPreguntas"] == 30
           and real["omitidas"] == 0 and real["resultado"] in ("aprobado", "no aprobado")
           and all(f["incompleta"] is False for f in por_id(real["preguntas"]).values()),
           "Expediente anterior incompleto")
    principales = [t for t in registro["turnos"] if t["etapa"] == "PRINCIPAL"]
    por_id(principales)
    consumo = registro["consumo"]
    exigir(consumo["llamadas"] == sum(len(t["llamadas"]) for t in registro["turnos"])
           and all(consumo[k] == sum(t[k] for t in registro["turnos"])
                   for k in ("tokensEntrada", "tokensSalida")), "Faltan llamadas del banco")
    exigir(registro["simulado"] is False and registro["motor"] == "langgraph"
           and consumo["sinUsoInformado"] == 0 and consumo["fallidas"] == 0
           and 0 < consumo["llamadas"] <= 100, "Uso del banco sin confirmar")
    costo = Decimal(str(consumo["costoUsd"]))
    exigir(0 < costo <= 9 and costo == (4*Decimal(consumo["tokensEntrada"])
                                       + 20*Decimal(consumo["tokensSalida"]))/1000000,
           "Consumo previo incompatible")
    return costo


def resumen_uso(linea):
    m = re.fullmatch(r"G10 USO (\d+) (\d+) (\d+) (\d+(?:\.\d+)?)", linea)
    exigir(m, "Sin reporte de consumo")
    n, entrada, salida = map(int, m.groups()[:3])
    costo = Decimal(m[4])
    exigir(n > 0 and entrada > 0 and salida > 0 and costo > 0
           and costo == (4*Decimal(entrada)+20*Decimal(salida))/1000000, "Saldo de demo sin conciliar")
    return dict(llamadas=n, tokensEntrada=entrada, tokensSalida=salida, costoUsd=str(costo))


def eventos(proceso, cola):
    try:
        for raw in proceso.stdout:
            linea = raw.decode("ascii", "ignore").strip()
            if re.fullmatch(r"G10 (?:READY \d{1,5}|USO [0-9. ]{7,90})", linea):
                cola.put(linea)
    finally:
        cola.put("FIN")


@contextmanager
def servidor(s, carpeta, env, cert, reporte):
    cmd = s.java_cmd("Demostracion10G", "evaluacion")
    p = subprocess.Popen(cmd, cwd=carpeta, env=env, stdin=subprocess.PIPE,
                         stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    cola = queue.Queue()
    lector = threading.Thread(target=eventos, args=(p, cola), daemon=True)
    lector.start()
    try:
        p.stdin.write(cert)
        p.stdin.flush()
        listo = cola.get(timeout=150)
        exigir(listo.startswith("G10 READY ") and 0 < int(listo.split()[-1]) <= 65535, "Sin servidor")
        try:
            yield "http://127.0.0.1:"+listo.split()[-1]
        finally:
            p.stdin.write(b"EXIT\n")
            p.stdin.flush()
            uso = resumen_uso(cola.get(timeout=120))
            reporte["consumo"] = uso
            limite = Decimal("0.90") if env.get("OLA10_DEMO_USD") == "0.90" else Decimal("1.00")
            exigir(uso["llamadas"] <= 10 and Decimal(uso["costoUsd"]) <= limite,
                   "Límite de demostración rebasado")
    finally:
        s.terminar(p)
        lector.join(5)
    exigir(p.returncode == 0, "Servidor sin cierre confirmado")


def navegar(s, url, cred, db):
    from .demo_web import demostrar
    with s.sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=s.chromium(), headless=True, env=s.base_env())
        try:
            page = browser.new_context().new_page()
            page.set_default_timeout(95000)
            page.goto(url+"/login")
            page.locator("#login-user").fill(cred[0])
            page.locator("#login-password").fill(cred[1])
            page.locator("#login-form button[type=submit]").click()
            page.wait_for_url("**/home**", timeout=20000)
            salida = demostrar(page, url, db)
            exigir(isinstance(salida, dict) and salida and
                   all(re.fullmatch("[a-zA-Z0-9_]{2,55}", k) and type(v) in (int, bool)
                       for k, v in salida.items()), "Solo indicadores agregados")
            return salida
        finally:
            browser.close()


def ejecutar(s):
    clave = os.environ.pop("OLA10_RF41_KEY")
    setup = os.environ.pop("TF_VAR_setup_password")
    password = os.environ.pop("TF_VAR_app_password")
    cluster = os.environ["OLA10_CLUSTER_ID"]
    limite = "0.90" if os.environ.get("OLA10_REPETICION") == "1" else "1.00"
    exigir(re.fullmatch("[a-f0-9]{24}", cluster) and re.fullmatch("[a-f0-9]{48}", password)
           and setup and clave.strip() and os.environ.pop("OLA10_RF41_USD") == limite, "Acceso inválido")
    previo()
    s.chromium()
    host = s.destino()
    carpeta = carpeta_corrida(cluster)
    costo = validar_saldo(carpeta)
    if limite == "0.90":
        from .reponer import saldo_anterior
        anterior = saldo_anterior(carpeta.parent)
        exigir(anterior + costo + Decimal(limite) + Decimal("0.50") <= 12, "Saldo global insuficiente")
    demo = carpeta/"demo"
    demo.mkdir(exist_ok=False)
    reporte = dict(completa=False, bancoUsd=str(costo))
    try:
        with s.MongoClient("mongodb+srv://"+host, username="ola10_setup", password=setup, authSource="admin",
                           serverSelectionTimeoutMS=20000, timeoutMS=40000) as cliente:
            db = cliente.wellmart
            exigir(db.faq.count_documents({}) == 87 and db.policy.count_documents({}) == 228
                   and db.agent_execution.count_documents({"active": True}) == 0, "Verificar estado de Atlas")
            with s.ventana(), s.embeddings(), s.grafo() as cert, s.acceso(db) as cred:
                env = s.java_env()
                env.update(WELLMART_ATLAS_HOST=host, WELLMART_ORQUESTACION_MOTOR="langgraph",
                           MONGODB_ATLAS_URI="mongodb+srv://wellmart_app:"+password+"@"+host+"/wellmart?authSource=admin",
                           EMBEDDINGS_URL="http://127.0.0.1:18082/v1/embeddings",
                           OLA10_POSTGRES_COPILOT_PASSWORD=env["POSTGRES_COPILOT_PASSWORD"],
                           ANTHROPIC_API_KEY=clave, OLA10_DEMO_USD=limite)
                with servidor(s, demo, env, cert, reporte) as url:
                    reporte["controles"] = navegar(s, url, cred, db)
            exigir(db.agent_execution.count_documents({"active": True}) == 0, "Ejecuciones pendientes")
        exigir(s.destino() == host and all(v is not False for v in reporte["controles"].values()),
               "Revisar controles")
        exigir(reporte["controles"].get("llamadas") == reporte["consumo"]["llamadas"] in (9, 10),
               "Llamadas de la demostración sin conciliar")
        reporte["completa"] = True
    finally:
        with (demo/"resultado.json").open("x", encoding="ascii") as out:
            json.dump(reporte, out, indent=2)


if __name__ == "__main__":
    from langgraph.integracion import ensayo
    try:
        ejecutar(ensayo)
    except Exception:
        raise SystemExit(1) from None
