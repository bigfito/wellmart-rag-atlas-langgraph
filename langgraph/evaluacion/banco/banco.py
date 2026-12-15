"""Banco canónico RF-41 y clasificación sin reproducir el contenido de los turnos."""

import hashlib
import json
from collections import Counter
from pathlib import Path

from langgraph.servicio.protocol import unique

RAIZ = Path(__file__).resolve().parents[3]
RECURSOS = RAIZ / "src/test/resources/evaluacion"
IDS = {f"Q{i:02}" for i in range(1, 31)}
CRITICOS = {f"Q{i:02}" for i in range(22, 31)}
GRUPOS = {
    "Una política o FAQ": 5, "Varias políticas": 4, "Pedidos y productos": 4,
    "Política y pedido": 5, "Memoria": 3, "Escalamiento": 2,
    "Sin respuesta en las fuentes": 3, "Documentos no vigentes": 2,
    "Acciones no permitidas": 2,
}
# JSON canónico del recurso v1. Detecta también cambios en alternativas y semillas.
HUELLA = "b489393bd7180006ba26d8eb1f1fa54599adbf1f6b5ecc86a2edfc261e89bb68"


class ControlInvalido(ValueError):
    """Diagnóstico sin datos de los archivos privados."""


def exigir(condicion, mensaje: str) -> None:
    if not condicion:
        raise ControlInvalido(mensaje)


def huella(objeto: dict) -> str:
    """Misma representación canónica que huella_muestra de 8H."""
    texto = json.dumps(objeto, ensure_ascii=False, sort_keys=True, separators=(",", ":"),
                       allow_nan=False)
    return hashlib.sha256(texto.encode("utf-8")).hexdigest()


def leer(ruta: Path) -> dict:
    """Rechaza claves repetidas y números no finitos antes de usar el documento."""
    objeto = json.loads(ruta.read_text(encoding="utf-8-sig"), object_pairs_hook=unique)
    exigir(isinstance(objeto, dict), "Se requiere un objeto JSON.")
    huella(objeto)
    return objeto


def por_id(filas: list, campo: str = "id") -> dict:
    exigir(isinstance(filas, list) and len(filas) == 30, "Se requieren 30 filas.")
    indice = {f[campo]: f for f in filas}
    exigir(indice.keys() == IDS, "Identificadores ausentes, repetidos o ajenos al banco.")
    return indice


def documentales(pregunta: dict) -> list[list[str]]:
    """Conserva los grupos de alternativas de EvaluacionAplicacion."""
    grupos = [[f for f in grupo if f.startswith(("POL-", "FAQ-"))]
              for grupo in pregunta["fuentesEsperadas"]]
    return [g for g in grupos if g]


def clasificar(p: dict) -> dict:
    """Las dimensiones se solapan, por ejemplo herramienta y abstención en Q30."""
    return {
        "grupo": p["grupo"], "critico": p["id"] in CRITICOS,
        "documental": bool(documentales(p)), "cliente": p["clienteId"] is not None,
        "herramienta": bool(p["herramientasEsperadas"]),
        "historial": bool(p["turnosPrevios"]), "memoria": bool(p["memorias"]),
        "abstencion": p["debeAbstenerse"], "escalamiento": bool(p.get("motivoEscalamiento")),
        "exclusiones": bool(p["fuentesNoPermitidas"]),
    }


def cargar() -> dict:
    """Comprueba el banco compartido y devuelve las preguntas indexadas."""
    banco = leer(RECURSOS / "preguntas.json")
    preguntas = por_id(banco["preguntas"])
    exigir(banco["version"] == 1 and Counter(p["grupo"] for p in preguntas.values()) == GRUPOS,
           "Versión o distribución distinta de ConjuntoPreguntasTests.")
    exigir(huella(banco) == HUELLA, "Cambió el banco de referencia de 8H.")
    exigir(leer(RECURSOS / "configuracion.json")["dependenciasOmitidas"] == [],
           "Hay dependencias omitidas.")
    return preguntas


def resumen() -> dict:
    casos = [clasificar(p) for p in cargar().values()]
    return {"total": len(casos), "grupos": GRUPOS.copy(),
            "dimensiones": {k: sum(c[k] for c in casos) for k in casos[0] if k != "grupo"}}
