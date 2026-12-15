"""Expedientes sintéticos. Todas las escrituras se limitan a un directorio temporal."""
import json
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest import TestCase
from unittest.mock import patch

from langgraph.evaluacion.banco.__main__ import ACTA, ARCHIVOS, procesar
from langgraph.evaluacion.banco.banco import huella
from langgraph.evaluacion.banco.cierre import consolidar, cotejar_historico
from langgraph.evaluacion.banco.conciliacion import CONCILIACION, REVISADA
from langgraph.evaluacion.banco.independiente import ACTA_AUTO, PAQUETE, RESPUESTA, contrastar, preparar
from langgraph.evaluacion.banco.revision import _comprobar, plantilla
from langgraph.evaluacion.banco.test_banco import _acta, _expediente
from langgraph.evaluacion.banco.test_independiente import _respuesta
from langgraph.evaluacion.ventana import informe


def _guardar(carpeta, nombre, objeto):
    (carpeta/nombre).write_text(json.dumps(objeto), encoding="utf8")


def _corrida(carpeta, docs, discrepancia=False):
    carpeta.mkdir(parents=True)
    for nombre, doc in zip(ARCHIVOS, docs, strict=True):
        _guardar(carpeta, nombre, doc)
    paquete = preparar(docs)
    registro = _respuesta(paquete)
    if discrepancia:
        registro["respuesta"]["evaluaciones"][0].update(veredicto="insuficiente")
    if docs[0]["resultado"] == "no aprobado":
        registro["sesion"] = "af345678-1234-1234-1234-123456789012"
    auto = contrastar(docs, paquete, registro)
    for nombre, obj in ((PAQUETE, paquete), (RESPUESTA, registro), (ACTA_AUTO, auto)):
        _guardar(carpeta, nombre, obj)
    return auto


class ConciliacionTests(TestCase):
    def setUp(self):
        raiz = Path(self.enterContext(TemporaryDirectory(dir=Path(__file__).parent))).resolve()
        self.enterContext(patch("langgraph.evaluacion.revisar.RAIZ", raiz))
        self.carpeta = raiz/"target/10g/prueba"
        self.docs = _expediente()
        self.manual = _acta(self.docs)

    def _bloquea(self, automatica):
        with self.assertRaises(ValueError):
            procesar("verificar-automatica" if automatica else "verificar", self.carpeta)
        with self.assertRaises(ValueError):
            informe(self.carpeta, automatica)
        self.assertFalse((self.carpeta/"comparacion-10g.md").exists())

    def test_discrepancia_manual_en_cualquiera_de_las_dos_actas(self):
        _corrida(self.carpeta, self.docs)
        _guardar(self.carpeta, ACTA, self.manual)
        _guardar(self.carpeta, REVISADA, self.manual)
        for nombre in (ACTA, REVISADA):
            with self.subTest(nombre=nombre):
                otra = _acta(self.docs)
                otra["revisiones"][2]["confirmado"] = False
                _guardar(self.carpeta, nombre, otra)
                self._bloquea(True)
                self._bloquea(False)
                _guardar(self.carpeta, nombre, self.manual)
        for accion in ("verificar", "verificar-automatica"):
            self.assertEqual(procesar(accion, self.carpeta)["rf41"]["revisiones"], 5)

    def test_discrepancia_automatica_incluso_sin_acta_o_con_acta_adulterada(self):
        auto = _corrida(self.carpeta, self.docs, discrepancia=True)
        _guardar(self.carpeta, REVISADA, self.manual)
        self._bloquea(False)
        (self.carpeta/ACTA_AUTO).unlink()
        self._bloquea(False)
        with self.assertRaises(ValueError):
            procesar("contrastar", self.carpeta)
        self.assertEqual(json.loads((self.carpeta/ACTA_AUTO).read_text(encoding="utf8")), auto)
        auto["revisiones"][0]["confirmado"] = True
        _guardar(self.carpeta, ACTA_AUTO, auto)
        self._bloquea(False)

    def test_conciliacion_manual_no_altera_el_conteo_automatico(self):
        auto = _corrida(self.carpeta, self.docs, discrepancia=True)
        _guardar(self.carpeta, ACTA, self.manual)
        rechazo = auto["revisiones"][0]
        resolucion = dict(huella=rechazo["huella"], confirmado=True, justificacion="Cotejo de prueba")
        _guardar(self.carpeta, CONCILIACION, dict(
            lote=huella(self.manual["huellas"]), revisor="Prueba", origen="Prueba",
            actas={ACTA: huella(self.manual), ACTA_AUTO: huella(auto)}, resoluciones=[resolucion]))
        self._bloquea(True)
        self.assertTrue(informe(self.carpeta)["conciliacionVerificada"])
        self.assertEqual(json.loads((self.carpeta/ACTA_AUTO).read_text(encoding="utf8")), auto)

    def test_contraste_guarda_el_original_antes_de_bloquear_por_el_dictamen_humano(self):
        auto = _corrida(self.carpeta, self.docs)
        (self.carpeta/ACTA_AUTO).unlink()
        self.manual["revisiones"][0]["confirmado"] = False
        _guardar(self.carpeta, ACTA, self.manual)
        with self.assertRaisesRegex(ValueError, "conciliación"):
            procesar("contrastar", self.carpeta)
        self.assertEqual(json.loads((self.carpeta/ACTA_AUTO).read_text(encoding="utf8")), auto)

    def test_solo_plantillas_vacias_de_la_corrida_son_neutras(self):
        _corrida(self.carpeta, self.docs)
        _guardar(self.carpeta, ACTA, _comprobar(*self.docs)[0])
        vacia = plantilla(*self.docs)
        _guardar(self.carpeta, REVISADA, vacia)
        self.assertFalse(procesar("verificar-automatica", self.carpeta)["certificado"])
        self._bloquea(False)
        _guardar(self.carpeta, REVISADA, dict(vacia, ejecucion="a"*32))
        self._bloquea(True)
        vacia["revisiones"][3]["confirmado"] = False
        _guardar(self.carpeta, REVISADA, vacia)
        self._bloquea(True)

    def test_conciliacion_vinculada_a_lote_actas_y_cada_discrepancia(self):
        auto = _corrida(self.carpeta, self.docs)
        filas = self.manual["revisiones"][:2]
        for f in filas:
            f["confirmado"] = False
        _guardar(self.carpeta, REVISADA, self.manual)
        antes = {p: p.read_bytes() for p in self.carpeta.iterdir()}
        actas = {ACTA_AUTO: huella(auto), REVISADA: huella(self.manual)}
        votos = [dict(huella=f["huella"], confirmado=True, justificacion="Cotejo de prueba") for f in filas]
        doc = dict(lote=huella(auto["huellas"]), revisor="Prueba", origen="Prueba",
                   actas=actas, resoluciones=votos)
        for cambio in (dict(lote="otro"), dict(actas={}), dict(revisor=" "), dict(resoluciones=votos[:1]),
                       dict(resoluciones=[votos[0]]*2), dict(resoluciones=[votos[0], dict(votos[1], confirmado=1)])):
            _guardar(self.carpeta, CONCILIACION, dict(doc, **cambio))
            self._bloquea(True)
        _guardar(self.carpeta, CONCILIACION, doc)
        self.assertTrue(informe(self.carpeta, True)["conciliacionVerificada"])
        self.assertEqual(antes, {p: p.read_bytes() for p in antes})
        self.manual["revisor"] = "Otro"
        _guardar(self.carpeta, REVISADA, self.manual)
        with self.assertRaises(ValueError):
            procesar("verificar-automatica", self.carpeta)

    def test_integridad_historica_no_concede_nueva_aceptacion(self):
        primera = self.carpeta.parent/"primera"
        docs = _expediente(("Q27",))
        docs[0]["resultado"] = "no aprobado"
        for doc in docs:
            doc["origen10G"]["ejecucion"] = "3"*32
        _corrida(primera, docs)
        _corrida(self.carpeta, self.docs)
        agregado = consolidar(primera, self.carpeta)
        with self.assertRaisesRegex(ValueError, "corte original"):
            cotejar_historico(primera, self.carpeta, agregado)
        with patch("langgraph.evaluacion.banco.cierre.CORTE_10G", huella(agregado)):
            resultado = cotejar_historico(primera, self.carpeta, agregado)
            self.assertFalse(resultado["nuevaAceptacion"])
            self.assertFalse(resultado["folioQ30Acreditado"])
            _guardar(primera, ACTA_AUTO, {})
            with self.assertRaisesRegex(ValueError, "alterada"):
                cotejar_historico(primera, self.carpeta, agregado)

    def test_cierre_contrasta_ambas_corridas_incluso_la_rechazada(self):
        primera = self.carpeta.parent/"primera"
        docs = _expediente(("Q27",))
        docs[0]["resultado"] = "no aprobado"
        for doc in docs:
            doc["origen10G"]["ejecucion"] = "2"*32
        _corrida(primera, docs)
        _corrida(self.carpeta, self.docs)
        base = _comprobar(*docs, incluir_rechazo=True)[0]
        _guardar(primera, ACTA, base)
        self.assertTrue(consolidar(primera, self.carpeta)["aceptacionTecnicaRF41"])
        for carpeta, manual in ((primera, base), (self.carpeta, self.manual)):
            manual.update(revisor="Prueba", origen="Prueba")
            for i, fila in enumerate(manual["revisiones"]):
                fila.update(confirmado=i != 0, justificacion="Prueba")
            _guardar(carpeta, REVISADA, manual)
            with self.assertRaisesRegex(ValueError, "conciliación"):
                consolidar(primera, self.carpeta)
            (carpeta/REVISADA).unlink()
