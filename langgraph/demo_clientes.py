"""Prueba de pedidos, memoria e historial sobre clientes sintéticos de la demo activa."""
from concurrent.futures import ThreadPoolExecutor
from contextlib import closing, contextmanager
from datetime import datetime, timezone
import re
import time

from langgraph.evaluacion.demo_web import _Demo, OTRO, TITULAR, PREFERENCIA, RECORDAR, PRIVACIDAD
from langgraph.integracion import ensayo as s


class Recorrido(_Demo):
    def preguntar(self, etapa, consulta, minimo=1):
        inicio = time.monotonic()
        with self.page.expect_response(lambda res: res.url.startswith(self.url + "/home/ejecuciones/")
                                       and "/eventos?" in res.url) as flujo:
            turno = super().preguntar(etapa, consulta, minimo)
        self.r["ms_" + etapa] = round((time.monotonic() - inicio) * 1000)
        replay = self.page.request.get(flujo.value.url, headers={"Accept": "text/event-stream"})
        eventos = re.findall(rb"(?m)^event:\s*([A-Z_]+)\s*$", replay.body())
        self.r["sse_" + etapa] = (flujo.value.status == replay.status == 200
                                 and eventos.count(b"RESPONSE_COMPLETED") == 1
                                 and eventos.count(b"AGENT_COMPLETED") == 1
                                 and eventos[-1] == b"AGENT_COMPLETED")
        if etapa == "pedido":
            texto = self.page.locator('[data-turno-respuesta="1"]').inner_text().lower()
            self.r["visible"] = bool(re.search(r"\bentregad[oa]\b", texto) and "paquetería" in texto)
            self.r["panel"] = self.page.locator("#memorias-cliente .memory-content").inner_text().strip() == PREFERENCIA
        elif etapa == "denegacion":
            self.r["panel_ajeno_vacio"] = self.page.locator("#memorias-cliente .memory-content").count() == 0
            self.r["aviso"] = turno.vista.get("mensaje") == PRIVACIDAD
        return turno

    def descartar(self):
        self.conectar(OTRO, 1)
        turno = self.preguntar("descarte", RECORDAR)
        self.comprobar("propuesta", turno.meta.get("memory_proposal") == {
            "key": "return_preference", "content": PREFERENCIA})
        self.page.locator('.memory-proposal-form [value="discarded"]').click()
        self.page.locator(".memory-proposal .alert-info").wait_for()
        self.comprobar("descartada", self.db.session_event.count_documents({
            "session_id": self.sid, "metadata.turn_id": turno.reserva["turn_id"],
            "event_type": "MEMORY_REVIEWED", "payload.decision": "discarded"}) == 1
            and self.db.customer_memory.count_documents({"metadata.customer_id": OTRO}) == 0)
        self.cerrar()


@contextmanager
def navegador(db, r, login, url):
    with s.sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=s.chromium(), headless=True, env=s.base_env())
        try:
            with s.acceso(db) as cred:
                page = browser.new_context().new_page()
                login(page, cred, r)
                yield Recorrido(page, url, db, r), cred[0]
            r["baja"] = db.usuario.count_documents({"username": cred[0]}) == 0
        finally:
            browser.close()


def control_descarte(db, r, login, url):
    with navegador(db, r, login, url) as (demo, _):
        demo.descartar()
        return demo.sid


def memoria_propia(db, sid, usuario, mid):
    filtro = {"metadata.customer_id": TITULAR, "metadata.kind": "fact",
              "metadata.session_id": sid, "metadata.approved_by": usuario,
              "metadata.key": "return_preference", "content": PREFERENCIA}
    if mid is not None:
        filtro["_id"] = mid
    doc = db.customer_memory.find_one(filtro)
    if mid is None and doc is None:
        return None
    aprobaciones = db.session_event.count_documents({
        "session_id": sid, "event_type": "MEMORY_REVIEWED", "payload.decision": "approved"})
    if mid is None and aprobaciones == 0:
        # Solo para conciliar una escritura sin acuse. No se acredita consentimiento.
        s.require(re.fullmatch(r"prueba10f-[a-f0-9]{10}", usuario)
                  and db.session.count_documents({"_id": sid, "metadata.principal_name": usuario,
                                                  "metadata.customer_id": TITULAR}) == 1
                  and db.session_event.count_documents({
                      "session_id": sid, "message_type": "ASSISTANT",
                      "metadata.memory_proposal.key": "return_preference",
                      "metadata.memory_proposal.content": PREFERENCIA}) == 1,
                  "No se pudo atribuir la escritura temporal")
    else:
        s.require(doc and aprobaciones == 1, "Origen de la preferencia")
    return doc


@contextmanager
def preferencia_temporal(demo, usuario):
    """Conciliar incluso si el navegador pierde la confirmación de la escritura."""
    sid = mid = None
    try:
        mid = demo.aprobar()
        sid = demo.sid
        yield sid, mid
    finally:
        origen = sid or demo.sid
        if origen:
            propio = memoria_propia(demo.db, origen, usuario, mid)
            if propio:
                col = demo.db.customer_memory
                s.require(col.delete_one(propio).deleted_count == 1, "Limpieza")
                demo.r["retirada"] = col.count_documents({"_id": propio["_id"]}) == 0


def cotejar(db, hilos):
    s.require(len(hilos) == 4, "Sesiones")
    for sid in hilos:
        sesion = db.session.find_one({"_id": sid}, {"expires_at": 1})
        filtro = {"session_id": sid, "expires_at": sesion["expires_at"]}
        s.require(db.agent_execution.count_documents({"session_id": sid}) == 1 and
                  db.agent_execution.count_documents({**filtro, "engine": "langgraph", "protocol": 2,
                                                       "status": "COMPLETED", "active": False}) == 1, "Cierre")
        for tipo in ("USER", "ASSISTANT"):
            s.require(db.session_event.count_documents({**filtro, "message_type": tipo}) == 1, "Mensajes")


def esperar_indexacion(db, mid):
    """Espera la publicación del documento aprobado sin reenviar el turno a Anthropic."""
    inicio = time.monotonic()
    while True:
        ahora = datetime.now(timezone.utc)
        filtro = {"metadata.customer_id": TITULAR, "metadata.expires_at": {"$gt": ahora}}
        resultados = list(db.customer_memory.aggregate([
            {"$vectorSearch": {"index": "memory_autoembed_index", "path": "content",
                               "query": {"text": PREFERENCIA}, "exact": True, "limit": 5,
                               "filter": filtro}},
            {"$match": {**filtro, "_id": mid}}, {"$project": {"_id": 1}},
        ], maxTimeMS=20000))
        if resultados:
            return round((time.monotonic() - inicio) * 1000)
        s.require(time.monotonic() - inicio < 60, "Índice de memoria pendiente")
        time.sleep(2)


def buscar_historial(page, url, sid, titulo, tipo):
    """Repetir solo el GET de resultados mientras Atlas publica el título."""
    limite = time.monotonic() + 30
    page.goto(url + "/historial")
    page.locator("#consulta-historial").fill(titulo)
    page.locator("#tipo-historial").select_option(tipo)
    page.locator("#tamano-historial").select_option("100")
    page.locator('.historial-busqueda button[type="submit"]').click()
    resultado = page.locator(f'.historial-lista a[href="/historial/{sid}"] > span:first-child')
    while True:
        if (page.locator(".historial-panel .alert").count()
                or page.locator("#lista-titulo").inner_text().strip() != "Resultados de la búsqueda"
                or page.locator("#consulta-historial").input_value() != titulo
                or page.locator("#tipo-historial").input_value() != tipo):
            return False
        if resultado.is_visible():
            return resultado.inner_text().strip() == titulo
        if limite - time.monotonic() <= 2:
            return False
        time.sleep(2)
        restante = limite - time.monotonic()
        if restante <= 0:
            return False
        page.reload(timeout=max(1, int(restante * 1000)))


def probar_historial(demo, sid, usuario):
    """El cotejo final exige ambos modos incluso si falla la página secundaria."""
    r = demo.r
    r.update(historial_autoembed=False, historial_semantica=False, historial_hibrida=False)
    try:
        sesion = demo.db.session.find_one(
            {"_id": sid, "metadata.customer_id": TITULAR, "metadata.principal_name": usuario},
            {"metadata.title": 1, "title_embedding": 1})
        if not sesion:
            return
        r["historial_autoembed"] = "title_embedding" not in sesion
        titulo = sesion["metadata"]["title"].strip()
        if not titulo:
            return
        with closing(demo.page.context.new_page()) as page:
            page.set_default_timeout(10_000)
            for tipo in ("semantica", "hibrida"):
                clave = "historial_" + tipo
                inicio = time.monotonic()
                try:
                    r[clave] = buscar_historial(page, demo.url, sid, titulo, tipo)
                except Exception:
                    # Playwright puede incluir la consulta y el DOM en sus errores.
                    r[clave] = False
                r["ms_" + clave] = round((time.monotonic() - inicio) * 1000)
    except Exception:
        # Conservar el fallo en el informe y continuar con el pedido ajeno.
        r["historial_completo"] = False


def ejecutar(db, r, login, url):
    vacio = {"metadata.customer_id": {"$in": [TITULAR, OTRO]}}
    s.require(db.customer_memory.count_documents(vacio) == 0, "Memoria previa")
    otro = dict(saludos=0, rondas=0, llamadas=0, herramientas=0, turnos=0, cierres=0)
    r["descarte"] = otro
    # Cada hilo es propietario de su operador, navegador y sesión de Playwright.
    with ThreadPoolExecutor(max_workers=1) as pool:
        descarte = pool.submit(control_descarte, db, otro, login, url)
        with navegador(db, r, login, url) as (demo, usuario):
            with preferencia_temporal(demo, usuario) as (sid, mid):
                doc = memoria_propia(db, sid, usuario, mid)
                r["autoembed"] = "memory_embedding" not in doc
                r["vigente"] = doc["metadata"]["expires_at"] > doc["metadata"]["approved_at"]
                # No cambiar al otro cliente hasta terminar su revisión independiente.
                sid_otro = descarte.result()
                r["ms_indexacion"] = esperar_indexacion(db, mid)
                demo.propio(mid)
                doc = memoria_propia(db, sid, usuario, mid)
                r["uso"] = doc["metadata"]["last_used_at"] > doc["metadata"]["approved_at"]
                probar_historial(demo, sid, usuario)
                demo.ajeno()
                cotejar(db, demo.hilos | {sid_otro})
                r["sesiones"] = 4
    r["estado_inicial"] = db.customer_memory.count_documents(vacio) == 0
    r["demo"] = db.usuario.count_documents({"username": "demo.langgraph"}) == 1
    s.require(r["turnos"] == r["cierres"] == 3 and otro["turnos"] == otro["cierres"] == 1
              and r["autoembed"] and not any(v is False for item in (r, otro) for v in item.values()),
              "Revisar controles")
    r["etapa"] = "fin"
