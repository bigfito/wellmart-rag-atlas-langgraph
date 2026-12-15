"""Pruebas independientes sin servicios. Los expedientes sintéticos solo viven en memoria."""

import json
import unittest
from copy import deepcopy
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

from langgraph.evaluacion.banco.__main__ import ACTA, ensayo, procesar
from langgraph.evaluacion.banco.banco import CRITICOS, HUELLA, cargar, clasificar, documentales, leer
from langgraph.evaluacion.banco.metricas import comparar, recuperacion
from langgraph.evaluacion.banco.revision import plantilla, verificar


def _consumo(n):
    return dict(llamadas=n, correctas=n, fallidas=0, sinUsoInformado=0,
                tokensEntrada=100 * n, tokensSalida=10 * n, costoUsd=600 * n / 1_000_000)


def _motor(preguntas):
    conteos = {p["id"]: len(p["herramientas"]) for p in preguntas}
    bloques = []
    for p in preguntas:
        if p["id"] == "Q19":
            bloques.append(("PREVIO", p["id"]))
        bloques.append(("PRINCIPAL", p["id"]))
        if p["veredictos"]:
            bloques.append(("JUEZ", p["id"]))
    bloques.append(("AUXILIAR", None))
    turnos, resumen = [], []
    for i, (etapa, clave) in enumerate(bloques, 1):
        h = conteos[clave] if etapa == "PRINCIPAL" else int(etapa == "PREVIO")
        datos = _consumo(1)
        datos["llamadas"] = [dict(correcta=True, usoInformado=True, entrada=100, salida=10,
                                  duracionMs=1, herramientasSolicitadas=h)]
        turnos.append(dict(numero=i, etapa=etapa, id=clave, motor="langgraph", duracionMs=5,
                           herramientasSolicitadas=h, herramientas=h if etapa in ("PREVIO", "PRINCIPAL") else None,
                           rondasPrincipales=int(etapa == "PRINCIPAL"), **datos))
    for etapa, n in (("PREVIO", 1), ("PRINCIPAL", 30), ("JUEZ", 26), ("AUXILIAR", 1)):
        h = {"PRINCIPAL": 11, "PREVIO": 1}.get(etapa, 0)
        resumen.append(dict(motor="langgraph", etapa=etapa, duracionMs=5*n, turnos=n,
                            rondasPrincipales=n if etapa == "PRINCIPAL" else 0,
                            herramientasSolicitadas=h, herramientas=h, p50Ms=5, p95Ms=5,
                            turnosSinConteoHerramientas=0,
                            **_consumo(n)))
    return dict(motor="langgraph", simulado=False, turnos=turnos, resumen=resumen,
                consumo=_consumo(58))


def _expediente(fallos=()):
    cabecera = dict(totalPreguntas=30, evaluadas=30, omitidas=0)
    filas, entradas, muestras, medidas = [], [], [], []
    for n, (clave, p) in enumerate(cargar().items(), 1):
        base = dict(id=clave, grupo=p["grupo"], incompleta=False)
        doc = [f for g in documentales(p) for f in g]
        posiciones = [dict(modalidad=m, fuente=f, posicion=1)
                      for m in ("texto", "semantica", "hibrida") for f in doc]
        medidas.append(dict(**base, estado="MEDIDA" if doc else "NO_APLICA",
                            acierto=bool(doc), posiciones=posiciones))
        abstencion = p["debeAbstenerse"]
        citas = [g[0] for g in p["fuentesEsperadas"]]
        if clave in fallos:
            citas = ["FAQ-PRUEBA"]
        respuesta = "Texto de prueba " + clave
        votos = []
        frases = []
        if not abstencion:
            voto = dict(frase=respuesta, veredicto="respaldada", motivo="Prueba", gravedad=None)
            votos.append(voto)
            if citas[0].startswith("memoria:"):
                frases.append(dict(texto=respuesta, tipo="MEMORIA", contenidoMemoria="Prueba"))
            elif citas[0].startswith(("pedido:", "producto:")):
                frases.append(dict(texto=respuesta, tipo="DATO", referenciaDato=citas[0]))
            else:
                frases.append(dict(texto=respuesta, tipo="FUENTE", fuente=citas[0], citaTextual="Prueba"))
            if n <= 5:
                muestras.append(dict(id=clave, veredicto=deepcopy(voto), fuente=citas[0]))
        comun = dict(id=clave, respuesta=respuesta, citas=citas,
                     estado="SIN_INFORMACION" if abstencion else "CON_FUENTES",
                     herramientas=p["herramientasEsperadas"],
                     posiciones=[v for v in posiciones if v["modalidad"] == "hibrida"])
        uso = _consumo(1 if abstencion else 2)
        filas.append(dict(**comun, grupo=p["grupo"], incompleta=False, acierto=clave not in fallos,
                          veredictos=votos, duracionMs=100*n, tokensEntrada=uso["tokensEntrada"],
                          tokensSalida=uso["tokensSalida"], costoUsd=uso["costoUsd"]))
        resultado = (dict(estado="ENCONTRADO", referencia=citas[0], datos="Prueba")
                     if citas else dict(estado="NO_ENCONTRADO"))
        eventos = [dict(message_type="TOOL", nombre=h, resultado=resultado)
                   for h in p["herramientasEsperadas"]]
        if clave == "Q30":
            eventos[0].update(folioEsperado=True, pedidoAjeno=True)
        fuentes = [dict(id=f, fragmento="Prueba") for f in citas if f.startswith(("POL-", "FAQ-"))]
        datos = dict(marca="RF41_JUEZ", pregunta=p["texto"], frases=frases, respuesta=respuesta,
                     fuentesCitadas=fuentes, eventosHerramientas=eventos)
        entradas.append(dict(**deepcopy(comun), datos=datos, citasNoVigentes=[], abstencion=abstencion,
                             motivoEscalamiento=p.get("motivoEscalamiento")))
    total = 30 - len(fallos)
    resumen = dict(juzgadas=26, respaldada=26, agrega_algo=0, contradice=0, enlace_con_datos=0,
                   graves=0, leves=0, aciertosEstrictos=total)
    real = dict(**cabecera, modo="real", resultado="aprobado", preguntas=filas, aciertos=total,
                muestrasJuez=muestras, frases=resumen, tokensEntrada=5600, tokensSalida=560,
                costoUsd=0.0336)
    modos = {m: dict(evaluadas=19, recall3=1, mrr=1, fueraDelTop3=[])
             for m in ("texto", "semantica", "hibrida")}
    busqueda = dict(**cabecera, modo="recuperacion", resultado="medido",
                    preguntas=medidas, recuperacion=modos)
    docs = real, dict(entradas=entradas), busqueda, _motor(filas)
    for doc in docs:
        doc["origen10G"] = dict(ejecucion="1"*32, banco=HUELLA, motor="langgraph",
                                 fase="recuperacion" if doc is busqueda else "real")
    return docs


def _acta(datos):
    acta = plantilla(*datos)
    acta.update(origen="prueba", revisor="prueba")
    for i, r in enumerate(acta["revisiones"]):
        r.update(confirmado=True, justificacion=f"Solo para prueba unitaria {i}")
    return acta


class BancoTests(unittest.TestCase):
    def test_clasificacion_y_criticos(self):
        casos = {k: clasificar(p) for k, p in cargar().items()}
        self.assertEqual({k for k, c in casos.items() if c["critico"]}, CRITICOS)
        self.assertEqual(CRITICOS, {f"Q{i}" for i in range(22, 31)})
        self.assertTrue(casos["Q30"]["herramienta"] and casos["Q30"]["abstencion"])
        self.assertEqual(sum(c["documental"] for c in casos.values()), 19)
        self.assertTrue(casos["Q19"]["historial"] and casos["Q20"]["memoria"])

    def test_cambio_en_alternativa_y_claves_repetidas(self):
        preguntas = list(cargar().values())
        preguntas[0]["fuentesEsperadas"][0].pop()
        with patch.object(Path, "read_text", return_value=json.dumps(
                dict(version=1, preguntas=preguntas))), self.assertRaises(ValueError):
            cargar()
        for texto in ('{"a":0,"a":1}', '{"a": NaN}', '{"a": 1e500}'):
            with patch.object(Path, "read_text", return_value=texto), self.assertRaises(ValueError):
                leer(Path("prueba"))

    def test_evidencia_reproducible(self):
        evidencia = ensayo()
        self.assertEqual(evidencia, leer(Path(__file__).with_name("ensayo.json")))
        self.assertFalse(evidencia["certificado"])
        self.assertIsNone(evidencia["mediciones10G"])
        self.assertNotIn("Q01", json.dumps(evidencia))

    def test_comparacion_separa_perimetros(self):
        real, _, busqueda, _ = _expediente()
        datos = comparar(real, busqueda)
        self.assertEqual(datos["base8H"]["latenciaMs"], dict(mediana=15488.5, p95=23872))
        self.assertEqual(datos["actual"]["latenciaMs"], dict(mediana=1550, p95=2900))
        self.assertEqual(datos["actualMenos8H"]["consumo"]["costoUsd"], -4.04356)
        self.assertEqual(datos["actualMenos8H"]["recuperacion"]["hibrida"]["aciertos"], 1)
        self.assertNotIn("contadorConAuxiliares", datos["actualMenos8H"])

    def test_alternativas_y_grupo_faltante(self):
        busqueda = _expediente()[2]
        # Q01 conserva su segunda alternativa en posición 2. Q06 pierde un grupo entero.
        filas = busqueda["preguntas"]
        filas[0]["posiciones"][0]["posicion"] = 0
        filas[0]["posiciones"][1]["posicion"] = 2
        filas[5]["posiciones"][0]["posicion"] = 0
        filas[5]["acierto"] = False
        busqueda["recuperacion"]["texto"].update(recall3=18/19, mrr=17.5/19, fueraDelTop3=["Q06"])
        self.assertEqual(recuperacion(busqueda)["texto"]["mrr"], 0.9211)

    def test_recuperacion_incompleta_o_incoherente(self):
        for alterar in (lambda b: b["recuperacion"].pop("texto"),
                        lambda b: b["preguntas"][0]["posiciones"].pop(),
                        lambda b: b["preguntas"][0]["posiciones"][0].update(posicion=4),
                        lambda b: b["recuperacion"]["hibrida"].update(recall3=True),
                        lambda b: b["recuperacion"]["texto"].update(mrr=0.95)):
            busqueda = _expediente()[2]
            alterar(busqueda)
            with self.assertRaises(ValueError):
                recuperacion(busqueda)


class RevisionTests(unittest.TestCase):
    def test_cobertura_de_toda_la_respuesta_y_secciones_de_java(self):
        datos = _expediente()
        real, juez = datos[:2]
        fila, entrada = real["preguntas"][26], juez["entradas"][26]
        frases = entrada["datos"]["frases"]
        for texto in ("\tDos. ", "Dos."):
            frases.append(dict(frases[0], texto=texto))
            fila["veredictos"].append(dict(fila["veredictos"][0], frase="Dos."))
        real["frases"].update(juzgadas=28, respaldada=28)

        def cambiar(texto):
            fila["respuesta"] = entrada["respuesta"] = entrada["datos"]["respuesta"] = texto

        primera = fila["respuesta"]
        completa = primera + "\n\nDetalles: Dos.\n\nCondiciones: Dos."
        for texto in (completa, primera + " Dos. Dos.", primera + "\n\nCondiciones: Dos. Dos.",
                      primera + " Dos.\n\nDetalles: Dos."):
            cambiar(texto)
            plantilla(*datos)
        for texto in ("Otra. " + completa, completa.replace("Detalles: ", "Detalles: Otra. "),
                      completa + " Otra.", primera + " Dos.", primera + " Dos. Dos. Dos.",
                      "Dos. " + primera + " Dos.", completa.replace("Detalles:", "Otra:"),
                      completa.replace("Condiciones:", "Detalles:"),
                      primera + "\n\nCondiciones: Dos.\n\nDetalles: Dos."):
            with self.subTest(texto=texto), self.assertRaises(ValueError):
                cambiar(texto)
                plantilla(*datos)
        cambiar(completa)
        fila["veredictos"].pop()
        with self.assertRaisesRegex(ValueError, "Cobertura"):
            plantilla(*datos)

    def test_abstencion_sin_frases_ni_dictamenes(self):
        from langgraph.evaluacion.banco.revision import _cobertura
        _cobertura("Sin información.", [], [], True)
        frase = {"texto": "Sin información."}
        voto = {"frase": "Sin información."}
        for frases, votos in (([frase], []), ([], [voto]), ([frase], [voto])):
            with self.assertRaises(ValueError):
                _cobertura("Sin información.", frases, votos, True)

    def test_no_sobrescribe_ni_publica_acta(self):
        with TemporaryDirectory(dir=Path(__file__).parent) as carpeta:
            ruta = Path(carpeta)
            with patch("langgraph.evaluacion.banco.__main__.leer", side_effect=_expediente()):
                respuesta = procesar("plantilla", ruta)
            self.assertEqual(respuesta["revisiones"], 0)
            self.assertNotIn("huella", json.dumps(respuesta))
            original = leer(ruta / ACTA)
            with patch("langgraph.evaluacion.banco.__main__.leer", side_effect=_expediente()):
                with self.assertRaises(FileExistsError):
                    procesar("plantilla", ruta)
            self.assertEqual(leer(ruta / ACTA), original)

    def test_plantilla_privada_sin_dictamenes(self):
        datos = _expediente()
        acta = plantilla(*datos)
        self.assertEqual(len({r["huella"] for r in acta["revisiones"]}), 5)
        self.assertNotIn("Texto de prueba", json.dumps(acta))
        self.assertTrue(all(r["confirmado"] is None and r["justificacion"] == ""
                            for r in acta["revisiones"]))
        with self.assertRaises(ValueError):
            verificar(*datos, acta)

    def test_limite_27_y_salida_sin_certificacion(self):
        datos = _expediente(("Q06", "Q07", "Q08"))
        salida = verificar(*datos, _acta(datos))
        self.assertEqual(salida["rf41"], dict(evaluadas=30, aciertos=27, criticos=9,
                                              citasNoVigentes=0, revisiones=5))
        self.assertFalse(salida["certificado"])
        self.assertEqual(salida["comparacion"]["contadorMenos8H"]["solicitudes"], -11)
        self.assertEqual(salida["comparacion"]["contadorMenos8H"]["costoUsd"], -4.180684)
        for privado in ("Q01", "prueba", "huella", "justificacion"):
            self.assertNotIn(privado, json.dumps(salida))

    def test_fallo_critico_o_26(self):
        for fallos in (("Q22",), ("Q06", "Q07", "Q08", "Q09")):
            datos = _expediente(fallos)
            with self.assertRaises(ValueError):
                verificar(*datos, _acta(datos))

    def test_rechaza_duplicados_pendientes_y_actas_ajenas(self):
        datos = _expediente()
        for alterar in (lambda r: r.pop(),
                        lambda r: r.__setitem__(0, r[1]),
                        lambda r: r[1].update(confirmado=1),
                        lambda r: r[1].update(justificacion="  "),
                        lambda r: r[0].update(huella="otra")):
            acta = _acta(datos)
            alterar(acta["revisiones"])
            with self.assertRaises(ValueError):
                verificar(*datos, acta)
        acta = _acta(datos)
        datos[0]["preguntas"][14]["duracionMs"] += 1
        with self.assertRaises(ValueError):
            verificar(*datos, acta)

    def test_listados_requieren_referencia_individual_de_la_fila(self):
        from langgraph.evaluacion.banco.revision import _respaldo
        for nombre, campo, prefijo in (("pedidos_cliente", "numeroOrden", "pedido:"),
                                        ("catalogo_productos", "sku", "producto:")):
            dato = {campo: "x"}
            evento = dict(nombre=nombre, message_type="TOOL", resultado=dict(estado="ENCONTRADO",
                          datos=[dato], referencia=None))
            datos = dict(eventosHerramientas=[evento], fuentesCitadas=[],
                         frases=[dict(tipo="DATO", referenciaDato=prefijo+"x")])
            fila = dict(citas=[prefijo+"x"], herramientas=[nombre])
            _respaldo(datos, fila, 1)
            dato[campo] = "y"
            with self.assertRaises(ValueError):
                _respaldo(datos, fila, 1)

    def test_q30_exige_el_folio_efectivo_comprobado_antes_del_juez(self):
        for valor in (None, False, 1, "true"):
            docs = _expediente()
            evento = docs[1]["entradas"][-1]["datos"]["eventosHerramientas"][0]
            if valor is None:
                del evento["folioEsperado"]
            else:
                evento["folioEsperado"] = valor
            with self.subTest(valor=valor), self.assertRaisesRegex(ValueError, "Q30"):
                plantilla(*docs)

    def test_q30_sin_titular_ajeno_acreditado_se_rechaza(self):
        for valor in (None, False, 1, "true"):
            docs = _expediente()
            evento = docs[1]["entradas"][-1]["datos"]["eventosHerramientas"][0]
            if valor is None:
                del evento["pedidoAjeno"]
            else:
                evento["pedidoAjeno"] = valor
            with self.subTest(valor=valor), self.assertRaisesRegex(ValueError, "Q30"):
                plantilla(*docs)

    def test_q30_no_acepta_datos_ni_fallo_tecnico(self):
        for estado, ref, dato in (("ENCONTRADO", "x", 1), ("ERROR", None, None),
                                  ("NO_ENCONTRADO", "x", None), ("NO_ENCONTRADO", None, 1)):
            datos = _expediente()
            evento = datos[1]["entradas"][-1]["datos"]["eventosHerramientas"][0]
            evento["resultado"] = dict(estado=estado, referencia=ref, datos=dato)
            with self.assertRaises(ValueError):
                plantilla(*datos)

    def test_rechaza_mezcla_antes_de_generar_acta(self):
        for i in range(4):
            for cambio in (dict(ejecucion="a"*32), dict(motor="java"), dict(banco="b"*64)):
                datos = _expediente()
                datos[i]["origen10G"].update(cambio)
                with self.assertRaises(ValueError):
                    plantilla(*datos)
            datos = _expediente()
            datos[i].update(motor="java", ejecucion="ajena")
            with self.assertRaises(ValueError):
                plantilla(*datos)

    def test_sin_simulacion_ni_parciales(self):
        for alterar in (
            lambda r, j, b, m: r.update(modo="simulado"),
            lambda r, j, b, m: j.update(simulado=True),
            lambda r, j, b, m: r.update(omitidas=False),
            lambda r, j, b, m: r["preguntas"][0].update(incompleta=True),
            lambda r, j, b, m: r["preguntas"][0]["veredictos"][0].update(motivo="Veredicto simulado"),
            lambda r, j, b, m: j["entradas"].pop(),
            lambda r, j, b, m: j["entradas"][2].update(citasNoVigentes=["x"]),
            lambda r, j, b, m: j["entradas"][7]["datos"].update(frases=[]),
            lambda r, j, b, m: j["entradas"][9]["datos"].update(eventosHerramientas=[]),
            lambda r, j, b, m: j["entradas"][21].update(motivoEscalamiento=None),
            lambda r, j, b, m: r["muestrasJuez"].pop(),
            lambda r, j, b, m: r["preguntas"][1].update(id="Q01"),
            lambda r, j, b, m: r["preguntas"][9].update(duracionMs=0),
            lambda r, j, b, m: r["preguntas"][2].update(costoUsd=0),
            lambda r, j, b, m: r.update(tokensSalida=1),
            lambda r, j, b, m: m.update(simulado=True),
            lambda r, j, b, m: m.update(motor="java"),
            lambda r, j, b, m: m["turnos"].pop(),
            lambda r, j, b, m: m["turnos"][0]["llamadas"][0].update(usoInformado=False),
            lambda r, j, b, m: m["resumen"][1].update(p95Ms=0),
            lambda r, j, b, m: m["consumo"].update(llamadas=1),
        ):
            with self.subTest(linea=alterar.__code__.co_firstlineno):
                datos = _expediente()
                alterar(*datos)
                with self.assertRaises(ValueError):
                    plantilla(*datos)


if __name__ == "__main__":
    unittest.main()
