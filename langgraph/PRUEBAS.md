# Pruebas de aceptación de LangGraph

**Punto de partida.** El [informe de 8H](../migration/8H-VERIFICACION.md#rf-41-después-del-corte) describe la aplicación Java anterior. Aprobó 30 de 30 respuestas y recuperó la referencia entre los tres primeros resultados híbridos en 18 de 19 casos. La versión con grafo requiere su propia medición.

Cada fila define un criterio. El responsable de integración registra en el plan la revisión de Git, el entorno, el resultado y la evidencia de cada ejecución. Las filas que dependen de componentes aún por conectar siguen pendientes hasta ejecutarlas en esa integración.

## 10B · Prueba local sin servicios externos

| ID | Ejercicio automatizado | Resultado exigido |
|---|---|---|
| B1 | Ejecutar el grafo con búsqueda y redacción controladas. Probar puntajes 0,666 y 0,667 por separado. | Una búsqueda por pregunta válida. El primer caso se abstiene sin llamar al modelo. El segundo admite una respuesta con cita vigente. |
| B2 | Probar una lista vacía, una cita ausente, una cita inventada y una excepción del proveedor. | Distinguir falta de evidencia y fallo técnico. Descartar la respuesta sin respaldo y ocultar detalles internos de errores. |
| B3 | Ejecutar el servicio de búsqueda Java con repositorio simulado en modo Atlas. Pasar el arreglo de `target/langgraph-faq.json` al nodo Python para la misma pregunta. | Java procesa la consulta como texto para la búsqueda semántica y excluye fuentes obsoletas. El grafo reconoce `FAQ-DEVO-001` y conserva su cita. |

El intercambio de un archivo en B3 verifica el formato de los datos. Aún se debe demostrar la comunicación entre servicios y la ejecución de la búsqueda en Atlas.

## 10C a 10F · Pruebas de integración y regresión

| ID | Prueba automatizada | Qué comprobar |
|---|---|---|
| I1 | Ejecutar un turno por POST sin JavaScript y otro por SSE. Forzar el retorno de Python en otro hilo Java y reutilizar ese hilo para un segundo operador. | Ambas rutas pasan por el grafo. La identidad del operador y del cliente procede del servidor. Cada evento, respuesta y herramienta conserva el turno correcto. Al terminar no queda contexto residual. |
| I2 | Reenviar la misma solicitud mientras está en curso y después de guardar. Enviar otra distinta en paralelo en la misma conversación. | El reenvío no repite modelo, herramienta ni escritura. El turno competidor recibe 409. Al recargar solo aparece una respuesta. |
| I3 | Detener un nodo con una barrera, cancelar antes y después de persistir la pregunta y liberar una respuesta tardía. Repetir tras una finalización confirmada. | Un único desenlace. Si gana la cancelación queda una sola pregunta marcada, sin respuesta tardía ni nuevas herramientas. Si gana el guardado se conserva el resultado. La reserva se libera. |
| I4 | Interrumpir el canal SSE, reconectar dos pestañas y simular caída de Python o tiempo de espera. | El canal recupera los eventos en orden. Cada ejecución termina una vez con `AGENT_COMPLETED`, `AGENT_FAILED` o `AGENT_CANCELLED`. El fallo permite reintentar sin duplicar efectos. |
| I5 | Comparar una FAQ, una pregunta de seguimiento, una preferencia aprobada y un pedido propio o ajeno. Repetir sin cliente identificado. | La búsqueda híbrida usa el puntaje semántico para la relevancia. La falta de evidencia documental por sí sola no bloquea una herramienta autorizada. Ningún pedido o recuerdo ajeno llega al modelo. |
| I6 | Aprobar, rechazar y volver a enviar una propuesta. Abrir otro hilo y probar el vencimiento con reloj controlado. | Solo se recupera lo aprobado y vigente del mismo cliente. La conversación vence a los 30 días del último mensaje y el recuerdo a los 12 meses del último uso. El texto ordinario no se convierte en preferencia. |

### Puntos de control en la base Java

- El [POST del formulario](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java#L914) y la [ejecución SSE](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java#L299) convergen en [CopilotoService.responder](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java#L370). Revisar las dos entradas al conectar el grafo.
- [ActividadTurno](../src/main/java/cloud/bigfito/rag/service/actividad/ActividadTurno.java#L6) y [TurnoMemoriaSessionService](../src/main/java/cloud/bigfito/rag/service/memoria/TurnoMemoriaSessionService.java#L49) usan `ThreadLocal`. Una llamada de retorno desde Python no hereda ese estado. Java debe validar la correlación y restaurar el ámbito del turno antes de usar el asesor de memoria.
- El [criterio de relevancia](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java#L488) distingue historial, recuerdos y herramientas. Validar también la [selección del puntaje híbrido](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java#L922) y la [cancelación](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java#L244).

Para repetir las pruebas Java de referencia desde la raíz en PowerShell, usar el entorno de pruebas aislado. Al incorporar el grafo, ejecutar los mismos escenarios con la nueva ruta activa y comprobar la traza de nodos.

```powershell
.\mvnw.cmd "-Dtest=ActividadAgenteTests,TurnosMemoriaTests,ConexionAgenteControllerTests,DecisionMemoriaServiceTests,BusquedaConocimientoServiceTests" test
```

## 10G y 10H · Demostración y evaluación pendientes

Con datos sintéticos, escrituras de prueba aisladas y presupuesto autorizado, el responsable de la demostración debe acreditar estas rutas en vivo.

1. **Recuperación semántica.** Mostrar el grafo ejecutado y el nodo que llama a Java. Seguir «¿Cuánto tiempo tengo para devolver un producto comprado en Wellmart?» desde la interfaz hasta [`$vectorSearch` en Atlas](../src/main/java/cloud/bigfito/rag/repository/busqueda/MongoConocimientoBusquedaRepository.java#L462). Enseñar el índice, modelo, dimensiones verificadas, filtros, candidatos y límite. Abrir la cita de los 30 días desde la recepción para un envío elegible. Repetir con evidencia insuficiente.
2. **Ruta alternativa.** Preguntar por una preferencia aprobada en un hilo anterior. Mostrar la lectura de `customer_memory`, el aislamiento entre clientes y la diferencia respecto del seguimiento dentro del mismo hilo mediante `session` y `session_event`. Explicar qué decide el grafo, qué propone el modelo y qué valida Java.
3. **Evaluación RF-41.** Repetir el [banco de preguntas](../src/test/resources/evaluacion/preguntas.json) con el grafo activo. Exigir al menos 27 de 30, los nueve críticos Q22 a Q30, cero citas no vigentes y las cinco revisiones de [RF-41](../migration/8H-VERIFICACION.md#evidencia-independiente-de-rf-41). Comparar por separado recuperación, tiempo por turno y consumo. Publicar solo resultados agregados.
