"""Controles previos a una única repetición en el clúster de ensayo."""
from decimal import Decimal
from pathlib import Path
from unittest import TestCase
from unittest.mock import patch
from . import reponer as r


class ControlLote(TestCase):
    def setUp(self):
        self.sesiones = [{"_id": "eval-"+str(i).zfill(36), "metadata": {"principal_name":"eval.calidad"}}
                         for i in range(30)]
        self.sesiones.append({"_id": "demo", "metadata": {"principal_name":"prueba10f-0123456789"}})
        self.ejecuciones = [dict(session_id=s["_id"], turn_id=str(n), active=False, status="COMPLETED",
                                 engine="langgraph") for n, s in enumerate(self.sesiones + self.sesiones[:1])]
        self.eventos = [{"_id":prefijo+e["turn_id"], "session_id":e["session_id"]}
                        for e in self.ejecuciones for prefijo in ("question/", "end/")]
        self.eventos.append(dict(_id="inicio", session_id="demo", event_type="AGENT_CONNECTED"))

    def test_lote_exacto(self):
        self.assertEqual(len(r.seleccion(self.sesiones, self.ejecuciones, self.eventos)), 31)

    def test_ninguna_sesion_ajena_ni_incompleta(self):
        for elemento, cambio in ((self.sesiones[0]["metadata"], dict(principal_name="ajena")),
                                 (self.ejecuciones[0], dict(active=True)),
                                 (self.ejecuciones[1], dict(status="FAILED")),
                                 (self.eventos[1], dict(session_id="otra"))):
            with patch.dict(elemento, cambio), self.assertRaises(ValueError):
                r.seleccion(self.sesiones, self.ejecuciones, self.eventos)

    def test_reserva_incluye_ambos_intentos_y_margen_de_infraestructura(self):
        anterior = dict(completa=False, controles=dict(consumo_confirmado=True, llamadas=2),
                        consumo=dict(llamadas=2, tokensEntrada=18500, tokensSalida=1741, costoUsd="0.108820"))
        with patch.object(r, "leer", return_value=anterior), patch.object(r, "validar_saldo", return_value=Decimal(4)):
            with self.assertRaises(ValueError):
                r.saldo_anterior(Path("."))
