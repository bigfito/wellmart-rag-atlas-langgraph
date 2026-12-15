# 10A · Contrato interno de turno v2

**Borrador para revisión · 14 de diciembre de 2026** · [Diseño y decisiones](10A-DISENO.md) · [Pruebas previstas](PRUEBAS.md)

**Cambios de v2.** Se sustituye la generación monolítica por una operación por ronda y por pasos separados de autorización y ejecución. La reserva y el cierre corresponden a Java en `agent_execution`. El canal nunca permite escribir en las colecciones. El protocolo está en diseño y se propone validarlo en 10B.

**Destino de datos.** En toda la ola 10, Java usará exclusivamente el perfil `atlas` para MongoDB, incluida la prueba B1–B12. Validar el [destino Atlas aislado](10A-DISENO.md#5-entorno-exclusivo-en-mongodb-atlas) antes de la admisión. Si la identidad del destino no coincide, rechazar el arranque. La dirección de bucle local del canal Java–Python solo describe el transporte entre esos dos procesos.

## 1. Transporte y autoridad

Java inicia una conexión `wss://localhost:8765/v2/turnos` por turno con el subprotocolo obligatorio `wellmart.turn.v2`. La dirección y el puerto son valores locales propuestos. Java corre en el host y Compose publicaría el puerto de Python solo en la interfaz de bucle local. Para la prueba entre procesos se puede elegir un puerto libre de bucle local. El navegador sigue comunicándose únicamente con Spring Boot.

| Control | Regla |
|---|---|
| Autenticación | TLS mutuo con una autoridad de confianza exclusiva del entorno. Validar cadena, vigencia y uso del certificado. Java comprueba el nombre del servidor y Python exige el nombre alternativo URI `urn:wellmart:orquestacion:java` del cliente. Rechazar certificados ausentes, vencidos o de otro entorno antes del primer mensaje. |
| Identidades | Para 10B se proponen identidades efímeras de prueba. Para integración, el entorno proporciona certificados y acceso a las llaves fuera del repositorio. Sin credenciales de servicio válidas el motor LangGraph queda indisponible. |
| Conexión | Ruta exacta, versión negociada y un solo turno por conexión. Rechazar orígenes de navegador, redirecciones, parámetros en la URL y degradación a transporte sin TLS. Sin cookies ni secretos en mensajes. |
| Aislamiento | Python no recibe acceso a MongoDB, PostgreSQL, proveedores del modelo, archivos de entorno ni sesiones del navegador. Java consulta pedidos y productos solo en el [clon de PostgreSQL 18](10A-DISENO.md#6-clon-local-de-postgresql-18) con el rol limitado a vistas. Un destino no validado impide iniciar el turno. |
| Entrada | JSON UTF-8, un objeto por mensaje de texto, hasta 16 KiB después de reunir fragmentos. Sin compresión. Rechazar binarios, claves duplicadas, valores fuera de dominio y campos adicionales. Una petición pendiente por turno y cola de un mensaje más una señal de cierre independiente. |

Java asocia cada conexión a una referencia aleatoria de un solo uso `run` y a un propietario local de la reserva. Comprueba ambos antes de despachar. Los identificadores de sesión, ejecución, turno, operador y cliente permanecen en Java. Conocer `run` por sí solo no permite introducir mensajes en otra conexión.

## 2. Conversación entre procesos

```mermaid
sequenceDiagram
    participant J as Hilo Java
    participant R as Receptor Java
    participant G as Grafo Python
    J->>G: START
    loop Un paso a la vez
        G->>R: STEP con operación
        R->>J: Mensaje en cola del turno
        J->>J: Validar y ejecutar
        J->>G: RESULT con señales
        G->>G: Elegir la arista siguiente
    end
    G->>R: FINISH con desenlace propuesto
    R->>J: Entregar propuesta
    J->>J: Confirmar en Atlas la ejecución y su efecto en el historial
    J-->>G: ACK si el enlace sigue abierto
```

Campos comunes obligatorios en todos los mensajes.

| Campo | Tipo y significado |
|---|---|
| `v` | Entero 2. Otra versión invalida el intercambio. |
| `run` | UUID v4 generado por Java, formato canónico en minúsculas. |
| `seq` | Entero de 0 a 16. `START` usa 0. Cada petición nueva de Python incrementa en uno. Su respuesta usa el mismo número. |
| `type` | Literal de la tabla siguiente. |

| Mensaje | Dirección | Otros campos obligatorios | Efecto |
|---|---|---|---|
| `START` | Java → Python | `remainingMs`, entero positivo hasta 90000 | Inicia una única ejecución del grafo con estado vacío. |
| `STEP` | Python → Java | `op` y los campos que exige la operación en la sección 3 | Solicita un paso sin argumentos de negocio libres. |
| `RESULT` | Java → Python | `op`, `facts`, `remainingMs` | Responde al paso pendiente. Solo se incluyen los hechos de esa operación. |
| `FINISH` | Python → Java | `outcome` | Propone `LOCAL`, `ANSWER` o `ABSTAIN`. Java comprueba la propuesta contra el resultado que conserva. |
| `ACK` | Java → Python | `outcome` | Confirma el desenlace persistido. La pérdida del acuse no altera el resultado. |
| `ERROR` | Cualquiera → contraparte | `code` | Aborta el intercambio. Java arbitra y clasifica el fallo. |
| `CANCEL` | Java → Python | Ninguno | Invalida el trabajo tras confirmar la marca. Python descarta el estado. |

`ERROR` y `CANCEL` usan el número del último paso recibido o emitido por quien los envía, incluido 0. Pueden interrumpir una espera. Si el canal ya no es fiable, Java lo cierra sin esperar confirmación. Python puede reportar `GRAPH`, `LIMIT` o `PROTOCOL`. Solo Java determina el estado visible y persistente.

Java identifica un paso por `(run, seq)` y vincula su contenido completo a esa clave. Una repetición idéntica del último paso resuelto recibe el resultado almacenado con el plazo actualizado. Mientras se procesa, se agrupa con la petición pendiente. Saltos, secuencias anteriores, cambios de operación, ruta o referencia invalidan el canal. No incrementar contadores al reproducir un resultado. Tras el cierre se descartan mensajes tardíos. Una reconexión pública consulta el estado en Java. No se reabre un grafo con el mismo envío.

## 3. Estado y operaciones permitidas

El grafo Python conserva `run`, secuencia, plazo restante, hechos recibidos, ruta y propuesta. Se propone un `StateGraph` con nodos asíncronos, aristas condicionales y fin explícito. El canal se inyecta en el contexto de ejecución. El estado se descarta al terminar, sin persistencia de LangGraph entre turnos. Java conserva consulta, fuentes, resultados, borrador, verificación y propuesta de memoria.

En el adaptador v2, `customer` indica cliente identificado y `history` indica mensajes previos en la vista activa. `RECALL` corresponde al recuerdo con historial. Si se omite `MEMORY`, el grafo trata la señal como `EMPTY`. `proposal` y `escalation` indican decisiones validadas por Java. La ausencia de esos dos elementos permite igualmente cerrar una respuesta respaldada.

Se exige cada campo de `facts` de la fila correspondiente. Las banderas son booleanas y los nombres en mayúsculas son literales. `CONTEXT`, `MEMORY`, `SEARCH`, `LOCAL_REPLY`, `VERIFY` y `REVIEW` se admiten una vez como máximo. Las repeticiones de modelo y herramientas requieren transiciones válidas.

| `op` | Datos que devuelve Java en `facts` | Decisión de LangGraph |
|---|---|---|
| `CONTEXT` | `customer`, `intent` en `LOCAL / OUTSIDE / RECALL / QUERY`, `history` | Primer paso. Si hay cliente, pedir `MEMORY`. Después clasificar la ruta con la intención. |
| `MEMORY` | `memory` en `USEFUL / EMPTY / UNAVAILABLE` | Solo con cliente. Si la lectura falla, excluir recuerdos y conservar el aviso. |
| `SEARCH` | `evidence`, `exact`, `empty`, `dataAllowed`, `toolsAvailable`, `refs` | Para intenciones distintas de `LOCAL`. Resolver según las reglas de abajo. |
| `LOCAL_REPLY` | `kind` en `LOCAL / ABSTAIN` | Java prepara la cortesía, aclaración, redirección o abstención. Proponer ese desenlace. |
| `CALL_MODEL` | `kind` en `FINAL / TOOLS / INSUFFICIENT / TOOL_LIMIT`, `round` entre 1 y 4, `calls` entre 0 y 3, `pending` | `FINAL` conduce a `VERIFY`. `TOOLS` exige validar la primera solicitud pendiente. Los otros dos casos conducen a `FINISH` con `ABSTAIN`. |
| `VALIDATE_TOOL` | `ref`, `allowed`, `category` en `ORDER / PRODUCT / OTHER` | Con autorización, pasar al nodo de pedido o producto correspondiente. `OTHER` siempre se deniega. Una denegación cancela el resto del lote y exige abstención. |
| `EXECUTE_ORDER` o `EXECUTE_PRODUCT` | `ref`, `result` en `OK / EMPTY / DENIED`, `calls` entre 1 y 3 | Con `OK` o `EMPTY`, retirar la referencia y validar la siguiente. Si se completó el lote, volver al modelo. `DENIED` exige abstención. |
| `VERIFY` | `supported`, `citedRefs` | Si hay respaldo, pedir `REVIEW`. Si falta, proponer `ABSTAIN`. |
| `REVIEW` | `proposal`, `escalation` | Java valida la propuesta y evalúa escalamiento. Proponer `ANSWER`. La aprobación de memoria sigue a cargo del operador. |

`refs` y `citedRefs` son arreglos de hasta 32 referencias documentales opacas distintas, de 1 a 64 caracteres alfanuméricos, guion o guion bajo. Las segundas son un subconjunto de las primeras. Los datos y las memorias se acreditan dentro de Java. Una respuesta fundada solo en ellos puede tener `citedRefs` vacío. En la prueba B3 se admiten códigos de la FAQ sintética. Los valores reales se sustituyen por alias locales al turno. Las listas sirven para seguimiento y nunca autorizan una lectura.

### Contrato del ciclo D2

- `STEP` con `CALL_MODEL` requiere `route` en `KNOWLEDGE / MEMORY / DATA`. Se fija en la primera ronda. Ningún otro paso incluye `route`. Cada ronda corresponde a una sola solicitud al proveedor. El contador de rondas se incrementa antes de enviarla. La ejecución automática de herramientas y los reintentos de generación deben estar desactivados en esta ruta.
- `pending` es una lista ordenada de pares `{ref, category}`, con las categorías de la tabla. Solo `TOOLS` admite una lista no vacía. Java genera referencias opacas de un solo uso de hasta 64 caracteres alfanuméricos, guion o guion bajo. Conserva en memoria la relación con turno, ronda, posición, identificador original, nombre y argumentos. Una respuesta ambigua, con solicitudes duplicadas del mismo identificador o estructura inválida produce `MODEL`.
- `VALIDATE_TOOL` y las dos operaciones `EXECUTE_*` requieren únicamente `ref` además de los campos comunes de `STEP`. Java devuelve esa referencia en `facts`. Se valida la cabeza del lote. Solo puede ejecutarse la referencia validada en el paso previo para la categoría autorizada. Cambiar de herramienta, saltarse la validación o reutilizar una referencia con otra secuencia produce `PROTOCOL` antes del efecto.
- Java comprueba otra vez el turno, permisos y saldo antes de iniciar la herramienta. Consume el cupo al autorizar el intento de ejecución, incluso si la consulta devuelve vacío o falla. Si se revocó el permiso antes de admitir el intento se aborta sin ejecutar ni consumir cupo. `DENIED` representa una denegación detectada durante el intento, por ejemplo un pedido ajeno. Jamás se envían al grafo parámetros, datos de pedidos ni texto de la conversación.
- Un lote que no cabe en el saldo de tres llamadas produce `TOOL_LIMIT` y `pending=[]` antes de ejecutar cualquier elemento del lote. La cuarta ronda permite redactar tras tres intentos. No se admite una quinta. Para cada lote completado Java incorpora al historial del modelo la solicitud original y un resultado por identificador, en orden. El asesor no repite el mensaje de usuario. Solo `VERIFY` evalúa un borrador final.
- Si hay cancelación confirmada, plazo agotado o desconexión previa a `FINISH`, invalidar todas las referencias y detener nuevas rondas. Una llamada ya enviada puede haber sido procesada. Los efectos tardíos quedan excluidos.

### Precedencia de las aristas

1. Java clasifica cortesía, capacidades, aclaración y recuerdo sin historia aplicable como `LOCAL`. Van directamente a `LOCAL_REPLY` después de la memoria opcional. El tema ajeno se redirige después de `SEARCH`.
2. Java calcula `evidence` con fuentes vigentes, modalidad, umbral y seguimiento. `exact` indica coincidencia documental vigente. `empty` indica que el conjunto enviado está vacío. `dataAllowed` requiere herramienta disponible y dato solicitado admisible. Cada herramienta vuelve a comprobar el alcance al ejecutarse.
3. Tras descartar tema ajeno, si `dataAllowed` es verdadero elegir `CALL_MODEL` con ruta `DATA`. Si hay memoria útil elegir `MEMORY` como ruta. Si hay evidencia, coincidencia exacta o recuerdo con historia elegir `KNOWLEDGE`. Las demás fuentes válidas se conservan en cada caso. La ruta orienta la respuesta y no concede acceso a herramientas.
4. Para paridad con [la condición actual](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java#L467), una lista vacía con herramientas disponibles aún permite `CALL_MODEL` con ruta `KNOWLEDGE`. Un resultado débil no vacío sin otra base termina en `LOCAL_REPLY` con abstención. Los casos B1 y B2 aíslan la relevancia apagando herramientas y memoria.
5. Java rechaza la generación sin precondiciones y un `ANSWER` sin verificación y revisión. Python nunca envía texto final, contenido de mensajes, argumentos de herramienta, filtros, consultas SQL o MQL ni instrucciones de escritura.

### Ejemplo sintético de pedido

Después de `CONTEXT`, `MEMORY` y `SEARCH`, el grafo elige `DATA`. Cada objeto del arreglo representa un mensaje independiente. Java conserva el pedido y sus datos.

```json
[
  {"v":2,"run":"bee9c555-5566-4be4-8260-a97c170dabe4","seq":4,"type":"STEP","op":"CALL_MODEL","route":"DATA"},
  {"v":2,"run":"bee9c555-5566-4be4-8260-a97c170dabe4","seq":4,"type":"RESULT","op":"CALL_MODEL","remainingMs":84000,"facts":{"kind":"TOOLS","round":1,"calls":0,"pending":[{"ref":"reqA","category":"ORDER"}]}},
  {"v":2,"run":"bee9c555-5566-4be4-8260-a97c170dabe4","seq":5,"type":"STEP","op":"VALIDATE_TOOL","ref":"reqA"},
  {"v":2,"run":"bee9c555-5566-4be4-8260-a97c170dabe4","seq":5,"type":"RESULT","op":"VALIDATE_TOOL","remainingMs":83900,"facts":{"ref":"reqA","allowed":true,"category":"ORDER"}},
  {"v":2,"run":"bee9c555-5566-4be4-8260-a97c170dabe4","seq":6,"type":"STEP","op":"EXECUTE_ORDER","ref":"reqA"},
  {"v":2,"run":"bee9c555-5566-4be4-8260-a97c170dabe4","seq":6,"type":"RESULT","op":"EXECUTE_ORDER","remainingMs":83800,"facts":{"ref":"reqA","result":"OK","calls":1}},
  {"v":2,"run":"bee9c555-5566-4be4-8260-a97c170dabe4","seq":7,"type":"STEP","op":"CALL_MODEL","route":"DATA"},
  {"v":2,"run":"bee9c555-5566-4be4-8260-a97c170dabe4","seq":7,"type":"RESULT","op":"CALL_MODEL","remainingMs":79800,"facts":{"kind":"FINAL","round":2,"calls":1,"pending":[]}}
]
```

Con respaldo, los pasos 8, 9 y 10 son `VERIFY`, `REVIEW` y `FINISH` con `ANSWER`. Si Java detecta una cita inválida sin otro respaldo, el paso 9 es `FINISH` con `ABSTAIN`.

### Contrato de persistencia D3

Java mantiene la relación efímera entre `run` y `agent_execution._id`. Tras reiniciar consulta la [clave de envío y la ejecución persistida](10A-DISENO.md#4-ejecuciones-en-mongodb-atlas) y comprueba de nuevo la titularidad de la conversación. La vigencia de la reserva y la versión esperada se controlan en Java. Quedan fuera del mensaje de Python.

| Resultado interno | Estado en `agent_execution` | Bitácora y canal público |
|---|---|---|
| `LOCAL`, `ANSWER` o `ABSTAIN` | `COMPLETED`, `active=false` | Respuesta válida o controlada y `AGENT_COMPLETED`. |
| Cancelación aceptada | `CANCELLED`, `active=false` | Pregunta única, `TURN_CANCELLED` y `AGENT_CANCELLED`. |
| Fallo confirmado | `FAILED`, `active=false` | `TURN_FAILED` si existe pregunta o se conserva la consulta. `AGENT_FAILED` cuando hay canal. Una reserva huérfana sin pregunta no crea conversación ficticia. |
| Confirmación desconocida | `RECONCILING`, `active=true`, o último estado conocido si no hay acceso | Retener exclusión y consultar estado. Sin acuse terminal hasta confirmar. |

Una actualización terminal exige el propietario del turno o conciliación autorizada, versión coincidente y estado activo. Los efectos se confirman juntos antes de notificar. Un `ACK` perdido se resuelve por lectura. Si una escritura de cancelación aborta de forma demostrable, sigue vigente el estado anterior. El cambio de motor nunca reinicia una ejecución.

## 4. Plazos, fallos y actividad

Valores iniciales de diseño. El plazo de **90 s** deja margen sobre el percentil 95 histórico de 23,87 s y el límite configurado de 60 s para el modelo. Se revisará con mediciones propias del grafo.

| Límite | Aplicación |
|---|---|
| 90 s desde la admisión | Java usa un reloj monotónico. A los 85 s deja de iniciar trabajo y reserva hasta 5 s para el cierre. Si el cierre sigue incierto, entra en conciliación. El plazo limita el trabajo admitido, sin garantizar que un proveedor interrumpa su ejecución. |
| 3 s de conexión y 2 s para recibir la siguiente decisión de Python | Cada espera se acota al saldo restante. Los 2 s empiezan al enviar `START` o `RESULT` y excluyen la ejecución de servicios Java. |
| Modelo hasta 60 s y cliente de embeddings de títulos y memoria hasta 15 s | Límites de [configuración](../src/main/resources/application.yml#L51) acotados al saldo de trabajo. Cada intercambio del ciclo comparte el mismo plazo. Consultas y llamadas bloqueantes deben aceptar un límite o quedar aisladas de efectos tardíos. |
| 16 solicitudes numeradas y 24 superpasos de LangGraph | La ruta válida más larga consume 16 solicitudes, contando 3 de contexto, memoria y búsqueda, 4 de modelo, 6 de validación y herramienta, 2 de verificación y revisión y 1 de cierre. Las decisiones se expresan como aristas. Medir los superpasos reales en B6. |

Un supervisor de Java invalida el permiso de ejecutar nuevos pasos al agotar el plazo o perder el canal. Comprueba la vigencia también dentro del asesor, antes de cada herramienta y antes de persistir. Si la desconexión llega **después** de aceptar `FINISH`, se completa la decisión local aunque falte el acuse. Una cancelación ya confirmada prevalece sobre cualquier error posterior.

| Situación | Tratamiento en Java y respuesta |
|---|---|
| Evidencia insuficiente, cita inválida sin otro respaldo o tope de herramientas | Abstención controlada. Cierre completado, sin presentar como verificado el texto rechazado. |
| `AUTH`, `PROTOCOL`, `LIMIT` o `GRAPH` | Rechazar la operación y cerrar. En fallo de autenticación no se intercambian mensajes. Guardar motivo técnico interno saneado y exponer fallo genérico. |
| `TRANSPORT` o `TIMEOUT` | Descartar borrador, conservar la pregunta cuando proceda y registrar fallo si se puede confirmar. No cambiar de motor durante el turno. |
| `SERVICE` | Fallo de lectura de contexto o búsqueda obligatoria. Impedir la redacción con datos incompletos. Una memoria opcional indisponible sigue su rama específica. |
| `MODEL` | Conservar clasificación de error, rechazo, truncamiento o tiempo agotado del proveedor. Un fallo técnico se distingue de la falta de evidencia. |
| `VECTOR` | Mantener la recuperación específica de RF-63 con `VECTORES_NO_DISPONIBLES` cuando corresponda. El envío en modo texto requiere una acción nueva. |
| `STORE` | Aplicar la [conciliación de D3](10A-DISENO.md#4-ejecuciones-en-mongodb-atlas). No repetir el modelo ni anunciar un cierre ficticio. |

Los códigos son internos y se traducen en Java. Para fallos nuevos del orquestador se propone agregar un motivo de dominio `orchestration_error` y comprobar su lectura junto a los [motivos vigentes](../src/main/java/cloud/bigfito/rag/model/memoria/MotivoFalloTurno.java). No atribuir una caída de Python al proveedor del modelo. El formulario recibe una vista recuperable. SSE conserva [RF-63](../docs/rf-63-actividad-agente.md#eventos-del-servidor) y emite un solo terminal entre `AGENT_COMPLETED`, `AGENT_FAILED` y `AGENT_CANCELLED`. En éxito, `RESPONSE_COMPLETED` precede al terminal.

**Evidencia para la revisión.** Conservar por ejecución una traza técnica efímera con alias local, secuencia, nodo realmente ejecutado, transición, motivo enumerado, duración y desenlace. Separar decisiones del grafo, propuestas del modelo y validaciones de Java. Correlacionar con los pasos existentes sin publicar nuevos tipos SSE. No registrar mensajes, identificadores de cliente, resultados de herramientas, credenciales ni vectores. Medir apertura del canal, esperas de decisión, servicios Java, cierre y total por separado.

## 5. Fundamento técnico

La [API de grafos de LangGraph](https://docs.langchain.com/oss/python/langgraph/graph-api) y su [control de flujo](https://docs.langchain.com/oss/python/langgraph/graph-api-control-flow) documentan nodos asíncronos, aristas y límites de superpasos. La propuesta usa un grafo por ejecución lógica y conserva la memoria entre turnos en Java.

El [ciclo de herramientas de Spring AI](https://docs.spring.io/spring-ai/reference/api/tools/tool-calling-advisor.html) sirve de referencia para el comportamiento automático. La viabilidad de aislar rondas con la versión exacta del [proyecto](../pom.xml#L22) y conservar el asesor de sesión se decidirá con B5–B7.

El [cliente WebSocket de Java 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.net.http/java/net/http/WebSocket.Builder.html) y su [receptor](https://docs.oracle.com/en/java/javase/25/docs/api/java.net.http/java/net/http/WebSocket.Listener.html) permiten separar recepción y despacho. Para Python se propone evaluar el [servidor asíncrono de websockets](https://websockets.readthedocs.io/en/stable/reference/asyncio/server.html) y la [validación de certificados de Python](https://docs.python.org/3/library/ssl.html#ssl.CERT_REQUIRED). La selección de versiones y la demostración de interoperabilidad quedan para 10B.
