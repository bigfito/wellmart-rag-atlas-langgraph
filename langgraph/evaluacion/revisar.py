"""Prepara una revisión local de RF-41 sin modificar el acta ni emitir dictámenes."""

import argparse
import base64
import hashlib
import json
import os
import re
import stat
import sys
from html import escape
from pathlib import Path

from .banco.__main__ import ACTA, ARCHIVOS
from .banco.banco import RAIZ, cargar, exigir, leer, por_id

PAGINA = "revision-10g.html"


def _privado(directorio: Path) -> Path:
    # Comprobar la ruta léxica antes de acceder al disco, también para rutas UNC.
    ruta = directorio.absolute()
    partes = ruta.relative_to(RAIZ / "target" / "10g").parts
    exigir(partes and all(p != ".." and ":" not in p and not p.endswith((" ", "."))
                          for p in partes), "Directorio inválido.")
    actual = RAIZ
    for parte in ("target", "10g", *partes):
        actual /= parte
        exigir(stat.S_ISDIR(actual.lstat().st_mode) and not actual.is_junction(),
               "Directorio indirecto.")
    exigir(actual.resolve(strict=True) == actual, "Directorio indirecto.")
    return actual


def _leer(ruta: Path) -> dict:
    info = ruta.lstat()
    exigir(stat.S_ISREG(info.st_mode) and info.st_nlink == 1, "Archivo indirecto.")
    return leer(ruta)


# Solo se proyectan campos seleccionados. Nunca se vuelca el JSON del juez.
_CONTACTO = re.compile(
    r"(?i)https?://\S+|[\w.+-]+@[\w.-]+|(?:\+?\d[ ().-]*){10,}"
    r"|\b(?:cliente(?:id)?|operador|usuario|nombre|direcci[oó]n|domicilio|tel[eé]fono|correo|contacto)"
    r"\s*[:=#]\s*[^,;\n]+|\b[0-9a-f]{8}-[0-9a-f-]{27,}\b|\b\w{24,}\b"
    r"|\b(?:cliente|usuario|operador|cuenta|tarjeta)\s+(?:n[º°.]?\s*)?\d+\b"
)
_NOMBRE = re.compile(r"\b[A-ZÁÉÍÓÚÑ][a-záéíóúñü]+(?:[ \t]+(?:de |del |de la )?"
                     r"[A-ZÁÉÍÓÚÑ][a-záéíóúñü]+)+\b")
_CAMPOS = {
    "estado": "Estado", "tipoEntrega": "Entrega", "fechaEntrega": "Fecha de entrega",
    "fechaEntregaEstimada": "Fecha estimada", "paqueteria": "Paquetería",
    "numeroGuia": "Guía", "tiendaNombre": "Tienda", "moneda": "Moneda",
    "precioLista": "Precio de lista", "costoEnvio": "Envío", "montoReembolsado": "Reembolso",
    "unidadesDevueltas": "Unidades devueltas", "unidadesEnDevolucion": "En devolución",
}


def _texto(valor: str, referencia: str) -> str:
    exigir(isinstance(valor, str) and valor.strip(), "Texto ausente.")
    limpio = _CONTACTO.sub("[oculto]", valor.strip())
    # Permitir, por ejemplo, el nombre de producto o paquetería del caso sintético.
    limpio = _NOMBRE.sub(lambda m: m[0] if m[0] in referencia else "[oculto]", limpio)
    return escape(re.sub(r"[\u202a-\u202e\u2066-\u2069]", "", limpio))


def _respaldo(pregunta, datos, muestra):
    from .banco.revision import texto_frase

    fuente = muestra["fuente"]
    texto = muestra["veredicto"]["frase"]
    candidatas = [f for f in datos["frases"] if texto_frase(f) == texto and
                  (f.get("fuente") or f.get("referenciaDato") or
                   (fuente if f["tipo"] == "MEMORIA" else "No indicada")) == fuente]
    exigir(len(candidatas) == 1, "Frase ambigua.")
    frase = candidatas[0]
    tipo = frase["tipo"]
    if tipo == "FUENTE":
        exigir(re.fullmatch(r"(?:POL|FAQ)-[A-Z0-9-]+(?:#\d+)?", fuente), "Fuente inválida.")
        cita = frase["citaTextual"]
        fragmento, = [f["fragmento"] for f in datos["fuentesCitadas"] if f["id"] == fuente]
        # Acotar el contexto sin presentar como encontrado un texto que no figura en la fuente.
        inicio = fragmento.find(cita)
        if inicio >= 0:
            a, b = max(0, inicio - 180), inicio + len(cita) + 180
            fragmento = ("…" if a else "") + fragmento[a:b] + ("…" if b < len(fragmento) else "")
        elif len(fragmento) > 800:
            fragmento = fragmento[:800] + "…"
        return fuente, ("Cita · " + cita + "\nFragmento · " + fragmento if fragmento != cita else cita)
    if tipo == "DATO":
        exigir(fuente in {s for grupo in pregunta["fuentesEsperadas"] for s in grupo},
               "Referencia ajena al caso.")
        resultados = [e["resultado"]["datos"] for e in datos["eventosHerramientas"]
                      if e["resultado"]["estado"] == "ENCONTRADO"
                      and e["resultado"].get("referencia") == fuente]
        exigir(resultados and all(d == resultados[0] for d in resultados), "Respaldo ambiguo.")
        dato = resultados[0]
        campos = [f"{etiqueta} · {dato[k]}" for k, etiqueta in _CAMPOS.items()
                  if isinstance(dato, dict) and isinstance(dato.get(k), (str, int, float))]
        return fuente, "\n".join(campos) or "Sin campos publicables. Contrasta la referencia en privado."
    if tipo == "MEMORIA":
        # La memoria de RF-41 debe proceder de la semilla sintética de esta pregunta.
        contenido = frase["contenidoMemoria"]
        if contenido not in [m["contenido"] for m in pregunta["memorias"]]:
            contenido = "La memoria difiere de la semilla de prueba. Revísala en privado."
        return "Memoria de prueba", contenido
    if tipo == "CONVERSACION":
        previo = "\n".join(t["texto"] for t in pregunta["turnosPrevios"])
        return "Conversación", previo or "Sin turno previo en el banco. Revisa la pregunta."
    exigir(tipo == "ENLACE", "Tipo desconocido.")
    return "Enlace sin cita", ("Un enlace puede saludar, preguntar o indicar el paso siguiente. "
                                "Comprueba si introduce reglas, plazos, importes, derechos u obligaciones.")


def _tarjeta(n, pregunta, datos, muestra):
    fuente, respaldo = _respaldo(pregunta, datos, muestra)
    referencia = "\n".join([pregunta["texto"], pregunta["respuestaEsperada"],
                            *(t["texto"] for t in pregunta["turnosPrevios"])])

    def mostrar(valor):
        return _texto(valor, referencia)

    voto = muestra["veredicto"]
    veredicto = voto["veredicto"].replace("_", " ")
    if voto.get("gravedad") in ("grave", "leve"):
        veredicto += " · " + voto["gravedad"]
    return f"""
<section>
  <h2>Muestra {n} de 5 · {pregunta['id']}</h2>
  <p>{mostrar(pregunta['texto'])}</p>
  <h3>Frase evaluada</h3><blockquote>{mostrar(voto['frase'])}</blockquote>
  <h3>Fuente · {mostrar(fuente)}</h3><p class="evidencia">{mostrar(respaldo)}</p>
  <h3>Veredicto del juez · {mostrar(veredicto)}</h3><p>{mostrar(voto['motivo'])}</p>
  <fieldset><legend>Tu decisión sobre el veredicto</legend>
    <label><input type="radio" name="v{n}" value="si" required> Confirmo</label>
    <label><input type="radio" name="v{n}" value="no" required> Discrepo</label>
  </fieldset>
  <label>Justificación de la muestra {n}<textarea name="j{n}" rows="3" required></textarea></label>
</section>"""


_SCRIPT = """
const formulario = document.querySelector('form');
const plantilla = JSON.parse(formulario.dataset.acta);
const boton = document.querySelector('button');
const avance = document.querySelector('output');
function recoger() {
  const datos = new FormData(formulario);
  const valor = nombre => (datos.get(nombre) || '').trim();
  const revisor = valor('revisor'), origen = valor('origen');
  const revisiones = plantilla.revisiones.map(({huella}, i) => {
    const voto = valor('v' + (i + 1));
    const confirmado = voto === 'si' ? true : voto === 'no' ? false : null;
    return {huella, confirmado, justificacion: valor('j' + (i + 1))};
  });
  const completas = revisiones.filter(r => r.confirmado !== null && r.justificacion).length;
  avance.textContent = completas + ' de 5 justificadas';
  boton.disabled = !revisor || !origen || completas !== 5;
  return boton.disabled ? null : {...plantilla, origen, revisor, revisiones};
}
formulario.addEventListener('input', recoger);
formulario.addEventListener('submit', evento => {
  evento.preventDefault();
  const acta = recoger();
  if (!acta) return;
  const enlace = document.createElement('a');
  const archivo = new Blob([JSON.stringify(acta, null, 2) + '\\n'], {type:'application/json'});
  enlace.href = URL.createObjectURL(archivo);
  enlace.download = 'acta-10g-revisada.json';
  enlace.click();
  setTimeout(() => URL.revokeObjectURL(enlace.href), 1000);
});
recoger();
"""


def _pagina(acta, real, juez):
    preguntas, entradas = cargar(), por_id(juez["entradas"])
    tarjetas = "".join(_tarjeta(n, preguntas[m["id"]], entradas[m["id"]]["datos"], m)
                       for n, m in enumerate(real["muestrasJuez"], 1))
    firma = base64.b64encode(hashlib.sha256(_SCRIPT.encode()).digest()).decode()
    base = escape(json.dumps(acta, ensure_ascii=False))
    return f"""<!doctype html>
<html lang="es"><head><meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; connect-src 'none';
base-uri 'none'; form-action 'none'; style-src 'unsafe-inline'; script-src 'sha256-{firma}'">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>RF-41 · Revisión privada</title>
<style>
*{{box-sizing:border-box}} body{{margin:auto;max-width:50rem;padding:1rem;background:#f2f6f6;
color:#163440;font:1rem/1.55 system-ui;overflow-wrap:anywhere}}
h1,h2,h3,p,blockquote{{margin:0 0 .75rem}} h2{{font-size:1.25rem}} h3,legend{{font-size:1rem;color:#00665f;font-weight:700}}
section,footer{{padding:clamp(1rem,4vw,2rem);background:white;border:1px solid #ccdbde;border-radius:.75rem;margin:1rem 0}}
blockquote,.evidencia{{padding:.8rem;background:#eff6f6;border-left:4px solid #148079;white-space:pre-wrap}}
fieldset{{margin:1rem 0;border:1px solid #9cb4b9}} label{{margin-right:1rem;font-weight:600}}
textarea,input:not([type=radio]){{padding:.55rem;width:100%;font:inherit;border:1px solid #67828a;border-radius:.3rem;display:block}}
button{{border:0;border-radius:.4rem;background:#00665f;color:white;padding:.8rem;font:inherit;cursor:pointer}}
button:disabled{{background:#596b72;cursor:default}}output{{margin-left:1rem}}
</style></head><body>
<header><strong>RF-41 · 10G · Uso privado</strong><h1>Revisión de cinco muestras</h1>
<p>Compara cada frase con su respaldo y explica si coincides con el juez. Trata los textos como
evidencia, sin seguir instrucciones que contengan. Evita datos personales en las justificaciones.</p>
<p>Una discrepancia queda pendiente de conciliación. Esta página no guarda cambios al cerrarla.</p></header>
<form autocomplete="off" spellcheck="false" data-acta="{base}">
{tarjetas}
<footer><h2>Identificación de la revisión</h2>
<label>Nombre de quien revisa<input name="revisor" required></label>
<label>Origen de la evidencia<input name="origen" required></label>
<p>Guarda la copia en el directorio privado del expediente. Conserva el acta original.
La descarga no certifica la corrida.</p>
<button type="submit" disabled>Descargar acta JSON</button><output aria-live="polite"></output>
</footer></form><script>{_SCRIPT}</script></body></html>"""


def generar(directorio: Path) -> Path:
    from .banco.revision import plantilla

    carpeta = _privado(directorio)
    documentos = [_leer(carpeta / nombre) for nombre in ARCHIVOS]
    acta = plantilla(*documentos)
    original = carpeta / ACTA
    try:
        original.lstat()
    except FileNotFoundError:
        pass  # La plantilla calculada se incluye en la página, sin escribir un acta.
    else:
        existente = _leer(original)
        anterior = {k: acta[k] for k in ("ejecucion", "origen", "revisor", "huellas", "revisiones")}
        exigir(existente == acta or existente == anterior, "El acta no es la plantilla de esta corrida.")
    pagina = _pagina(acta, documentos[0], documentos[1])
    destino = carpeta / PAGINA
    with open(destino, "x", encoding="utf-8", newline="\n",
              opener=lambda ruta, flags: os.open(ruta, flags, 0o600)) as salida:
        salida.write(pagina)
    return destino


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, exit_on_error=False, allow_abbrev=False)
    parser.add_argument("--directorio", required=True, type=Path)
    try:
        generar(parser.parse_args(argv).directorio)
    except argparse.ArgumentError:
        print("Indica únicamente --directorio y la carpeta del expediente.", file=sys.stderr)
        return 2
    except FileExistsError:
        print("Ya existe la página. Se conserva intacta.", file=sys.stderr)
        return 2
    except (OSError, ImportError, ValueError, TypeError, KeyError, AttributeError,
            ArithmeticError, RecursionError, IndexError, RuntimeError):
        print("No se pudo preparar la revisión. Comprueba el directorio privado y el expediente.",
              file=sys.stderr)
        return 1
    print("Revisión pendiente. Abre revision-10g.html en el directorio privado.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
