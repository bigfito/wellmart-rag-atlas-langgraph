"""Ensayo y control documental local de RF-41. Solo se publican agregados."""

import argparse
import json
import sys
from decimal import InvalidOperation
from pathlib import Path

from .banco import ControlInvalido, leer, resumen
from .metricas import historico

ARCHIVOS = ("real.json", "real-entradas-juez.json", "recuperacion.json",
            "real-metricas-langgraph.json")
ACTA = "acta-10g.json"
AUTOMATICAS = ("preparar-automatica", "contrastar", "verificar-automatica")


def ensayo() -> dict:
    """No abre informes privados ni requiere las dependencias de migración."""
    return {"estado": "ensayo_offline", "certificado": False,
            "banco": resumen(), "historico8H": historico(),
            "procedencia8H": {"latenciaMs": "csv", "consumo": "csv",
                              "recuperacion": "informe_agregado",
                              "contadorConAuxiliares": "informe_agregado"},
            "mediciones10G": None, "revisiones10G": 0}


def procesar(accion: str, directorio: Path) -> dict:
    if accion == "ensayo":
        return ensayo()

    from .revision import plantilla, verificar

    if accion in AUTOMATICAS:
        from ..revisar import _privado, _leer
        from .independiente import procesar_automatica
        carpeta = _privado(directorio)
        return procesar_automatica(accion, carpeta, [_leer(carpeta/n) for n in ARCHIVOS])
    documentos = [leer(directorio / nombre) for nombre in ARCHIVOS]
    acta = directorio / ACTA
    if accion == "plantilla":
        pendiente = plantilla(*documentos)
        with acta.open("x", encoding="utf-8") as salida:
            json.dump(pendiente, salida, indent=2, ensure_ascii=False)
            salida.write("\n")
        return {"estado": "pendiente_de_revision", "revisiones": 0, "certificado": False}
    from .conciliacion import conciliar
    seleccion, conciliada = conciliar(directorio, documentos)
    resultado = verificar(*documentos, seleccion)
    if conciliada:
        resultado["conciliacionVerificada"] = True
    return resultado


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("accion", choices=("ensayo", "plantilla", "verificar", *AUTOMATICAS))
    parser.add_argument("--directorio", type=Path, default=Path("target/evaluacion"))
    args = parser.parse_args()
    try:
        salida = procesar(args.accion, args.directorio)
    except FileExistsError:
        sys.stderr.write("Ya existe el archivo. Se conserva intacto.\n")
        return 2
    except ModuleNotFoundError:
        sys.stderr.write("Se requieren las dependencias locales de migration/requirements.txt.\n")
        return 2
    except ControlInvalido as error:
        sys.stderr.write(f"Control rechazado. {error}\n")
        return 1
    except (OSError, ValueError, TypeError, AttributeError, KeyError, InvalidOperation,
            OverflowError, RecursionError):
        # Los mensajes de JSON y las rutas pueden incluir material privado.
        sys.stderr.write("Control rechazado. Revise cobertura, formato, métricas y acta.\n")
        return 1
    print(json.dumps(salida, indent=2, sort_keys=True, allow_nan=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
