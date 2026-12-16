"""Supervisor de la demo con sesión de Atlas o credenciales locales de .env."""
from contextlib import ExitStack, contextmanager
import json
import logging
import os
from pathlib import Path
import queue
import re
import subprocess
import sys
import threading
import time
import tkinter as tk
from getpass import getpass
from tkinter import ttk
from urllib.error import HTTPError
from urllib.parse import quote
from urllib.request import Request, ProxyHandler, HTTPRedirectHandler, build_opener

import bcrypt
from pymongo import MongoClient
from pymongo.errors import DuplicateKeyError, OperationFailure

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
from langgraph.integracion import ensayo as s
from clone import require
import propio

USER = "demo.langgraph"
URL = "http://127.0.0.1:8081"
ESTADO_APP = ROOT / "target/ola10-demo-estado.json"
STATUS = ESTADO_APP
REVISION = sys.argv[1:] == ["--10j"]
DESDE_ENV = sys.argv[1:] == ["--env"]
ESTADO_J = ROOT / "target/10j-estado.json"
if REVISION:
    STATUS = ESTADO_J
STOP = ROOT / f"target/ola10-demo-detener-{os.getpid()}"
cancel = threading.Event()
events = queue.Queue()
inputs = queue.Queue(maxsize=1)


@contextmanager
def exclusivo(estado):
    # Windows libera el bloqueo también si el proceso termina inesperadamente.
    import msvcrt
    with estado.with_suffix(".lock").open("a+b") as f:
        f.seek(0)
        msvcrt.locking(f.fileno(), msvcrt.LK_NBLCK, 1)
        try:
            yield
        finally:
            f.seek(0)
            msvcrt.locking(f.fileno(), msvcrt.LK_UNLCK, 1)


def validar_java():
    carpeta = ROOT / "target"
    clase = carpeta / "test-classes/cloud/bigfito/rag/evaluacion/AplicacionLocal.class"
    require(clase.is_file(), "Compilar la aplicación local")
    jars = (carpeta / "ola10-classpath.txt").read_text(encoding="utf8").strip().split(os.pathsep)
    require(all(Path(jar).is_absolute() and Path(jar).is_file() for jar in jars), "Classpath")
    for nombre in ("application.yml", "application-atlas.yml", "application-ola10.yml"):
        require((carpeta / "classes" / nombre).read_bytes() == (ROOT / "src/main/resources" / nombre).read_bytes(),
                "Configuración de Maven desactualizada")


def entorno_java(host, app, api):
    from langgraph.evaluacion.ventana import entorno
    codificada = quote(app, safe="")
    env = entorno(s, host, codificada, local=True)
    env.update(MONGODB_ATLAS_PASSWORD=codificada, ANTHROPIC_API_KEY=api)
    return env


def status(code, message):
    # No copiar mensajes de excepción, entradas ni líneas de procesos al registro.
    data = dict(pid=os.getpid(), estado=code, protocolo=2)
    temp = STATUS.with_suffix(".tmp")
    temp.write_text(json.dumps(data), encoding="ascii")
    temp.replace(STATUS)
    events.put((code, message))


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def validar_api(key):
    # Consultar metadatos del modelo no genera una conversación.
    endpoint = "https://api.anthropic.com/v1/models/claude-opus-5-5"
    client = build_opener(ProxyHandler({}), NoRedirect())
    request = Request(endpoint, headers={"x-api-key": key, "anthropic-version": "2023-06-01"})
    try:
        with client.open(request, timeout=15) as r:
            return "OK" if json.load(r).get("id") == "claude-opus-5-5" else "SIN_CONFIRMAR"
    except HTTPError as e:
        return "RECHAZADA" if e.code in (401, 403) else "SIN_CONFIRMAR"
    except (OSError, ValueError):
        return "SIN_CONFIRMAR"


def registrar(col, password):
    # Nunca cambiar un operador preexistente. En reinicios, autenticarlo.
    existing = col.find_one({"username": USER})
    if existing is None:
        digest = bcrypt.hashpw(password, bcrypt.gensalt(12, prefix=b"2a")).decode("ascii")
        try:
            col.insert_one({"username": USER, "displayName": "Demo LangGraph", "passwordHash": digest})
        except DuplicateKeyError:
            pass
        existing = col.find_one({"username": USER})
    return existing is not None and bcrypt.checkpw(password, existing["passwordHash"].encode("ascii"))


def login(password):
    with s.sync_playwright() as playwright:
        browser = playwright.chromium.launch(executable_path=s.chromium(), headless=True, env=s.base_env())
        try:
            page = browser.new_page()
            page.set_default_timeout(20000)
            page.goto(URL + "/login")
            page.locator("#login-user").fill(USER)
            page.locator("#login-password").fill(password)
            page.locator("#login-form button[type=submit]").click()
            page.wait_for_url(URL + "/home**")
            require(page.locator("#login-form").count() == 0, "Login")
        finally:
            browser.close()


@contextmanager
def web(env, cert):
    # Evitar que Spring importe el .env del supervisor, que puede incluir el rol de pruebas.
    carpeta = ROOT / "target"
    require(not (carpeta / ".env").exists(), "Revisar target/.env")
    pedido = (ROOT / "langgraph/servicio/pedido.json").resolve(strict=True)
    cmd = s.java_cmd("AplicacionLocal", "evaluacion")
    cmd.insert(1, f"-Dwellmart.ensayo.pedido={pedido}")
    child = subprocess.Popen(cmd, cwd=carpeta,
                             env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                             stderr=subprocess.DEVNULL)
    env.clear()
    try:
        q = queue.Queue()
        def lines():
            for line in child.stdout:
                if line.strip() == b"READY" or line.startswith(b"ERROR "):
                    q.put(line.strip())
            q.put(b"EOF")
        threading.Thread(target=lines, daemon=True).start()
        child.stdin.write(cert)
        child.stdin.flush()
        end = time.monotonic() + 150
        while not cancel.is_set() and time.monotonic() < end:
            try:
                reply = q.get(timeout=1)
            except queue.Empty:
                continue
            if reply == b"READY":
                yield child
                return
            parts = reply.split()
            stage = parts[1] if len(parts) == 3 else b"JVM"
            if stage in (b"SPRING",b"MOTOR",b"POSTGRES",b"CANAL"):
                status(stage.decode(), "Falló el arranque de Java.")
            raise RuntimeError("JVM")
        raise TimeoutError()
    finally:
        s.terminar(child)


def run(bloqueos):
    global STATUS
    if DESDE_ENV:
        from langgraph.demo_env import vincular
        config, password = inputs.get_nowait()
        status("DESTINO", "Confirmando la identidad del M20…")
        vincular(config, s.base_env())
        app = config.pop("MONGODB_ATLAS_PASSWORD")
        setup = None
    else:
        app = os.environ.pop("TF_VAR_app_password")
        setup = os.environ.pop("TF_VAR_setup_password")
        config = dict(line.split("=", 1) for line in (ROOT/".env").read_text(encoding="utf-8-sig").splitlines()
                      if line.startswith(("WELLMART_ATLAS_HOST=", "WELLMART_ORQUESTACION_MOTOR=",
                                          "SPRING_PROFILES_ACTIVE=")))
    status("VALIDANDO", "Comprobando el M20 y los recursos locales…")
    host = s.destino()
    require(host == config["WELLMART_ATLAS_HOST"] and config["WELLMART_ORQUESTACION_MOTOR"] == "langgraph"
            and config["SPRING_PROFILES_ACTIVE"] == "atlas,ola10", "Destino incorrecto")
    validar_java()
    s.preflight()
    def connection(role, pwd):
        return MongoClient("mongodb+srv://" + host, username=role, password=pwd, authSource="admin",
                           tls=True, serverSelectionTimeoutMS=15000, timeoutMS=30000)
    with connection("wellmart_app", app) as client:
        require(client.wellmart.faq.count_documents({}) == 87 and
                client.wellmart.policy.count_documents({}) == 228, "Corpus")
        if DESDE_ENV:
            operador = client.wellmart.USUARIO.find_one({"username": USER}, {"passwordHash": 1})
            require(operador, "El operador de demo debe existir")
            nuevo = False
    if not DESDE_ENV:
        with connection("ola10_setup", setup) as client:
            nuevo = client.wellmart.USUARIO.find_one({"username": USER}, {"_id": 1}) is None
    if REVISION:
        from langgraph.evaluacion import revision10j as j
        require(not nuevo, "No existe el operador de la demo")
        anterior = j.comprobar_sesion()
        with connection("ola10_setup", setup) as client:
            j.comprobar_datos(client.wellmart)
    aviso = ("Elige una contraseña nueva para el operador." if nuevo
             else "Introduce la contraseña del operador existente.")
    while not cancel.is_set():
        if DESDE_ENV:
            api = config.pop("ANTHROPIC_API_KEY")
            status("OPERADOR", "Verificando el operador existente de la demo…")
            require(bcrypt.checkpw(password.encode("utf8"), operador["passwordHash"].encode("ascii")),
                    "Contraseña del operador incorrecta")
            status("API", "Verificando el acceso a Anthropic…")
            result = validar_api(api)
            require(result != "RECHAZADA", "Anthropic rechazó la clave")
            break
        status("CREDENCIALES", aviso)
        while not cancel.is_set():
            try:
                api, password = inputs.get(timeout=.5)
                break
            except queue.Empty:
                continue
        if cancel.is_set():
            return
        status("API", "Verificando el acceso al modelo sin generar mensajes…")
        result = validar_api(api)
        if result == "RECHAZADA":
            aviso = "Anthropic rechazó la clave o el acceso. Revisa los permisos e inténtalo de nuevo."
            continue
        status("OPERADOR", "Comprobando el operador en el M20…")
        with connection("ola10_setup", setup) as client:
            if registrar(client.wellmart.USUARIO, password.encode("utf8")):
                break
        aviso = "El operador existe con otra contraseña. No se ha modificado."
    if cancel.is_set():
        return
    if REVISION:
        require(result == "OK" and not cancel.is_set(), "No se confirmó acceso al modelo")
        with connection("ola10_setup", setup) as client:
            j.comprobar_datos(client.wellmart)
        status("RELEVO", "Esperando al cierre ordenado de la demo…")
        j.relevar(anterior)
        bloqueos.enter_context(exclusivo(ESTADO_APP))
        STATUS = ESTADO_APP
    del setup
    status("SERVICIOS", "Iniciando PostgreSQL 18, fechas y LangGraph…")
    with propio.servicios(), s.grafo(demo=True) as cert:
        if REVISION:
            try:
                j.evaluar(s, host, app, api, cert, status, cancel)
                resultado = "BANCO_GENERADO"
            except Exception as error:
                resultado = "REVISAR_" + type(error).__name__
            ESTADO_J.write_text(json.dumps({"pid": os.getpid(), "estado": resultado}), encoding="ascii")
            if cancel.is_set():
                return
        status("ARRANCANDO", "Iniciando la aplicación y comprobando el canal mTLS…")
        env = entorno_java(host, app, api)
        del api, app
        with web(env, cert) as child:
            status("LOGIN", "Verificando el inicio de sesión en el navegador…")
            login(password)
            del password
            message = "Lista en " + URL + "/login. Mantén esta ventana abierta."
            if REVISION and resultado != "BANCO_GENERADO":
                message += " Revisar el resultado del banco RF-41."
            if result != "OK":
                message += " Acceso al modelo pendiente de confirmar."
            status("LISTA" if result == "OK" else "LISTA_SIN_VALIDAR_API", message)
            while not cancel.wait(1):
                require(child.poll() is None, "JVM")


def supervise():
    with ExitStack() as bloqueos:
        try:
            bloqueos.enter_context(exclusivo(STATUS))
        except (OSError, RuntimeError, subprocess.SubprocessError):
            events.put(("ERROR_OCUPADA", "Ya hay un supervisor activo o no se pudo reservar el estado."))
            return
        supervisar_reservado(bloqueos)


def supervisar_reservado(bloqueos):
    try:
        run(bloqueos)
        mensaje = ("Evaluación cancelada antes de pausar la demo." if STATUS == ESTADO_J else
                   "Servicios de la demo detenidos. Estado anterior restaurado. El M20 sigue activo.")
        status("CERRADA", mensaje)
    except Exception as exc:
        try:
            previous = json.loads(STATUS.read_text())["estado"]
        except Exception:
            previous = "INICIO"
        if not re.fullmatch("[A-Z_0-9]+", previous):
            previous = "INICIO"
        kind = type(exc).__name__
        if DESDE_ENV and isinstance(exc, OperationFailure) and exc.code == 18 and previous == "VALIDANDO":
            status("ERROR_ATLAS_AUTENTICACION",
                   "Atlas rechazó el acceso de wellmart_app. Comprueba MONGODB_ATLAS_PASSWORD "
                   "en .env y la contraseña de ese usuario de base de datos en el M20.")
            return
        status("ERROR_" + previous + "_" + kind, "No se completó la operación en la etapa " + previous + ". Revisa el estado local.")


def main():
    logging.disable(logging.CRITICAL)
    if DESDE_ENV:
        from langgraph.demo_env import leer
        try:
            datos = leer(ROOT / ".env")
        except ValueError as exc:
            sys.exit(str(exc))
        password = datos.pop("WELLMART_DEMO_PASSWORD", None)
        if not password:
            if not sys.stdin.isatty():
                sys.exit("Se requiere una consola interactiva para la contraseña de demo.langgraph.")
            password = getpass("Contraseña de demo.langgraph: ")
        if not 12 <= len(password.encode("utf8")) <= 72 or password == datos["ANTHROPIC_API_KEY"]:
            sys.exit("Revisa la contraseña de demo.langgraph.")
        inputs.put_nowait((datos, password))
        del datos, password
    root = tk.Tk()
    root.title("Wellmart | 10J y demo local" if REVISION else "Wellmart | Demo local LangGraph")
    root.resizable(False, False)
    pane = ttk.Frame(root, padding=24)
    pane.grid()
    ttk.Label(pane, text="Wellmart · LangGraph y Atlas M20", font=("Segoe UI", 14, "bold")).grid(sticky="w")
    ttk.Label(pane, text="Operador  demo.langgraph   ·   Acceso local 127.0.0.1:8081").grid(sticky="w", pady=(4,14))
    if REVISION:
        ttk.Label(pane, text="RF-41 · 30 preguntas · límite de Anthropic 9 USD. Al iniciar se pausa la demo.\nAl terminar, la aplicación volverá a abrirse en esta ventana.", wraplength=460).grid(sticky="w")
    msg = tk.StringVar(value="Preparando entorno…")
    ttk.Label(pane, textvariable=msg, wraplength=460, width=68).grid(sticky="w", pady=5)
    fields = []
    for label in (() if DESDE_ENV else ("Clave de API de Anthropic", "Contraseña del operador (mínimo 12 caracteres)", "Confirmar contraseña")):
        ttk.Label(pane, text=label).grid(sticky="w", pady=(8,2))
        field = ttk.Entry(pane, show="●", width=60, exportselection=False)
        field.grid(sticky="ew")
        fields.append(field)

    def clear():
        for f in fields:
            f.configure(state="normal")
            f.delete(0, "end")
            f.configure(state="disabled")

    def submit():
        key, pwd, confirm = [field.get() for field in fields]
        key = key.strip()
        if not key or not key.isascii() or not key.isprintable() or " " in key:
            msg.set("Revisa la clave de API.")
        elif pwd != confirm or len(pwd.strip()) < 12 or len(pwd.encode("utf8")) > 72 or pwd == key:
            msg.set("Comprueba las contraseñas. Deben coincidir y ocupar como máximo 72 bytes.")
        else:
            start.configure(state="disabled")
            clear()
            inputs.put_nowait((key,pwd))

    def stop():
        if not worker.is_alive():
            root.destroy()
            return
        cancel.set()
        clear()
        start.configure(state="disabled")
        close.configure(state="disabled")
        msg.set("El cierre esperará a que termine el proceso en curso y restaurará los servicios locales.")

    start = ttk.Button(pane, text="Pausar demo e iniciar 10J" if REVISION else "Iniciar aplicación", command=submit, state="disabled")
    if not DESDE_ENV:
        start.grid(sticky="ew", pady=(18,5))
    close = ttk.Button(pane, text="Detener demo y restaurar servicios", command=stop)
    close.grid(sticky="ew")
    root.protocol("WM_DELETE_WINDOW", stop)
    clear()
    worker = threading.Thread(target=supervise)
    worker.start()

    def poll():
        if STATUS != ESTADO_J and STOP.exists() and worker.is_alive() and not cancel.is_set():
            STOP.unlink()
            stop()
        while not events.empty():
            code, text = events.get()
            if cancel.is_set() and code != "CERRADA" and not code.startswith("ERROR_"):
                continue
            msg.set(text)
            if code == "CREDENCIALES" and not cancel.is_set():
                for f in fields:
                    f.configure(state="normal")
                start.configure(state="normal")
                root.lift()
                root.attributes("-topmost",True)
                root.after(800, lambda: root.attributes("-topmost", False))
                fields[0].focus_force()
            if code == "CERRADA" or code.startswith("ERROR_"):
                close.configure(text="Cerrar",state="normal")
        root.after(300, poll)

    poll()
    root.mainloop()


if __name__ == "__main__":
    main()
