# RF-64 · Ensayo de reversión de 8F

**14 de diciembre de 2026 · Opción B · Etapa cerrada**

El responsable aprobó el [cierre de 8E](8E-EVALUACION.md) y el inicio de esta etapa. El objetivo es demostrar que el estado de Atlas tras los cambios simulados puede volver a MongoDB Community con los vectores locales necesarios. La aplicación habitual conserva su configuración. No se ha autorizado el corte.

**Cierre de 8F aprobado el 14 de diciembre de 2026.** El responsable aceptó los resultados y autorizó la [preparación de 8G](8G-PREPARACION.md). El traslado definitivo permanece sujeto a autorización expresa.

## Trabajo en paralelo

```mermaid
flowchart LR
    A[8E aprobada] --> B[1. Captura y conciliación BSON]
    A --> C[2. Reconstrucción de vectores]
    A --> D[3. Integridad y permisos]
    B --> E[Ensayo en réplica vacía]
    C --> E
    D --> E
    E --> F[Verificación y decisión de traslado]
```

| Responsable | Entrega | Criterio de aceptación |
|---|---|---|
| Frente 1 | [Captura y conciliación](inventario.py) | Detectar cambios entre lecturas y diferencias por identificador, tipo BSON y valor en las seis colecciones. |
| Frente 2 | [Rehidratación](rehidratar_locales.py) | Generar vectores de 1024 componentes desde el texto vigente. Preservar los vectores operativos válidos. Excluir operadores y eventos. |
| Frente 3 | [Integridad](integridad.py) | Verificar identidad, secuencias y versiones, aislamiento, vigencia y dimensiones. |
| Coordinación | [Retorno transaccional](ensayo_reversion.py) y [escenario de integración](tests/escenario_reversion.py) | Verificar la restauración con MongoDB, búsqueda local, permisos y la aplicación. Confirmar que un rechazo del validador no deja escrituras parciales. |

## Origen y alcance de la evidencia

Se consultó `wellmart` en el M10 mediante el conector de Atlas en modo de lectura. Dos recorridos ordenados por identificador coincidieron en las 87 FAQ y 227 secciones. Se verificaron por conteo las cuatro colecciones operativas vacías. El corpus sintético se transfirió al laboratorio con protección temporal de Windows. El conector entrega documentos de conocimiento en formato JSON. La comprobación de tipos BSON se realiza desde su incorporación a la réplica local.

Los cambios posteriores se hicieron exclusivamente en `wellmart_prueba` de una réplica desechable. La restauración se dirigió a una base `wellmart` vacía de esa réplica, con sus índices y validadores locales. Se usaron PostgreSQL y el modelo local de embeddings en contenedores aislados. No se copiaron los operadores ni las conversaciones del entorno habitual. No se modificaron documentos en Atlas, no se crearon cuentas de prueba en el M10 y no se invocó a Claude.

## Resultados del ensayo con cambios

| Control | Evidencia |
|---|---|
| Captura inicial del laboratorio | 88 FAQ, incluida una transitoria, y 227 secciones. Las otras cuatro colecciones estaban vacías. Los seis flujos BSON de `mongodump` coincidieron con la lectura de 315 documentos. |
| Rechazo de una entrada incompleta | El validador rechazó al operador sin nombre con el código 121. Tras abortar la transacción quedaron cero documentos en el destino. |
| Retorno con el operador corregido | 87 FAQ, 227 secciones, un operador, una sesión, dos eventos y una memoria. Los 319 documentos coincidieron con el estado posterior a los cambios, salvo los vectores reconstruidos. El segundo juego de seis flujos BSON también coincidió con ese estado. |
| Conservación de cambios | Se conservaron las ediciones de `FAQ-DEVO-001` y `POL-DEVO-001#1`. La FAQ temporal eliminada no reapareció. Un intento posterior de restaurar sobre el destino poblado se rechazó. |
| Búsqueda | Los siete índices se encontraron en estado `READY` y consultables. En las cuatro colecciones con índice vectorial se recuperó el documento de control entre los tres primeros al buscar con su propio vector. Este control verifica la indexación y no mide la relevancia de preguntas nuevas. |
| Pruebas de migración | 30/30 en Python, separadas de las pruebas de carga del corpus. |
| Integración Java | 13/13 en el entorno restaurado. Siete de [permisos](../src/test/java/cloud/bigfito/rag/SeguridadRf09IT.java), cinco de [fuentes y catálogos](../src/test/java/cloud/bigfito/rag/FuentesIntegracionIT.java) y una de [recuperación tras interrupción](../src/test/java/cloud/bigfito/rag/RecuperacionCatalogoIT.java). |

Los flujos de respaldo se compararon en memoria por identificador y representación BSON. La restauración partió de la lectura actual de las colecciones de prueba. Este ensayo no certifica la recuperación de un archivo de respaldo externo ni la duración de una ventana real de corte.

## Segunda restauración del corpus original

Se preparó una réplica desechable nueva con el contenido del M10 sin ediciones de control y las cuatro colecciones operativas vacías. Se conciliaron seis flujos BSON con los 314 documentos, se reconstruyeron los vectores y se verificaron de nuevo los siete índices. El [verificador del corpus](../knowledge-base/carga/verificar_mongodb.py) terminó con **cero errores** al usar `--skip-repeat`. El texto y los metadatos coincidieron con los PDF. La conciliación final confirmó las mismas 87 FAQ y 227 secciones.

| Modalidad | Aciertos en la réplica restaurada | Referencia local de 8C |
|---|---:|---:|
| Texto | 8/10 | 8/10 |
| Semántica | 10/10 | 10/10 |
| Híbrida | 9/10 | 9/10 |

La [referencia local](OLA-8-AVANCE.md#recuperación-y-relevancia) utiliza las mismas diez preguntas del verificador. Esta medición es independiente de las treinta preguntas de RF-41. Las dos restauraciones se hicieron en réplicas distintas. Se retiraron los contenedores, las redes, los volúmenes y la copia temporal del corpus. El inventario de Atlas se mantuvo sin cambios.

## Preparación del traslado

1. Mantener la opción B de 8D. Los vectores de títulos y memorias permanecen bajo cálculo local. Solo el conocimiento usa `autoEmbed` en Atlas.
2. Antes de la ventana de traslado, repetir el inventario de ambos entornos. La lectura de 8D registró 12 operadores, cuatro sesiones, 22 eventos y una memoria locales. Son referencias históricas sujetas a cambios y caducidad.
3. Acordar la ventana de suspensión de escrituras y el presupuesto específico de las verificaciones posteriores. Confirmar que los accesos se limitan al clúster previsto y que la aplicación conserva sus permisos mínimos.
4. En el corte autorizado, suspender las escrituras, comparar las lecturas actuales en memoria y conciliar el resultado de la sincronización. Si hay diferencias sin explicar, detener el cambio de perfil y mantener el entorno actual.

En 8F no se aprovisionaron recursos de nube. Se mantuvo el [límite incremental de 5 USD](8E-EVALUACION.md#comparación-operativa-y-presupuesto) para la ola. El responsable descartó la conciliación de facturación en el [cierre de 8H](8H-VERIFICACION.md#configuración-y-cierre).

## Cómo reproducir las comprobaciones

Ejecutar estas pruebas en PowerShell desde la raíz del proyecto. Las herramientas de migración usan Python 3.13 y un entorno virtual independiente.

```powershell
uv venv --python 3.13 target/venv8f
uv pip install --python target/venv8f/Scripts/python.exe -r migration/requirements.txt
target/venv8f/Scripts/python.exe -B -m unittest discover -s migration/tests
```

Para el ensayo de integración, utilizar una réplica desechable `rs0` sin otros escritores ni volúmenes del proyecto en uso. Vincular los servicios a la interfaz local en puertos alternativos. Preparar `wellmart` con los scripts 01, 04, 07 y 08 de [MongoDB](../data-models/mongodb-model/) en modo local. Dejar `wellmart_prueba` vacía. Preparar el esquema y los permisos de [PostgreSQL](../data-models/postgresql-model/) en el laboratorio. El destino debe estar aislado incluso tras un error de red o de validación.

El ejemplo recibe el cliente local ya autenticado con `directConnection=True`, `tz_aware=True` y host `127.0.0.1` en un puerto diferente de 27017. El argumento `corpus` contiene las listas `faq` y `policy` del piloto sin vectores manuales y sin el identificador transitorio `FAQ-DEVO-999`. Ejecutar las tres funciones en el mismo proceso. No introducir secretos en el código ni en los argumentos.

```python
from migration.tests.escenario_reversion import preparar, cambiar, probar

def verificar_retorno(cliente_local, corpus, puerto_embeddings):
    origen = cliente_local.wellmart_prueba
    destino = cliente_local.wellmart
    preparar(origen, corpus)
    cambiar(origen)
    return probar(origen, destino, puerto=puerto_embeddings)
```

El [escenario](tests/escenario_reversion.py) agrega una FAQ temporal, la elimina y edita una FAQ y una sección. Introduce un operador ficticio, una sesión, un turno de dos eventos y una memoria. Omite los vectores operativos para probar su regeneración. La prueba de rechazo quita el nombre del operador antes de restaurar y comprueba que MongoDB rechace la transacción por esquema. A continuación corrige el operador y repite la operación. Las pruebas unitarias también cubren el caso de vectores operativos válidos que deben permanecer intactos.

El [procedimiento de migración](MIGRATION-TO-ATLAS.md#5-estrategia-de-reversión-al-entorno-local-sin-pérdida-de-cambios) mantiene el origen local disponible y compara los datos vigentes de ambos extremos en memoria. La doble lectura en memoria detecta diferencias observables y requiere detener escrituras. Si la caducidad altera el inventario, se debe conciliar el cambio antes de reintentar.
