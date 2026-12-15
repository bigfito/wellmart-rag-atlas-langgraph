"""Pruebas locales de saldo, protocolo y reserva de la demostración real."""
from decimal import Decimal
from io import BytesIO
from pathlib import Path
from queue import Queue
from types import SimpleNamespace
from unittest import TestCase
from unittest.mock import patch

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
        for linea in ("G10 USO 11 90000 8000 0.520000", "G10 USO 8 90000 8000 0.000000",
                      "G10 USO 8 230000 8000 1.080000", "G10 USO 0 0 0 0", "FIN"):
            with self.assertRaises(ValueError):
                demo.resumen_uso(linea)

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
