"""Ventana exclusiva para 10F. No exporta ni lee la base de origen."""
from contextlib import contextmanager
import hashlib
import subprocess
import time

from check import java_cmd, java_env
from clone import (MONTAJES, ROOT, SOURCE, activos, assert_target, control, docker,
                   identificar_clon, require, target_sql, verificar_origen)

ORIGEN = tuple(MONTAJES)
FIRMA = "6f6124f7220cae3164104d052afbc6334ec834c11e07f307eacf5886e67e4db6"


def salud(cid):
    return docker("inspect","-f","{{.State.Health.Status}}",cid).decode().strip()


def esperar(ids):
    limite = time.monotonic() + 130
    while not all(salud(cid) == "healthy" for cid in ids):
        require(time.monotonic() < limite, "Servicios sin confirmar")
        time.sleep(2)


def detenido(cid):
    estado = docker("inspect","-f","{{.State.Running}}",cid).strip()
    require(estado in (b"true", b"false"), "Estado desconocido")
    return estado == b"false"


@contextmanager
def ventana(*, permitir_sin_embeddings=False):
    inicial = activos()
    clon = identificar_clon()
    estados = [set(), set(ORIGEN)]
    if permitir_sin_embeddings:
        estados.append({SOURCE, "mongodb-search-fechas-1"})
    require(set(inicial) in estados and detenido(clon), "Revisar estado inicial")
    verificar_origen(inicial)
    esperar(inicial.values())
    require(identificar_clon() == clon and detenido(clon) and activos() == inicial, "Cambió el estado inicial")
    arranque = False
    try:
        if inicial:
            docker("stop","--time","45",*(inicial[n] for n in reversed(ORIGEN) if n in inicial))
        require(not activos() and all(detenido(cid) for cid in inicial.values()), "El proyecto hermano sigue activo")
        arranque = True
        docker("start",clon)
        esperar([clon])
        assert_target(clon)
        require(target_sql("SELECT shobj_description(oid,'pg_database') FROM pg_database WHERE datname=current_database()", clon)
                == "wellmart-roc-ola10","Marca del clon incorrecta")
        firma = hashlib.sha256(target_sql(control(), clon).encode()).hexdigest()
        require(firma == FIRMA, "El corte del clon cambió")
        print("FIRMA_OK PG18",flush=True)
        yield
    finally:
        try:
            if arranque and not detenido(clon):
                docker("stop","--time","45",clon)
        finally:
            # La parada puede haberse aplicado aunque se perdiera la respuesta.
            require(detenido(clon), "No iniciar el hermano hasta detener el clon")
            for nombre in ORIGEN:
                if nombre in inicial and detenido(inicial[nombre]):
                    docker("start",inicial[nombre])
                    if nombre == SOURCE:
                        esperar([inicial[nombre]])
            esperar(inicial.values())
            require(inicial == activos() and detenido(clon), "Revisar restauración")
            print("RESTAURADO",len(inicial),flush=True)


if __name__=="__main__":
    with ventana():
        p=subprocess.run(java_cmd("ClonPostgres"),cwd=ROOT,env=java_env(),capture_output=True,timeout=60)
        require(p.returncode==0,"Falló la validación JDBC")
        print("JDBC_PG3_OK",flush=True)
