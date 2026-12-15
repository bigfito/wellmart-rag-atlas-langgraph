# 10A · Diseño de la orquestación de Wellmart ROC Atlas

**Revisión 2 · 14 de diciembre de 2026 · Base local `05252f9` · Pendiente de revisión con Adolfo**

[Plan de la ola 10](PLAN-LANGGRAPH.md) · [Contrato interno v2](10A-CONTRATO.md) · [Validación propuesta en 10B](PRUEBAS.md)

**Propuesta C+C.** El operador podrá seguir en el grafo cada consulta al modelo, la herramienta solicitada y el regreso al modelo. Java conservará en `agent_execution` el estado operativo necesario para detectar un reenvío y recuperar un resultado. La conversación y las preferencias seguirán teniendo su propio ciclo de vida.

Las alternativas C de D2 y D3 son las hipótesis preferidas. La [matriz de 10B](PRUEBAS.md) permite aceptar, ajustar o descartar cada una por separado. La implementación queda pendiente de revisión.

## 1. Decisiones para revisar

| ID | Recomendación | Consecuencia que debe aceptarse |
|---|---|---|
| D1 | Java abre un WebSocket seguro por turno hacia Python. El hilo que tiene la reserva atiende todas las solicitudes del grafo. | Se conserva el contexto del turno. Hay un enlace y una negociación TLS por turno, cuyo costo se medirá en 10B. |
| D2 · C | LangGraph elige cada llamada al modelo, la validación, el nodo de pedido o producto y el retorno al modelo. Java autoriza y ejecuta cada paso. | Se podrá ver el ciclo completo. Hay que demostrar que Spring AI admite una sola ronda por solicitud y que conserva el historial sin duplicarlo. |
| D3 · C | Java registra una ejecución por envío en `agent_execution`, séptima colección de `wellmart`. | Se podrá recuperar el desenlace tras perder la caché. Se requieren índices, permisos, retención y cierre transaccional con la bitácora. |
| D4 | Identidad mutua por certificados, mensajes cerrados y permisos por turno. | El despliegue necesita identidades de servicio. Python solo recibe señales de decisión y referencias opacas. |
| D5 | Límite inicial de 90 s por turno. Selección de motor por configuración, con Java por defecto. | Ante un fallo no se vuelve a ejecutar el mismo turno. El operador puede recuperar el estado y decidir un nuevo envío. |

**Alcance de la ola 10.** Toda la persistencia MongoDB y las consultas de búsqueda de la ola, incluidas las pruebas de 10B, usarán exclusivamente MongoDB Atlas. Se excluyen MongoDB Community Server, `mongot` local y cualquier réplica de pruebas fuera de Atlas. Las credenciales, la creación de recursos y las ejecuciones quedan fuera de esta revisión.

## 2. Recorrido de un turno

```mermaid
flowchart LR
    U[Operador] -->|Formulario o SSE| J[Spring Boot]
    J --> A[Admisión y reserva común]
    A --> S{Motor del turno}
    S -->|java| B[Coordinación actual]
    S -->|langgraph| D[Despachador en el hilo Java]
    D <-->|WSS con TLS mutuo| G[LangGraph en Python]
    B --> O[Operaciones de Java]
    D --> O
    A --> R[(Atlas · agent_execution)]
    O --> M[(Atlas · conocimiento y memoria)]
    O --> L[Spring AI y Claude]
    O --> H[Herramientas autorizadas]
    H --> P[(PostgreSQL 18 · vistas del clon local)]
    O --> C[Cierre transaccional en Java]
    C --> R
    C --> E[(Atlas · session y session_event)]
    C --> J
    J -->|HTML o eventos y resultado| U
```

Los dos canales públicos conservan los [contratos de conversación](../docs/contratos-aplicacion.md#conversación-y-memoria). El formulario espera la vista en el hilo de la petición. SSE devuelve 202 y el trabajador conserva la reserva. Una desconexión del navegador solo retira la suscripción. El cliente recupera eventos con `Last-Event-ID` y consulta el resultado si recibe 410. Se mantienen los límites actuales de 128 eventos y tres minutos de retención tras el cierre.

**Cambio propuesto en la entrada.** Hoy el [formulario](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java#L909) genera el identificador de turno antes de llamar al copiloto y registra el resultado después. El [trabajador SSE](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java#L281) ya conoce la ejecución al empezar. Se unifica la admisión antes de asignar el título, lanzar un trabajador o abrir un canal. Ambos motores consultan la misma reserva. La ruta clásica sigue sin ofrecer reproducción SSE propia.

**Contexto del hilo.** Dentro de [ActividadTurno.ejecutar](../src/main/java/cloud/bigfito/rag/service/actividad/ActividadTurno.java#L22), el hilo dueño consume una cola acotada exclusiva del turno. El receptor de red solo reconstruye mensajes, comprueba tamaño y los deposita en la cola. El dueño valida la secuencia y llama a los servicios. Abre [AmbitoTurno](../src/main/java/cloud/bigfito/rag/service/memoria/TurnoMemoriaSessionService.java#L67) alrededor de Spring AI y lo cierra aun si ocurre una excepción. Al salir invalida la generación de la reserva, cierra el canal y restaura los valores anteriores de ambos `ThreadLocal`. La cancelación puede llegar por otro hilo y se arbitra en Java. Ninguna espera de red retiene el monitor de sesión ni una transacción abierta.

Se descartó llamar de vuelta a rutas HTTP de Java desde Python. Cada petición exigiría reconstruir identidad y ámbito en otro hilo. El canal saliente permite que Java atienda las operaciones sin exponer rutas nuevas al navegador.

## 3. D2 · Ciclo de herramientas dirigido por LangGraph

```mermaid
flowchart TD
    A[Contexto e intención] -->|Cliente identificado| B[Memoria autorizada]
    A -->|Consulta general| C{Intención}
    B --> C
    C -->|Local| D[Respuesta local]
    C -->|Resto| E[Recuperación documental]
    E --> F{Evaluar señales}
    F -->|Tema ajeno o sin base suficiente| D
    F -->|Conocimiento, memoria o dato permitido| G[CALL_MODEL]
    G -->|Solicitud pendiente| H[VALIDATE_TOOL]
    H -->|Pedido autorizado| I[EXECUTE_ORDER]
    H -->|Producto autorizado| K[EXECUTE_PRODUCT]
    I --> Q{¿Quedan solicitudes en el lote?}
    K --> Q
    Q -->|Sí| H
    Q -->|No| G
    H -->|Denegación| X[Abstención controlada]
    G -->|Insuficiente o límite| X
    G -->|Borrador final| V[VERIFY]
    V -->|Respaldo válido| P[REVIEW]
    V -->|Sin respaldo| X
    D --> Z[FINISH]
    P --> Z
    X --> Z
    Z --> J[Java confirma y publica]
```

**Por qué cambiar el ciclo.** Hoy [CopilotoAiConfig](../src/main/java/cloud/bigfito/rag/config/copiloto/CopilotoAiConfig.java#L38) registra el asesor automático y [CopilotoService](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java#L561) recibe la respuesta al terminar el ciclo. En la ruta `langgraph`, Java debe devolver el control a Python después de **cada** respuesta del proveedor. El motor `java` conserva su ciclo actual como referencia. Los dos comparten admisión y cierre.

1. **El modelo propone.** El adaptador de Spring AI hace una sola ronda, sin ejecución automática ni reintentos de generación. Java custodia los mensajes originales del proveedor, identificadores de llamada, argumentos y resultados. Python conoce la categoría y una referencia opaca por solicitud.
2. **El grafo dirige.** Python elige la arista según el resultado. Si hay herramientas pendientes, solicita validación y elige el nodo que corresponde. Las solicitudes de un lote se procesan en orden. El siguiente intercambio con el modelo requiere una respuesta por cada solicitud válida del lote.
3. **Java autoriza.** Antes de ejecutar, Java comprueba la referencia, la operación concreta, argumentos, pertenencia, plazo, estado y cupo. El cliente procede de la sesión. Las herramientas conservan las consultas parametrizadas de lectura. Un pedido ajeno o una operación denegada termina en respuesta controlada sin revelar datos. Un fallo de infraestructura interrumpe el ciclo.
4. **Una conversación por turno.** El hilo propietario abre un solo ámbito de memoria para las rondas. El adaptador incorpora la pregunta una vez, conserva la correlación de solicitudes y resultados y evita insertar borradores como respuestas finales. Reutiliza el [contador y registro Java](../src/main/java/cloud/bigfito/rag/service/copiloto/herramientas/EjecutorHerramientas.java#L36) sin recrearlos por ronda. Java verifica citas y datos antes del cierre. Si el asesor actual repite mensajes o ejecuta herramientas por su cuenta, D2 requiere ajuste antes de avanzar.

**Límites y fallos.** Hasta tres intentos de ejecución de herramientas en total y cuatro rondas de modelo. Una llamada autorizada que falla consume su lugar. El último resultado puede volver al modelo para redactar. Si un lote supera el cupo restante, se rechaza completo. Un reenvío de transporte no consume otro lugar. La cancelación invalida referencias pendientes y resultados tardíos. El [contrato v2](10A-CONTRATO.md) fija las transiciones permitidas.

### Tres recorridos para la demostración

| Caso | Transiciones esperadas | Evidencia visible |
|---|---|---|
| «¿Cuánto tiempo tengo para devolver un producto comprado en Wellmart?» | Contexto general → recuperación → redacción → verificación → propuesta → cierre | En el caso sintético, `FAQ-DEVO-001` vigente respalda los 30 días desde la recepción de un envío elegible. Retirar el respaldo debe producir abstención si no hay otra base autorizada. |
| Cliente identificado en un hilo nuevo con una preferencia aprobada | Contexto → memoria → recuperación → redacción con memoria → verificación → propuesta → cierre | Pregunta de atención que use la preferencia, por ejemplo «¿Qué opción de entrega me conviene?». Se vincula el recuerdo a su fuente. Al cambiar de cliente o vencer el recuerdo desaparece esa señal. |
| «¿Dónde está mi pedido y qué política aplica si llega tarde?» | Contexto → memoria → recuperación → modelo → validación → pedido → modelo → verificación → revisión → cierre | Dos rondas, una lectura de pedido propio y una cita vigente. La traza distingue la propuesta de Claude, la transición del grafo y la autorización de Java. |

La segunda ruta evita confundir el historial de un hilo con una preferencia duradera. Una petición explícita de recordar el hilo sin mensajes previos puede resolverse localmente según la [clasificación existente](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java#L409).

### Datos y recuperación

- La conversación sigue en `session` y `session_event`. Caduca 30 días después del último mensaje. `customer_memory` conserva preferencias aprobadas hasta 12 meses desde el último uso, salvo eliminación anticipada. Solo se renuevan las memorias citadas tras confirmar el resultado. La decisión del operador sigue en `POST /memoria-cliente/decision`. Véase el [modelo de memoria](../data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md).
- Una recuperación lógica usa [BusquedaConocimientoService](../src/main/java/cloud/bigfito/rag/service/busqueda/BusquedaConocimientoService.java#L69) para FAQ y políticas. Puede evaluar la pregunta sola y una variante contextualizada. Si solo esta última alcanza el umbral, se exige seguimiento. Los códigos exactos vigentes conservan su tratamiento.
- Para el perfil [Atlas](../src/main/resources/application-atlas.yml#L18), `voyage-4` vectoriza `content` con `query.text`. La búsqueda híbrida combina ramas con `$rankFusion` y evalúa relevancia con el puntaje semántico. El umbral en Atlas es 0,667. El modo de texto usa 0. El [repositorio](../src/main/java/cloud/bigfito/rag/repository/busqueda/MongoConocimientoBusquedaRepository.java#L462) toma el mayor de candidatos configurados y límite. El valor base es 200. Los títulos y memorias se almacenan y consultan en Atlas. La generación de sus vectores es un servicio distinto del motor de base de datos.
- Java comprueba vigencia y pertenencia antes de usar las fuentes y vuelve a validar las citas al cerrar. La pregunta actual no sirve de evidencia para un recuerdo. La configuración y los resultados históricos de [8H](../migration/8H-VERIFICACION.md#rf-41-después-del-corte) no certifican el destino, las dimensiones ni el rendimiento del futuro entorno de prueba.

## 4. Ejecuciones en MongoDB Atlas

**D3-C · Separación de datos.** `agent_execution` guarda el estado operativo. `session` y `session_event` conservan la conversación, sus mensajes y desenlaces. Se retira la propuesta de insertar `TURN_RESERVED` en la conversación. `customer_memory` mantiene su proceso de aprobación. Python descarta su estado al finalizar. Se recupera el resultado confirmado, sin reanudar un nodo interrumpido ni incorporar checkpoints de LangGraph.

### Identidad y reserva

1. El servidor valida sesión, operador, cliente y conversación abierta y vigente. Conserva la [clave actual](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java#L61) formada por conversación, `envioId` y huella de modalidad y consulta recortada. Cambiar texto o modalidad crea otro envío. Si falta el UUID o es inválido se genera uno, por lo que el cliente debe conservar el UUID válido para deduplicar.
2. Java busca una coincidencia autorizada, adquiere la exclusión de conversación y vuelve a comprobar identidad y coincidencia. Si otro envío ocupa la conversación devuelve 409. Un duplicado activo obtiene la referencia SSE existente o un aviso 409 en el formulario. Un duplicado concluido recupera el resultado propio por `turnId`.
3. Java crea `turnId` y `executionId` y admite el envío con una inserción en `agent_execution` en estado `RUNNING` antes de asignar título, invocar al modelo o lanzar un trabajador. La inserción exige una sesión propia, vigente y abierta. Solo el propietario de la inserción confirmada arranca. Si la confirmación se pierde, primero se relee por clave. Un conflicto con otra clave activa devuelve 409.
4. Ambos motores usan la misma colección. Si se pierde la caché, Java autoriza de nuevo al operador, recupera la ejecución por clave y reconstruye la vista por `turn_id` desde los eventos. Una ejecución activa sin dueño confirmado pasa a conciliación. La garantía cubre los envíos admitidos por esta versión durante la vigencia de la sesión. Se supone una instancia Java activa por entorno. Varias instancias requerirían acordar un mecanismo de relevo del propietario.

### Documento e índices propuestos

| Campos | Tipo e invariantes |
|---|---|
| `_id`, `session_id`, `turn_id` | Cadenas con el identificador de ejecución, la referencia de conversación y el turno. Inmutables. |
| `idempotency_key` | SHA-256 hexadecimal de la clave completa de envío en UTF-8. La huella es interna. |
| `engine`, `protocol` | `java` o `langgraph`. Versión 2 para el canal del grafo, sin canal para Java. |
| `status`, `active`, `version` | Estado enumerado, booleano y entero largo desde 1. Cada transición compara la versión previa y la incrementa. |
| `created_at`, `updated_at`, `deadline_at`, `expires_at` | Fechas BSON en UTC. El plazo operativo y la caducidad de datos se comprueban por separado. |
| `outcome`, `reason`, `model_rounds`, `tool_calls` | Al cerrar, guardar el desenlace, motivo enumerado cuando corresponda y contadores conocidos. Ante caída, admitir contadores desconocidos. |

El validador exige los campos base, rechaza campos extra y comprueba estados y rangos. Nunca se copian argumentos, texto, respuestas, resultados, identificadores de cliente ni credenciales. Los nodos y tiempos intermedios se observan en la traza efímera. En el camino normal se escribe al admitir y al cerrar, evitando una actualización por nodo.

- Índices únicos en `_id`, `idempotency_key` y `turn_id`. Un [índice único parcial](https://www.mongodb.com/docs/manual/core/index-partial/) en `session_id` con filtro `active: true` impide dos ejecuciones activas en una conversación. El estado `RECONCILING` conserva esa exclusión.
- Índice por `session_id` para recuperación y borrado e índice [TTL](https://www.mongodb.com/docs/manual/core/index-ttl/) sobre `expires_at` con `expireAfterSeconds: 0`. La reserva hereda la caducidad de la sesión. La misma renovación de la conversación actualiza la caducidad de sus ejecuciones. Se medirá ese costo adicional. La reserva sola no renueva la sesión. Java rechaza datos vencidos aunque sigan físicamente presentes.
- La preparación del entorno Atlas creará colección, validador e índices. El rol de aplicación necesita lectura, inserción y actualización, sin permisos administrativos. Incluir el borrado por sesión en la operación autorizada de eliminación de clientes. Revisar [roles](../data-models/mongodb-model/07-usuarios-y-roles.js), [borrado](../data-models/mongodb-model/10-eliminar-datos-cliente.js), inventarios y controles que hoy esperan seis colecciones. Son cambios futuros.

### Propiedad de cada efecto

| Efecto | Dueño en Java | Regla propuesta |
|---|---|---|
| Pregunta | [Adaptador del asesor](../src/main/java/cloud/bigfito/rag/service/memoria/TurnoMemoriaSessionService.java#L106) o cierre | Usar `question/{turnId}` en ambos caminos. Si falta la pregunta, añadirla al lote final. Confirmar por registro ante una carrera. |
| Herramientas | Ejecutor Java, a petición del grafo | Asociar cada evento con turno, ordinal y posición en el intercambio. Verificar propiedad y vigencia antes de tomar el cupo y antes de incorporar el resultado. |
| Respuesta, fallo o cancelación | Coordinador Java y [servicio de memoria](../src/main/java/cloud/bigfito/rag/service/memoria/ConversacionMemoriaService.java#L568) | Los tres desenlaces compiten por el mismo `_id`, `end/{turnId}`. Guardar el tipo de evento existente que corresponda. Una abstención es una respuesta comprobada. |
| Memoria del cliente | Java y operador | Una propuesta no concede permiso de escritura. Conservar la decisión explícita y deduplicar su repetición. Separar la renovación de una memoria ya usada de la creación de otra. |

**Cierre atómico.** Java comprueba `_id`, propietario local, `status`, `active` y versión esperada. En una misma transacción actualiza `agent_execution` a terminal con `active=false` y añade a la bitácora el único cierre y la pregunta si corresponde. El [repositorio](../src/main/java/cloud/bigfito/rag/repository/memoria/MongoSessionRepository.java#L379) debe compartir la misma sesión transaccional para asignar `seq` y validar `event_version`. El código actual abre su propia transacción. Separar los dos commits dejaría una ventana de inconsistencia. Ninguna transacción incluye red al modelo o a Python. Los efectos posteriores de compactación y renovación de memorias no alteran el desenlace.

### Carrera entre cancelación y guardado

```mermaid
stateDiagram-v2
    [*] --> RUNNING: admisión confirmada
    RUNNING --> COMPLETED: respuesta o abstención
    RUNNING --> CANCELLED: cancelación confirmada
    RUNNING --> FAILED: fallo confirmado
    RUNNING --> RECONCILING: propietario ausente o resultado dudoso
    RECONCILING --> FAILED: interrupción acreditada
    RECONCILING --> CANCELLED: cancelación acreditada
    RECONCILING --> COMPLETED: resultado acreditado
```

Se conserva el [arbitraje de Java](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java#L623). Al admitir una cancelación se suspenden nuevos efectos. Un aborto confirmado permite seguir si queda plazo. La marca persistida gana y deja una pregunta con `TURN_CANCELLED`. Java invalida la ejecución, comunica la cancelación a Python si sigue conectado y descarta respuestas tardías. Si ya ganó el guardado, se devuelve 409. El cierre confirmado libera la reserva una sola vez por su propietario. Un trabajador antiguo nunca libera la reserva de otro.

**Resultado incierto.** El arbitraje entre guardar y cancelar ocurre en Java. Si se desconoce el resultado de una [transacción](https://www.mongodb.com/docs/manual/core/transactions-in-applications/), resolver primero su confirmación y releer ejecución y eventos. Un terminal confirmado prevalece. Ante duda conservar el bloqueo local y, si la base lo permite, pasar de `RUNNING` a `RECONCILING` por versión. Un error de comunicación jamás autoriza a repetir la generación. Al reiniciar, revisar ejecuciones activas antes de admitir otra en la misma conversación. Si el propietario desapareció y se confirmó la ausencia de cierre, marcar fallo por interrupción. Si existe pregunta, conservarla y añadir su fallo. Si solo existía la reserva, cerrar únicamente la ejecución, sin inventar mensajes. Una discrepancia entre estados y eventos exige revisión. El plazo vencido por sí solo no prueba que el proveedor dejó de procesar la llamada.

## 5. Entorno exclusivo en MongoDB Atlas

**Recomiendo una copia estructural de `wellmart` en un clúster de pruebas de un proyecto Atlas separado.** La [validación de arranque](../src/main/java/cloud/bigfito/rag/config/ValidacionAtlas.java#L26) exige el nombre `wellmart` en el perfil Atlas configurado y comprueba el host y las identidades. Otra base con nombre distinto dentro del clúster actual requeriría cambiar ese contrato y compartiría los recursos de búsqueda. El proyecto separado permite aislar también los permisos.

| Opción | Uso propuesto | Costo y limitaciones |
|---|---|---|
| Copia estructural y datos sintéticos | Preferida para 10B. Replicar los validadores e índices ordinarios, Search y Vector Search necesarios. Cargar un subconjunto controlado de FAQ y políticas, con fuentes vigentes y vencidas. Crear operadores, hilos y preferencias sintéticos. Añadir `agent_execution` solo en pruebas. | Requiere preparar el esquema y esperar a que los índices estén consultables. Evita trasladar conversaciones y datos de acceso del origen. |
| Restauración completa desde instantánea | Considerarla si se requiere reproducir volumen, distribución o un problema exclusivo del conjunto actual y existe un respaldo compatible. | La [restauración de clúster en Atlas](https://www.mongodb.com/docs/atlas/backup/cloud-backup/restore-from-snapshot/) reemplaza los datos de destino. Usar un destino nuevo y vacío. Aislar y sanear la copia antes de habilitar acceso. Verificar reconstrucción de índices y permisos. |

**Condiciones de aislamiento.** Confirmar los identificadores de proyecto y clúster de origen y destino. Para que las mediciones sean comparables, priorizar el mismo nivel, región, versión y funciones de búsqueda del origen, incluido `autoEmbed`. El M10 de 8H es una referencia histórica. La aplicación de prueba solo podrá operar en el destino.

### Ventana de 48 horas y eliminación

El segundo clúster es temporal. Se toma como inicio la hora de creación registrada por Atlas. Las 48 horas incluyen aprovisionamiento, carga, indexación, mediciones y cierre. Preparar el prototipo y los datos sintéticos antes de crear el recurso. El costo del segundo clúster dentro de esta ventana queda contemplado en el plan.

| Momento límite | Acción del responsable de integración |
|---|---|
| Antes de crear | Confirmar que existe un mecanismo de eliminación con permisos suficientes. El conector disponible permite pausar, pero no expone la operación de eliminación. Prever el cierre por la consola o la API de Atlas. |
| Al crear | Registrar proyecto, identificador de clúster, host, hora de creación y vencimiento en UTC y hora de Ciudad de México. Programar el cierre para ese recurso concreto. |
| Al terminar las pruebas o al cumplir 46 horas, lo que ocurra primero | Detener nuevas pruebas, finalizar el trabajo en curso, guardar métricas y evidencias saneadas fuera del clúster y registrar casos pendientes. Se proponen dos horas de margen para completar la baja. |
| Antes de cumplir 48 horas | Confirmar los identificadores del destino temporal y su diferencia con el origen. Apagar el entorno de prueba y solicitar la eliminación definitiva del segundo clúster. Comprobar en Atlas que desapareció y registrar el resultado. Si la baja se bloquea, avisar de inmediato. |

Una [pausa en Atlas](https://www.mongodb.com/docs/atlas/pause-terminate-cluster/) es reversible. El cierre requiere verificar la eliminación. La ventana no se amplía por demoras ni por pruebas pendientes. El alcance de la baja se limita al segundo clúster.

## 6. Clon local de PostgreSQL 18

**Ejecución por turnos.** Los dos proyectos comparten el equipo y nunca se ejecutan al mismo tiempo. Cada uno puede aprovechar la CPU y la memoria disponibles durante su turno. La segunda instancia de PostgreSQL 18 conserva sus propios datos, roles y configuración para que los cambios persistan de forma independiente al alternar proyectos.

| Recurso | Referencia del repositorio, por confirmar en origen | Destino propuesto para la ola 10 |
|---|---|---|
| Proyecto Compose | `mongodb-search` | `wellmart-roc-ola10` con archivo independiente, red propia y solo los servicios autorizados |
| PostgreSQL | Imagen indicada en [Compose](../docker-compose.yml#L125) de la serie 18 | Contenedor independiente con la misma versión 18.x verificada |
| Acceso desde Java | `localhost:5432/wellmart` por defecto | `127.0.0.1:55432/wellmart_ola10` si el puerto está libre |
| Datos | Montaje relativo `./data/postgres` | Volumen exclusivo `wellmart-roc-ola10_pgdata` en `/var/lib/postgresql` |
| Usuario Java | `wellmart_copilot` | Rol independiente del mismo nombre y secreto propio, limitado a las seis vistas de `retail` |
| Actualización de pedidos | [Servicio fechas](../docker-compose.yml#L145) al iniciar y cada hora | Desactivado durante la clonación y las mediciones. Una actualización necesaria se realiza exclusivamente en el clon antes de fijar la referencia. |

El [nombre del proyecto Compose](https://docs.docker.com/compose/how-tos/project-name/) permite separar los recursos administrados por Compose. Comprobar además la identidad física del volumen, las rutas montadas y la red. No reutilizar el archivo de entorno del hermano, su volumen ni su servicio de fechas. Si el puerto previsto está ocupado, escoger otro explícitamente y registrar el cambio.

### Procedimiento de copia y conexión

1. **Identificar el origen.** Antes de copiar, confirmar contenedor, instancia, versión, nombre efectivo de base y esquema `retail`. Los valores de la tabla son referencias de configuración. Detener la preparación ante ambigüedad. Usar una identidad de lectura existente que pueda exportar los objetos necesarios. El rol del copiloto solo lee vistas y no basta para clonar.
2. **Exportar durante el turno del origen.** Con la ola 10 detenida, usar [pg_dump de PostgreSQL 18](https://www.postgresql.org/docs/18/app-pgdump.html) en formato personalizado y guardar la copia temporal fuera del repositorio y de los volúmenes de ambos proyectos. Excluir propietarios, permisos de origen, roles globales y credenciales de la restauración. Obtener conteos y totales de control de la misma instantánea lógica. Comprobar que terminó la exportación y que el archivo es legible antes de cerrar el entorno de origen.
3. **Cambiar de proyecto y restaurar.** Confirmar que los servicios locales del hermano están detenidos y sus volúmenes conservados. Entonces iniciar PostgreSQL de la ola 10. Leer la copia con [pg_restore](https://www.postgresql.org/docs/18/app-pgrestore.html) sobre el destino vacío explícito, sin recrear la base de origen, sin propietarios ni permisos heredados y con parada ante error. Recrear en el clon los permisos de [03-rol-solo-lectura.sql](../data-models/postgresql-model/03-rol-solo-lectura.sql#L27). Retirar la copia temporal cuando PG2 confirme la integridad.
4. **Conectar Java.** Fijar explícitamente `POSTGRES_PORT`, `POSTGRES_DB` y `POSTGRES_COPILOT_USER` para el entorno de prueba. La [configuración actual](../src/main/resources/application.yml#L10) contiene valores por omisión que podrían dirigir el tráfico al hermano. Validar antes de admitir turnos el destino JDBC efectivo, la identidad del contenedor y volumen, la base, el rol y una marca de entorno exclusiva del clon. Si falta un dato o coincide el destino con el origen, impedir el inicio. Retirar el acceso de exportación del proceso de prueba.
5. **Fijar la referencia.** Validar el clon antes de cualquier ajuste de fechas. Conservar la correspondencia entre clientes de PostgreSQL y memorias sintéticas de Atlas. Desde ese momento todas las consultas de pedido y producto se dirigirán solo a la copia, sin sincronización automática con el origen.

**Cierre independiente.** Al terminar, detener solo los servicios propios de la ola 10. El plazo de eliminación de 48 horas aplica al segundo clúster Atlas. La eliminación del volumen PostgreSQL requiere una decisión independiente. El ciclo de Terraform de Atlas no debe gestionar el proyecto Compose del hermano.

## 7. Reversión y condiciones de avance

El selector propuesto `wellmart.orquestacion.motor` admite `java` por defecto y `langgraph`. Se fija al admitir cada turno, manteniendo siempre el perfil `atlas`. Para revertir, detener admisiones, drenar o conciliar turnos, seleccionar `java` y reiniciar. Ambos motores mantienen la admisión y el cierre con `agent_execution`. Recuperar el último resultado y comprobar un turno nuevo antes de retirar Python. Volver al binario anterior perdería el control de ejecuciones de D3 y requiere una revisión separada.

| Riesgo y responsable | Prueba prevista | Criterio para seguir |
|---|---|---|
| Transporte y contexto · integración | B4, I1 | Dos procesos y dos operadores conservan la identidad y el hilo correcto. Ningún contexto residual. |
| Ciclo del modelo · Java y Python | B5–B7 e I5 | Cada herramienta es visible en el grafo. El asesor conserva una pregunta y el turno comparte un solo contador. |
| Doble ejecución · Java | B8–B11, I2, I3 e I7 | Una sola admisión, cierre coherente y ningún segundo consumo por reenvío, también tras perder caché. |
| Caída, demora o mensajes inválidos · QA | I4 y pruebas del contrato | Rechazo antes del efecto, recuperación ordenada y cierre único. |
| Calidad y privacidad · integración | I5, I6 y RF-41 | Aislamiento entre clientes. Al menos 27/30, los nueve críticos, cero citas vencidas y cinco revisiones. |
| Destino incorrecto o compartido · líder | Antes de 10B y cada cambio de entorno | Verificar proyecto, clúster y host de Atlas contra el destino permitido. Ante una discrepancia, detener el ensayo antes de escribir. |

**Punto de revisión.** Confirmar o ajustar la propuesta C+C y el alcance de la prueba en Atlas B1–B12. La ejecución de 10B fue autorizada el 14 de diciembre de 2026. Consultar el [registro del ensayo](10B.md) antes de resolver la aceptación de las decisiones.
