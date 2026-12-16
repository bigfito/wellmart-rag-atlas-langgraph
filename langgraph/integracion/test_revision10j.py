"""Supervisor y evaluación local sin red ni servicios activos."""
from contextlib import nullcontext
import json
import os
from pathlib import Path
from queue import Queue
import secrets
from tempfile import TemporaryDirectory
from unittest import TestCase, skipUnless
from unittest.mock import Mock, patch

from langgraph import demo_local as demo, demo_clientes as clientes
from langgraph.evaluacion import revision10j as j


class ControlDemo(TestCase):
    @skipUnless(os.name == "nt", "Supervisor Windows")
    def test_segundo_lanzador_no_sobrescribe_estado(self):
        with TemporaryDirectory() as scratch:
            estado = Path(scratch) / "estado.json"
            estado.write_text("original")
            with demo.exclusivo(estado), patch.object(demo, "STATUS", estado), \
                    patch.object(demo, "run") as run, patch.object(demo, "events", Queue()):
                demo.supervise()
                run.assert_not_called()
                self.assertEqual(estado.read_text(), "original")
                self.assertEqual(demo.events.get_nowait()[0], "ERROR_OCUPADA")
            with demo.exclusivo(estado):
                self.assertEqual(estado.read_text(), "original")

    def test_autoembed_espera_la_memoria_propia_antes_de_preguntar(self):
        db = Mock()
        db.customer_memory.aggregate.side_effect = [[], [{"_id": "propia"}]]
        with patch.object(clientes.time, "sleep") as pausa:
            clientes.esperar_indexacion(db, "propia")
        pausa.assert_called_once()
        etapas = db.customer_memory.aggregate.call_args.args[0]
        vector = etapas[0]["$vectorSearch"]
        self.assertEqual(vector["path"], "content")
        self.assertEqual(vector["query"], {"text": clientes.PREFERENCIA})
        self.assertEqual(etapas[1]["$match"], {**vector["filter"], "_id": "propia"})
        self.assertEqual(vector["filter"]["metadata.customer_id"], clientes.TITULAR)
        self.assertIn("metadata.expires_at", vector["filter"])

    def test_destinos_java_explicitos(self):
        with patch.object(demo.s, "java_env", return_value={"POSTGRES_COPILOT_PASSWORD": secrets.token_hex()}) as java_env:
            env = demo.entorno_java("bigcluster-langgraph.example.mongodb.net", secrets.token_hex(), secrets.token_hex())
        java_env.assert_called_once_with(local=True)
        self.assertNotIn("EMBEDDINGS_URL", env)
        self.assertTrue(env["MONGODB_ATLAS_URI"].endswith("@bigcluster-langgraph.example.mongodb.net/wellmart?authSource=admin"))
        self.assertNotIn("TF_VAR_setup_password", env)
        self.assertNotIn("MONGODB_ATLAS_CLIENT_SECRET", env)

    def test_clase_ausente_no_releva_servicios(self):
        with TemporaryDirectory() as scratch, patch.object(demo, "ROOT", Path(scratch)), \
                patch.object(demo.propio, "servicios") as relevo, self.assertRaises(RuntimeError):
            demo.validar_java()
        relevo.assert_not_called()

    def test_aprobacion_con_timeout_limpia_solo_alta_propia(self):
        guion = Mock(sid="propia", r={})
        guion.aprobar.side_effect = TimeoutError()
        col = guion.db.customer_memory
        doc = {"_id": "nueva", "content": clientes.PREFERENCIA}
        col.find_one.return_value = doc
        col.delete_one.return_value.deleted_count = 1
        col.count_documents.return_value = 0
        guion.db.session_event.count_documents.return_value = 1
        with self.assertRaises(TimeoutError), clientes.preferencia_temporal(guion, "operador"):
            self.fail("Sin acuse de aprobación")
        consulta = col.find_one.call_args.args[0]
        self.assertEqual(consulta["metadata.session_id"], "propia")
        self.assertEqual(consulta["metadata.approved_by"], "operador")
        col.delete_one.assert_called_once_with(doc)
        self.assertTrue(guion.r["retirada"])

    def test_sin_acuse_ni_alta_no_borra(self):
        guion = Mock(sid="propia", r={})
        guion.aprobar.side_effect = TimeoutError()
        guion.db.customer_memory.find_one.return_value = None
        with self.assertRaises(TimeoutError), clientes.preferencia_temporal(guion, "operador"):
            self.fail()
        guion.db.customer_memory.delete_one.assert_not_called()

    def test_insercion_temporal_sin_evento_exige_sesion_y_propuesta_propias(self):
        for sesiones, propuestas in [(0, 1), (1, 0), (1, 1)]:
            guion = Mock(sid="propia", r={})
            guion.aprobar.side_effect = TimeoutError()
            col = guion.db.customer_memory
            col.find_one.return_value = {"_id": "dato"}
            col.delete_one.return_value.deleted_count = 1
            col.count_documents.return_value = 0
            guion.db.session_event.count_documents.side_effect = [0, propuestas]
            guion.db.session.count_documents.return_value = sesiones
            valida = sesiones == propuestas == 1
            with self.assertRaises(TimeoutError if valida else RuntimeError), \
                    clientes.preferencia_temporal(guion, "prueba10f-0123456789"):
                self.fail()
            self.assertEqual(col.delete_one.call_count, int(valida))

    def test_solo_releva_al_propietario_confirmado(self):
        with TemporaryDirectory() as scratch, patch.object(j, "ROOT", Path(scratch)), \
                patch.object(j, "leer", return_value={"pid": 5, "estado": "LISTA", "protocolo": 2}):
            with self.assertRaises(ValueError):
                j.relevar(8)
            self.assertFalse(j.orden_cierre(5).exists())

    def test_banco_no_invoca_al_proveedor_si_falla_recuperacion(self):
        s = Mock()
        s.destino.return_value = "destino"
        with TemporaryDirectory() as tmp, patch.dict(os.environ, {"OLA10_CLUSTER_ID": "0"*24}), \
                patch.object(j.v, "carpeta_corrida", return_value=Path(tmp)/"nuevo"), \
                patch.object(j.v, "entorno", return_value={}), patch.object(j.v, "lanzar") as lanzar, \
                patch.object(j, "leer", return_value={"origen10G": {}}):
            with self.assertRaises(ValueError):
                j.evaluar(s, "destino", "", "", b"", Mock(), demo.threading.Event())
            lanzar.assert_called_once()
            self.assertEqual(lanzar.call_args.args[4], "recuperacion")
            self.assertNotIn("ANTHROPIC_API_KEY", lanzar.call_args.args[2])

    def test_cancelacion_al_recuperar_evita_el_banco(self):
        cancel = demo.threading.Event()
        s = Mock()
        s.destino.return_value = "destino"
        env = {}
        def recuperacion():
            return {"origen10G": dict(ejecucion=env["OLA10_RF41_ID"], banco=j.HUELLA,
                                      motor="langgraph", fase="recuperacion")}
        with TemporaryDirectory() as tmp, patch.dict(os.environ, {"OLA10_CLUSTER_ID": "0"*24}), \
                patch.object(j.v, "carpeta_corrida", return_value=Path(tmp)/"nuevo"), \
                patch.object(j.v, "entorno", return_value=env), \
                patch.object(j.v, "lanzar", side_effect=lambda *args: cancel.set()) as lanzar, \
                patch.object(j.v, "recuperacion", return_value={"texto":{"aciertos":1}}), \
                patch.object(j, "leer", side_effect=lambda ruta: recuperacion()):
            with self.assertRaisesRegex(ValueError, "Cancelado"):
                j.evaluar(s, "destino", "", "", b"", Mock(), cancel)
            lanzar.assert_called_once()

    def test_datos_previos_no_se_reemplazan(self):
        db = Mock()
        db.agent_execution.count_documents.return_value = 0
        db.customer_memory.count_documents.return_value = 1
        with self.assertRaises(ValueError):
            j.comprobar_datos(db)
        db.customer_memory.delete_one.assert_not_called()

    @patch.object(demo.propio, "servicios", return_value=nullcontext())
    def test_supervisor_reabre_la_demo_incluso_si_falla_el_banco(self, servicios):
        with TemporaryDirectory() as tmp, patch.object(demo, "ROOT", Path(tmp)), \
                patch.object(demo, "ESTADO_J", Path(tmp)/"j.json"), patch.object(demo, "STATUS", Path(tmp)/"estado.json"), \
                patch.object(demo, "REVISION", True), patch.object(demo, "validar_java"), \
                patch.object(demo, "status") as status, patch.object(demo, "s") as s, \
                patch.object(demo, "MongoClient") as cliente, patch.object(demo, "login") as login, \
                patch.object(demo, "web", return_value=nullcontext(Mock())), patch.object(demo, "inputs", Queue()), \
                patch.object(demo, "registrar", return_value=True), patch.object(demo, "cancel") as cancel, \
                patch.object(demo, "exclusivo", return_value=nullcontext()), \
                patch.object(demo, "validar_api", return_value="OK"), patch.object(j, "comprobar_sesion"), \
                patch.object(j, "comprobar_datos"), patch.object(j, "relevar"), \
                patch.object(j, "evaluar", side_effect=RuntimeError()), \
                patch.dict(os.environ, {"TF_VAR_app_password": "", "TF_VAR_setup_password": ""}):
            (Path(tmp)/".env").write_text("WELLMART_ATLAS_HOST=host\nWELLMART_ORQUESTACION_MOTOR=langgraph\nSPRING_PROFILES_ACTIVE=atlas,ola10\n")
            s.destino.return_value = "host"
            s.java_env.return_value = {"POSTGRES_COPILOT_PASSWORD": ""}
            cancel.is_set.return_value = False
            cancel.wait.return_value = True
            db = cliente.return_value.__enter__.return_value.wellmart
            db.faq.count_documents.return_value = 87
            db.policy.count_documents.return_value = 228
            demo.inputs.put((secrets.token_hex(), secrets.token_hex()))
            demo.run(Mock())
            servicios.assert_called_once_with()
            s.ventana.assert_not_called()
            login.assert_called_once()
            self.assertEqual(status.call_args.args[0], "LISTA")
            self.assertEqual(json.loads(demo.ESTADO_J.read_text())["estado"], "REVISAR_RuntimeError")
