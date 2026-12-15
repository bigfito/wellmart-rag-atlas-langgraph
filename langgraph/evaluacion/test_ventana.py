"""Pruebas con expedientes sintéticos y procesos sustituidos. Sin conexiones."""
from contextlib import nullcontext, redirect_stdout
import io
import json
import os
from pathlib import Path
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import MagicMock, patch

from . import ventana as v
from .banco.__main__ import ACTA, ARCHIVOS
from .banco.test_banco import _acta, _expediente
from langgraph.terraform import operator10b as op


class VentanaTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.raiz = Path(temp.name)
        self.cluster = "a"*24
        self.salida = self.raiz/"10g"/self.cluster/"target/evaluacion"
        self.supervisor = MagicMock()
        self.supervisor.java_cmd.return_value = ["java", "original"]
        self.supervisor.java_env.return_value = {"POSTGRES_COPILOT_PASSWORD": "prueba"}
        self.supervisor.destino.return_value = "bigcluster-langgraph.prueba.mongodb.net"
        self.supervisor.grafo.return_value = nullcontext(b"prueba")
        self.datos = _expediente()
        self.entorno = dict(OLA10_CLUSTER_ID=self.cluster, OLA10_RF41_USD="9.00",
                            TF_VAR_app_password="a"*48, OLA10_RF41_KEY="solo-prueba")

    def simular(self, comando, **kwargs):
        self.assertNotIn("solo-prueba", str(comando))
        self.assertIn("--evaluacion.identidad=stdin", comando)
        self.assertEqual(kwargs["cwd"], self.raiz/"10g"/self.cluster)
        self.assertEqual(kwargs["input"], b"prueba")
        self.assertEqual(kwargs["env"]["OLA10_RF41_BANCO"], v.HUELLA)
        for doc in self.datos:
            doc["origen10G"]["ejecucion"] = kwargs["env"]["OLA10_RF41_ID"]
        self.assertEqual(kwargs["env"]["WELLMART_ORQUESTACION_MOTOR"], "langgraph")
        if "--evaluacion.modo=recuperacion" in comando:
            self.assertNotIn("ANTHROPIC_API_KEY", kwargs["env"])
            self.assertIn("--spring.ai.model.chat=none", comando)
            self.salida.mkdir(parents=True)
            (self.salida/ARCHIVOS[2]).write_text(json.dumps(self.datos[2]))
        else:
            self.assertIn("--evaluacion.modo=real", comando)
            self.assertIn("--evaluacion.limiteCosto=9.00", comando)
            self.assertEqual(kwargs["env"]["ANTHROPIC_API_KEY"], "solo-prueba")
            for nombre, doc in zip(ARCHIVOS, self.datos):
                if nombre != ARCHIVOS[2]:
                    (self.salida/nombre).write_text(json.dumps(doc))
        return SimpleNamespace(returncode=0)

    def correr(self):
        with patch.object(v, "TARGET", self.raiz), patch.object(v, "previo"), \
                patch.dict(os.environ, self.entorno, clear=True), \
                patch.object(v.subprocess, "run", side_effect=self.simular) as proc:
            self.proceso = proc
            return v.ejecutar(self.supervisor)

    def test_orden_acta_vacia_y_resumen_solo_despues_de_revision(self):
        self.assertFalse(self.correr()["certificado"])
        self.assertEqual(self.proceso.call_count, 2)
        self.supervisor.ventana.return_value.__exit__.assert_called_once()
        informe = self.salida/"comparacion-10g.md"
        with self.assertRaises(ValueError):
            v.informe(self.salida)
        self.assertFalse(informe.exists())
        original = (self.salida/ACTA).read_bytes()
        (self.salida/"acta-10g-revisada.json").write_text(json.dumps(_acta(self.datos)))
        self.assertFalse(v.informe(self.salida)["certificado"])
        self.assertEqual(original, (self.salida/ACTA).read_bytes())
        texto = informe.read_text(encoding="utf8")
        self.assertIn("30/30", texto)
        self.assertIn("4.215484", texto)
        self.assertNotIn("Solo para prueba", texto)
        self.assertNotIn(self.datos[0]["preguntas"][0]["respuesta"], texto)
        with self.assertRaises(FileExistsError):
            v.informe(self.salida)

    def test_sin_repeticiones_ni_mezclas(self):
        self.correr()
        with self.assertRaises(FileExistsError):
            self.correr()
        self.proceso.assert_not_called()

    def test_no_inicia_inferencia_con_cero_resultados_en_todo_el_corpus(self):
        with patch.object(v, "recuperacion", return_value={"hibrida": {"aciertos": 0}}), self.assertRaises(ValueError):
            self.correr()
        self.assertEqual(self.proceso.call_count, 1)

    def test_el_diagnostico_no_copia_el_mensaje_ni_la_consulta(self):
        marca = v.diagnostico(b"G10 CASO Q01\nIllegalStateException: marca\n at x.App.java:14")
        self.assertEqual(marca, dict(tipos=["IllegalStateException"], lineas=["App.java:14"], casos=1))

    def test_sin_inferencia_si_recuperacion_incompleta(self):
        self.datos[2]["preguntas"].pop()
        with self.assertRaises(ValueError):
            self.correr()
        self.assertEqual(self.proceso.call_count, 1)
        self.supervisor.ventana.return_value.__exit__.assert_called_once()

    def test_cambio_destino_despues_de_recuperacion(self):
        self.supervisor.destino.side_effect = ["uno", "otro"]
        with self.assertRaises(ValueError):
            self.correr()
        self.assertEqual(self.proceso.call_count, 1)

    def test_faltan_credenciales_presupuesto_o_destino(self):
        for k, dato in (("OLA10_CLUSTER_ID", "../otro"), ("OLA10_RF41_KEY", " "),
                        ("OLA10_RF41_USD", "6.72"), ("OLA10_RF41_USD", "9.01"),
                        ("OLA10_RF41_USD", "NaN"), ("TF_VAR_app_password", "")):
            with patch.dict(self.entorno, {k: dato}), self.assertRaises(ValueError):
                self.correr()
        self.supervisor.ventana.assert_not_called()

    def operador(self, nivel, codigo):
        config = dict(project_id=op.PROJECT_ID, cluster_id=self.cluster, host=self.supervisor.destino())
        with patch.dict(os.environ, dict(self.entorno, TF_VAR_setup_password="prueba"), clear=True), \
                patch.object(op.sys, "argv", ["operator10b.py", "rf41"]), \
                patch.object(op, "local_resources", return_value=dict.fromkeys(op.RESOURCES)), \
                patch.object(op, "destination", return_value=config), patch.object(op, "tier", return_value=nivel), \
                patch.object(op.subprocess, "run", return_value=SimpleNamespace(returncode=codigo)) as proc, \
                redirect_stdout(io.StringIO()) as salida:
            self.proceso = proc
            op.main()
            self.assertEqual(salida.getvalue().strip(), "OLA10 RF41_OK")

    def test_separacion_de_roles_y_operacion(self):
        self.operador("M20", 0)
        control, banco = self.proceso.call_args_list
        self.assertIn("--verificar", control.args[0])
        self.assertIn("TF_VAR_setup_password", control.kwargs["env"])
        self.assertNotIn("OLA10_RF41_KEY", control.kwargs["env"])
        self.assertNotIn("TF_VAR_app_password", control.kwargs["env"])
        self.assertNotIn("TF_VAR_setup_password", banco.kwargs["env"])
        self.assertEqual(banco.args[0][-1], "rf41")

    def test_operador_se_detiene_antes_del_banco(self):
        for nivel, codigo, n in (("M10", 0, 0), ("M20", 1, 1)):
            with self.assertRaises(SystemExit):
                self.operador(nivel, codigo)
            self.assertEqual(self.proceso.call_count, n)
