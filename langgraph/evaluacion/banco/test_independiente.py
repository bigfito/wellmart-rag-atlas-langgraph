"""RF-41 v0.61. Pruebas de separación con casos sintéticos y sin inferencia."""
import json
from copy import deepcopy
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest import TestCase
from unittest.mock import patch

from langgraph.evaluacion.banco.__main__ import ACTA, ARCHIVOS, procesar
from langgraph.evaluacion.banco.banco import huella
from langgraph.evaluacion.banco.independiente import (
    ACTA_AUTO, INSTRUCCIONES, JUEZ, PAQUETE, RESPUESTA, REVISOR,
    contrastar, preparar, verificar_automatica,
)
from langgraph.evaluacion.banco.revision import plantilla, verificar
from langgraph.evaluacion.banco.test_banco import _acta, _expediente


def _respuesta(paquete):
    # Doble local de pruebas. Ningún veredicto de la corrida real interviene aquí.
    return dict(modeloJuez=JUEZ, modeloRevisor=REVISOR, motor="Codex",
                sesion="12345678-1234-1234-1234-123456789012",
                contexto="aislado-sin-veredictos", recibidaUTC="2026-12-15T10:00:00+00:00",
                huellaPaquete=huella(paquete), instrucciones=INSTRUCCIONES,
                respuesta=dict(lote=paquete["lote"], evaluaciones=[
                    dict(id=c["id"], referencia=c["referencia"], veredicto="respaldada", gravedad=None,
                         justificacion="Solo para la prueba unitaria de " + c["id"])
                    for c in paquete["muestras"]]))


class IndependienteTests(TestCase):
    def setUp(self):
        self.docs = _expediente()
        self.paquete = preparar(self.docs)
        self.registro = _respuesta(self.paquete)

    def test_ciego_sin_juicios_ni_identificadores_de_sesion(self):
        datos = json.dumps(self.paquete)
        self.assertEqual(len(self.paquete["muestras"]), 5)
        for clave in ("motivo", "gravedad", "veredicto", "acierto", "ejecucion", "clienteId", "revisor"):
            self.assertNotIn('"'+clave+'"', datos)
        self.assertNotIn("1"*32, datos)

    def test_cinco_huellas_de_cuatro_preguntas_no_son_una_seleccion(self):
        real, juez = self.docs[:2]
        fila, entrada = real["preguntas"][0], juez["entradas"][0]
        voto = dict(fila["veredictos"][0], frase="Otra frase.")
        fila["veredictos"].append(voto)
        entrada["datos"]["frases"].append(dict(entrada["datos"]["frases"][0], texto=voto["frase"]))
        fila["respuesta"] += " " + voto["frase"]
        entrada["datos"]["respuesta"] = entrada["respuesta"] = fila["respuesta"]
        real["frases"].update(juzgadas=27, respaldada=27)
        real["muestrasJuez"][-1] = dict(real["muestrasJuez"][0], veredicto=voto)
        self.assertEqual(len({huella(m) for m in real["muestrasJuez"]}), 5)
        for accion in (lambda: plantilla(*self.docs), lambda: preparar(self.docs)):
            with self.assertRaisesRegex(ValueError, "cinco preguntas distintas"):
                accion()

    def test_q13_proyecta_solo_el_precio_del_producto_consultado(self):
        real, juez = self.docs[:2]
        fila = real["preguntas"][12]
        fuente = fila["citas"][0]
        real["muestrasJuez"][0] = dict(id="Q13", veredicto=fila["veredictos"][0], fuente=fuente)
        resultado = juez["entradas"][12]["datos"]["eventosHerramientas"][0]["resultado"]
        campos = dict(sku=fuente.split(":")[1], moneda="MXN", precioLista=312.75)
        producto = dict(campos, precio=999, clienteId="privado", pagos=["privado"])
        resultado["datos"] = producto
        caso = preparar(self.docs)["muestras"][0]
        self.assertEqual(caso["evidencia"]["resultados"], [dict(consulta="precio_producto", campos=campos)])
        self.assertEqual(caso["evidencia"]["resultados"][0]["campos"]["precioLista"],
                         resultado["datos"]["precioLista"])
        for cambio in (dict(precioLista=None), dict(precioLista=True), dict(precioLista=""),
                       dict(precioLista=-1), dict(sku="otro"), dict(moneda=" ")):
            resultado["datos"] = dict(producto, **cambio)
            with self.subTest(cambio=cambio), self.assertRaisesRegex(ValueError, "precio insuficiente"):
                preparar(self.docs)
        resultado["datos"] = producto
        producto.pop("precioLista")
        with self.assertRaisesRegex(ValueError, "precio insuficiente"):
            preparar(self.docs)
        with self.assertRaisesRegex(ValueError, "precio insuficiente"):
            plantilla(*self.docs)

    def test_perfiles_y_procedencia(self):
        for cambio in (dict(modeloRevisor=JUEZ), dict(modeloJuez=REVISOR), dict(modeloRevisor="desconocido"),
                       dict(contexto="compartido"), dict(sesion=""), dict(instrucciones="confirmar"),
                       dict(huellaPaquete="otro"), dict(recibidaUTC="2026-12-15")):
            with self.subTest(cambio=cambio), self.assertRaises(ValueError):
                contrastar(self.docs, self.paquete, dict(self.registro, **cambio))

    def test_no_intercambiar_corridas_ni_muestras(self):
        for doc in self.docs:
            doc["origen10G"]["ejecucion"] = "b"*32
        otro = preparar(self.docs)
        self.assertNotEqual(otro["lote"], self.paquete["lote"])
        with self.assertRaises(ValueError):
            contrastar(self.docs, otro, self.registro)
        for cambiar in (lambda p: p["muestras"].pop(),
                        lambda p: p["muestras"][0].update(frase="otra"),
                        lambda p: p["muestras"][0].update(evidencia={})):
            copia = deepcopy(otro)
            cambiar(copia)
            with self.assertRaises(ValueError):
                contrastar(self.docs, copia, _respuesta(copia))

    def test_faltantes_repetidas_o_con_confirmacion_prefijada(self):
        for cambiar in (lambda v: v.pop(), lambda v: v.__setitem__(1, v[0]),
                        lambda v: v[0].update(confirmado=True), lambda v: v[0].update(referencia="otra"),
                        lambda v: v[0].update(justificacion=" "), lambda v: v[0].update(justificacion="Prueba"),
                        lambda v: v[0].update(justificacion=v[1]["justificacion"])):
            registro = deepcopy(self.registro)
            cambiar(registro["respuesta"]["evaluaciones"])
            with self.assertRaises(ValueError):
                contrastar(self.docs, self.paquete, registro)

    def test_discrepancia_insuficiencia_y_manipulacion(self):
        for decision, gravedad in (("contradice", "grave"), ("agrega_algo", "leve"), ("insuficiente", None)):
            self.registro["respuesta"]["evaluaciones"][2].update(veredicto=decision, gravedad=gravedad)
            acta = contrastar(self.docs, self.paquete, self.registro)
            self.assertFalse(acta["revisiones"][2]["confirmado"])
            with self.assertRaises(ValueError):
                verificar_automatica(self.docs, self.paquete, self.registro, acta)
            acta["revisiones"][2]["confirmado"] = True
            with self.assertRaises(ValueError):
                verificar_automatica(self.docs, self.paquete, self.registro, acta)

    def test_gravedad_de_respaldada_solo_informativa_como_en_java(self):
        real = self.docs[0]
        real["muestrasJuez"][0]["veredicto"]["gravedad"] = "leve"
        real["preguntas"][0]["veredictos"][0]["gravedad"] = "leve"
        paquete = preparar(self.docs)
        reg = _respuesta(paquete)
        acta = contrastar(self.docs, paquete, reg)
        fila = acta["revisiones"][0]
        self.assertEqual(fila["gravedadJuez"], "leve")
        self.assertIsNone(fila["gravedadEfectivaJuez"])
        self.assertTrue(fila["confirmado"])
        self.assertEqual(verificar_automatica(self.docs, paquete, reg, acta)["rf41"]["revisiones"], 5)

    def test_no_elevar_un_banco_fallido_a_aprobado(self):
        for fallos in (("Q27",), ("Q06", "Q07", "Q08", "Q09")):
            docs = _expediente(fallos)
            docs[0]["resultado"] = "no aprobado"
            paquete = preparar(docs)
            reg = _respuesta(paquete)
            acta = contrastar(docs, paquete, reg)
            self.assertTrue(all(r["confirmado"] for r in acta["revisiones"]))
            with self.assertRaises(ValueError):
                verificar_automatica(docs, paquete, reg, acta)
            docs[0]["resultado"] = "aprobado"
            with self.assertRaises(ValueError):
                preparar(docs)

    def test_manual_sigue_siendo_posible_sin_reciclar_acta_automatica(self):
        self.assertEqual(verificar(*self.docs, _acta(self.docs))["rf41"]["revisiones"], 5)
        auto = contrastar(self.docs, self.paquete, self.registro)
        with self.assertRaises(ValueError):
            verificar(*self.docs, auto)

    def test_integracion_archivos_no_sobrescribe_y_solo_expone_agregados(self):
        with TemporaryDirectory() as raiz, patch("langgraph.evaluacion.revisar.RAIZ", Path(raiz)):
            carpeta = Path(raiz)/"target/10g/test"
            carpeta.mkdir(parents=True)
            for n, doc in zip(ARCHIVOS, self.docs):
                (carpeta/n).write_text(json.dumps(doc), encoding="utf8")
            procesar("plantilla", carpeta)
            original = (carpeta/ACTA).read_bytes()
            procesar("preparar-automatica", carpeta)
            self.assertTrue((carpeta/PAQUETE).exists())
            (carpeta/RESPUESTA).write_text(json.dumps(self.registro), encoding="utf8")
            procesar("contrastar", carpeta)
            with self.assertRaises(FileExistsError):
                procesar("contrastar", carpeta)
            self.assertTrue((carpeta/ACTA_AUTO).exists())
            salida = procesar("verificar-automatica", carpeta)
            self.assertEqual(salida["rf41"]["revisiones"], 5)
            self.assertFalse(salida["certificado"])
            self.assertEqual((carpeta/ACTA).read_bytes(), original)
            for privado in ("justificacion", "sesion", "Q01", "Texto de prueba", "fragmento"):
                self.assertNotIn(privado, json.dumps(salida))
