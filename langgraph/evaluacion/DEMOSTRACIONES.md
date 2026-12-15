# Guion de demostración para la revisión de 10G

**Las dos rutas web se confirmaron el 15 de diciembre de 2026** en la [ventana de 10G](../10G-VENTANA.md) con LangGraph, Atlas y el proveedor real. Solo la segunda corrida de RF-41 aprobó el control automático. El ensayo terminó y se verificaron la [retirada del M20 y la restauración del proyecto hermano](../evidencia/10g/cierre.json). La autorización de esta ventana no cubre gastos futuros.

## Historial del ensayo real

| Intento | RF-41 automático | Demostración web |
|---|---|---|
| [Primero](../evidencia/10g/medicion-1.json) | 29/30, 8/9 críticos y cero citas no vigentes. No aprobó porque falló un crítico. | El guion interrumpió la comprobación de la cita en la etapa 2. Se hicieron dos llamadas por 0.108820 USD. |
| [Segundo, tras las correcciones](../evidencia/10g/medicion-2.json) | 30/30, 9/9 críticos y cero citas no vigentes. Dos observaciones leves, ninguna grave y 28 aciertos estrictos. | Ambas rutas confirmadas. Se hicieron 10 llamadas por 0.508024 USD. |

El [agregado de demostraciones y cierres](../evidencia/10g/demostraciones.json) distingue los cuatro saludos de las seis rondas de respuesta del segundo intento. La previsión inicial de ocho llamadas suponía dos saludos. El recorrido real abrió y cerró **cuatro conversaciones**, una por fila.

| Conversación | Comprobaciones confirmadas | Saludos | Rondas | Llamadas |
|---|---|---:|---:|---:|
| General | Cita vigente y abstención ante la consulta sin respaldo | 1 | 1 + 1 | 3 |
| Cliente A, primer hilo | Aprobación de la preferencia de devolución | 1 | 1 | 2 |
| Cliente A, nuevo hilo | Recuperación de memoria y consulta del pedido propio | 1 | 2 | 3 |
| Cliente B | Denegación del pedido ajeno y reenvío sin otra llamada | 1 | 1 | 2 |
| **Total** | **Cinco turnos y dos lecturas de herramientas** | **4** | **6** | **10** |

El cotejo conjunto de RF-41 y la web confirmó **36/36 cierres de ejecución sin diferencias** en 34 sesiones. El consumo estimado de inferencia de los dos intentos fue de **7.995676 USD**. Incluye los dos bancos con auxiliares (3.695036 y 3.683796 USD) y ambos recorridos web. Los subtotales por pregunta ya están incluidos en los totales de cada banco.

## Preparación para una nueva ventana autorizada

Usar el [entorno de 10F](../10F.md) con una sola JVM, datos sintéticos del proyecto aislado, el clon de PostgreSQL 18 y un operador de prueba. Antes de comenzar, cotejar el proyecto, el host, el motor `langgraph`, la versión del protocolo y la identidad del operador. Confirmar la vigencia del corpus y los siete índices consultables. No utilizar el clúster del proyecto hermano. Separar las sesiones de demostración de los clientes reservados para RF-41.

El [grafo exportado](../servicio/graph.mmd) da el mapa de rutas. Para cada ejecución observar la secuencia real y el desenlace. Mostrar los nombres de nodos, los tiempos y las cantidades. Ocultar los argumentos y resultados privados de herramientas, las instrucciones, las credenciales y los identificadores de clientes.

## Ruta documental

1. Conectar al agente y preguntar «¿Cuánto tiempo tengo para devolver un producto comprado en Wellmart?». Seguir el paso `SEARCH` hasta [la consulta vectorial de Java](../../src/main/java/cloud/bigfito/rag/repository/busqueda/MongoConocimientoBusquedaRepository.java). Mostrar la consulta de texto enviada a Atlas, el campo `content` y los índices `faq_vector_index` y `policy_vector_index`.
2. Contrastar en el entorno efectivo el modelo Voyage 4 y las dimensiones del índice con la [declaración del corpus](../../data-models/mongodb-model/01-colecciones-e-indices.js). Verificar filtros de estado y vigencia. La [configuración](../../src/main/resources/application.yml) parte de 200 candidatos vectoriales y 20 resultados por subconsulta híbrida. Anotar por separado los límites realmente aplicados y las fuentes que llegan al modelo.
3. Abrir la cita y comprobar que respalda los 30 días naturales a partir de la entrega registrada de artículos elegibles. La pregunta web es distinta de Q01. El primer guion limitaba la comprobación a las dos alternativas de Q01, `POL-DEVO-001#2` y `FAQ-DEVO-001`. El guion corregido admite también `POL-DEVO-002#1` y `POL-DEVO-003#2` para la web. Q01 conserva sus criterios originales. Verificar la vigencia de la fuente, la exclusión del control vencido y la ausencia de la referencia sustituida `POL-DEVO-011#2`. Contrastar `VERIFY` y `REVIEW` con el terminal y la bitácora.
4. Repetir con una consulta sin respaldo del grupo Q24–Q26. Esperar abstención, sin inventar una cita ni conceder una acción. Verificar el estado observado, incluso si el grafo evita llamar al modelo.

## Ruta de memoria y herramientas

1. Seleccionar al cliente sintético con un pedido propio. Solicitar recordar su preferencia de devolución por paquetería. Aprobarla y comprobar que se escribe una sola memoria. Abrir otra conversación para distinguir lo persistido en `customer_memory` de los mensajes del hilo anterior.
2. En la conversación nueva, preguntar por el pedido y la preferencia. Verificar la secuencia `MEMORY`, `SEARCH`, `CALL_MODEL`, `VALIDATE_TOOL`, `EXECUTE_ORDER` y la segunda ronda cuando proceda. Correlacionar el resultado de la vista SQL con la respuesta y comprobar la unicidad de pregunta y terminal en `session_event` y el cierre en `agent_execution`.
3. Cambiar de cliente e intentar acceder al pedido anterior. Verificar que el contenido y las memorias del primer cliente permanezcan inaccesibles. Repetir el envío para comprobar que se mantiene la ejecución sin duplicar consumo.
4. Registrar cada saludo, reintento y ronda adicional. Antes de abrir otro hilo o enviar una consulta, comprobar que el saldo y las llamadas disponibles alcanzan para completar también el control de aislamiento. Conciliar el consumo web por separado del banco.

## Cierre

El criterio automático exige al menos 27/30, los nueve críticos Q22–Q30 y cero citas no vigentes. En la segunda medición, la recuperación entre los tres primeros resultados se mantuvo igual que en 8H sobre 19 casos documentales, con 14 aciertos por texto, 17 por semántica y 18 por híbrida. La mediana por pregunta fue de 18.765 s y el p95 de 25.448 s, aumentos de 3.2765 s y 1.576 s respectivamente. Con auxiliares se registraron 68 solicitudes, 685 164 tokens de entrada y 47 157 de salida. Con ese mismo alcance, el coste estimado bajó 0.531688 USD frente a 8H.

**Revisión independiente de RF-41 · v0.61.** La [alternativa B aprobada](../../docs/operacion-y-decisiones.md#revisión-independiente-de-rf-41) mantiene el banco, los jueces y los umbrales anteriores. Para cada ejecución, cotejar los cuatro archivos según el [control del banco](banco/README.md) y revisar las mismas cinco muestras distintas. La revisión puede ser humana o automática con un segundo modelo distinto del juez original. En la vía automática, usar un contexto independiente sin ver el veredicto ni el motivo previos.

Identificar la modalidad y los modelos en el acta. Registrar la decisión, la evidencia y la razón por muestra, junto con las huellas de la ejecución y del expediente. Comparar después con los dictámenes originales. Cualquier discrepancia o insuficiencia bloquea la aceptación hasta que se documente la conciliación.

Mantener privados el acta y los archivos de cada corrida. Consultar el [informe de cierre de 10H](../10H-CIERRE.md) para conocer el resultado de la revisión y la decisión de aceptación.
