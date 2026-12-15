"""Pruebas de la demo sin credenciales reales ni conexiones externas."""
from io import BytesIO
import secrets
from unittest import TestCase
from unittest.mock import Mock, patch
from urllib.error import HTTPError

from langgraph import demo_local as demo
from langgraph.demo_e2e import contenido
from langgraph import demo_clientes as clientes


class DemoLocalTest(TestCase):
    def test_memoria_de_prueba_requiere_autor_origen_y_consentimiento(self):
        db = Mock()
        doc = {"_id": "m"}
        db.customer_memory.find_one.return_value = doc
        db.session_event.count_documents.return_value = 1
        self.assertIs(clientes.memoria_propia(db, "s", "operador", "m"), doc)
        db.customer_memory.find_one.assert_called_once_with({
            "_id": "m", "metadata.customer_id": clientes.TITULAR, "metadata.kind": "fact",
            "metadata.session_id": "s", "metadata.approved_by": "operador",
            "metadata.key": "return_preference", "content": clientes.PREFERENCIA})
        db.session_event.count_documents.assert_called_once_with({
            "session_id": "s", "event_type": "MEMORY_REVIEWED", "payload.decision": "approved"})
        for total in (0, 2):
            db.session_event.count_documents.return_value = total
            with self.assertRaises(RuntimeError):
                clientes.memoria_propia(db, "s", "operador", "m")
        db.customer_memory.delete_one.assert_not_called()

    def test_memoria_previa_impide_abrir_el_navegador(self):
        db = Mock()
        db.customer_memory.count_documents.return_value = 1
        with patch.object(clientes, "navegador") as navegador, self.assertRaises(RuntimeError):
            clientes.ejecutar(db, {}, Mock(), demo.URL)
        navegador.assert_not_called()
        db.customer_memory.delete_one.assert_not_called()

    def test_cotejo_rechaza_ejecuciones_duplicadas(self):
        db = Mock()
        db.session.find_one.return_value = {"expires_at": 1}
        db.agent_execution.count_documents.return_value = 2
        with self.assertRaises(RuntimeError):
            clientes.cotejar(db, {"a", "b", "c", "d"})

    def test_consultas_documentales(self):
        self.assertTrue(contenido("Q01", "Tienes 30 días naturales desde la entrega."))
        self.assertFalse(contenido("Q01", "Tienes 130 días naturales desde la entrega."))
        self.assertTrue(contenido("Q02", "Por cambio de opinión, no se le reembolsa el envío."))
        self.assertTrue(contenido("Q02", "El flete no se devuelve por cambio de opinión."))
        self.assertFalse(contenido("Q02", "Por cambio de opinión se devuelve el flete."))
        self.assertFalse(contenido("Q02", "El envío se reembolsa por cambio de opinión. No se devuelve el importe neto."))
        self.assertFalse(contenido("Q02", "El envío no se devuelve si el producto es defectuoso."))

    def test_alta_y_reinicio_no_reemplazan_el_operador(self):
        col = Mock()
        usuarios = {}
        col.find_one.side_effect = lambda filtro: usuarios.get(filtro["username"])
        col.insert_one.side_effect = lambda doc: usuarios.update({doc["username"]: doc})
        password = secrets.token_hex(16).encode()
        self.assertTrue(demo.registrar(col, password))
        self.assertEqual(set(usuarios[demo.USER]), {"username", "displayName", "passwordHash"})
        self.assertTrue(demo.registrar(col, password))
        self.assertFalse(demo.registrar(col, secrets.token_hex(16).encode()))
        col.insert_one.assert_called_once()
        col.update_one.assert_not_called()

    def test_alta_concurrente_exige_la_clave_del_operador_que_ya_existe(self):
        col = Mock()
        digest = demo.bcrypt.hashpw(secrets.token_bytes(24), demo.bcrypt.gensalt(4))
        col.find_one.side_effect = [None, {"passwordHash": digest.decode()}]
        col.insert_one.side_effect = demo.DuplicateKeyError("duplicado")
        self.assertFalse(demo.registrar(col, secrets.token_bytes(24)))

    @patch.object(demo, "build_opener")
    def test_metadatos_sin_generacion_ni_redireccion(self, opener):
        abrir = opener.return_value.open
        abrir.return_value = BytesIO(b'{"id":"claude-opus-5-5"}')
        self.assertEqual(demo.validar_api(secrets.token_hex()), "OK")
        request = abrir.call_args.args[0]
        self.assertEqual(request.get_method(), "GET")
        self.assertEqual(request.full_url, "https://api.anthropic.com/v1/models/claude-opus-5-5")
        self.assertIsNone(opener.call_args.args[1].redirect_request())
        for code in (401, 403, 429, 503):
            abrir.side_effect = HTTPError(request.full_url, code, "", {}, None)
            expected = "RECHAZADA" if code in (401, 403) else "SIN_CONFIRMAR"
            self.assertEqual(demo.validar_api(secrets.token_hex()), expected)
