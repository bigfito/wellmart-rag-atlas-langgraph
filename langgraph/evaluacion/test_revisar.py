"""Pruebas sin servicios. Solo crean expedientes sintéticos en directorios temporales."""

import base64
import hashlib
import json
import re
import shutil
import subprocess
import unittest
from contextlib import redirect_stderr, redirect_stdout
from html import unescape
from io import StringIO
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

from langgraph.evaluacion import revisar
from langgraph.evaluacion.banco.__main__ import ACTA, ARCHIVOS
from langgraph.evaluacion.banco.banco import cargar
from langgraph.evaluacion.banco.revision import plantilla
from langgraph.evaluacion.banco.test_banco import _expediente


class RevisarTests(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.raiz = Path(tmp.name).resolve()
        self.enterContext(patch.object(revisar, "RAIZ", self.raiz))
        self.carpeta = self.raiz / "target/10g/PRIVADO/target/evaluacion"
        self.carpeta.mkdir(parents=True)
        self.docs = _expediente()
        self.pagina = self.carpeta / revisar.PAGINA

    def guardar(self, con_acta=True):
        for nombre, datos in zip(ARCHIVOS, self.docs, strict=True):
            (self.carpeta / nombre).write_text(json.dumps(datos), encoding="utf-8")
        if con_acta:
            (self.carpeta / ACTA).write_text(json.dumps(plantilla(*self.docs)), encoding="utf-8")

    def ejecutar(self, codigo=0, ruta=None):
        captura = StringIO()
        with redirect_stdout(captura), redirect_stderr(captura):
            resultado = revisar.main(["--directorio", str(ruta or self.carpeta)])
        self.assertEqual(resultado, codigo)
        for secreto in ("PRIVADO", self.raiz.name, "Q01", "Texto de prueba", "1"*32):
            self.assertNotIn(secreto, captura.getvalue())

    def test_solo_cinco_muestras_y_originales_intactos(self):
        self.guardar()
        antes = {p: p.read_bytes() for p in self.carpeta.iterdir()}
        self.ejecutar()
        html = self.pagina.read_text(encoding="utf-8")
        self.assertEqual(html.count("<section>"), 5)
        self.assertEqual(html.count('type="radio"'), 10)
        self.assertEqual(html.count("<textarea"), 5)
        self.assertNotIn("checked", html)
        self.assertNotIn("Texto de prueba Q06", html)
        self.assertIn("POL-DEVO-001#2", html)
        self.assertIn(cargar()["Q01"]["texto"], html)
        self.assertEqual(_plantilla_html(html), plantilla(*self.docs))
        self.ejecutar(2)
        self.assertEqual(set(self.carpeta.iterdir()), set(antes) | {self.pagina})
        self.assertEqual(antes, {p: p.read_bytes() for p in antes})
        self.assertEqual(html, self.pagina.read_text(encoding="utf-8"))

    def test_inyeccion_y_datos_ajenos_no_se_ejecutan_ni_se_exportan(self):
        real, juez, *_ = self.docs
        datos = juez["entradas"][0]["datos"]
        ataque = '</script><img src=x onerror="alert(1)"> &'
        datos["fuentesCitadas"][0].update(fragmento=ataque + " nombre: PRIVADO", autor="PRIVADO")
        datos["frases"][0]["citaTextual"] = ataque + " Sol Ejemplo, cliente 987654"
        real["preguntas"][0]["veredictos"][0]["motivo"] = ataque + " persona@example.org +52 555 555 5555"
        real["muestrasJuez"][0]["veredicto"]["motivo"] = real["preguntas"][0]["veredictos"][0]["motivo"]
        self.guardar(False)
        self.ejecutar()
        self.assertFalse((self.carpeta / ACTA).exists())
        html = self.pagina.read_text(encoding="utf-8")
        self.assertIn("&lt;/script&gt;&lt;img", html)
        self.assertIn("default-src 'none'", html)
        self.assertIn("connect-src 'none'", html)
        self.assertEqual(html.count("</script>"), 1)
        script = re.search(r"<script>(.*?)</script>", html, re.S)[1]
        firma = base64.b64encode(hashlib.sha256(script.encode()).digest()).decode()
        self.assertIn("script-src 'sha256-" + firma + "'", html)
        for dato in ("PRIVADO", "@example", "555 555", "Sol Ejemplo", "987654",
                     "<img", "innerHTML", "fetch(", "localStorage"):
            self.assertNotIn(dato, html)

    def test_respaldo_especifico_sin_exponer_eventos_ni_identidad(self):
        real, juez, *_ = self.docs
        muestras = []
        for indice in (10, 20, 19, 2, 3):
            fila = real["preguntas"][indice-1]
            datos = juez["entradas"][indice-1]["datos"]
            frase = datos["frases"][0]
            fuente = fila["citas"][0]
            if indice == 10:
                evento = datos["eventosHerramientas"][0]
                evento["argumentos"] = "PRIVADO"
                evento["resultado"]["datos"] = dict(estado="recibido", clienteId=956876,
                                                    nombre="PRIVADO", correo="PRIVADO")
            elif indice == 20:
                frase["contenidoMemoria"] = cargar()["Q20"]["memorias"][0]["contenido"]
            elif indice in (19, 2):
                frase.clear()
                frase.update(texto=fila["respuesta"], tipo="CONVERSACION" if indice == 19 else "ENLACE")
                fuente = "No indicada"
            muestras.append(dict(id=fila["id"], veredicto=fila["veredictos"][0], fuente=fuente))
        real["muestrasJuez"] = muestras
        self.guardar()
        self.ejecutar()
        html = self.pagina.read_text(encoding="utf-8")
        for contenido in ("Estado · recibido", "tienda física", "Centro Envíos", "Enlace sin cita"):
            self.assertIn(contenido, html)
        for oculto in ("PRIVADO", "956876", "eval-preferencia", "eventosHerramientas", "Texto de prueba Q01"):
            self.assertNotIn(oculto, html)
        self.assertEqual(_plantilla_html(html), plantilla(*self.docs))

    def test_acta_ajena_o_con_dictamenes_se_conserva(self):
        self.guardar()
        for cambio in ("ejecucion", "huella", "dictamen"):
            acta = plantilla(*self.docs)
            if cambio == "ejecucion":
                acta["ejecucion"] = "2"*32
            elif cambio == "huella":
                acta["revisiones"][0]["huella"] = "0"*64
            else:
                acta["revisiones"][0]["confirmado"] = False
            archivo = self.carpeta / ACTA
            archivo.write_text(json.dumps(acta), encoding="utf-8")
            self.ejecutar(1)
            self.assertEqual(json.loads(archivo.read_text(encoding="utf-8")), acta)
            self.assertFalse(self.pagina.exists())

    def test_rechaza_origen_mezclado_archivo_roto_y_directorios_ajenos(self):
        self.docs[2]["origen10G"]["ejecucion"] = "a"*32
        self.guardar(False)
        self.ejecutar(1)
        (self.carpeta / ARCHIVOS[0]).write_text("PRIVADO", encoding="utf-8")
        self.ejecutar(1)
        for ruta in (self.raiz, self.raiz / "target/10g", self.carpeta / "../evaluacion"):
            with patch.object(revisar, "_leer", side_effect=AssertionError):
                self.ejecutar(1, ruta)
        self.assertFalse(self.pagina.exists())

    def test_rechaza_archivo_enlazado(self):
        self.guardar()
        archivo = self.carpeta / ARCHIVOS[0]
        (self.raiz / "copia").hardlink_to(archivo)
        self.ejecutar(1)
        self.assertFalse(self.pagina.exists())

    @unittest.skipUnless(shutil.which("node"), "Se necesita Node local para probar la descarga")
    def test_descarga_exige_todas_las_decisiones_y_conserva_la_discrepancia(self):
        self.guardar()
        self.ejecutar()
        html = self.pagina.read_text(encoding="utf-8")
        # Ejecutar el script generado con dobles del DOM. Ni navegador ni conexiones.
        programa = """
const assert = require('node:assert/strict');
const valores = new Map(), eventos = {}, control = {};
const form = {dataset:{acta:process.argv[2]},addEventListener:(k,f)=>eventos[k]=f};
let descarga;
const document = {querySelector:k=>k==='form'?form:control,
                  createElement:()=>({click(){descarga=this;}})};
const FormData = class {get(k){return valores.get(k);}};
const URL = {createObjectURL:b=>b, revokeObjectURL:()=>{}};
const setTimeout = f=>f();
""" + re.search(r"<script>(.*?)</script>", html, re.S)[1] + """
const enviar = ()=>eventos.submit({preventDefault(){}});
assert.equal(control.disabled,true);
for(let n=1;n<=5;n++){
  valores.set('j'+n,'Razón sintética '+n);
  if(n<5) valores.set('v'+n,'si');
}
enviar(); assert.equal(descarga,undefined);
valores.set('revisor','Prueba'); valores.set('origen','Temporal');
enviar(); assert.equal(descarga,undefined);
valores.set('v5','no'); valores.set('j5','  ');
enviar(); assert.equal(descarga,undefined);
valores.set('j5','Discrepancia sintética');
eventos.input(); assert.equal(control.disabled,false);
enviar(); assert.equal(descarga.download,'acta-10g-revisada.json');
descarga.href.text().then(texto=>process.stdout.write(texto));
"""
        resultado = subprocess.run(["node", "-", json.dumps(_plantilla_html(html))], cwd=self.raiz,
                                   input=programa, capture_output=True, encoding="utf-8", timeout=10)
        self.assertEqual(resultado.returncode, 0, resultado.stderr)
        copia = json.loads(resultado.stdout)
        base = plantilla(*self.docs)
        self.assertEqual(copia["revisor"], "Prueba")
        self.assertEqual(copia["origen"], "Temporal")
        self.assertEqual(copia["ejecucion"], base["ejecucion"])
        self.assertEqual(copia["huellas"], base["huellas"])
        self.assertEqual([r["huella"] for r in copia["revisiones"]], [r["huella"] for r in base["revisiones"]])
        self.assertIs(copia["revisiones"][-1]["confirmado"], False)
        self.assertEqual(copia["revisiones"][-1]["justificacion"], "Discrepancia sintética")
        self.assertIs(copia["revisiones"][0]["confirmado"], True)


def _plantilla_html(html):
    return json.loads(unescape(re.search(r'data-acta="([^"]+)"', html)[1]))


if __name__ == "__main__":
    unittest.main()
