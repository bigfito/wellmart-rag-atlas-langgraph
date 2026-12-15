"""Control de 10G. El modo predeterminado solo comprueba archivos locales."""
import argparse
from decimal import Decimal
import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import subprocess
import tempfile
import sys

from .banco.__main__ import ensayo, procesar
from .banco.banco import HUELLA, RAIZ, RECURSOS, exigir, leer
from .banco.metricas import recuperacion
from .presupuesto import calcular

TARGET = RAIZ / "target"
CLASE = "cloud.bigfito.rag.evaluacion.EvaluacionAplicacion"


def previo():
    banco = ensayo()["banco"]
    plan = calcular()
    for nombre in ("preguntas.json", "configuracion.json"):
        exigir((TARGET/"test-classes/evaluacion"/nombre).read_bytes() == (RECURSOS/nombre).read_bytes(),
               "Recursos de Maven desactualizados")
    for nombre in ("application.yml", "application-atlas.yml", "application-ola10.yml"):
        exigir((TARGET/"classes"/nombre).read_bytes() == (RAIZ/"src/main/resources"/nombre).read_bytes(),
               "Configuración de Maven desactualizada")
    exigir((TARGET/"test-classes"/(CLASE.replace(".", "/")+".class")).is_file(), "Compilar RF-41")
    jars = (TARGET/"ola10-classpath.txt").read_text(encoding="utf8").strip().split(os.pathsep)
    exigir(all(Path(jar).is_absolute() and Path(jar).is_file() for jar in jars), "Revisar classpath")
    with (RAIZ/"data/embeddings/voyage-4-nano-Q8_0.gguf").open("rb") as modelo:
        exigir(hashlib.file_digest(modelo, "sha256").hexdigest() ==
               "c6ed6cc898d50ae1a4492809affadc6c0d023f8ac05c07a37abe20c563152560", "Modelo distinto")
    return dict(estado="preparacion_local", autorizaGasto=False, preguntas=banco["total"],
                llamadas=plan["rf41"]["totalLlamadas"], estimadoRF41=str(plan["rf41"]["subtotal"]))


def diagnostico(salida):
    """Sustituir las trazas por tipos, códigos y posiciones del código de la aplicación."""
    tipos = re.findall(rb"\b[A-Z][A-Za-z0-9]{1,65}(?:Exception|Error|Failure)\b", salida)
    lineas = re.findall(rb"\b[A-Z][a-zA-Z0-9]{1,50}\.java:\d{1,5}\b", salida)
    pasos = re.findall(rb"(?m)^G10 CASO Q[0-3][0-9]\b", salida)
    return dict(tipos=[v.decode() for v in list(dict.fromkeys(tipos))[:10]],
                lineas=[v.decode() for v in list(dict.fromkeys(lineas))[:12]], casos=len(pasos))


def lanzar(cmd, carpeta, env, cert, modo, limite, solo_arranque=False):
    opciones = ["--spring.profiles.active=atlas,ola10", "--spring.config.location=classpath:/application.yml",
                "--logging.file.name=", "--server.port=0", "--server.address=127.0.0.1",
                "--evaluacion.identidad=stdin", "--evaluacion.completa=true", "--evaluacion.modo="+modo]
    if modo == "recuperacion":
        exigir("ANTHROPIC_API_KEY" not in env, "Clave inesperada")
        opciones.append("--spring.ai.model.chat=none")
    else:
        exigir(modo == "real" and env["ANTHROPIC_API_KEY"].strip(), "Modo o clave incorrectos")
        opciones.extend(["--evaluacion.limiteCosto="+limite, "--evaluacion.maxLlamadas=100", "--spring.ai.anthropic.max-retries=0"])
    if solo_arranque:
        opciones.append("--evaluacion.soloArranque=true")
    proceso = subprocess.run([*cmd, *opciones], cwd=carpeta, input=cert, env=env,
                             timeout=160 if solo_arranque else 5400,
                             stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    salida = getattr(proceso, "stdout", b"")
    correcto = proceso.returncode == 0 and (not solo_arranque or b"G10 ARRANQUE OK" in salida)
    if not correcto or modo == "real":
        marca = TARGET/"10g-arranque.json" if solo_arranque else carpeta/(modo+"-control.json")
        marca.write_text(json.dumps(dict(modo=modo, correcto=correcto, **diagnostico(salida))), encoding="ascii")
    exigir(correcto, "Fallo del evaluador")


def canal(supervisor):
    previo()
    with tempfile.TemporaryDirectory(dir=TARGET) as tmp, supervisor.grafo() as cert:
        carpeta = Path(tmp)
        ejemplo = Path("langgraph/servicio/pedido.json")
        (carpeta/ejemplo).parent.mkdir(parents=True)
        shutil.copyfile(RAIZ/ejemplo, carpeta/ejemplo)
        env = dict(supervisor.base_env(), WELLMART_ORQUESTACION_MOTOR="langgraph",
                   OLA10_RF41_ID=secrets.token_hex(16), OLA10_RF41_BANCO=HUELLA)
        lanzar(supervisor.java_cmd("PruebaCanal10G", "evaluacion"), carpeta, env, cert, "recuperacion", "")
        origen = leer(carpeta/"prueba.json")["origen10G"]
        exigir(origen == dict(ejecucion=env["OLA10_RF41_ID"], banco=HUELLA, motor="langgraph",
                              fase="recuperacion"), "Serialización incompatible")
    return dict(estado="canal_local_verificado", autorizaGasto=False)


def entorno(supervisor, host, password):
    env = supervisor.java_env()
    env.update(WELLMART_ATLAS_HOST=host, WELLMART_ORQUESTACION_MOTOR="langgraph",
               MONGODB_ATLAS_URI="mongodb+srv://wellmart_app:"+password+"@"+host+"/wellmart?authSource=admin",
               EMBEDDINGS_URL="http://127.0.0.1:18082/v1/embeddings",
               OLA10_POSTGRES_COPILOT_PASSWORD=env["POSTGRES_COPILOT_PASSWORD"])
    return env


def arranque(supervisor):
    """Validar ambos contextos antes de consumir la sesión de pago. Sin acceso a la clave real."""
    exigir("OLA10_RF41_KEY" not in os.environ and "ANTHROPIC_API_KEY" not in os.environ, "Entorno inesperado")
    password = os.environ.pop("TF_VAR_app_password")
    host = supervisor.destino()
    previo()
    cmd = supervisor.java_cmd("EvaluacionAplicacion", "evaluacion")
    with tempfile.TemporaryDirectory(dir=TARGET) as tmp, supervisor.ventana(), supervisor.embeddings(), supervisor.grafo() as cert:
        env = entorno(supervisor, host, password)
        lanzar(cmd, Path(tmp), env, cert, "recuperacion", "", True)
        lanzar(cmd, Path(tmp), dict(env, ANTHROPIC_API_KEY="solo-arranque"), cert, "real", "9.00", True)
    return dict(estado="arranque_verificado", autorizaGasto=False)


def carpeta_corrida(cluster):
    carpeta = TARGET/"10g"/cluster
    if os.environ.get("OLA10_REPETICION") == "1":
        return carpeta/"segunda"
    return carpeta


def ejecutar(supervisor):
    limite = os.environ.pop("OLA10_RF41_USD")
    clave = os.environ.pop("OLA10_RF41_KEY")
    password = os.environ.pop("TF_VAR_app_password")
    cluster = os.environ["OLA10_CLUSTER_ID"]
    exigir(re.fullmatch("[a-f0-9]{24}", cluster) and re.fullmatch("[a-f0-9]{48}", password)
           and clave.strip() and re.fullmatch(r"[6-9][.][0-9]{2}", limite)
           and calcular()["rf41"]["subtotal"] <= Decimal(limite) <= 9, "Revisar parámetros de RF-41")
    previo()
    host = supervisor.destino()
    carpeta = carpeta_corrida(cluster)
    if os.environ.get("OLA10_REPETICION") == "1":
        from .reponer import saldo_anterior
        exigir(limite == "6.73", "Revisar saldo de la segunda corrida")
        saldo_anterior(carpeta.parent)
    carpeta.mkdir(parents=True, exist_ok=False)
    datos = carpeta/"target/evaluacion"
    cmd = supervisor.java_cmd("EvaluacionAplicacion", "evaluacion")
    corrida = secrets.token_hex(16)
    with supervisor.ventana(), supervisor.embeddings(), supervisor.grafo() as cert:
        env = entorno(supervisor, host, password)
        env.update(OLA10_RF41_ID=corrida, OLA10_RF41_BANCO=HUELLA)
        lanzar(cmd, carpeta, env, cert, "recuperacion", limite)
        busqueda = leer(datos/"recuperacion.json")
        exigir(busqueda["origen10G"] == dict(ejecucion=corrida, banco=HUELLA, motor="langgraph",
                                             fase="recuperacion"), "Recuperación ajena")
        medicion = recuperacion(busqueda)
        exigir(any(m["aciertos"] > 0 for m in medicion.values()), "Sin recuperación en ninguna modalidad")
        exigir(supervisor.destino() == host, "Cambio de destino")
        lanzar(cmd, carpeta, dict(env, ANTHROPIC_API_KEY=clave), cert, "real", limite)
    exigir(leer(datos/"recuperacion.json") == busqueda, "Cambió la medición de recuperación")
    return procesar("plantilla", datos)


def informe(directorio, automatica=False):
    resultado = procesar("verificar-automatica" if automatica else "verificar", directorio)
    rf = resultado["rf41"]
    serie = resultado["comparacion"]
    filas = [
        "# RF-41 · Comparación de LangGraph con 8H", "",
        f"{rf['aciertos']}/30 aciertos, {rf['criticos']}/9 críticos, {rf['citasNoVigentes']} citas no vigentes "
        f"y {rf['revisiones']} revisiones. El control comprueba coherencia documental. "
        "La aceptación y las dos demostraciones se revisan por separado.",
        "Revisión automática independiente con Codex (GPT-6)." if automatica else "Revisión manual.",
        *(["Conciliación de discrepancias verificada."] if resultado.get("conciliacionVerificada") else []),
        "",
        "| Indicador | 8H | 10G | Diferencia |", "|---|---:|---:|---:|",
    ]
    def fila(nombre, seccion, campo):
        valores = [serie[k][seccion][campo] for k in ("base8H", "actual", "actualMenos8H")]
        filas.append(f"| {nombre} | {valores[0]} | {valores[1]} | {valores[2]} |")
    for modo in ("texto", "semantica", "hibrida"):
        for k in ("recall3", "mrr"):
            valores = [serie[t]["recuperacion"][modo][k] for t in ("base8H", "actual", "actualMenos8H")]
            filas.append(f"| {modo} · {'Recall@3' if k == 'recall3' else 'MRR'} | "
                         f"{valores[0]} | {valores[1]} | {valores[2]} |")
    fila("Mediana por pregunta (ms)", "latenciaMs", "mediana")
    fila("p95 por pregunta (ms)", "latenciaMs", "p95")
    fila("Principal y juez (USD)", "consumo", "costoUsd")
    for k in ("solicitudes", "tokensEntrada", "tokensSalida", "costoUsd"):
        filas.append(f"| Con auxiliares · {k} | {serie['base8H']['contadorConAuxiliares'][k]} | "
                     f"{serie['contadorConAuxiliares'][k]} | {serie['contadorMenos8H'][k]} |")
    filas.extend(["", "Los importes se solapan. Se excluyen infraestructura y demostraciones.", ""])
    with (directorio/"comparacion-10g.md").open("x", encoding="utf8") as salida:
        salida.write("\n".join(filas))
    return resultado


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("accion", nargs="?", default="previo", choices=("previo", "canal", "arranque", "rf41", "informe"))
    parser.add_argument("--directorio", type=Path)
    parser.add_argument("--automatica", action="store_true", help="Cotejar la revisión independiente de RF-41 v0.61")
    args = parser.parse_args()
    if args.automatica and args.accion != "informe":
        parser.error("--automatica solo se admite con informe")
    try:
        if args.accion in ("rf41", "canal", "arranque"):
            from langgraph.integracion import ensayo as supervisor
            resultado = {"rf41": ejecutar, "canal": canal, "arranque": arranque}[args.accion](supervisor)
        elif args.accion == "informe":
            resultado = informe(args.directorio, args.automatica)
        else:
            resultado = previo()
        print(json.dumps(resultado, ensure_ascii=True, allow_nan=False))
        return 0
    except Exception as exc:
        print("Control 10G detenido. Revise la etapa y los archivos locales.", type(exc).__name__,
              file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
