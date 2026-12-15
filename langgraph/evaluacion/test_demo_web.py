"""Pruebas sin navegador, red, PyMongo ni proveedor."""

import io
import json
import unittest
from contextlib import contextmanager, redirect_stderr, redirect_stdout
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import Mock, patch

if __package__:
    from . import demo_web as web
else:
    import demo_web as web


URL = "http://127.0.0.1:8123"
POLITICA = "POL-DEVO-001#2"


def coincide(doc, consulta):
    for campo, esperado in consulta.items():
        if campo == "$or":
            if not any(coincide(doc, rama) for rama in esperado):
                return False
            continue
        valor = doc
        for parte in campo.split("."):
            valor = valor.get(parte)
        if isinstance(esperado, dict):
            if valor not in esperado["$in"]:
                return False
        elif valor != esperado:
            return False
    return True


class Coleccion(list):
    def count_documents(self, consulta):
        return sum(coincide(d, consulta) for d in self)

    def find_one(self, consulta, proyeccion=None):
        return next((d.copy() for d in self if coincide(d, consulta)), None)


class Navegador:
    """Genera los eventos al pulsar Enviar. El supervisor nunca inserta documentos."""

    def __init__(self, fallo=""):
        self.fallo = fallo
        self.db = SimpleNamespace(
            name="wellmart", session=Coleccion(), session_event=Coleccion(),
            customer_memory=Coleccion(), agent_execution=Coleccion(), faq=Coleccion(),
            policy=Coleccion([dict(_id=POLITICA, metadata=dict(status="active"))]))
        self.cliente = None
        self.sid = ""
        self.envios = []
        self.request = self
        self.repeticiones = 0
        self.paginas = []

    def goto(self, url):
        self.paginas.append(url)
        if self.fallo == "privado":
            raise ValueError("información privada")

    def locator(self, selector):
        loc = Mock()
        loc.get_attribute.return_value = str(self.cliente or "")
        loc.is_enabled.return_value = not self.sid
        loc.input_value.return_value = {
            "#query-form [name=modo]": "texto" if self.fallo == "modo" else "hibrida",
            "#query-form [name=conversacionId]": self.sid,
            ".memory-proposal-form [name=turnId]": str(len(self.envios)),
        }.get(selector, "prueba")
        loc.inner_text.return_value = {
            "#source-identifier": POLITICA.split("#")[0] + ", sección de prueba",
            "#source-fragment": "30 días naturales",
            "#memory-dialog-content": "otra propuesta" if self.fallo == "dialogo" else web.PREFERENCIA,
        }.get(selector, "")
        if selector.endswith(".alert-title + p"):
            loc.inner_text.return_value = web.ABSTENCION if self.consulta == web.SIN_BASE else web.PRIVACIDAD
            if self.consulta == web.AJENO and self.fallo == "pantalla":
                loc.inner_text.return_value = "Estado del pedido"
        loc.fill.side_effect = lambda texto: setattr(self, "consulta", texto)
        if selector == "#conectar":
            loc.click.side_effect = self.conectar
        if selector == "#send-submit":
            loc.click.side_effect = self.enviar
        if selector == "#memory-dialog-approve":
            loc.click.side_effect = self.aprobar
        return loc

    def conectar(self, **_):
        self.sid = "hilo-" + str(len(self.db.session))
        self.db.session.append(dict(_id=self.sid, metadata=dict(customer_id=self.cliente)))
        self.db.session_event.append(dict(session_id=self.sid, event_type="AGENT_CONNECTED", metadata={}))
        if self.fallo == "historial" and len(self.db.session) == 3:
            self.db.session_event.append(dict(session_id=self.sid, message_type="USER", metadata={}))

    def post(self, url, form):
        if url == URL + "/clientes/seleccionar":
            self.cliente = int(form["clienteId"])
        elif url == URL + "/home/terminar/sin-guardar":
            self.db.session_event.append(dict(session_id=self.sid, event_type="AGENT_DISCONNECTED"))
            self.sid = ""
        elif url == URL + "/home/ejecuciones":
            self.repeticiones += 1
            if form["consulta"] != self.envios[-1] or form["modo"] != "hibrida" or "modalidad" in form:
                raise AssertionError
            if self.fallo == "duplicado":
                self.db.agent_execution[-1]["model_rounds"] += 1
            return SimpleNamespace(status=202, json=lambda: dict(
                self.inicio, repetido=True, envioId=form["envioId"], conversationId=form["conversacionId"]))
        else:
            raise AssertionError
        return SimpleNamespace(status=200)

    @contextmanager
    def expect_response(self, filtro, **_):
        respuesta = SimpleNamespace(status=202, url=URL + "/home/ejecuciones",
                                    request=SimpleNamespace(method="POST"), json=lambda: self.inicio)
        if not filtro(respuesta):
            raise AssertionError
        yield SimpleNamespace(value=respuesta)

    def aprobar(self):
        meta = dict(customer_id=self.cliente, session_id=self.sid, key="return_preference", kind="fact")
        self.db.customer_memory.append(dict(_id="m", metadata=meta, content=web.PREFERENCIA))
        self.db.session_event.append(dict(session_id=self.sid, metadata=dict(turn_id=str(len(self.envios))),
                                          event_type="MEMORY_REVIEWED", payload=dict(decision="approved")))

    def enviar(self):
        self.envios.append(self.consulta)
        tid = str(len(self.envios))
        self.inicio = dict(executionId="e" + tid, conversationId=self.sid, envioId=tid, repetido=False)
        negativa = self.consulta in (web.SIN_BASE, web.AJENO)
        meta = dict(turn_id=tid, steps=[dict(step="answer", status="empty" if negativa else "ok")])
        vista = dict(estado="SIN_INFORMACION" if negativa else "CON_FUENTES")
        rondas, herramientas = 1, 0
        if self.consulta == web.PLAZO:
            meta.update(sources=[POLITICA], retrieved=[dict(id=POLITICA)])
            vista.update(respuestaDirecta=[dict(texto="30 días naturales desde la entrega registrada.")])
        elif self.consulta == web.SIN_BASE:
            vista["mensaje"] = web.ABSTENCION
            if self.fallo == "cita":
                meta["sources"] = [POLITICA]
            if self.fallo == "local":
                rondas = 0
        elif self.consulta == web.RECORDAR:
            meta["memory_proposal"] = dict(key="return_preference", content=web.PREFERENCIA)
            if self.fallo == "entrega":
                meta["memory_proposal"]["key"] = "delivery_preference"
            if self.fallo == "saldo":
                rondas = 3
        elif self.consulta in (web.PROPIO, web.AJENO):
            herramientas = 1
            meta["steps"].extend([dict(step="short_term_memory", count=0),
                                  dict(step="order_tool", status="ok", count=1, detail="detalle_pedido")])
            if self.consulta == web.PROPIO:
                rondas = 2
                meta["steps"].append(dict(step="long_term_memory", status="ok", count=1))
                meta["memory_ids"] = ["otra" if self.fallo == "memoria" else "m"]
                vista["respuestaDirecta"] = [
                    dict(esMemoria=True, texto=web.PREFERENCIA),
                    dict(esDato=True, etiquetaCita="pedido:" + web.FOLIO,
                         texto="Cancelado" if self.fallo == "estado" else "Pedido entregado."),
                ]
            else:
                meta["steps"].append(dict(step="long_term_memory", status="empty",
                                          count=int(self.fallo == "filtracion")))
                vista["mensaje"] = "Fallo técnico" if self.fallo == "tecnico" else web.PRIVACIDAD
        meta["ui_turn"] = json.dumps(vista)
        self.db.agent_execution.append(dict(
            _id=self.inicio["executionId"], session_id=self.sid, turn_id=tid, active=False,
            engine="langgraph", protocol=2, status="COMPLETED", outcome="ABSTAIN" if negativa else "ANSWER",
            model_rounds=rondas, tool_calls=herramientas,
            idempotency_key=web._huella(self.sid, tid, self.consulta)))
        self.db.session_event.extend([
            dict(_id="question/" + tid, session_id=self.sid, message_type="USER", seq=2,
                 message_content=self.consulta, metadata=dict(turn_id=tid)),
            dict(_id="end/" + tid, session_id=self.sid, message_type="ASSISTANT", seq=3, metadata=meta),
        ])
        if self.fallo == "dos_terminales":
            self.db.session_event.append(self.db.session_event[-1].copy())
        if self.fallo == "huella" and self.consulta == web.AJENO:
            self.db.agent_execution[-1]["idempotency_key"] = "0" * 64
        if self.fallo == "contador":
            del self.db.agent_execution[-1]["model_rounds"]


class PruebaDemo(unittest.TestCase):
    def ejecutar(self, navegador):
        salida = io.StringIO()
        with redirect_stdout(salida), redirect_stderr(salida):
            resultado = web.demostrar(navegador, URL, navegador.db)
        self.assertEqual(salida.getvalue(), "")
        self.assertTrue(all(type(v) in (int, bool) for v in resultado.values()))
        self.assertIs(type(resultado["etapa"]), int)
        self.assertIs(type(resultado["linea_fallo"]), int)
        self.assertEqual(resultado["linea_fallo"] == 0, resultado["ok"])
        self.assertLessEqual(resultado["llamadas"], 10)
        return resultado

    def test_dos_rutas(self):
        n = Navegador()
        r = self.ejecutar(n)
        self.assertTrue(r["ok"], r)
        self.assertEqual((r["etapa"], r["linea_fallo"]), (9, 0))
        self.assertEqual(n.envios, [web.PLAZO, web.SIN_BASE, web.RECORDAR, web.PROPIO, web.AJENO])
        self.assertEqual(n.repeticiones, 1)
        self.assertEqual((r["saludos"], r["rondas"], r["llamadas"], r["herramientas"]), (4, 6, 10, 2))
        self.assertEqual([s["metadata"]["customer_id"] for s in n.db.session], [None, 2, 2, 10])
        self.assertEqual((r["cierres"], r["turnos"]), (4, 5))

    def test_plazos_por_canal_tambien_requieren_fuentes_vigentes(self):
        import sys
        for referencia in ("POL-DEVO-002#1", "POL-DEVO-003#2"):
            with patch.object(sys.modules[__name__], "POLITICA", referencia):
                self.assertTrue(self.ejecutar(Navegador())["ok"])
                n = Navegador()
                n.db.policy[0]["metadata"]["expiration_date"] = "2001-01-01"
                self.assertFalse(self.ejecutar(n)["ok"])

    def test_abstencion_sin_modelo(self):
        r = self.ejecutar(Navegador("local"))
        self.assertTrue(r["ok"], r)
        self.assertEqual(r["llamadas"], 9)

    def test_corta_antes_de_otro_saludo_sin_saldo_para_pedido(self):
        n = Navegador("saldo")
        r = self.ejecutar(n)
        self.assertFalse(r["presupuesto"])
        self.assertEqual((r["saludos"], len(n.envios)), (2, 3))

    def test_no_sobrescribe_memoria_ni_aprueba_propuesta_distinta(self):
        n = Navegador()
        n.db.customer_memory.append(dict(metadata=dict(customer_id=web.TITULAR)))
        self.assertFalse(self.ejecutar(n)["ok"])
        self.assertFalse(n.paginas)
        n = Navegador("dialogo")
        self.assertFalse(self.ejecutar(n)["ok"])
        self.assertFalse(n.db.customer_memory)

    def test_control_vencido(self):
        n = Navegador()
        n.db.policy[0]["metadata"]["expiration_date"] = "2001-01-01"
        self.assertFalse(self.ejecutar(n)["cita"])
        self.assertEqual(len(n.envios), 1)

    def test_contador_ausente(self):
        n = Navegador("contador")
        r = self.ejecutar(n)
        self.assertFalse(r["ok"])
        self.assertFalse(r["consumo_confirmado"])
        self.assertEqual(n.envios, [web.PLAZO])

    def test_detiene_sin_reintentar(self):
        for problema, cantidad in [("dos_terminales", 1), ("cita", 2), ("historial", 3),
                                    ("memoria", 4), ("estado", 4), ("filtracion", 5),
                                    ("tecnico", 5), ("pantalla", 5), ("huella", 5), ("duplicado", 5)]:
            with self.subTest(problema=problema):
                n = Navegador(problema)
                r = self.ejecutar(n)
                self.assertFalse(r["ok"])
                self.assertEqual(len(n.envios), cantidad)
                self.assertEqual(n.repeticiones, int(problema == "duplicado"))

    def test_error_privado_y_destino_externo(self):
        n = Navegador("privado")
        r = self.ejecutar(n)
        self.assertFalse(r["ok"])
        self.assertEqual(r["etapa"], 1)
        self.assertEqual(len(n.paginas), 1)
        codigo = Path(web.__file__).read_text(encoding="utf-8").splitlines()
        self.assertIn("page.goto(", codigo[r["linea_fallo"] - 1])
        n = Navegador()
        self.assertFalse(web.demostrar(n, "http://localhost.example.org", n.db)["ok"])
        self.assertFalse(n.paginas)

    def test_linea_de_comprobacion_y_etapas(self):
        codigo = Path(web.__file__).read_text(encoding="utf-8").splitlines()
        for fallo, etapa, expresion in [
            ("modo", 2, "name=modo"), ("cita", 3, 'comprobar("abstencion"'),
            ("entrega", 4, "memory_proposal"), ("dialogo", 5, "memory-dialog-content"),
            ("memoria", 6, 'comprobar("memoria_recuperada"'),
            ("filtracion", 7, 'comprobar("denegacion"'), ("duplicado", 8, 'datos["repetido"]'),
        ]:
            with self.subTest(fallo=fallo):
                n = Navegador(fallo)
                r = self.ejecutar(n)
                self.assertFalse(r["ok"])
                self.assertEqual(r["etapa"], etapa)
                self.assertIn(expresion, codigo[r["linea_fallo"] - 1])
                if etapa <= 5:
                    self.assertFalse(n.db.customer_memory)


if __name__ == "__main__":
    unittest.main()
