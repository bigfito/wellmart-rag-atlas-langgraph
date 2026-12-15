# Arquitectura de un turno en la ola 10

**10H.1 · Cierre técnico verificado.** La primera corrida de RF-41 no se aprobó y la segunda se aprobó automáticamente. Consulta los [resultados históricos de 10G](../langgraph/10G-VENTANA.md) y los [criterios de cierre en el visor](wellmart-roc-architecture.html#decisiones). La segunda corrida cumplió RF-41 según el [informe de cierre de 10H](../langgraph/10H-CIERRE.md).

El [visor autónomo](wellmart-roc-architecture.html) abre la ruta de ensayo con `atlas,ola10`. Sus cinco vistas se editan dentro de `main#ola10` en el HTML. El [visor de perfiles base](wellmart-roc-architecture.html?base=1) conserva la [fuente de Archify](diagramas/wellmart-roc.architecture.json) y su revisión histórica. Regenerar el HTML completo desde ese JSON eliminaría la vista de la ola 10.

## Del envío al resultado

El [controlador](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java) recibe el formulario en `POST /home` o inicia el envío progresivo en `POST /home/ejecuciones`. La segunda vía permite seguir los eventos, cancelar y recuperar el resultado por identificador. Cerrar el lector SSE deja el turno en marcha.

| Decisión | Qué se puede comprobar en el código |
|---|---|
| D1 · Hilo propietario | [CanalGrafo](../src/main/java/cloud/bigfito/rag/service/orquestacion/canal/CanalGrafo.java) abre el WSS saliente por turno. El hilo de Java ejecuta las operaciones y confirma el resultado antes del acuse. |
| D2 · C · Control | [graph.py](../langgraph/servicio/graph.py) decide los destinos. [Aristas](../src/main/java/cloud/bigfito/rag/service/orquestacion/canal/Aristas.java) comprueba la transición, la ruta o la referencia. [CopilotoService](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java) resuelve cada paso, incluidas las respuestas locales y la verificación de citas. |
| D3 · C · Escrituras | [ServicioEjecucionAgente](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java) combina conversación, envío y huella de modalidad y consulta. [AdmisionDurable](../src/main/java/cloud/bigfito/rag/service/ejecucion/AdmisionDurable.java) usa la huella de esa clave para admitir o recuperar. |
| D4 · Aislamiento | [ConfiguracionOrquestacion](../src/main/java/cloud/bigfito/rag/config/ConfiguracionOrquestacion.java) restringe el destino a Atlas de ensayo y al clon PostgreSQL. El [servicio Python](../langgraph/servicio/channel.py) exige TLS mutuo. El [protocolo](../langgraph/servicio/protocol.py) limita los mensajes a 16 KiB y la secuencia a 16 pasos. |
| D5 · Reversión | [MotorTurno](../src/main/java/cloud/bigfito/rag/service/orquestacion/MotorTurno.java) selecciona el flujo Java o el grafo según la configuración de arranque. Se reservan 5 de los 90 segundos para cerrar. La recuperación exige una sola JVM propietaria. Volver a Java mantiene los datos y evita repetir una ejecución admitida. |

## Cómo leer el grafo

El [grafo interactivo](wellmart-roc-architecture.html#grafo) reproduce los 11 nodos operativos, el inicio, el fin y las 25 transiciones de [graph.mmd](../langgraph/servicio/graph.mmd). Selecciona **Pedido** para seguir el [ejemplo sintético v2](../langgraph/servicio/pedido.json). Tras la primera ronda, Java valida y ejecuta la lectura. El lote termina, el grafo pide otra ronda y solo una respuesta respaldada pasa de `VERIFY` a `REVIEW`. Los otros botones ilustran rutas posibles.

En [secuencia](wellmart-roc-architecture.html#secuencia), el ciclo `STEP` y `RESULT` se repite por operación. En `SEARCH`, un tema ajeno toma la salida local. Después tienen prioridad los datos permitidos y la memoria útil. La ruta de conocimiento requiere evidencia, coincidencia exacta, recuerdo con historial o búsqueda vacía con herramientas disponibles. Cada solicitud del lote requiere su propia validación. Un rechazo o una lectura denegada lleva a la abstención. Un error de transporte o protocolo se trata fuera de las transiciones normales.

## Qué persiste tras una interrupción

La [vista de persistencia](wellmart-roc-architecture.html#persistencia) distingue el plazo de trabajo del vencimiento TTL. La reserva nueva hereda la caducidad del hilo. [MongoSessionRepository](../src/main/java/cloud/bigfito/rag/repository/memoria/MongoSessionRepository.java) renueva la bitácora y las ejecuciones vigentes al anexar eventos. El [validador e índices](../data-models/mongodb-model/11-ejecuciones-atlas.json) limitan a una reserva activa por hilo.

[MongoEjecucionRepository](../src/main/java/cloud/bigfito/rag/repository/ejecucion/MongoEjecucionRepository.java) comprueba la titularidad y la versión. El cierre normal confirma el estado y el evento terminal en la misma transacción e incluye la pregunta si falta. Al recuperar una reserva huérfana, la conciliación conserva la exclusión hasta confirmar `FAILED` con motivo `INTERRUPTED`. Solo agrega un evento de fallo si ya había pregunta. El vencimiento del plazo por sí solo no acredita la pérdida del propietario.

## Evidencia de la ventana autorizada

[10F](../langgraph/10F.md) acreditó la integración aislada con proveedor sintético. En la [simulación de 10G](../langgraph/10G.md), cada motor recorrió 30 casos con dobles. Las dos mediciones reales de RF-41 usaron LangGraph y el mismo banco.

| Medición real | Aciertos | Críticos | Citas no vigentes | Aciertos estrictos | Dictamen automático |
|---|---:|---:|---:|---:|---|
| [Primera](../langgraph/evidencia/10g/medicion-1.json) | 29/30 | 8/9 | 0 | 26/30 | No aprobado |
| [Segunda, tras las correcciones](../langgraph/evidencia/10g/medicion-2.json) | 30/30 | 9/9 | 0 | 28/30 | Aprobado |

La primera medición falló un caso crítico. La segunda registró dos observaciones leves y ninguna grave. La búsqueda híbrida mantuvo los 18 aciertos en 19 consultas documentales de 8H. La mediana por pregunta fue de 18,765 s y el p95 de 25,448 s.

El guion interrumpió el primer intento web en la etapa 2. En el segundo, las [dos rutas web](../langgraph/evidencia/10g/demostraciones.json) confirmaron la cita y la abstención, la aprobación y recuperación de la preferencia en otro hilo, el pedido propio, la denegación ajena y el reenvío. La demostración completó cinco turnos en cuatro conversaciones. El cotejo conjunto de la evaluación y la demostración verificó **36/36 cierres sin diferencias**.

Se confirmó la retirada del M20 y la restauración del proyecto hermano. La autorización de esta ventana no cubre gastos futuros.

## RF-41 v0.61 · Alternativa B

El usuario aprobó dos modalidades de revisión independiente. Se conservan el banco, los jueces y los umbrales de **al menos 27/30 aciertos, 9/9 críticos (Q22–Q30) y cero citas no vigentes**. Las dos modalidades revisan las mismas cinco muestras distintas de cada ejecución. Cada corrida conserva su selección y su resultado automático.

| Modalidad | Cómo se contrasta cada muestra |
|---|---|
| Humana | Una persona compara la frase con su evidencia y justifica su decisión sobre el dictamen del juez. |
| Automática | Un segundo modelo distinto del juez original evalúa la frase y la evidencia en un contexto independiente por ejecución, sin conocer el veredicto ni el motivo previos. El cotejo se realiza después de registrar su dictamen. |

El acta identifica la ejecución, la modalidad, el modelo generador, el juez original y la persona revisora o el segundo modelo. Conserva las huellas de la ejecución y del expediente. Por cada muestra registra su identificador, la evidencia, el dictamen y la razón.

**Cualquier discrepancia o insuficiencia bloquea la aceptación hasta su conciliación documentada.** La conciliación se vincula a la ejecución y al expediente sin sustituir los dictámenes originales. El revisor independiente coincidió con el juez en 5/5 muestras de cada corrida. El [informe de cierre](../langgraph/10H-CIERRE.md) conserva el rechazo de la primera por Q27 y la aceptación de la segunda.

## Comprobación local

Desde la raíz y con el entorno Python del proyecto ya instalado, estas pruebas se ejecutan sin bases ni proveedor.

```powershell
langgraph\.venv\Scripts\python.exe -B docs\diagramas\test_ola10.py -v
langgraph\.venv\Scripts\python.exe -B -m unittest discover -s langgraph/servicio -p test_graph.py -v
```

El [control documental](diagramas/test_ola10.py) coteja las cifras con los tres agregados de 10G y comprueba las etiquetas y los extremos de las flechas, los recorridos, el pedido de ejemplo, las operaciones Java, la secuencia, el esquema y los enlaces. Es una comprobación estática. La [suite del grafo](../langgraph/servicio/test_graph.py) contrasta la exportación compilada con `graph.mmd` y ejercita las rutas con un canal simulado.
