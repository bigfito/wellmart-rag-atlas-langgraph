"""Lee solo los campos de la operación y comprueba la identidad del M20 localmente."""
import os
import re
from urllib.parse import unquote

from langgraph.terraform import operator10b as operador


def leer(ruta, *, pruebas=False):
    claves = {'SPRING_PROFILES_ACTIVE', 'WELLMART_ORQUESTACION_MOTOR',
              'WELLMART_ATLAS_HOST', 'MONGODB_ATLAS_USERNAME'}
    obligatorias = claves | ({'MONGODB_ATLAS_SETUP_PASSWORD'} if pruebas else
                            {'MONGODB_ATLAS_PASSWORD', 'ANTHROPIC_API_KEY'})
    admitidas = obligatorias if pruebas else obligatorias | {'WELLMART_DEMO_PASSWORD'}
    datos = {}
    for linea in ruta.read_text(encoding='utf-8-sig').splitlines():
        nombre, sep, valor = linea.partition('=')
        nombre = nombre.strip()
        if not sep or nombre not in admitidas:
            continue
        if nombre in datos:
            raise ValueError('Campo duplicado en .env: ' + nombre)
        datos[nombre] = valor.strip()
    faltan = sorted(k for k in obligatorias if not datos.get(k))
    if faltan:
        raise ValueError('Falta completar en .env: ' + ', '.join(faltan))
    if (datos['MONGODB_ATLAS_USERNAME'] != 'wellmart_app'
            or datos['SPRING_PROFILES_ACTIVE'] != 'atlas,ola10'
            or datos['WELLMART_ORQUESTACION_MOTOR'] != 'langgraph'):
        raise ValueError('Revisa usuario, motor y perfiles de la demo.')
    clave = 'MONGODB_ATLAS_SETUP_PASSWORD' if pruebas else 'MONGODB_ATLAS_PASSWORD'
    # PyMongo recibe la contraseña literal. Solo descodificar si el valor
    # completo ya está en formato URI. Java lo codifica al construir la URI.
    valor = datos[clave]
    if valor.startswith(('mongodb://', 'mongodb+srv://', '${')):
        raise ValueError('Revisa ' + clave)
    if re.fullmatch(r'(?:[a-zA-Z0-9._~-]|%[a-fA-F0-9]{2})+', valor):
        try:
            datos[clave] = unquote(valor, errors='strict')
        except UnicodeError:
            raise ValueError('Codificación UTF-8 incorrecta en ' + clave) from None
    if not datos[clave].isprintable():
        raise ValueError('Revisa ' + clave)
    if not pruebas:
        api = datos['ANTHROPIC_API_KEY']
        if not api.isascii() or not api.isprintable() or ' ' in api or api.startswith(('"', "'")):
            raise ValueError('Revisa ANTHROPIC_API_KEY')
    return datos


def vincular(datos, base):
    # Solo se consultan los metadatos de la instalación, sin plan ni cambios en Atlas.
    os.environ['TF_VAR_project_id'] = operador.PROJECT_ID
    destino = operador.destination(base)
    if (destino['name'] != operador.CLUSTER or destino['host'] != datos['WELLMART_ATLAS_HOST']
            or operador.tier(operador.local_resources()[operador.ADDRESS]) != 'M20'):
        raise ValueError('El destino del .env no coincide con el M20 dedicado.')
    os.environ.update(OLA10_HOST=destino['host'], OLA10_PROJECT_ID=destino['project_id'],
                      OLA10_CLUSTER_ID=destino['cluster_id'])
