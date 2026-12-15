"""Contrasta las dos vías de revisión sin sustituir ningún dictamen emitido."""
from ..revisar import _leer
from .__main__ import ACTA
from .banco import exigir, huella
from .independiente import ACTA_AUTO, PAQUETE, RESPUESTA, contrastar
from .revision import _comprobar, _texto, emitida

REVISADA = "acta-10g-revisada.json"
CONCILIACION = "conciliacion-10g.json"


def _opcional(ruta):
    try:
        ruta.lstat()
    except FileNotFoundError:
        return None
    return _leer(ruta)


def _resolver(documento, base, actas, pendientes):
    exigir(documento is not None, "Hay discrepancias pendientes de conciliación.")
    exigir(pendientes and documento.keys() == {"lote", "actas", "revisor", "origen", "resoluciones"}
           and documento["lote"] == huella(base["huellas"])
           and documento["actas"] == {nombre: huella(a) for nombre, a in actas.items()}
           and _texto(documento["revisor"]) and _texto(documento["origen"]),
           "Conciliación sin atribución o de otra revisión.")
    filas = documento["resoluciones"]
    exigir(isinstance(filas, list) and len(filas) == len(pendientes)
           and all(f.keys() == {"huella", "confirmado", "justificacion"}
                   and f["confirmado"] is True and _texto(f["justificacion"]) for f in filas)
           and {f["huella"] for f in filas} == pendientes,
           "La conciliación no confirma cada dictamen discrepante.")


def conciliar(carpeta, documentos, *, automatica=None):
    """En la vía automática se recibe el acta ya recalculada y cotejada con el original."""
    if automatica is None:
        base, _ = _comprobar(*documentos)
    else:
        # El contraste ya validó el expediente, incluso en un intento rechazado.
        # Recuperar la plantilla sin atribuir los votos automáticos a un humano.
        base = dict(ejecucion=automatica["ejecucion"], huellas=automatica["huellas"],
                    origen="", revisor="", revisiones=[
                        dict(huella=f["huella"], confirmado=None, justificacion="")
                        for f in automatica["revisiones"]])
    actas = {}
    for nombre in (ACTA, REVISADA):
        manual = _opcional(carpeta/nombre)
        if manual is not None and emitida(manual, documentos[0], base):
            actas[nombre] = manual
    if automatica is None:
        seleccion = next((a for a in actas.values() if all(f["confirmado"] for f in a["revisiones"])), None)
        exigir(seleccion is not None, "Se requieren cinco confirmaciones manuales.")
        registro = _opcional(carpeta/RESPUESTA)
        automatica = _opcional(carpeta/ACTA_AUTO)
        if registro is not None or automatica is not None:
            exigir(registro is not None and automatica is not None,
                   "Revisión automática incompleta. Se requiere el contraste original.")
            calculada = contrastar(documentos, _leer(carpeta/PAQUETE), registro)
            exigir(huella(automatica) == huella(calculada), "Acta automática alterada.")
    else:
        seleccion = automatica
        exigir(all(f["confirmado"] is True for f in seleccion["revisiones"]),
               "Se requieren cinco coincidencias automáticas.")
    if automatica is not None:
        actas[ACTA_AUTO] = automatica
    pendientes = {f["huella"] for acta in actas.values() for f in acta["revisiones"]
                  if not f["confirmado"]}
    documento = _opcional(carpeta/CONCILIACION)
    if pendientes or documento is not None:
        _resolver(documento, base, actas, pendientes)
    return seleccion, huella(documento) if documento is not None else None
