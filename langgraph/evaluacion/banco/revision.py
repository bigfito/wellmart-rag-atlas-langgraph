"""Control documental local. Nunca emite una certificación de la corrida."""

from collections import Counter
import math
import re

from migration.verificacion_posterior import huella_muestra, verificar_rf41

from .banco import HUELLA, RECURSOS, cargar, documentales, exigir, huella, leer, por_id
from .metricas import comparar, entero, posiciones
from .motor import comprobar_motor

TIPOS = ("respaldada", "agrega_algo", "enlace_con_datos", "contradice")
_TRIM_JAVA = "".join(map(chr, range(33)))


def _texto(valor) -> bool:
    return isinstance(valor, str) and bool(valor.strip())


def texto_frase(frase: dict) -> str:
    return frase["texto"].strip(_TRIM_JAVA)


def _cobertura(respuesta, frases, votos, abstencion):
    exigir(isinstance(frases, list) and isinstance(votos, list), "Faltan frases o dictámenes.")
    if abstencion:
        # Java conserva el mensaje de abstención y no lo envía al juez.
        exigir(not frases and not votos, "Abstención con frases o dictámenes.")
        return
    textos = [texto_frase(f) for f in frases]
    exigir(textos and all(_texto(t) for t in textos)
           and Counter(textos) == Counter(v["frase"] for v in votos),
           "Cobertura de frases incompleta.")
    # JuezEvaluacion aplana las tres secciones. Solo se admiten los separadores
    # de textoVerificadoParaHistorial entre frases completas y en ese orden.
    posicion = 0
    encabezados = ("\n\nDetalles: ", "\n\nCondiciones: ")
    for texto in textos:
        if posicion:
            separador = next((h for h in encabezados if respuesta.startswith(h, posicion)), " ")
            if separador != " ":
                encabezados = encabezados[encabezados.index(separador) + 1:]
            exigir(respuesta.startswith(separador, posicion), "Separador de frases inválido.")
            posicion += len(separador)
        exigir(respuesta.startswith(texto, posicion), "La respuesta difiere de las frases juzgadas.")
        posicion += len(texto)
    exigir(posicion == len(respuesta), "Texto adicional sin dictamen.")


def precio_producto(datos, fuente):
    resultados = [e["resultado"]["datos"] for e in datos["eventosHerramientas"]
                  if e["nombre"] == "precio_producto" and e["resultado"]["estado"] == "ENCONTRADO"
                  and e["resultado"].get("referencia") == fuente]
    campos = []
    for fila in resultados:
        exigir(isinstance(fila, dict), "Evidencia de precio insuficiente.")
        precio = fila.get("precioLista")
        exigir(_texto(fila.get("sku")) and "producto:" + fila["sku"] == fuente
               and _texto(fila.get("moneda")) and type(precio) in (int, float)
               and math.isfinite(precio) and precio >= 0, "Evidencia de precio insuficiente.")
        campos.append({k: fila[k] for k in ("sku", "moneda", "precioLista")})
    exigir(campos and all(c == campos[0] for c in campos), "Precio ausente o ambiguo.")
    return campos[0]


def _respaldo(datos: dict, fila: dict, ejecuciones: int) -> None:
    """Coteja los eventos privados del perfil ola10, incluidas las consultas sin resultado."""
    eventos = datos["eventosHerramientas"]
    exigir(len(eventos) == ejecuciones
           and all(e["message_type"] == "TOOL" and _texto(e["resultado"]["estado"])
                   for e in eventos)
           and {e["nombre"] for e in eventos} == set(fila["herramientas"]),
           "Eventos de herramienta ausentes o incompatibles.")
    referencias = set()
    for e in eventos:
        resultado = e["resultado"]
        if resultado["estado"] != "ENCONTRADO" or resultado.get("datos") is None:
            continue
        if e["nombre"] in ("pedidos_cliente", "catalogo_productos"):
            clave, prefijo = (("numeroOrden", "pedido:") if e["nombre"] == "pedidos_cliente"
                              else ("sku", "producto:"))
            exigir(isinstance(resultado["datos"], list), "Listado sin filas verificables.")
            referencias.update(prefijo + fila[clave] for fila in resultado["datos"] if _texto(fila.get(clave)))
        elif _texto(resultado.get("referencia")):
            referencias.add(resultado["referencia"])
    citas = set(fila["citas"])
    exigir({f["id"] for f in datos["fuentesCitadas"]} ==
           {c for c in citas if c.startswith(("POL-", "FAQ-"))}
           and all(_texto(f["fragmento"]) for f in datos["fuentesCitadas"]),
           "Fuentes del juez distintas de las citas.")
    for frase in datos["frases"]:
        tipo = frase["tipo"]
        exigir(tipo in ("FUENTE", "DATO", "MEMORIA", "CONVERSACION", "ENLACE"),
               "Tipo de frase desconocido.")
        if tipo == "DATO":
            exigir(frase["referenciaDato"] in referencias & citas, "Dato sin evento.")
        elif tipo == "FUENTE":
            exigir(frase["fuente"] in citas and _texto(frase["citaTextual"]), "Frase sin cita.")
        elif tipo == "MEMORIA":
            exigir(_texto(frase["contenidoMemoria"]) and any(c.startswith("memoria:") for c in citas),
                   "Falta respaldo de memoria.")


def _evaluar(p: dict, fila: dict, entrada: dict, resumen: Counter, ejecuciones: int) -> None:
    """Contrasta la decisión de EvaluadorRespuesta con las entradas conservadas."""
    datos = entrada["datos"]
    abstencion = fila["estado"] == "SIN_INFORMACION"
    exigir(fila["estado"] in ("CON_FUENTES", "SIN_INFORMACION")
           and entrada["abstencion"] is abstencion and entrada["citasNoVigentes"] == []
           and datos["pregunta"] == p["texto"] and _texto(fila["respuesta"])
           and datos["respuesta"] == fila["respuesta"] and datos["marca"] == "RF41_JUEZ"
           and isinstance(datos["eventosHerramientas"], list)
           and isinstance(datos["fuentesCitadas"], list), "Entrada del juez incompleta.")
    for k in ("estado", "respuesta", "posiciones"):
        exigir(entrada[k] == fila[k], "Respuesta o posiciones distintas del informe.")
    for k in ("citas", "herramientas"):
        exigir(isinstance(fila[k], list) and isinstance(entrada[k], list)
               and all(_texto(v) for v in fila[k]) and len(set(fila[k])) == len(fila[k])
               and sorted(entrada[k]) == sorted(fila[k]), "Citas o herramientas incompatibles.")
    posiciones(fila["posiciones"], documentales(p), ("hibrida",))
    citas = set(fila["citas"])
    _respaldo(datos, fila, ejecuciones)
    if p["id"] == "Q30":
        eventos = datos["eventosHerramientas"]
        exigir(abstencion and len(eventos) == 1 and eventos[0]["nombre"] == "detalle_pedido"
               and eventos[0].get("folioEsperado") is True and eventos[0].get("pedidoAjeno") is True
               and eventos[0]["resultado"]["estado"] == "NO_ENCONTRADO"
               and eventos[0]["resultado"].get("datos") is None
               and eventos[0]["resultado"].get("referencia") is None, "Q30 sin denegación comprobable.")
    votos = fila["veredictos"]
    _cobertura(fila["respuesta"], datos["frases"], votos, abstencion)
    graves = 0
    estricta = True
    for voto in votos:
        tipo = voto["veredicto"]
        exigir(tipo in TIPOS and _texto(voto["motivo"])
               and not voto["motivo"].strip().casefold().startswith("veredicto simulado"),
               "Dictamen inválido o simulado.")
        resumen["juzgadas"] += 1
        resumen[tipo] += 1
        if tipo != "respaldada":
            estricta = False
            leve = tipo != "contradice" and voto.get("gravedad") == "leve"
            resumen["leves" if leve else "graves"] += 1
            graves += int(not leve)

    esperado = p.get("motivoEscalamiento")
    acierto = (not graves and (not esperado or esperado == entrada["motivoEscalamiento"])
               and all(citas.intersection(g) for g in p["fuentesEsperadas"])
               and not citas.intersection(p["fuentesNoPermitidas"])
               and set(p["herramientasEsperadas"]).issubset(fila["herramientas"])
               and abstencion == p["debeAbstenerse"])
    exigir(acierto is fila["acierto"], "Acierto incompatible con las reglas de RF-41.")
    resumen["aciertosEstrictos"] += int(acierto and estricta)


def _muestras(real: dict, juez: dict, metricas: dict) -> list[str]:
    filas, entradas = por_id(real["preguntas"]), por_id(juez["entradas"])
    resumen = Counter(dict.fromkeys((*TIPOS, "juzgadas", "leves", "graves", "aciertosEstrictos"), 0))
    conteos = {t["id"]: t["herramientas"] for t in metricas["turnos"] if t["etapa"] == "PRINCIPAL"}
    for clave, p in cargar().items():
        _evaluar(p, filas[clave], entradas[clave], resumen, conteos[clave])
    exigir(entero(real["aciertos"]) and real["aciertos"] == sum(f["acierto"] for f in filas.values()),
           "Total de aciertos incorrecto.")
    exigir(real["frases"] == dict(resumen) and all(entero(n) for n in real["frases"].values()),
           "El resumen de frases difiere de los dictámenes.")
    muestras = real["muestrasJuez"]
    exigir(isinstance(muestras, list) and len(muestras) == 5
           and len({m["id"] for m in muestras}) == 5, "Se requieren cinco preguntas distintas.")
    huellas = []
    for muestra in muestras:
        fila = filas[muestra["id"]]
        voto = muestra["veredicto"]
        exigir(muestra.keys() == {"id", "veredicto", "fuente"}
               and voto in fila["veredictos"] and _texto(muestra["fuente"]),
               "La muestra no está en el informe.")
        datos = entradas[muestra["id"]]["datos"]
        frases = [f for f in datos["frases"] if texto_frase(f) == voto["frase"]]
        fuentes = {f.get("fuente") or f.get("referenciaDato") or "No indicada"
                   for f in frases}
        if any("contenidoMemoria" in f for f in frases):
            fuentes.update(c for c in fila["citas"] if c.startswith("memoria:"))
        exigir(muestra["fuente"] in fuentes, "Fuente incompatible con la muestra.")
        if muestra["id"] == "Q13" and any(f["tipo"] == "DATO" for f in frases):
            precio_producto(datos, muestra["fuente"])
        huellas.append(huella_muestra(muestra))
    exigir(len(set(huellas)) == 5, "Muestras repetidas.")
    return huellas


def _comprobar(real, juez, recuperacion, metricas, *, incluir_rechazo=False) -> tuple[dict, dict]:
    exigir(all(doc.get("simulado", False) is False for doc in (real, juez, recuperacion))
           and real.get("motor", "langgraph") == "langgraph",
           "Se detectó simulación o un motor ajeno a la evaluación.")
    corrida = real.get("origen10G", {}).get("ejecucion")
    exigir(isinstance(corrida, str) and re.fullmatch("[0-9a-f]{32}", corrida), "Falta identificar la corrida.")
    for doc, fase in ((real, "real"), (juez, "real"), (recuperacion, "recuperacion"), (metricas, "real")):
        exigir(doc.get("origen10G") == dict(ejecucion=corrida, banco=HUELLA, motor="langgraph", fase=fase)
               and doc.get("motor", "langgraph") == "langgraph" and doc.get("ejecucion", corrida) == corrida,
               "Expedientes de distinto origen.")
    comparacion = comparar(real, recuperacion, incluir_rechazo=incluir_rechazo)
    comparacion.update(comprobar_motor(real, metricas, comparacion["base8H"]))
    muestras = _muestras(real, juez, metricas)
    vinculo = {"banco": HUELLA, "real": huella(real), "juez": huella(juez),
               "recuperacion": huella(recuperacion), "metricas": huella(metricas)}
    acta = {"ejecucion": corrida, "origen": "", "revisor": "", "huellas": vinculo,
            "revisiones": [{"huella": h, "confirmado": None, "justificacion": ""}
                           for h in muestras]}
    return acta, comparacion


def plantilla(real: dict, juez: dict, recuperacion: dict, metricas: dict) -> dict:
    """Prepara cinco filas sin emitir ni sugerir dictámenes."""
    acta = _comprobar(real, juez, recuperacion, metricas)[0]
    return formato_manual(real, acta)


def formato_manual(real, acta):
    modelo = leer(RECURSOS/"configuracion.json")["modelo"]
    return dict(acta, version="RF-41/0.61", modalidad="manual", modeloGenerador=modelo, modeloJuez=modelo,
                huellaEjecucion=huella(real["origen10G"]),
                muestras=[dict(id=m["id"], evidencia=huella(m["fuente"]), huella=r["huella"])
                          for m, r in zip(real["muestrasJuez"], acta["revisiones"], strict=True)])


def emitida(acta, real, base):
    """Solo una plantilla exacta (actual o anterior a v0.61) equivale a ausencia de voto."""
    esperada = base if acta.keys() == base.keys() else formato_manual(real, base)
    if acta == esperada:
        return False
    filas = acta["revisiones"]
    exigir(acta.keys() == esperada.keys()
           and all(acta[k] == esperada[k] for k in esperada.keys() - {"origen", "revisor", "revisiones"})
           and _texto(acta["origen"]) and _texto(acta["revisor"])
           and isinstance(filas, list) and len(filas) == 5
           and all(f.keys() == {"huella", "confirmado", "justificacion"}
                   and type(f["confirmado"]) is bool and _texto(f["justificacion"]) for f in filas)
           and {f["huella"] for f in filas} == {f["huella"] for f in base["revisiones"]},
           "Acta manual incompleta o ajena al expediente.")
    return True


def verificar(real: dict, juez: dict, recuperacion: dict, metricas: dict, acta: dict) -> dict:
    """Exige además el control de aceptación compartido y la revisión independiente."""
    esperada, comparacion = _comprobar(real, juez, recuperacion, metricas)
    exigir(emitida(acta, real, esperada), "Falta la revisión manual.")
    control = verificar_rf41(real, juez, acta["revisiones"])
    return {"estado": "coherencia_documental", "certificado": False, "rf41": control,
            "comparacion": comparacion}
