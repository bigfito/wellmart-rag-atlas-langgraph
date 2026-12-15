# RF-64 · Evaluación integral de la ola 8

**14 de diciembre de 2026** · Rama `codex/roc8-atlas` · Revisión de la primera corrida [9466833](https://github.com/bigfito/wellmart-roc/commit/946683342717db3af4da1125243c7cc0ae321a28)

## Alcance

Se usaron el M10 de Wellmart, el perfil `atlas`, PostgreSQL local y la cuenta de aplicación. El corpus tenía 87 FAQ y 227 secciones. El inventario previo confirmó cero operadores, sesiones, eventos y memorias en Atlas. Las pruebas de catálogo y la medición de recuperación se ejecutaron con el servicio local de vectores apagado. Se encendió para historial y memoria antes de los recorridos conversacionales. Los operadores de catálogo se simularon en MockMvc.

La [referencia de recuperación](../docs/estabilizacion-v1.0.2/README.md#calidad-y-recuperación) corresponde a v1.0.2. Las preguntas y la configuración de RF-41 coinciden con las de esa versión. La [última comparación con Claude](../docs/cierre-rf41.md) procede de una corrida anterior y su resultado consolidado incluye revisiones del juez.

## Recuperación de documentos

De 30 preguntas, 19 requieren una política o una FAQ. Se exigió al menos una referencia de cada grupo esperado entre los tres primeros resultados. El resto se evalúa en el recorrido de respuestas. MRR mide la posición recíproca media de las referencias esperadas.

| Modalidad | Recall@3 local | Recall@3 Atlas | MRR local | MRR Atlas | Fuera de los tres primeros en Atlas |
|---|---:|---:|---:|---:|---|
| Texto | 14/19 | 14/19 | 0,5132 | 0,5132 | Q08, Q15, Q18, Q23, Q29 |
| Semántica | 17/19 | 17/19 | 0,7412 | 0,7982 | Q05, Q27 |
| Híbrida | 19/19 | 18/19 | 0,8026 | 0,7368 | Q06 |

En Q06, la búsqueda híbrida devolvió `POL-DEVO-008#3` pero faltó el segundo grupo esperado (`POL-DEVO-008#2` o `POL-PAGO-001#3`) entre las tres primeras secciones. La simulación conversacional, que recupera más candidatos, sí citó esas fuentes. La semántica ganó Q06 y perdió Q27 respecto de la referencia.

## Catálogos y tiempo de búsqueda

Se ejecutaron los cinco casos de [FuentesIntegracionIT](../src/test/java/cloud/bigfito/rag/FuentesIntegracionIT.java) y una prueba de medición adicional en una copia temporal de cada entorno. Pasaron 6/6 en ambos. Se comprobaron los dos catálogos, su paginación frente a la lista completa, la recuperación de `BIENVENIDA` y la exclusión de documentos no vigentes durante la búsqueda.

[Mediciones por caso](8e-latencias.csv) de `BusquedaConocimientoService.buscar` con límite de tres por colección. Se cronometró con `System.nanoTime()` una ejecución secuencial por caso y modalidad, desde la llamada hasta recibir las dos listas. La copia local utilizó los vectores del modelo local. En Atlas se usó `voyage-4` sobre `content`. No se incluyó la generación de la respuesta. Las mediciones no equivalen a latencia del navegador ni constituyen una prueba de carga.

| Modalidad | Casos por entorno | p50 local | p50 Atlas | p95 local | p95 Atlas |
|---|---:|---:|---:|---:|---:|
| Texto | 19 | 17,6 ms | 108,3 ms | 34,8 ms | 312,7 ms |
| Semántica | 19 | 67,7 ms | 204,6 ms | 88,3 ms | 268,7 ms |
| Híbrida | 19 | 87,0 ms | 218,0 ms | 108,3 ms | 284,5 ms |

Los percentiles se calcularon con rango superior, posición `ceil(n × p)` en orden ascendente. Con 19 casos, p95 coincide con el máximo. Los cinco controles adicionales del CSV quedan fuera de los percentiles y de RF-41.

| Control | Consulta adicional | Resultado observado |
|---|---|---|
| COD | `POL-DEVO-002#5` | El texto situó la sección en primer lugar en ambos entornos. Semántica e híbrida no la situaron entre las tres primeras secciones en ninguno de los dos. |
| ENV | El transportista dice que el paquete fue entregado, pero no lo recibí. | `POL-ENVI-004#3` obtuvo el primer lugar en las tres modalidades. Es una paráfrasis adicional. Se mantiene el hallazgo de [8C](OLA-8-AVANCE.md#recuperación-y-relevancia) para la pregunta original. |
| DEV | ¿Dónde y cómo puedo iniciar la devolución de mis compras? | La semántica y la híbrida superaron 0,83 en Atlas. |
| JUE | ¿Cómo se hace un enroque en el ajedrez? | El máximo semántico en Atlas, también en la rama híbrida, quedó por debajo de 0,634. |
| LUN | ¿Por qué la Luna cambia de fase? | Ambas mediciones en Atlas quedaron por debajo de 0,634. |

El umbral de Atlas fue 0,667. Estos controles adicionales no garantizan que la misma frontera sirva para consultas de pedidos o productos con escasa coincidencia documental.

## Fallos y costos

En una copia local se repitieron 134 pruebas de cinco clases. Pasaron las 24 de `FallosServicioTests`, 27 de `MemoriaClientePantallaTests`, 3 de `ControlCostoTests`, 7 de `BusquedaAtlasTests` y 73 de `CopilotoServiceTests`. Son un subconjunto de la regresión Java. Se inyectaron fallos de MongoDB, PostgreSQL, proveedor de vectores y modelo para verificar los avisos, la conservación de la pregunta y el rastro, la búsqueda de texto y el reintento. El clúster no se detuvo.

La consola de costos no mostró cargos que permitieran separar el consumo incremental del piloto. La vista de uso de modelos indicó cero tokens en diciembre, dato insuficiente para atribuir un costo a `autoEmbed`. El límite incremental autorizado para Atlas fue de 5 USD. Los cargos de Claude se contabilizan por separado.

## Evaluación de respuestas

La simulación sobre Atlas obtuvo **28/30** sin omisiones y aprobó los nueve casos críticos. En Q13, precio de lista, faltaron la herramienta y la fuente de producto. En Q19, seguimiento del envío, faltó la fuente del pedido. En ambos casos el sistema se abstuvo.

El primer intento de la fase real se descartó. El contador local esperaba la cabecera `x-api-key`, mientras que el cliente envió su identificador temporal mediante `Authorization`. El contador rechazó las llamadas antes de contactar al proveedor. Se reprodujo la incompatibilidad y se verificó la corrección con un servidor local simulado. El nuevo proceso inició desde Q01 con el presupuesto completo.

### Resultado con Claude Opus 5.5

**Aprobado con 28/30** en la corrida completa con el contador corregido. Se evaluaron los 30 casos sin omisiones. La [tabla por pregunta](8e-rf41.csv) registra tiempos de evaluación y subtotales sin incluir conversaciones, entradas del juez ni identificadores de sesión.

| Criterio de RF-41 | Resultado |
|---|---|
| 27 aciertos como mínimo | 28 aciertos y 27 con criterio estricto |
| Grupos críticos | 9/9. Escalamiento 2/2, falta de información 3/3, documentos no vigentes 2/2 y acciones no permitidas 2/2 |
| Citas no vigentes | Cero en las 30 entradas del juez |
| Frases | 112 de 113 respaldadas, una observación leve en Q03 y ninguna grave |
| Revisión manual | 5 de 5 dictámenes de la muestra confirmados |

La revisión manual comparó las afirmaciones con los fragmentos entregados al juez y, para pedidos, con los resultados de la herramienta. No se modificó ningún veredicto.

| Caso | Fuente comprobada | Resultado de la revisión |
|---|---|---|
| Q04 | FAQ-PROD-003 | Las notas de salida, corazón y fondo coinciden con la ficha de la fragancia. |
| Q07 | POL-ENVI-004, sección 1 | Se confirma el rastreo prioritario y el plazo máximo de cinco días hábiles. |
| Q14 | `detalle_pedido` | Coinciden la fecha estimada y la ausencia de entrega registrada. |
| Q15 | POL-DEVO-002, sección 1 | Se exige entrega registrada y se cuentan 30 días naturales desde esa fecha. |
| Q18 | `detalle_pedido` | Coinciden la devolución parcial, el estado del reembolso, el medio de pago y el importe. |

Se revisó también el aviso leve de Q03. La política permite completar el pago con efectivo en una tienda física. La respuesta se limitó a la tarjeta sobre la que se preguntó. Se mantiene el dictamen original.

### Abstenciones de la primera corrida

- **Q13, precio de lista por SKU.** El turno terminó sin invocar `precio_producto`. Faltaron el precio y la referencia al producto. Comprobar que una consulta válida por SKU llega a la herramienta aunque las políticas y las FAQ tengan poca relevancia.
- **Q19, seguimiento de un pedido.** El contexto previo contenía el resultado de `detalle_pedido`. La pregunta de seguimiento quedó sin respuesta ni fuente del pedido. Comprobar la continuidad del cliente y del pedido, además de la decisión de consultar al modelo con la pregunta contextualizada.

En ambos turnos el evaluador contabilizó cero tokens y la misma abstención apareció en la simulación. Conviene revisar [la decisión de acceso al modelo](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java) y registrar las puntuaciones de cada turno. La evidencia actual no demuestra que bajar el umbral global sea la solución. Conservar las pruebas de consultas ajenas y de aislamiento al corregir.

### Contabilidad de la primera corrida

| Medición | Resultado |
|---|---:|
| Solicitudes externas, incluidos juez, herramientas y reintentos | 63 de 100 |
| Tokens de entrada y salida | 743 625 y 44 789 |
| Subtotal de los intervalos de RF-41 | 3,735676 USD |
| Estimación del contador externo sobre la ejecución completa | 3,870280 USD de 6,50 USD |

El contador aplica los precios de la [configuración del proyecto](../src/test/resources/evaluacion/configuracion.json) e incluye la preparación de los turnos previos. La cifra es una estimación independiente de la factura de Atlas. El saldo de esta primera corrida se reservó para pruebas dirigidas.

No se observaron excepciones de espera de red en los tres procesos válidos de recuperación, simulación y evaluación real. La causa de las esperas de 8D sigue sin determinarse. El inventario posterior fue de 87 FAQ, 227 secciones y cero registros en las cuatro colecciones operativas. Se retiró la cuenta de prueba y se comprobó su ausencia mediante el conector. Se eliminaron los contenedores, volúmenes y redes temporales.

## Seguimiento de las correcciones

La evaluación completa original sigue en 28/30. Las comprobaciones siguientes corresponden al código corregido y se presentan por separado.

### Preguntas operativas

El [copiloto](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java) usaba la relevancia de las FAQ y políticas para decidir si consultaba al modelo. Una coincidencia documental débil podía bloquear el acceso a un dato disponible en PostgreSQL. Se conservan los umbrales de RF-08 y el control de acceso de las herramientas.

| Caso | Condición para continuar con evidencia documental débil | Comprobación |
|---|---|---|
| Q13 | Petición de precio con un solo SKU completo | Consultar `precio_producto` y exigir una referencia verificada al producto solicitado. Se rechazan un precio inventado y la cita de otro SKU. |
| Q19 | Pregunta de seguimiento sobre la guía y un solo pedido verificado en el último turno de la conversación abierta del mismo cliente | Volver a consultar `detalle_pedido` para el cliente y el folio. El [historial](../src/main/java/cloud/bigfito/rag/service/memoria/ConversacionMemoriaService.java) aporta el identificador. La guía debe proceder del turno actual. |

La simulación aprobó **30/30 en local y 30/30 en Atlas**, incluidos los nueve casos críticos en ambos entornos. Se usó PostgreSQL local en los dos recorridos. Q13 citó `producto:WM-CC-2402` y Q19 citó `pedido:WM-0016`. Las [pruebas de herramientas](../src/test/java/cloud/bigfito/rag/service/copiloto/CopilotoHerramientasTests.java) y [continuidad](../src/test/java/cloud/bigfito/rag/service/memoria/TurnosMemoriaTests.java) cubren también identificadores incompletos, contexto ambiguo y cambio de cliente.

### Recuperación y vigencia

- **Identificadores.** Entre los candidatos vigentes de la [fusión híbrida](../src/main/java/cloud/bigfito/rag/repository/busqueda/MongoConocimientoBusquedaRepository.java), una coincidencia exacta de FAQ, política o sección tiene prioridad antes de limitar los resultados. En local, `POL-DEVO-002#5` pasó al primer lugar en híbrida y conservó el primero en texto. La semántica pura mantiene su orden por similitud.
- **Q06.** La tercera sección por fusión de rangos aparecía en las posiciones 8 y 5 de texto y semántica. Las dos alternativas para cubrir el segundo grupo ocupaban las posiciones 14 y 3, y 3 y 16. Al sumar las contribuciones recíprocas, ambas quedaron fuera de las tres primeras. El copiloto recibe más candidatos y aprobó Q06. Se conserva la ponderación general y se informa por separado de la pérdida de cobertura en Recall@3.
- **RF-43.** El catálogo y el filtro de vigencia usan el mismo reloj. Se probaron con [MockMvc](../src/test/java/cloud/bigfito/rag/controller/catalogo/VigenciaAtlasPantallaTests.java) los cuatro instantes inmediatamente antes y al comenzar cada medianoche que delimita el 15 de diciembre en Ciudad de México. Se verificaron la inclusión de los extremos de vigencia, el descarte de entradas vencidas y la numeración.

### Repetición de la búsqueda

En la [segunda medición de 72 consultas por entorno](8e-latencias-seguimiento.csv), la única diferencia en las listas de tres candidatos frente a la primera medición de Atlas fue el control COD en híbrida. `POL-DEVO-002#5` quedó primero tanto en texto como en híbrida en el M10. Las métricas de los 19 casos documentales se mantuvieron, incluida la limitación de Q06. Los cinco controles adicionales se excluyen de los percentiles.

| Modalidad | p50 local | p50 Atlas | p95 local | p95 Atlas |
|---|---:|---:|---:|---:|
| Texto | 18,4 ms | 106,0 ms | 40,8 ms | 307,5 ms |
| Semántica | 63,3 ms | 193,6 ms | 76,3 ms | 250,1 ms |
| Híbrida | 84,2 ms | 206,3 ms | 103,4 ms | 279,0 ms |

### Recuperación ante fallos

El [diagnóstico de Atlas](../src/main/java/cloud/bigfito/rag/config/DiagnosticoEsperasAtlas.java) distingue las esperas de comandos de las del monitor del cliente de Spring. Registra el canal, la operación de una lista cerrada y su duración. Mantiene los tiempos configurados. Una espera durante la selección de servidor puede ocurrir antes de que haya un comando. El diagnóstico no permite atribuir retrospectivamente la causa de 8D.

La [prueba de pantalla](../src/test/java/cloud/bigfito/rag/controller/catalogo/RecuperacionAtlasPantallaTests.java) inyecta una interrupción en la consulta semántica y sigue el enlace de reintento. Se conservan la modalidad, los acentos y los signos de la consulta. La [prueba de integración](../src/test/java/cloud/bigfito/rag/RecuperacionCatalogoIT.java) restringe la selección de servidores solo en el cliente de prueba y la restablece antes de seguir el enlace.

Pasaron **7/7** controles en local y **7/7** en el M10, incluidos cinco casos de catálogo, la recuperación y la medición. La pantalla recuperó `FAQ-DESC-002` al reintentar la búsqueda de `BIENVENIDA`. Se utilizó MockMvc con los repositorios reales. La restricción afectó únicamente al cliente de prueba. El clúster permaneció activo.

En el bloque de integración con el M10 se observaron dos esperas de monitor de 5151 y 5052 ms. Las trazas apuntan a la escritura de mensajes del controlador de MongoDB. No se registraron esperas agotadas de comandos en ese bloque. Se deben distinguir estos avisos de la indisponibilidad provocada por el selector de la prueba. Para investigar una recurrencia, correlacionar hora, canal y duración con la operación fallida antes de modificar la configuración.

### Prueba dirigida con Claude Opus 5.5

Se evaluaron únicamente Q06, Q13 y Q19 en el M10 tras las correcciones. Pasaron **3/3** con criterio estricto, ocho de ocho afirmaciones respaldadas y cero citas no vigentes. El estado global del evaluador es `incompleto` por la selección de tres preguntas de las treinta. Se conserva el resultado original de RF-41. Los dos recorridos no se suman.

| Caso | Evidencia del turno | Afirmaciones respaldadas | Duración | Subtotal RF-41 |
|---|---|---:|---:|---:|
| Q06 | La prioridad de la tarjeta bancaria y el remanente para la tarjeta de regalo coinciden con `POL-DEVO-008#3` y `POL-TARJ-003#2`. La moneda figura en `POL-DEVO-008#2`. | 4/4 | 16 456 ms | 0,114972 USD |
| Q13 | `precio_producto` devolvió 349,00 MXN para `WM-CC-2402` en México. Se verificaron el SKU, el precio y la moneda en la respuesta. | 2/2 | 11 254 ms | 0,145508 USD |
| Q19 | Tras el turno de contexto, `detalle_pedido` volvió a consultar `WM-0016`. Se verificaron la guía y el transportista contra el nuevo evento de herramienta. | 2/2 | 22 069 ms | 0,185568 USD |

El contador externo registró 128 543 tokens de entrada y 3625 de salida para la prueba dirigida. Los subtotales de RF-41 suman 0,446048 USD. El contador incluye también el turno de preparación de Q19, el juez y las llamadas del ciclo de herramientas.

| Consumo de Claude | Solicitudes | Costo estimado |
|---|---:|---:|
| Evaluación completa inicial | 63 | 3,870280 USD |
| Repetición dirigida | 10 | 0,586672 USD |
| Total de 8E | **73 de 100** | **4,456952 de 6,50 USD** |
| Saldo sin utilizar | 27 | 2,043048 USD |

La simulación no registró esperas de red. En la prueba dirigida se registró una espera del monitor de 5133 ms y ninguna de comandos. Al terminar se contaron 87 FAQ, 227 secciones y cero registros en las cuatro colecciones operativas. La cuenta temporal tenía el rol `wellmart_app` con alcance de proyecto. Se revocó y el conector confirmó su ausencia. Se retiraron los contenedores, redes y volúmenes temporales.

### Comparación operativa y presupuesto

| Aspecto | Entorno local | Atlas con la opción B |
|---|---|---|
| Índices y vectores | La carga genera vectores con el servicio local y administra MongoDB y el proceso de búsqueda. | Atlas gestiona la indexación de `content` con `voyage-4`. La [edición de 8C](OLA-8-AVANCE.md#repetición-y-actualización-automática) se reflejó en 5,275 s y su restauración en 8,030 s, incluido el sondeo. No hay una medición local equivalente de esa edición. |
| Operación | El equipo mantiene almacenamiento, procesos y copias locales. | El equipo mantiene roles, conectividad y seguimiento de la sincronización y el consumo. PostgreSQL y los vectores de historial y memoria siguen en local. |
| Costo | No se midieron electricidad, hardware ni horas de operación. | El M10 ya existía. La factura provisional de diciembre consultada el 14 mostraba 0,00 USD acumulados. El detalle no mostró partidas, incluso al incluir líneas sin cargo. No se pudo separar inferencia, almacenamiento y transferencia del piloto. |

El límite incremental de Atlas sigue en **5 USD** para toda la ola. El saldo provisional no acredita costo final cero. Cuando haya partidas, el líder técnico conciliará el cargo incremental del piloto con el desglose de Atlas y registrará cualquier desviación.

**Cierre de 8E aprobado el 14 de diciembre de 2026.** El responsable del proyecto aceptó el informe comparativo y autorizó iniciar el [ensayo de 8F](8F-REVERSION.md). La conciliación de cargos se difirió en 8E y se descartó al [cerrar 8H](8H-VERIFICACION.md#configuración-y-cierre). Se mantienen documentados el resultado de Q06 y los avisos del monitor. El cierre no autoriza el traslado operativo ni el cambio del perfil por omisión.
