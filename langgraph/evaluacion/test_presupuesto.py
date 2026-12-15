from decimal import Decimal
from unittest import TestCase

from langgraph.evaluacion.presupuesto import calcular


class PresupuestoTest(TestCase):
    def test_importes_con_turno_previo_y_juez(self):
        informe = calcular()
        self.assertFalse(informe['autorizaGasto'])
        self.assertEqual(informe['limiteActualPorProceso'],Decimal('0.50'))
        self.assertEqual(informe['rf41']['totalLlamadas'],73)
        self.assertEqual(informe['rf41']['subtotal'],Decimal('6.724'))
        self.assertEqual(informe['inferencia']['llamadas'],81)
        self.assertEqual(informe['inferencia']['conMargen25'],Decimal('9.285'))
        self.assertEqual(informe['inferencia']['siDuplicaSalidaGeneracion'],Decimal('9.468'))
        self.assertEqual(informe['totalOrientativo'],Decimal('8.288'))

    def test_tarifa_independiente_sin_modificar_el_presupuesto_de_inferencia(self):
        alterno = calcular(48,Decimal('0.30'),0)
        self.assertEqual(alterno['totalOrientativo'],Decimal('21.828'))
        self.assertEqual(alterno['inferencia'],calcular()['inferencia'])
        self.assertEqual(alterno['referencia8H']['costoUsd'],Decimal('4.215484'))

    def test_demostracion_web_aisla_cuatro_conversaciones(self):
        ventana = calcular(tarifa_m20=Decimal("0.19"), saludos=4)
        self.assertEqual(ventana["totalOrientativo"], Decimal("8.424"))
        self.assertEqual(ventana["inferencia"]["llamadas"], 83)
        self.assertEqual(ventana["demostracion"]["subtotal"], Decimal("0.880"))
        self.assertEqual(calcular()["demostracion"]["llamadas"]["saludos"], 2)
        with self.assertRaises(ValueError):
            calcular(saludos=-1)

    def test_rechaza_ventana_o_consumo_invalidos(self):
        for horas,tarifa,tokens in [(49,'0.2',0),(0,'1',1),(1,'0',0),(1,'NaN',0),(1,'1',-1)]:
            with self.assertRaises(ValueError):
                calcular(horas,Decimal(tarifa),tokens)
