"""Ventana exclusiva para 10F. No exporta ni lee la base de origen."""
from contextlib import contextmanager
import hashlib
import json
import subprocess
import time

from check import java_cmd, java_env
from clone import docker, TARGET, VOLUME, ROOT, assert_target, require, control, target_sql

ORIGEN = tuple("mongodb-search-" + x + "-1" for x in ("postgres","embeddings","fechas"))
FIRMA = "6f6124f7220cae3164104d052afbc6334ec834c11e07f307eacf5886e67e4db6"


def activos():
    return set(docker("ps","--filter","label=com.docker.compose.project=mongodb-search",
                      "--format","{{.Names}}").decode().splitlines())


def salud(nombre):
    return docker("inspect","-f","{{.State.Health.Status}}",nombre).decode().strip()


def esperar(nombres):
    limite = time.monotonic() + 130
    while not all(salud(n) == "healthy" for n in nombres):
        require(time.monotonic() < limite, "Servicios sin confirmar")
        time.sleep(2)


def detenido():
    return docker("inspect","-f","{{.State.Running}}",TARGET).strip() == b"false"


@contextmanager
def ventana():
    inicial = activos()
    require(inicial in (set(),set(ORIGEN)) and detenido(), "Revisar estado inicial")
    montajes = json.loads(docker("inspect","-f","{{json .Mounts}}",TARGET))
    require(len(montajes)==1 and montajes[0].get("Name")==VOLUME, "Montaje incorrecto")
    require(docker("inspect","-f","{{.Config.Image}}",TARGET).strip().startswith(b"postgres:18."), "Versión incorrecta")
    esperar(inicial)
    try:
        if inicial:
            docker("stop","--time","45",*reversed(ORIGEN))
        require(not activos(), "El proyecto hermano sigue activo")
        docker("start",TARGET)
        esperar([TARGET])
        assert_target()
        require(target_sql("SELECT shobj_description(oid,'pg_database') FROM pg_database WHERE datname=current_database()")
                == "wellmart-roc-ola10","Marca del clon incorrecta")
        firma = hashlib.sha256(target_sql(control()).encode()).hexdigest()
        require(firma == FIRMA, "El corte del clon cambió")
        print("FIRMA_OK PG18",flush=True)
        yield
    finally:
        if not detenido():
            docker("stop","--time","45",TARGET)
        require(detenido(), "No iniciar el hermano hasta detener el clon")
        for nombre in ORIGEN:
            if nombre in inicial and nombre not in activos():
                docker("start",nombre)
                if nombre == ORIGEN[0]:
                    esperar([nombre])
        esperar(inicial)
        require(inicial == activos() and detenido(), "Revisar restauración")
        print("RESTAURADO",len(inicial),flush=True)


if __name__=="__main__":
    with ventana():
        p=subprocess.run(java_cmd("ClonPostgres"),cwd=ROOT,env=java_env(),capture_output=True,timeout=60)
        require(p.returncode==0,"Falló la validación JDBC")
        print("JDBC_PG3_OK",flush=True)
