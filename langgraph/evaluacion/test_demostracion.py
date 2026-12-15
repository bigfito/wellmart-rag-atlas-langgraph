"""Pruebas locales de saldo, protocolo y reserva de la demostración real."""
from contextlib import nullcontext
from decimal import Decimal
from io import BytesIO
import json
from pathlib import Path
from queue import Queue
from types import SimpleNamespace
from unittest import TestCase
from unittest.mock import Mock, mock_open, patch

from . import demostracion as demo


class ControlesDemo(TestCase):
    def test_presupuesto_no_basta_con_declarar_cero(self):
        uso = dict(llamadas=73, sinUsoInformado=0, fallidas=0,
                   tokensEntrada=1_000_000, tokensSalida=100_000, costoUsd=6)
        origen = dict(ejecucion="a"*32, fase="real", motor="langgraph", banco=demo.HUELLA)
        turnos = [dict(id=f"Q{i:02}", etapa="PRINCIPAL", llamadas=[{}]*2, tokensEntrada=30000,
                       tokensSalida=3000) for i in range(1, 31)]
        turnos.append(dict(etapa="JUEZ", llamadas=[{}]*13, tokensEntrada=100000, tokensSalida=10000))
        registro = dict(motor="langgraph", simulado=False, consumo=uso, origen10G=origen, turnos=turnos)
        real = dict(modo="real", evaluadas=30, totalPreguntas=30, omitidas=0, origen10G=origen,
                    resultado="aprobado", preguntas=[dict(id=f"Q{i:02}", incompleta=False) for i in range(1,31)])
        with patch.object(demo, "leer", side_effect=lambda p: real if p.name == "real.json" else registro):
            with patch.dict(real, evaluadas=1), self.assertRaises(ValueError):
                demo.validar_saldo(Path("."))
            self.assertEqual(demo.validar_saldo(Path(".")), Decimal(6))
            for cambio in [dict(llamadas=101), dict(fallidas=1), dict(sinUsoInformado=1),
                           dict(costoUsd=0), dict(costoUsd=10, tokensEntrada=2_000_000)]:
                with patch.dict(uso, cambio), self.assertRaises(ValueError):
                    demo.validar_saldo(Path("."))

    def test_importes_y_solicitudes(self):
        self.assertEqual(demo.resumen_uso("G10 USO 8 90000 8000 0.520000")["llamadas"], 8)
        for linea in ("G10 USO 8 90000 8000 0.000000", "G10 USO 8 230000 8000 1.000000",
                      "G10 USO 0 0 0 0", "FIN"):
            with self.assertRaises(ValueError):
                demo.resumen_uso(linea)

    def corrida(self, navegador, jvm, salida=10000, codigo=0):
        s = Mock()
        s.destino.return_value = "prueba.invalid"
        db = Mock()
        db.faq.count_documents.return_value = 87
        db.policy.count_documents.return_value = 228
        db.agent_execution.count_documents.return_value = 0
        s.MongoClient.return_value = nullcontext(SimpleNamespace(wellmart=db))
        s.ventana.return_value = nullcontext()
        s.embeddings.return_value = nullcontext()
        s.grafo.return_value = nullcontext(b"prueba\n")
        s.acceso.return_value = nullcontext(("usuario", "prueba"))
        s.java_env.return_value = dict(POSTGRES_COPILOT_PASSWORD="prueba")
        env = dict(OLA10_RF41_KEY="prueba", TF_VAR_setup_password="prueba", TF_VAR_app_password="a"*48,
                   OLA10_CLUSTER_ID="b"*24, OLA10_RF41_USD="1.00")
        costo = Decimal(800000+20*salida)/1000000
        linea = f"G10 READY 8031\nG10 USO {jvm} 200000 {salida} {costo:.6f}\n"
        p = SimpleNamespace(stdout=BytesIO(linea.encode()),
                            stdin=BytesIO(), returncode=codigo)
        archivo = mock_open()
        with patch.object(demo.os, "environ", env), patch.object(demo, "previo"), \
             patch.object(demo, "carpeta_corrida", return_value=Path(".")), \
             patch.object(demo, "validar_saldo", return_value=Decimal(6)), \
             patch.object(Path, "mkdir"), patch.object(Path, "open", archivo), \
             patch.object(demo.subprocess, "Popen", return_value=p), \
             patch.object(demo, "navegar", return_value=dict(ok=True, llamadas=navegador)):
            try:
                demo.ejecutar(s)
            except ValueError:
                fallo = True
            else:
                fallo = False
        reporte = json.loads("".join(c.args[0] for c in archivo().write.call_args_list))
        self.assertEqual(reporte["completa"], not fallo)
        return reporte

    def test_concilia_navegador_y_jvm_con_tope_exacto(self):
        for web, jvm in ((9, 9), (10, 10), (9, 10), (10, 9), (8, 8), (11, 11)):
            with self.subTest(web=web, jvm=jvm):
                reporte = self.corrida(web, jvm)
                self.assertEqual(reporte["completa"], web == jvm and jvm in (9, 10))
                self.assertEqual(reporte["consumo"]["costoUsd"], "1.000000")
                self.assertEqual(reporte["consumo"]["llamadas"], jvm)

    def test_exceso_conserva_medicion_aun_si_java_rechaza_el_cierre(self):
        for codigo in (0, 1):
            reporte = self.corrida(10, 10, salida=10001, codigo=codigo)
            self.assertFalse(reporte["completa"])
            self.assertEqual(reporte["consumo"], dict(llamadas=10, tokensEntrada=200000,
                                                      tokensSalida=10001, costoUsd="1.000020"))

    def test_tope_de_repeticion(self):
        for salida in (5000, 5001):
            linea = f"G10 READY 8031\nG10 USO 9 200000 {salida} 0.{800000+20*salida}\n"
            p = SimpleNamespace(stdout=BytesIO(linea.encode()), stdin=BytesIO(), returncode=0)
            reporte = {}
            with patch.object(demo.subprocess, "Popen", return_value=p), \
                 (self.assertRaises(ValueError) if salida > 5000 else nullcontext()):
                with demo.servidor(Mock(), Path("."), {"OLA10_DEMO_USD": "0.90"}, b"prueba\n", reporte):
                    pass
            self.assertEqual(reporte["consumo"]["tokensSalida"], salida)

    def test_salida_privada_se_descarta(self):
        p = SimpleNamespace(stdout=BytesIO(b"privado\nG10 READY 8031\nG10 USO 4 90000 8000 0.520000\n"))
        cola = Queue()
        demo.eventos(p, cola)
        self.assertEqual(list(cola.queue), ["G10 READY 8031", "G10 USO 4 90000 8000 0.520000", "FIN"])

    def test_intento_incompleto_restaurado(self):
        p = SimpleNamespace(stdout=BytesIO(b"G10 READY 8031\nG10 USO 1 10000 2000 0.080000\n"),
                            stdin=BytesIO(), returncode=0)
        cierre = []
        s = SimpleNamespace(java_cmd=lambda *args: [], terminar=cierre.append)
        reporte = {}
        with patch.object(demo.subprocess, "Popen", return_value=p), self.assertRaises(ValueError):
            with demo.servidor(s, Path("."), {}, b"prueba\n", reporte):
                raise ValueError("Interrupción controlada")
        self.assertEqual(cierre, [p])
        self.assertEqual(reporte["consumo"]["llamadas"], 1)
        self.assertEqual(p.stdin.getvalue(), b"prueba\nEXIT\n")
