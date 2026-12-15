"""Paridad del visor local con el grafo, el ejemplo v2 y el modelo de Atlas."""

from collections import Counter
import json
from pathlib import Path
import re
import unittest
from xml.etree import ElementTree as ET


ROOT = Path(__file__).resolve().parents[2]
DOCS = ROOT / "docs"
SERVICE = ROOT / "langgraph/servicio"
JAVA = ROOT / "src/main/java/cloud/bigfito/rag"


def read(path):
    return path.read_text(encoding="utf-8")


def on_border(rect, point):
    x, y, w, h = (int(rect.get(k)) for k in ("x", "y", "width", "height"))
    a, b = point
    return (a in (x, x + w) and y <= b <= y + h or
            b in (y, y + h) and x <= a <= x + w)


class ParidadOla10(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        page = read(DOCS / "wellmart-roc-architecture.html")
        fragment = page[page.index('<main id="ola10">'):page.index('</main>') + 7]
        cls.main = ET.fromstring(fragment.replace("&nbsp;", " "))
        cls.graph = cls.main.find("section[@data-view='grafo']")
        export = read(SERVICE / "graph.mmd")
        cls.nodes = re.findall(r"^\s*(\w+)\(", export, re.M)
        cls.edges = re.findall(r"^\s*(\w+) (?:-->|-\.->) (\w+);", export, re.M)

    def test_topologia_y_flechas(self):
        nodes = self.graph.findall(".//g[@data-node]")
        paths = self.graph.findall(".//path[@data-edge]")
        self.assertCountEqual((n.get("data-node") for n in nodes), self.nodes)
        self.assertEqual(Counter(tuple(p.get("data-edge").split()) for p in paths),
                         Counter(self.edges))
        boxes = {n.findtext("text"): n.find("rect") for n in nodes}
        for node in nodes:
            self.assertEqual(node.get("data-node"), node.findtext("text"))
        for path in paths:
            # El SVG usa trazos ortogonales absolutos. Comprobar también los extremos
            # evita aceptar una flecha mal dibujada aunque su etiqueta sea correcta.
            source, target = path.get("data-edge").split()
            d = path.get("d")
            self.assertRegex(d, r"^M\d+ \d+(?:[HV]\d+)+$")
            point = list(map(int, re.findall(r"\d+", d)[:2]))
            self.assertTrue(on_border(boxes[source], point), source)
            for axis, value in re.findall(r"([HV])(\d+)", d):
                point["HV".index(axis)] = int(value)
            self.assertTrue(on_border(boxes[target], point), target)

    def test_recorridos_y_pedido(self):
        routes = {b.text: b.get("data-route").split()
                  for b in self.graph.findall(".//button[@data-route]") if b.get("data-route")}
        for name, route in routes.items():
            self.assertEqual((route[0], route[-1]), ("__start__", "__end__"), name)
            for edge in zip(route, route[1:]):
                self.assertIn(edge, self.edges, name)
        messages = json.loads(read(SERVICE / "pedido.json"))
        steps = [m["op"] for m in messages if m["type"] == "STEP"]
        self.assertEqual(routes["Pedido"], ["__start__", *steps, "FINISH", "__end__"])

    def test_operaciones_java(self):
        steps = set(self.nodes) - {"__start__", "__end__", "FINISH"}
        for file in ["service/copiloto/CopilotoService.java", "service/orquestacion/canal/Aristas.java"]:
            cases = re.findall(r'case ((?:"\w+"(?:,\s*)?)+)\s*->', read(JAVA / file))
            handled = set(re.findall(r'"(\w+)"', " ".join(cases)))
            self.assertFalse(steps - handled, (file, steps - handled))
        channel = read(JAVA / "service/orquestacion/canal/CanalGrafo.java")
        self.assertIn('"FINISH".equals(p.op())', channel)

    def test_secuencia(self):
        view = self.main.find("section[@data-view='secuencia']")
        labels = [t.text for t in view.findall(".//svg/text")]
        operations = [label.split()[0] for label in labels if " · " in label]
        self.assertEqual(operations, ["POST", "START", "STEP", "RESULT", "FINISH", "ACK"])
        self.assertLess(labels.index("Confirmar evento y estado en una transacción"),
                        labels.index("Releer la ejecución y verificar el historial"))
        self.assertLess(labels.index("Releer la ejecución y verificar el historial"),
                        labels.index("ACK · si el canal sigue abierto"))

    def test_persistencia(self):
        schema = json.loads(read(ROOT / "data-models/mongodb-model/11-ejecuciones-atlas.json"))
        fields = schema["options"]["validator"]["$and"][0]["$jsonSchema"]["properties"]
        text = " ".join(self.main.find("section[@data-view='persistencia']").itertext())
        for value in fields["status"]["enum"] + fields["outcome"]["enum"]:
            self.assertIn(value, text)
        indexes = {tuple(i["key"]): i for i in schema["indexes"] if i.get("unique")}
        self.assertEqual(set(indexes), {("session_id",), ("turn_id",), ("idempotency_key",)})
        self.assertEqual(indexes[("session_id",)]["partialFilterExpression"], {"active": True})
        self.assertTrue(any(i["key"] == {"expires_at": 1} and i.get("expireAfterSeconds") == 0
                            for i in schema["indexes"]))

    def test_enlaces(self):
        views = [s.get("data-view") for s in self.main.findall("section")]
        self.assertCountEqual(views, [a.get("href")[1:] for a in self.main.findall("nav/a")])
        for a in self.main.findall(".//a"):
            link = a.get("href")
            if not link.startswith(("#", "?")):
                with self.subTest(enlace=link):
                    self.assertTrue((DOCS / link).is_file(), link)

    def test_mediciones_10g(self):
        guia = read(DOCS / "arquitectura-ola10.md")
        visor = "".join(self.main.find("section[@data-view='decisiones']").itertext())
        for numero in (1, 2):
            archivo = f"medicion-{numero}.json"
            datos = json.loads(read(ROOT / "langgraph/evidencia/10g" / archivo))
            aciertos = f"{datos['aciertos']}/{datos['evaluadas']}"
            criticos = f"{datos['criticos']}/9"
            estrictos = f"{datos['frases']['aciertosEstrictos']}/{datos['evaluadas']}"
            fila = next(linea for linea in guia.splitlines() if archivo in linea)
            self.assertIn(f"{aciertos} | {criticos} | {datos['citasNoVigentes']} | {estrictos} | "
                          f"{datos['estadoAutomatico'].capitalize()}", fila)
            self.assertIn(f"{aciertos} aciertos y {criticos} críticos", visor)
            self.assertEqual(datos["muestras"], 5)
            aprobado = (datos["aciertos"] >= 27 and datos["criticos"] == 9
                        and datos["citasNoVigentes"] == 0)
            self.assertEqual(aprobado, numero == 2)
            self.assertEqual(datos["estadoAutomatico"], "aprobado" if aprobado else "no aprobado")
            self.assertIn("Segunda medición aprobada automáticamente" if aprobado else
                          "Primera medición no aprobada", visor)
            self.assertFalse(datos["certificado"])
        self.assertEqual(datos["frases"]["leves"], 2)
        self.assertIn(f"resultado estricto en {estrictos}", visor)
        self.assertIn(f"{datos['citasNoVigentes']} citas no vigentes", visor)
        for texto in (guia, visor):
            self.assertIn("no cubre gastos futuros", texto)
        self.assertIn("../langgraph/10G-VENTANA.md", guia)
        self.assertIsNotNone(self.main.find(".//a[@href='../langgraph/10G-VENTANA.md']"))

    def test_revision_independiente_rf41(self):
        guia = read(DOCS / "arquitectura-ola10.md")
        decisiones = self.main.find("section[@data-view='decisiones']")
        cierre = "../langgraph/10H-CIERRE.md"
        self.assertIn(f"]({cierre})", guia)
        self.assertIsNotNone(decisiones.find(f".//a[@href='{cierre}']"))
        for documento in (guia, " ".join(decisiones.itertext())):
            texto = " ".join(documento.split())
            for criterio in (
                "RF-41 v0.61 · Alternativa B", "Cierre técnico verificado", "5/5",
                "27/30 aciertos, 9/9 críticos (Q22–Q30) y cero citas no vigentes",
                "las mismas cinco muestras distintas de cada ejecución",
                "Humana", "Automática", "segundo modelo distinto del juez original",
                "contexto independiente por ejecución", "sin conocer el veredicto ni el motivo previos",
                "la modalidad, el modelo generador, el juez original",
                "huellas de la ejecución y del expediente", "la evidencia, el dictamen y la razón",
                "discrepancia o insuficiencia bloquea la aceptación hasta su conciliación documentada",
            ):
                self.assertIn(criterio, texto)

    def test_cierre_independiente_10h(self):
        evidencia = json.loads(read(ROOT / "langgraph/evidencia/10g/revision-independiente.json"))
        self.assertEqual(evidencia["version"], "RF-41/0.61")
        self.assertEqual(evidencia["modalidad"], "automatica")
        self.assertNotEqual(evidencia["modeloJuez"], evidencia["modeloRevisor"])
        self.assertEqual(evidencia["contextosIndependientes"], 2)
        mediciones = evidencia["mediciones"]
        self.assertEqual([(m["resultadoBanco"], m["aciertos"], m["coincidencias"], m["muestras"])
                          for m in mediciones], [("no aprobado", 29, 5, 5), ("aprobado", 30, 5, 5)])
        for campo in ("huellaExpediente", "huellaPaquete", "huellaRespuesta", "huellaActa"):
            self.assertNotEqual(mediciones[0][campo], mediciones[1][campo])
        self.assertTrue(evidencia["aceptacionTecnicaRF41"])
        self.assertFalse(evidencia["certificacionExterna"])

    def test_demostraciones_10g(self):
        web = json.loads(read(ROOT / "langgraph/evidencia/10g/demostraciones.json"))
        self.assertFalse(web["primera"]["completa"])
        self.assertTrue(web["segunda"]["completa"])
        controles = web["segunda"]["controles"]
        for clave in ("cita", "abstencion", "preferencia_aprobada", "memoria_recuperada",
                      "pedido_propio", "denegacion", "reenvio"):
            self.assertTrue(controles[clave], clave)
        self.assertEqual((controles["rondas_pedido"], controles["rondas_denegacion"]), (2, 1))
        cotejo = web["cotejo"]
        self.assertFalse(cotejo["diferencias"])
        self.assertEqual(cotejo["estados"]["COMPLETED"], cotejo["ejecuciones"])
        for texto in (read(DOCS / "arquitectura-ola10.md"), "".join(self.main.itertext())):
            self.assertIn(f"etapa {web['primera']['etapa']}", texto)
            self.assertIn(f"{cotejo['pares']}/{cotejo['ejecuciones']} cierres sin diferencias", texto)


if __name__ == "__main__":
    unittest.main()
