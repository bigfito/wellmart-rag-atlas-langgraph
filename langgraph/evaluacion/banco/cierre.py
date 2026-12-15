"""Revalidar las dos revisiones privadas de la ola 10 y emitir únicamente sus agregados."""
import argparse
import json
from pathlib import Path
import sys

from ..revisar import _leer, _privado
from .__main__ import ARCHIVOS
from .banco import exigir, huella
from .independiente import (ACTA_AUTO, JUEZ, PAQUETE, RESPUESTA, REVISOR, VERSION,
                            contrastar, verificar_automatica)


def consolidar(primera, segunda):
    sesiones, corridas, lotes = set(), set(), []
    for indice, carpeta in enumerate((primera, segunda), 1):
        d = _privado(carpeta)
        documentos = [_leer(d/f) for f in ARCHIVOS]
        real = documentos[0]
        paquete, registro, acta = [_leer(d/f) for f in (PAQUETE, RESPUESTA, ACTA_AUTO)]
        recalculada = contrastar(documentos, paquete, registro)
        exigir(huella(acta) == huella(recalculada), "Acta alterada.")
        exigir(acta["sesion"] not in sesiones and acta["ejecucion"] not in corridas,
               "Contexto compartido o medición duplicada.")
        sesiones.add(acta["sesion"])
        corridas.add(acta["ejecucion"])
        coincidencias = sum(v["confirmado"] for v in recalculada["revisiones"])
        exigir(coincidencias == 5, "Conciliación pendiente.")
        if indice == 2:
            verificar_automatica(documentos, paquete, registro, acta)
        else:
            exigir(real["resultado"] == "no aprobado", "Falta el primer intento de 10G.")
        lotes.append(dict(corrida=indice, resultadoBanco=real["resultado"], aciertos=real["aciertos"],
                          coincidencias=coincidencias, muestras=len(acta["revisiones"]),
                          gravedadNoAplicable=sum(v["dictamenJuez"] == "respaldada" and
                                                 v["gravedadJuez"] is not None for v in acta["revisiones"]),
                          huellaExpediente=paquete["lote"], huellaPaquete=huella(paquete),
                          huellaRespuesta=huella(registro), huellaActa=huella(acta)))
    return dict(version=VERSION, modalidad="automatica", modeloGenerador=JUEZ, modeloJuez=JUEZ,
                modeloRevisor=REVISOR, contextosIndependientes=len(sesiones), mediciones=lotes,
                aceptacionTecnicaRF41=True, certificacionExterna=False)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--primera", type=Path, required=True)
    parser.add_argument("--segunda", type=Path, required=True)
    parser.add_argument("--cotejar", type=Path, help="Comparar con el registro agregado conservado")
    args = parser.parse_args()
    try:
        informe = consolidar(args.primera, args.segunda)
        if args.cotejar:
            exigir(huella(_leer(args.cotejar)) == huella(informe), "Huellas incompatibles.")
        print(json.dumps(informe, indent=2, ensure_ascii=True))
        return 0
    except (OSError, ValueError, TypeError, KeyError, AttributeError, ArithmeticError, IndexError, RuntimeError):
        print("Cierre rechazado. Revise las mediciones y las actas privadas.", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
