# 10B · Segunda ejecución en Atlas · Diagnóstico del M10

**15 de diciembre de 2026 · Control de estabilidad fallido.** El M10 quedó activo con el corpus verificado. La búsqueda híbrida de políticas volvió a fallar tras 12 vueltas medidas completas. Esta etapa terminó antes del cambio de nivel. El [control posterior en M20](10B-M20.md) documenta la actualización del mismo clúster y la repetición de las sondas.

## Despliegue e identidad

El 15 de diciembre de 2026 a la **01:17:26 de Ciudad de México** (07:17:26 UTC), Atlas registró el alta de `bigcluster-langgraph` en el proyecto de ensayo `02-PRJ-SA-LANGGRAPH`. Su identificador es `6b20e986037c8ffd4dcf554c`. Este despliegue es distinto del que se [eliminó a las 00:39:58](10B.md#cierre-confirmado). El [operador](terraform/operator10b.py) verifica la etiqueta, el identificador y el proyecto antes de actuar sobre el destino.

Terraform creó el clúster, el acceso desde una IP, un rol y dos usuarios. Atlas confirmó un M10 de tres nodos con MongoDB 8.0.40 en GCP `CENTRAL_US`. El disco admite crecimiento automático y el cómputo permanece fijo. A la 01:38:21 el clúster ya figuraba en `IDLE`. Los planes posteriores devolvieron cero altas, cambios y bajas.

**Límite de uso** · 17 de diciembre de 2026 a la 01:17:26 de Ciudad de México (07:17:26 UTC). Se programó una comprobación local de cierre con unas tres horas de margen. Depende del equipo, de Codex y de la sesión de PowerShell con las credenciales en memoria. Atlas no tiene una baja automática garantizada por esa comprobación. Conservar el estado de Terraform y el vínculo local hasta verificar la baja.

## Contenido de `wellmart`

- La [preparación](terraform/prepare.py) reconstruyó 87 FAQ y 227 secciones de políticas desde 60 PDF del repositorio. Las huellas SHA-256 del BSON ordenado por `_id` coincidieron con el corte de 10B antes y después de la carga. Se añadió la política vencida `POL-TEST-999#1` para probar los filtros. Se evitó toda lectura del clúster original.
- El [control de carga](evidencia/etapa-2/carga.txt) confirmó siete colecciones, 19 índices ordinarios adicionales a `_id` y el borrado transaccional del cliente sintético de prueba. El [inventario de la 01:42:21](evidencia/etapa-2/inventario.json) dejó vacías las cinco colecciones ajenas al corpus. Verificó tres índices TTL y siete de Search y Vector Search en `READY` y consultables en ese instante.
- Tras escribir el inventario, el operador intentó ejecutar por error la comprobación de cierre propia del aprovisionamiento. Se corrigió esa ruta y se añadió una prueba de regresión. Al repetir la preparación, la comprobación de metadatos `list_search_indexes` recibió el [código 125, CommandFailed](https://www.mongodb.com/docs/manual/reference/error-codes/). El conector de Atlas también agotó la espera al listar los índices de `customer_memory`. Se limitó a 45 s cada operación futura de preparación con [`timeoutMS` de PyMongo](https://www.mongodb.com/docs/languages/python/pymongo-driver/current/connect/connection-options/csot/).

## Control de lectura

La [sonda Java](../src/test/java/cloud/bigfito/rag/ola10/Atlas10B.java) usa un solo trabajador. Una vuelta ejecuta un ping y después una lectura por identificador y tres búsquedas en cada colección. La pregunta fija es «¿Cuánto tiempo tengo para devolver un producto comprado en Wellmart?». La consulta de control por identificador recupera directamente la política vencida. La exclusión por vigencia se comprueba por separado en el servicio.

Los tiempos son de extremo a extremo en el cliente. El primer ping puede incluir la conexión. El límite de lectura del socket es de 18 s y el tiempo total puede incluir también la apertura de otra conexión. Las sondas se ejecutaron sin PostgreSQL, WSL, LangGraph, reserva de turnos ni escritura de historiales.

## Resultado de las dos primeras sondas

Las seis operaciones básicas respondieron. **Las doce búsquedas agotaron el tiempo de lectura** con `MongoSocketReadTimeoutException`. Cada columna corresponde a una JVM independiente. Las horas son locales del 15 de diciembre, los CSV usan UTC y los tiempos de la tabla están en milisegundos.

| Operación | [Inicio 01:48:07](evidencia/etapa-2/sonda-1.csv) | [Inicio 01:50:56](evidencia/etapa-2/sonda-2.csv) |
|---|---:|---:|
| Ping | 4 420 | 648 |
| FAQ por identificador | 485 | 676 |
| FAQ texto | 18 018 | 18 020 |
| FAQ vectorial | 18 912 | 18 437 |
| FAQ híbrida | 22 100 | 18 384 |
| Política por identificador | 2 174 | 535 |
| Política texto | 18 005 | 18 003 |
| Política vectorial | 20 351 | 18 618 |
| Política híbrida | 19 711 | 18 215 |

Un tiempo de espera agotado indica que el cliente dejó de esperar. Se desconoce si el servidor completó la consulta más tarde. Por eso los valores de las búsquedas fallidas no sirven para estimar el p95 de respuestas correctas.

## Recuperación temporal

La [tercera sonda](evidencia/etapa-2/sonda-3.csv) comenzó a la 01:53:46, después de que el conector volviera a mostrar ambos índices de FAQ como consultables. Las tres búsquedas de FAQ agotaron la espera. A partir de la 01:54:41 las tres búsquedas de políticas devolvieron diez resultados cada una. Texto tardó 1 309 ms, vectorial 1 071 ms e híbrida 416 ms. Las colecciones se consultaron en momentos distintos, por lo que esta vuelta por sí sola no demuestra un problema exclusivo de FAQ.

La [cuarta sonda](evidencia/etapa-2/sonda-4.csv), a la 01:55:10, completó las nueve operaciones. Las búsquedas de FAQ tardaron 539 ms en texto, 1 240 ms en vectorial y 972 ms en híbrida. Las de políticas tardaron 317, 500 y 1 006 ms, respectivamente. Se mantuvieron la consulta, los índices, el nivel del clúster y el límite de lectura. Esta recuperación permitió iniciar la serie secuencial.

## Métricas del primario

Se consultaron las métricas de [proceso](https://www.mongodb.com/docs/api/doc/atlas-admin-api-v2/2025-02-19/operation/operation-getgroupprocessmeasurements) y [disco](https://www.mongodb.com/docs/api/doc/atlas-admin-api-v2/2024-08-05/operation/operation-getgroupprocessdiskmeasurements) con granularidad solicitada de un minuto. La [serie conservada](evidencia/etapa-2/primario.csv) mantiene las horas de cada muestra y las unidades de Atlas. Hay huecos y desfases entre indicadores. Se muestran observaciones puntuales, sin interpolar.

| Hora local | Momento | CPU en espera de E/S, normalizada | Memoria disponible (KB) | Intercambio usado (KB) |
|---|---|---:|---:|---:|
| 01:38:34 | Carga | 14,92 % | 1 027 096 | 3 352 |
| 01:43:17 | Antes de la primera sonda | 86,91 % | 159 092 | 13 640 |
| 01:48:27 | Primera sonda | 90,34 % | 151 148 | 209 980 |
| 01:51:32 | Segunda sonda | 83,94 % | 274 404 | 343 116 |
| 01:54:43 | Tercera sonda | 79,10 % | 329 956 | 305 316 |
| 01:55:42 | Serie secuencial | 28,75 % | 172 164 | 307 388 |

La cola global fue cero a la 01:49:20 y a la 01:51:41. En la partición de datos, las muestras de la 01:49:33 y la 01:51:32 registraron 7,52 y 10,13 IOPS, profundidad de cola de 0,039 y 0,026 y menos del 15 % del espacio utilizado. La espera de E/S del sistema y el aumento del intercambio son compatibles con presión de memoria. Con esta evidencia no se puede atribuir el fallo exclusivamente al disco de datos, al proceso de Search o a la generación de embeddings.

El fallo se reprodujo en búsqueda de texto, que prescinde del embedding de la consulta. Tampoco requirió la reserva D3, el grafo ni los historiales del ensayo anterior. Por tanto, esta incidencia por sí sola no permite descartar D2-C ni D3-C.

## Serie secuencial y decisión para B12

**El M10 recuperó el servicio durante un intervalo breve. Volvió a fallar con un solo trabajador.** La [serie](evidencia/etapa-2/serie.csv) empezó a la 01:55:19 en una JVM nueva. Completó la vuelta inicial, cinco calentamientos y **12 de las 30 vueltas medidas**. En la decimotercera, la búsqueda vectorial de políticas tardó 6 435 ms. La híbrida siguiente agotó la espera a los 18 009 ms. El banco se detuvo con 170 operaciones correctas y una fallida. En la consulta de métricas de la 01:57:21, el último dato disponible de espera de CPU por E/S correspondía a la 01:55:42. Falta una muestra de ese indicador durante el último fallo.

Las medianas de las doce vueltas medidas completas describen únicamente el intervalo anterior a la interrupción. Las dos últimas consultas de la vuelta fallida se informan por separado para evitar que queden ocultas al resumir la serie.

| Colección | Texto (ms) | Vectorial (ms) | Híbrida (ms) |
|---|---:|---:|---:|
| FAQ | 210,24 | 221,22 | 229,93 |
| Políticas | 79,44 | 230,68 | 290,47 |

**Mantener D2-C y D3-C en revisión.** [El generador del informe](poc/resultados_sonda.py) rechaza la serie incompleta. No hay un p95 válido para esta ejecución, ni una nueva validación de las citas y la vigencia de B3, ni una medición del presupuesto de +500 ms de B12.

Recomiendo probar el mismo corpus y la misma consulta en M20, previa revisión del cambio. En la [guía de dimensionamiento de MongoDB](https://www.mongodb.com/docs/vector-search/deployment/deployment-options/), la memoria total del nodo pasa de 2 GB en M10 a 4 GB en M20. La comparación permitiría comprobar si mejora la estabilidad con más recursos. El cambio de nivel puede alterar varias características a la vez, así que una mejora por sí sola tampoco demostraría la causa.

1. Conservar el límite de 48 horas del alta original. Si se autoriza el cambio, revisar el plan de Terraform y el control de identidad antes de modificar el nivel. El operador de esta etapa rechazaba modificaciones del clúster.
2. Repetir la sonda y, si pasa, la serie secuencial con la misma consulta y límites. Correlacionar de nuevo con las muestras del primario. Si vuelve a fallar, conservar las horas UTC y las métricas para soporte de Atlas.
3. Reanudar la comparación entre `coste-aislado` y `coste` con un trabajador solo cuando el control sea estable y el proyecto hermano esté detenido. El clon de PostgreSQL 18 se mantuvo apagado durante toda esta etapa. Quedan pendientes las variantes de cuatro trabajadores y la revisión previa a 10C.

## Verificación local

Pasaron 14 pruebas del [operador](terraform/test_operator10b.py), cinco del [lanzador e informes](poc/test_banco.py), tres del [corpus](terraform/test_corpus.py) y doce del [banco Java](../src/test/java/cloud/bigfito/rag/ola10/BancoB12Test.java). Las pruebas comprobaron que los comandos de preparación y sonda validan de nuevo el destino al terminar, que las métricas de disco se consultan en la ruta del primario y que un fallo de la sonda impide arrancar el grafo.
