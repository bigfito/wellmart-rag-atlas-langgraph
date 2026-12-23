# Pruebas de aceptación de LangGraph

**Punto de partida.** El [informe de 8H](../migration/8H-VERIFICACION.md#rf-41-después-del-corte) describe la aplicación Java anterior. Aprobó 30 de 30 respuestas y recuperó la referencia entre los tres primeros resultados híbridos en 18 de 19 casos. La versión con grafo requiere su propia medición.

Cada fila define un criterio. El responsable de integración registra en el plan la revisión de Git, el entorno, el resultado y la evidencia de cada ejecución. Las filas que dependen de componentes aún por conectar siguen pendientes hasta ejecutarlas en esa integración.

## 10B · Validación de D2-C y D3-C en MongoDB Atlas

**Prueba de concepto ejecutada.** Los informes históricos del primer ensayo y el resultado final de 10B validaron D2-C y D3-C. El objetivo fue resolver dos preguntas con evidencia independiente. ¿Puede LangGraph controlar cada ronda sin que Spring AI ejecute herramientas por su cuenta o duplique el historial? ¿Puede `agent_execution` impedir un segundo procesamiento incluso tras un reinicio y conservar el mismo desenlace que la conversación?

### Preparación prevista tras la autorización

**Destino único para la ola 10.** Usar el entorno exclusivo en Atlas (en la demo actual: `cluster-gcp-mx.dehxap.mongodb.net`, base `wellmart`, colección `usuario` en minúsculas, usuario administrador `bigfito` y usuario de aplicación `wellmart_app`; véase [DEMO-LOCAL.md](DEMO-LOCAL.md)). Con el perfil `atlas,ola10` y LangGraph, `wellmart_app` requiere permisos (`find`, `insert` y `update`) sobre `wellmart.agent_execution` en Atlas además de las seis colecciones base. Antes de habilitar escrituras comprobar el proyecto y clúster de pruebas, el host configurado, la base `wellmart`, el perfil `atlas`, la red, permisos, versiones e índices consultables (`faq_search_index`, `faq_vector_index`, `policy_search_index`, `policy_vector_index`, `session_text_index`, `session_autoembed_index` y `memory_autoembed_index`). Ante destino desconocido, coincidencia con el origen o falta de permisos, detener el ensayo. No existe ruta de sustitución con MongoDB Community Server, `mongot` local, contenedores MongoDB ni bases en memoria.

| Parte | Real en la prueba | Simulada o excluida |
|---|---|---|
| D2 | Grafo Python, proceso Java con las dependencias del [POM](../pom.xml#L22), asesor de sesión, adaptador de rondas, contador, autorización, canal [v2](10A-CONTRATO.md), recuperación documental en Atlas y consultas Java sobre las vistas del clon PostgreSQL 18. | Proveedor conversacional determinista. Simular fallos de herramientas únicamente en las variantes que lo requieran y registrar cada invocación al adaptador. |
| D3 | MongoDB Atlas aislado con transacciones, índices, validador y repositorio Java. Aplicar las mismas reglas de admisión y cierre en ambos motores. | Se provocarán fallos en el cliente o entre procesos. Sin intervención en la infraestructura compartida ni escrituras sobre la base de origen. |
| Aislamiento | Identidades efímeras del canal, permisos exclusivos del proyecto Atlas de prueba y claves de datos sintéticos por corrida. | Sin Claude real ni datos privados del origen. Registrar consumo de búsqueda, embeddings automáticos y transferencia. |

**10B.0** fijará las versiones instaladas, archivos del prototipo, datos de entrada, mecanismo para detener cada proceso en un punto conocido y cómo contar los efectos fuera del proceso que se reinicia. Los tres responsables prepararán grafo, adaptador Java y pruebas independientes. El líder comprobará los resultados y el aislamiento.

**Preparación de datos.** Comparar validadores y definiciones de índices con las especificaciones del proyecto. Confirmar `content`, `voyage-4`, dimensiones, filtros, espera de indexación y rol limitado. Reservar datos diferentes para las variantes concurrentes.

**Ventana de prueba.** Preparar antes del aprovisionamiento el corpus sintético, los casos B1–B12 y los mecanismos de captura. Aplicar el cierre del clúster temporal en un máximo de 48 horas desde su creación. Conservar fuera del clúster las evidencias de cada bloque al completarlo. Si falta tiempo, registrar los casos pendientes y proceder a la baja. Adjuntar al informe las horas de inicio y eliminación confirmada.

### PG1–PG3 · Aislamiento previo de PostgreSQL

Realizar estos controles en 10B después de su autorización y antes de empezar la ventana de 48 horas de Atlas. Aplicar el [procedimiento de respaldo y recuperación](DEMO-LOCAL.md#respaldo-y-recuperación) sobre el stack Compose `wellmart-rag-atlas-langgraph` (`postgres` 18.7 en `127.0.0.1:55432`, base `wellmart_ola10`, y `fechas`). Si falla un control, detener el ensayo. No resolver una indisponibilidad conectando la aplicación al proyecto hermano.

| ID | Comprobación prevista | Resultado exigido |
|---|---|---|
| PG1 | Registrar la identidad del origen y completar la exportación con el clon detenido. Confirmar el cierre del entorno de origen antes de iniciar el clon. Contrastar proyecto Compose, contenedor, red, volumen, puerto y base con el registro previo. Simular configuración ausente o dirigida al origen. | Los periodos de ejecución no se solapan. Los volúmenes son distintos. Java rechaza destinos sin validar y no vuelve al puerto de origen por omisión. |
| PG2 | Comparar la restauración contra la instantánea de control antes de ajustar fechas. Revisar conteos por tabla, totales de pedidos y pagos, claves externas, índices, secuencias y las seis vistas. | Coincidencia de datos del corte y estructura funcional. Registrar solo resultados agregados. El actualizador horario del clon permanece detenido. |
| PG3 | Desde la conexión efectiva de Java, comprobar base y rol, lectura de las seis vistas, ausencia de lectura directa de tablas y de permisos de escritura. Seleccionar un pedido propio, otro ajeno y un producto del clon. | Solo se admiten las consultas previstas. Registrar la identidad saneada del destino. Usar esos mismos casos en B5, B7 e I5 y cotejar los clientes con los datos sintéticos de Atlas. |

Durante B5, B7 y B12, comprobar que las lecturas reales llegan exclusivamente al clon. La lectura inicial de exportación y control debe estar cerrada antes de iniciar esas pruebas. Conservar la misma referencia de pedidos y fechas entre variantes.

### B1–B4 · Referencia y transporte

En B1 y en la variante vacía de B2 usar una pregunta general sin historial, memoria, herramientas ni coincidencia por código. Una recuperación lógica puede consultar ambas colecciones. La señal de umbral se calcula en Java antes de comunicarla al grafo. Para B1, B2 y las dos ramas de B4 fijar las entradas del evaluador de relevancia después de la recuperación para reproducir los límites exactos. Distinguir en la evidencia el puntaje inyectado del observado en Atlas. B3 usa los puntajes originales.

| ID | Ejercicio automatizado | Resultado exigido |
|---|---|---|
| B1 | Ejecutar el grafo con búsqueda y redacción controladas. Probar puntajes 0,666 y 0,667 por separado. | Una búsqueda por pregunta válida. El primer caso se abstiene sin llamar al modelo. El segundo admite una respuesta con cita vigente. |
| B2 | Probar una lista vacía, una cita ausente, una cita inventada y una excepción del proveedor. | Distinguir falta de evidencia y fallo técnico. Descartar la respuesta sin respaldo y ocultar detalles internos de errores. |
| B3 | Ejecutar la búsqueda Java sobre la copia en Atlas con `$vectorSearch` y `query.text`. Repetir con la búsqueda híbrida. Comparar resultados contra el corpus sintético, incluida una fuente vencida. | Índices consultables y modo de consulta documentado. La fuente vencida queda excluida y el alias de `FAQ-DEVO-001` llega hasta la cita verificada. El canal solo transporta los hechos permitidos. |
| B4 | Ejecutar Java y Python en procesos distintos con ambos puntajes de B1. Repetir con certificado no autorizado, versión anterior y paso duplicado. | El grafo ejecuta `SEARCH → CALL_MODEL → VERIFY → REVIEW` o `SEARCH → LOCAL_REPLY`. La negociación inválida no llega a `CONTEXT`. Un paso duplicado no repite su efecto. |

### B5–B7 · D2 y control de herramientas

| ID | Ejercicio y variantes | Condición de aceptación |
|---|---|---|
| B5 | Preguntar por un pedido propio y la política aplicable. El proveedor simulado devuelve una solicitud de pedido y después una respuesta con cita. Detener el grafo antes de autorizar la herramienta. Repetir con producto y con una FAQ sin herramienta. | En la pausa hay una ronda y cero lecturas. Al liberar, la traza sigue `CALL_MODEL → VALIDATE_TOOL → EXECUTE_ORDER → CALL_MODEL → VERIFY → REVIEW → FINISH`. Exactamente dos rondas, una lectura y una pregunta persistida. El segundo intercambio contiene una sola respuesta a la solicitud original. Producto usa `EXECUTE_PRODUCT`. La FAQ requiere una ronda y cero herramientas. |
| B6 | Ejecutar tres herramientas consecutivas en rondas diferentes con memoria y búsqueda. Probar también un lote de dos y otra solicitud, un lote que exceda el saldo y una cuarta solicitud tras consumir el cupo. | Con tres llamadas válidas se permite redactar en la cuarta ronda y cerrar con `seq=16` dentro de 24 superpasos. Orden y correlación intactos en cada lote. Un lote excesivo no ejecuta ninguna de sus solicitudes. `TOOL_LIMIT` produce abstención. Nunca hay cuarta herramienta ni quinta ronda. |
| B7 | Presentar referencia ajena, categoría cambiada, operación sin validar, pedido de otro cliente, pedido sin identificar cliente y parámetro de identidad inyectado. Repetir un paso idéntico. Cancelar entre validación y ejecución y durante la lectura. Simular una herramienta que falla. | Rechazo previo al efecto no autorizado. Si la pertenencia se resuelve al consultar, la lectura queda filtrada por el cliente autorizado. Ningún dato ajeno llega al modelo. La repetición no consume cupo ni repite la lectura. Un intento que falla consume un lugar. Tras cancelación no hay ronda posterior ni resultado tardío. |

Para B5–B7 cotejar las transiciones del grafo compilado con contadores independientes de proveedor, herramienta y asesor. Comprobar el contenido del historial sintético por identificador y orden. Si el asesor automático consume una petición antes del nodo de ejecución, falla D2 aunque la respuesta final sea correcta.

### B8–B11 · D3 y recuperación operativa

| ID | Ejercicio y variantes | Condición de aceptación |
|---|---|---|
| B8 | Enviar al mismo tiempo dos solicitudes idénticas por los adaptadores de formulario y SSE. Repetir después del cierre y tras vaciar caché y sesión HTTP, recuperando primero la autorización. Lanzar además otro envío en la misma conversación y uno en otra. | Una ejecución por clave y un solo propietario. El duplicado activo recupera la referencia o recibe aviso de turno ocupado. El competidor distinto recibe 409. La otra conversación progresa. Al cerrar se recuperan los identificadores originales y el resultado, sin repetir generación. Cambiar texto o modalidad después del cierre produce otra clave. |
| B9 | Detener y reiniciar Java conservando MongoDB después de admitir, después de guardar la pregunta, después de una herramienta y después del commit sin acuse. Probar también la caída de Python antes y después de aceptar `FINISH`. | Ninguna reejecución automática. La reserva huérfana sin pregunta termina en fallo sin mensajes inventados. Una pregunta existente se conserva una vez. Un cierre confirmado se recupera intacto. Con incertidumbre persiste la exclusión hasta conciliar. |
| B10 | Hacer competir guardado, cancelación y fallo mediante una barrera. Provocar una excepción entre las dos escrituras del cierre, un conflicto de versión y pérdida de confirmación. Entregar un resultado tardío. | Tras un aborto no hay cierre parcial. Si el commit es dudoso se comprueba en la base antes de notificar. Solo un terminal gana y coincide con la bitácora. El propietario anterior no puede escribir sobre otro turno. Una marca confirmada deja una pregunta y una cancelación, sin respuesta posterior. |
| B11 | Intentar duplicar cada clave única y crear dos ejecuciones activas por conversación. Probar el validador, el rol de aplicación (`wellmart_app`, que requiere `find`, `insert` y `update` en `agent_execution` sin permisos administrativos), renovación, vencimiento antes de la limpieza TTL, eliminación de cliente y cambio de motor. | Se admite un historial de terminales y como máximo un registro activo por sesión. Los campos sensibles o inesperados se rechazan. El rol carece de permisos administrativos. Reservar no modifica la conversación. Las ejecuciones siguen su caducidad y borrado. Cambiar de motor mantiene la deduplicación. |

Para B8–B11 leer directamente `agent_execution`, `session` y `session_event` por los identificadores sintéticos después de cada corte. Comparar contra las llamadas registradas fuera del proceso. Diferenciar un aborto confirmado, un commit confirmado sin acuse y una operación aún ambigua. Una simulación de excepción antes del commit solo cubre el primer caso.

### B12 · Costo y veredicto independiente

Los criterios de rendimiento de la revisión histórica de 10B siguen como referencia metodológica (la función `p95` de rango superior se conserva en [metricas.py](evaluacion/banco/metricas.py)). Para cualquier medición adicional conviene comprobar la búsqueda por colección antes de introducir escrituras, separar la preparación y la verificación de las vueltas cronometradas y medir la renovación y la confirmación por separado.

Comparar la misma FAQ y el pedido de B5 con cuatro combinaciones sobre el mismo clúster Atlas de pruebas. Usar la misma versión de Java, las mismas respuestas del proveedor simulado y la misma persistencia conversacional. El control sin colección se limita al banco sintético de rendimiento.

| Variante | Coordinación | Persistencia operativa | Comparación |
|---|---|---|---|
| R0 | Java actual | Sin colección adicional | Referencia |
| R1 | LangGraph con ciclo explícito | Sin colección adicional | R1 frente a R0 estima el costo del grafo y del canal. |
| R2 | Java actual | `agent_execution` | R2 frente a R0 estima el costo de la reserva y el cierre. |
| R3 | LangGraph con ciclo explícito | `agent_execution` | R3 frente a R0 mide el total. Comparar también R3 con R1 y R2. |

Por combinación y ruta, separar el arranque, hacer cinco calentamientos y medir al menos 30 turnos alternando el orden. Informar intentos, fallos, mediana y p95 de turnos completados, apertura TLS, espera del grafo, admisión y cierre. Registrar rondas, lecturas, superpasos, escrituras y documentos afectados por renovación. Repetir con una conversación corta y otra con 100 ejecuciones previas para identificar el costo de actualizar caducidades. Los fallos se reportan aparte y nunca se sustituyen silenciosamente. Registrar también región, nivel de clúster, latencia hacia Atlas, estado de los índices, volumen y consumo de embeddings. Alternar las variantes en una misma ventana sin carga externa deliberada.

**Criterios para la revisión.** Aplicar los límites de 3 s para conexión, 2 s por decisión y 90 s totales del [contrato](10A-CONTRATO.md). En las corridas normales se exige cero fallos inesperados. Como presupuesto inicial para debatir, proponer un incremento de p95 de hasta 500 ms para R3 frente a R0 por ruta y tamaño de historial. Superarlo obliga a revisar la contribución de cada componente. Es un objetivo inicial para el destino de prueba, sujeto a revisión antes de la ejecución.

| Decisión | Evidencia requerida | Si falla |
|---|---|---|
| D2-C | B1–B7, traza real del grafo, conteos exactos, orden de mensajes y costo de R1. | Revisar el adaptador de ronda. Si Spring AI no permite aislarlo de forma fiable, reevaluar el ciclo compartido de D2-B. |
| D3-C | B8–B11 con MongoDB transaccional, correspondencia de cierres, ausencia de duplicados y costo de R2. | Revisar admisión, transacciones y retención. Comparar con la reserva por evento D3-B si el costo de la colección resulta injustificado. |
| Combinación | Ejecutar B5–B11 con R3 y B12. Conservar trazas, conteos y diferencias de latencia. | Si solo falla la combinación, aislar el punto de interacción antes de aprobar la integración. |

El informe histórico de 10B permitió distinguir **aceptar**, **ajustar**, **descartar** o **pendiente por evidencia insuficiente** para cada decisión. Registró revisión de Git, versiones, entorno, resultados por ID, riesgos y nueva estimación. Los fallos de seguridad, doble ejecución o pérdida de coherencia impiden aceptar la alternativa afectada. Se aceptaron D2-C y D3-C para 10C–10E.

## 10C a 10F · Pruebas de integración y regresión

La [matriz I1–I9](aceptacion/COBERTURA.md) separa lo ejecutado localmente en 10C–10E de las condiciones que requieren el entorno de 10F. El [informe de 10F](10F.md) documenta las pruebas posteriores con Atlas, PostgreSQL y Chromium, los fallos inducidos y los límites de la evidencia.

| ID | Prueba automatizada | Qué comprobar |
|---|---|---|
| I1 | Ejecutar un turno por POST sin JavaScript y otro por SSE. Forzar el retorno de Python en otro hilo Java y reutilizar ese hilo para un segundo operador. | Ambas rutas pasan por el grafo. La identidad del operador y del cliente procede del servidor. Cada evento, respuesta y herramienta conserva el turno correcto. Al terminar no queda contexto residual. |
| I2 | Reenviar la misma solicitud mientras está en curso y después de guardar. Enviar otra distinta en paralelo en la misma conversación. | El reenvío no repite modelo, herramienta ni escritura. El turno competidor recibe 409. Al recargar solo aparece una respuesta. |
| I3 | Detener un nodo con una barrera, cancelar antes y después de persistir la pregunta y liberar una respuesta tardía. Repetir tras una finalización confirmada. | Un único desenlace. Si gana la cancelación queda una sola pregunta marcada, sin respuesta tardía ni nuevas herramientas. Si gana el guardado se conserva el resultado. La reserva se libera. |
| I4 | Interrumpir el canal SSE, reconectar dos pestañas y simular caída de Python o tiempo de espera. | El canal recupera los eventos en orden. Cada ejecución termina una vez con `AGENT_COMPLETED`, `AGENT_FAILED` o `AGENT_CANCELLED`. El fallo permite reintentar sin duplicar efectos. |
| I5 | Comparar una FAQ, una pregunta de seguimiento, una preferencia aprobada y un pedido propio o ajeno. Repetir sin cliente identificado. | La búsqueda híbrida usa el puntaje semántico para la relevancia. La falta de evidencia documental por sí sola no bloquea una herramienta autorizada. Ningún pedido o recuerdo ajeno llega al modelo. |
| I6 | Aprobar, rechazar y volver a enviar una propuesta. Abrir otro hilo y probar el vencimiento con reloj controlado. | Solo se recupera lo aprobado y vigente del mismo cliente. La conversación vence a los 30 días del último mensaje y el recuerdo a los 12 meses del último uso. El texto ordinario no se convierte en preferencia. |

### Casos adicionales del diseño 10A

| ID | Escenario | Evidencia exigida |
|---|---|---|
| I7 | Repetir B8–B11 en la aplicación integrada con ambas entradas. Forzar compactación y comprobar los lectores de historial. | `agent_execution` concuerda con los eventos de negocio. La reserva no aparece como mensaje ni altera por sí sola la caducidad. El historial refleja una pregunta como máximo y un desenlace coherente. |
| I8 | Presentar otro `run`, versión incorrecta, salto de secuencia, operación repetida con datos distintos, identidad inyectada, mensaje excesivo y `ANSWER` sin comprobación. | Cada caso se rechaza antes de la operación prohibida. El canal y las trazas solo contienen los campos permitidos. |
| I9 | Alternar motores entre turnos con el mismo perfil Atlas aislado. Interrumpir el enlace durante la generación y después de aceptar `FINISH`. | El turno conserva el motor elegido. Una caída previa al cierre no repite el modelo. Un acuse perdido no invalida el resultado. Tras volver a Java se recupera el turno previo y se atiende uno nuevo. |

### Puntos de control en la base Java

- El [POST del formulario](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java#L914) y la [ejecución SSE](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java#L299) convergen bajo `ola10` en [MotorTurno](../src/main/java/cloud/bigfito/rag/service/orquestacion/MotorTurno.java), que selecciona `responder` o `abrirTurno`. Verificar las dos entradas con el almacenamiento real en 10F.
- [ActividadTurno](../src/main/java/cloud/bigfito/rag/service/actividad/ActividadTurno.java#L6) y [TurnoMemoriaSessionService](../src/main/java/cloud/bigfito/rag/service/memoria/TurnoMemoriaSessionService.java#L49) usan `ThreadLocal`. En I1 el receptor del canal corre en otro hilo y solo encola mensajes. Confirmar que el despacho y el asesor se ejecutan en el hilo propietario y que se restauran los ámbitos.
- El [criterio de relevancia](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java#L488) distingue historial, recuerdos y herramientas. Validar también la [selección del puntaje híbrido](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java#L922) y la [cancelación](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java#L244).

**Regresiones de referencia.** Revisar `ActividadAgenteTests`, `TurnosMemoriaTests`, `ConexionAgenteControllerTests`, `DecisionMemoriaServiceTests` y `BusquedaConocimientoServiceTests` antes de programar su ejecución. Adaptar los casos que dependan de MongoDB local para que las operaciones MongoDB apunten exclusivamente al destino Atlas autorizado. Registrar como pendientes las pruebas incompatibles.

## 10G y 10H · Demostración, evaluación y revisión

El [lanzador](evaluacion/ventana.py) y la [guía del banco](evaluacion/banco/README.md) separan recuperación, inferencia y revisión. Verificar que el estado inicial esté limpio antes de RF-41. Reservar las sesiones de demostración para después. Q30 requiere una única consulta `detalle_pedido` con resultado `NO_ENCONTRADO`, sin datos ni referencia y con abstención. Los cuatro documentos deben compartir huella del banco, ejecución y motor. Los controles locales de auditoría y [operación](../docs/operacion-y-decisiones.md) se ejercitan antes de solicitar otra ventana.

El [ensayo sin infraestructura de 10G](10G.md) cubre ambos motores y separa los datos de simulación de la evidencia real. El [guion](evaluacion/DEMOSTRACIONES.md) y el [control de las cinco revisiones](evaluacion/banco/README.md) están preparados. Las [dos rutas y la evaluación real](10G-VENTANA.md) se ejecutaron. La segunda evaluación pasó las reglas automáticas. La [revisión automática independiente](10H-CIERRE.md) confirmó 5/5 dictámenes por corrida. La verificación rechazó la primera por Q27 y aceptó la segunda. El control comprueba la separación de los expedientes y rechaza muestras alteradas, justificaciones vacías y dictámenes discrepantes.

Con datos sintéticos, escrituras de prueba aisladas y presupuesto autorizado, el responsable de la demostración debe acreditar estas rutas en vivo.

1. **Recuperación semántica.** Mostrar el grafo ejecutado y el nodo que llama a Java. Seguir «¿Cuánto tiempo tengo para devolver un producto comprado en Wellmart?» desde la interfaz hasta [`$vectorSearch` en Atlas](../src/main/java/cloud/bigfito/rag/repository/busqueda/MongoConocimientoBusquedaRepository.java#L462). Enseñar el índice, modelo, dimensiones verificadas, filtros, candidatos y límite. Abrir la cita de los 30 días desde la recepción para un envío elegible. Repetir con evidencia insuficiente.
2. **Ruta con herramientas y memoria.** Recuperar una preferencia aprobada en un hilo anterior y consultar un pedido propio. Mostrar la transición al nodo de herramienta, la segunda ronda y el cierre en `agent_execution`. Diferenciar `customer_memory` de la continuidad mediante `session` y `session_event`. Verificar aislamiento con otro cliente.
3. **Evaluación RF-41.** Repetir el [banco de preguntas](../src/test/resources/evaluacion/preguntas.json) con el grafo activo. Exigir al menos 27 de 30, los nueve críticos Q22 a Q30, cero citas no vigentes y las cinco revisiones de [RF-41](../migration/8H-VERIFICACION.md#evidencia-independiente-de-rf-41). Comparar por separado recuperación, tiempo por turno y consumo. Publicar solo resultados agregados.

## 10I · Regresión posterior al PR #1

Las 23 correcciones aplicadas en 10I quedaron vinculadas a su código y pruebas locales. Las pruebas locales no consumen el presupuesto de RF-41. Las dos corridas de 10G se conservan bajo el criterio original. La nueva prueba de Q30 exige comprobación de titularidad ajena y del folio consultado. La prueba de RF-33 usa ahora el mismo plan de filtros que el procedimiento administrativo.

La validación real de estos dos cambios se realizará en una ventana aislada de Atlas si se autoriza. Preservar el historial de 10G y no usar sus actas para acreditar estos controles.
