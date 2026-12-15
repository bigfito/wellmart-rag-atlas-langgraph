"""Control documental local. Nunca emite una certificación de la corrida."""

from collections import Counter
import re

from migration.verificacion_posterior import huella_muestra, verificar_rf41

from .banco import HUELLA, RECURSOS, cargar, documentales, exigir, huella, leer, por_id
from .metricas import comparar, entero, posiciones
from .motor import comprobar_motor

TIPOS = ("respaldada", "agrega_algo", "enlace_con_datos", "contradice")


def _texto(valor) -> bool:
    return isinstance(valor, str) and bool(valor.strip())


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
               and eventos[0]["resultado"]["estado"] == "NO_ENCONTRADO"
               and eventos[0]["resultado"].get("datos") is None
               and eventos[0]["resultado"].get("referencia") is None, "Q30 sin denegación comprobable.")
    frases, votos = datos["frases"], fila["veredictos"]
    exigir(isinstance(frases, list) and isinstance(votos, list) and bool(frases) != abstencion
           and all(_texto(f["texto"]) and f["texto"].strip() in fila["respuesta"] for f in frases)
           and Counter(f["texto"].strip() for f in frases) == Counter(v["frase"] for v in votos),
           "Cobertura de frases incompleta.")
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
    exigir(isinstance(muestras, list) and len(muestras) == 5, "Se requieren cinco muestras.")
    huellas = []
    for muestra in muestras:
        fila = filas[muestra["id"]]
        voto = muestra["veredicto"]
        exigir(muestra.keys() == {"id", "veredicto", "fuente"}
               and voto in fila["veredictos"] and _texto(muestra["fuente"]),
               "La muestra no está en el informe.")
        frases = entradas[muestra["id"]]["datos"]["frases"]
        fuentes = {f.get("fuente") or f.get("referenciaDato") or "No indicada"
                   for f in frases if f["texto"].strip() == voto["frase"]}
        if any("contenidoMemoria" in f and f["texto"].strip() == voto["frase"] for f in frases):
            fuentes.update(c for c in fila["citas"] if c.startswith("memoria:"))
        exigir(muestra["fuente"] in fuentes, "Fuente incompatible con la muestra.")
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
    modelo = leer(RECURSOS/"configuracion.json")["modelo"]
    acta.update(version="RF-41/0.61", modalidad="manual", modeloGenerador=modelo, modeloJuez=modelo,
                huellaEjecucion=huella(real["origen10G"]),
                muestras=[dict(id=m["id"], evidencia=huella(m["fuente"]), huella=r["huella"])
                          for m, r in zip(real["muestrasJuez"], acta["revisiones"], strict=True)])
    return acta


def verificar(real: dict, juez: dict, recuperacion: dict, metricas: dict, acta: dict) -> dict:
    """Exige además el control de aceptación compartido y la revisión independiente."""
    # Preservar las plantillas manuales anteriores a v0.61, sin admitir una modalidad distinta.
    antigua = {"ejecucion", "origen", "revisor", "huellas", "revisiones"}
    if set(acta) != antigua:
        formato = plantilla(real, juez, recuperacion, metricas)
        exigir(set(acta) == set(formato) and all(acta[k] == formato[k] for k in set(formato) - antigua),
               "Atribución o muestras de la revisión manual incompatibles.")
    exigir(acta.get("modalidad", "manual") == "manual"
           and all(f.keys() == {"huella", "confirmado", "justificacion"} for f in acta["revisiones"]),
           "La revisión automática exige cotejar también el paquete y los dictámenes originales.")
    esperada, comparacion = _comprobar(real, juez, recuperacion, metricas)
    exigir(acta["ejecucion"] == esperada["ejecucion"] and acta["huellas"] == esperada["huellas"]
           and all(_texto(acta[k]) for k in ("ejecucion", "origen", "revisor")),
           "Acta sin atribución o de otros archivos.")
    control = verificar_rf41(real, juez, acta["revisiones"])
    return {"estado": "coherencia_documental", "certificado": False, "rf41": control,
            "comparacion": comparacion}
