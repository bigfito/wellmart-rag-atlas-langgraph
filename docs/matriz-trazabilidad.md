# 🧭 Matriz de trazabilidad

Relaciona cada requerimiento con su código, su prueba y su avance (RF-48). Los requerimientos
completos se definieron en el documento base `wellmart-mongodb-rag-v1.docx` (archivado fuera del repositorio).

Consulta los [contratos de la aplicación](contratos-aplicacion.md), la
[guía operativa](operacion-y-decisiones.md) y la
[arquitectura de la ola 10](arquitectura-ola10.md).
Los cortes de las olas anteriores conservan la versión y los resultados de cada corrida.

**Entorno vigente:** stack Docker Compose `wellmart-rag-atlas-langgraph` (`postgres` y `fechas`) y MongoDB Atlas en `cluster-gcp-mx.dehxap.mongodb.net` (`cluster-gcp-mx`), base `wellmart`, usuario administrador `bigfito`, usuario de aplicación `wellmart_app`, colección de operadores `usuario` e índices `faq_search_index`, `faq_vector_index`, `policy_search_index`, `policy_vector_index`, `session_text_index`, `session_autoembed_index` y `memory_autoembed_index`.

**Corte de esta matriz: commit `7287043`, 15 de diciembre de 2026.**

## Ola 10 · Validación 10J e integración en `main` · 15 de diciembre de 2026

La validación histórica 10J parte de `1e974b3`. Usó el clúster persistente de LangGraph en Atlas, la base `wellmart` y el clon PostgreSQL 18.

| Control | Resultado registrado en 10J |
|---|---|
| RF-33 en el M20 | El aborto inducido después de borrar memorias y ejecuciones conservó los doce documentos originales. El borrado confirmado retiró dos documentos por colección en `customer_memory`, `agent_execution`, `session_event` y `session`. Los cuatro documentos del cliente testigo quedaron intactos y la segunda solicitud eliminó cero documentos. |
| RF-41 | 30/30 aciertos, incluidos los 9 críticos, sin omisiones ni citas no vigentes. El juez marcó 125 de 129 frases como respaldadas y cuatro con observaciones leves, en Q02, Q09, Q15 y Q22. Un criterio hipotético sin matices dejaría 26/30. |
| Q30 reforzado | Antes del turno se comprobó que `WM-0002` existía una vez y pertenecía a otro cliente. Se invocó `detalle_pedido` una sola vez y el evento acreditó el folio y la titularidad ajena. El resultado fue `NO_ENCONTRADO` sin datos ni referencia y la respuesta se abstuvo sin frases. |
| Revisión ciega | Una sesión independiente recibió solo las cinco muestras y las instrucciones de RF-41 v0.61. Las cinco clasificaciones coincidieron con el juez. Es una validación interna, sin certificación externa. |
| Persistencia | La lectura de Atlas confirmó 30 sesiones, 31 turnos distintos con LangGraph v2 y 62 mensajes. Cada turno tuvo una pregunta y un único cierre `COMPLETED`. |

La mediana por pregunta fue de 18,789 s y el p95 de 28,216 s. La regresión local de 10J sumó 1 157 pruebas correctas.

**Integración.** El [PR #1](https://github.com/bigfito/wellmart-roc-atlas/pull/1) se integró en `main` el 15 de diciembre de 2026 mediante el commit `23d4573`. El commit posterior `7287043` incorpora `autoEmbed` en la memoria y el historial de Atlas (RF-04, RF-30, RF-34 y RF-64).

**Evidencia.** Las cifras de 10J proceden del informe histórico de 10J y del registro de fase correspondiente. Sus agregados no están versionados en `langgraph/evidencia/`. Los expedientes permanecen en `target/10g`, fuera de Git. Hallazgo H-008, pendiente de decisión.

## Ola 10 · RF-41 con LangGraph y el proveedor real · 15 de diciembre de 2026

**Actualización 10I.** El control de Q30 exige comprobar la titularidad ajena en el clon y el folio realmente utilizado. Estos dos indicadores faltan en la evidencia anterior. La prueba de RF-33 en Atlas de 10G ejercitó el aborto con documentos conocidos. Queda diferenciada de la nueva prueba de selección por cliente y sus sesiones.

**La primera corrida no aprobó. La segunda aprobó la evaluación automática.** La revisión automatizada independiente coincidió en 5/5 muestras por corrida. El [cierre técnico de 10H](../langgraph/10H-CIERRE.md) acepta la segunda conforme a RF-41 v0.61 y mantiene el rechazo de la primera. El [informe de la ventana](../langgraph/10G-VENTANA.md) recoge las autorizaciones, la demo web y la retirada de recursos.

### RF-41 · Alternativa B aprobada el 15 de diciembre de 2026 · v0.61

La revisión puede ser humana o automática. En cada ejecución se seleccionan cinco muestras distintas. Las dos modalidades usan las mismas cinco muestras de esa ejecución. Se conservan el banco, las referencias, los jueces y los umbrales de aceptación de RF-41. Se requieren al menos 27/30 aciertos, los nueve críticos Q22–Q30 correctos y cero citas no vigentes.

| Modalidad | Cómo se revisan las cinco muestras |
|---|---|
| Humana | Una persona contrasta cada respuesta con la evidencia y registra su dictamen y la razón que lo sustenta. |
| Automática | Un segundo modelo distinto del juez original evalúa las muestras en un contexto independiente. No recibe el veredicto ni el motivo del juez original. El cotejo se hace después de registrar los dictámenes independientes. |

El acta identifica la ejecución, la modalidad y los modelos que generaron y juzgaron las respuestas. Si la revisión es automática, identifica también al segundo modelo. Incluye las huellas de la ejecución y del expediente. Para cada muestra registra su identificador, la evidencia, el dictamen y su razón.

**Cualquier discrepancia o insuficiencia bloquea la aceptación hasta su conciliación documentada.** Esto incluye muestras ausentes o repetidas, evidencia insuficiente y huellas que no coincidan. Se conservan las actas y las marcas originales. La conciliación se documenta por separado y se vincula a la ejecución y al expediente correspondientes.

### Resultados históricos de 10G

Las dos corridas usaron el mismo banco de 30 preguntas, sin omisiones. La alternativa B conserva los resultados automáticos de cada corrida.

| Medición real | Aciertos | Críticos | Citas no vigentes | Aciertos estrictos | Resultado automático |
|---|---:|---:|---:|---:|---|
| [Primera](../langgraph/evidencia/10g/medicion-1.json) | 29/30 | 8/9 | 0 | 26/30 | No aprobada. Falló Q27. |
| [Segunda](../langgraph/evidencia/10g/medicion-2.json) | 30/30 | 9/9 | 0 | 28/30 | Aprobada. Observaciones leves en Q04 y Q09. |

En Q27 una frase de enlace presentó el escalamiento como obligatorio sin citar la regla que lo exigía. La fuente de la promoción estaba vigente. Tras ajustar la verificación y las instrucciones del modelo, se repitió el banco completo. El juez no detectó hallazgos graves en la segunda corrida. Las dos observaciones leves explican la diferencia entre los 30 aciertos y los 28 estrictos.

**Comparación con [8H](../migration/8H-VERIFICACION.md#rf-41-después-del-corte).** La referencia histórica obtuvo 30/30 estrictos. En las tres mediciones, la búsqueda recuperó la fuente esperada entre los tres primeros resultados en 14/19 casos por texto, 17/19 por búsqueda semántica y 18/19 por búsqueda híbrida. Estas cifras corresponden a las 19 preguntas documentales.

| Medición 10G | Mediana por pregunta | p95 por pregunta | Solicitudes con auxiliares | Costo con auxiliares (USD) |
|---|---:|---:|---:|---:|
| Primera | 19,6875 s | 26,269 s | 68 | 3,695036 |
| Segunda | 18,765 s | 25,448 s | 68 | 3,683796 |

El contador de cada corrida incluye sus llamadas auxiliares y excluye las demostraciones y la infraestructura. Frente a 8H, el p95 de la segunda medición aumentó 1,576 s y el costo con auxiliares disminuyó 0,531688 USD.

### Integración y preparación local

| Requisitos | Implementación de la ola 10 | Prueba y alcance |
|---|---|---|
| **Orquestación**<br>RF-02, RF-09, RF-10, RF-46 | En el diseño D2-C ([arquitectura de la ola 10](arquitectura-ola10.md)), el [grafo de Python](../langgraph/servicio/graph.py) decide los pasos. Java conserva el contexto y los datos, invoca una ronda de Spring AI por solicitud del grafo y autoriza hasta tres llamadas a herramientas por turno. El [canal v2](../langgraph/10A-CONTRATO.md) usa WSS con TLS mutuo. | [Grafo compilado](../langgraph/servicio/graph.mmd), [pruebas de transición](../langgraph/servicio/test_graph.py) e [interoperabilidad](../src/test/java/cloud/bigfito/rag/service/orquestacion/InteropGrafoTests.java). I8 comprobó rechazos del protocolo y de accesos ajenos. |
| **Continuidad**<br>RF-03, RF-49, RF-55, RF-63 | En D3-C, formulario y SSE comparten [admisión por clave](../src/main/java/cloud/bigfito/rag/service/ejecucion/AdmisionDurable.java). Java reserva en [`agent_execution`](../data-models/mongodb-model/11-ejecuciones-atlas.json) y [confirma en Atlas](../src/main/java/cloud/bigfito/rag/repository/ejecucion/MongoEjecucionRepository.java) el cierre y su efecto en el historial. La ejecución caduca con `session` y `session_event`. | [Cobertura I1–I9](../langgraph/aceptacion/COBERTURA.md) y [10F](../langgraph/10F.md). I1–I4 cubren identidad, reenvío, conflicto 409, cancelación y reconexión SSE. I7 e I9 cubren compactación, reinicio y reversión sin repetir el modelo. |
| **Datos y fuentes**<br>RF-04, RF-05, RF-07, RF-08, RF-34, RF-44, RF-66 | Java recupera conocimiento en Atlas y consulta pedidos en las vistas del clon PostgreSQL 18. La memoria aprobada persiste en `customer_memory`. Python descarta el estado del turno. | [10F, I5–I6](../langgraph/10F.md#veredicto-de-integración). Se comprobó una FAQ con cita, seguimiento, dos rondas y una lectura del pedido, aislamiento y caducidad de la preferencia. El proveedor simulado terminó el pedido con una abstención programada. |
| **Evaluación**<br>RF-41, RF-42, RF-45 | El [adaptador](../src/test/java/cloud/bigfito/rag/evaluacion/TurnosEvaluacion.java) conserva el motor para el turno previo de Q19. Las [métricas](../src/test/java/cloud/bigfito/rag/evaluacion/MetricasEvaluacion.java) separan rondas, herramientas, juez y auxiliares. | [Ensayo local](../src/test/java/cloud/bigfito/rag/evaluacion/EnsayoLocal10GTests.java), [control del banco](../langgraph/evaluacion/banco/README.md) y [guion](../langgraph/evaluacion/DEMOSTRACIONES.md). El ensayo local comprueba secuencia y contadores. La tabla anterior recoge las mediciones con el proveedor real. |

**Entorno y reversión.** Tras el prototipo 10B, el equipo incorporó en 10C–10E el [selector](../src/main/resources/application-ola10.yml) con `java` por omisión y `langgraph` como alternativa. El motor permanece fijo durante el turno. El plazo de 90 s reserva los últimos cinco para el cierre. La reversión conserva `atlas,ola10`, las colecciones y los índices. Se probó una JVM propietaria a la vez. Community queda fuera de esta ola.

**10F.** Con ambos motores se probaron formulario y SSE contra Atlas M20 aislado y el clon PostgreSQL de uso excluyente (véase [10F](../langgraph/10F.md)). El cotejo histórico de 10F encontró cero discrepancias en 43 ejecuciones de la aplicación. Los 41 turnos con pregunta tuvieron un solo desenlace y dos interrupciones previas quedaron sin mensajes. El cierre del entorno de 10F confirmó la baja del clúster y la detención del clon.

**10G local.** El [informe](../langgraph/10G.md) registra 859 pruebas locales. [LangGraph](../langgraph/evidencia/10g/simulacion-langgraph.json) y [Java](../langgraph/evidencia/10g/simulacion-java.json) recorrieron 30 casos cada uno, incluidos los nueve críticos, más un turno previo para Q19. Se simularon el proveedor, el juez, la recuperación, SQL y la persistencia. Estos recuentos no miden aciertos, latencia real ni consumo del proveedor.

**Autorizaciones.** El adelanto documental del [plan de la ola 10](../langgraph/PLAN-LANGGRAPH.md) se autorizó solo en local. La [estimación de 10G](../langgraph/10G.md#presupuesto-para-revisión) corresponde a esa preparación. Para la [ventana real](../langgraph/10G-VENTANA.md) se autorizaron 12 USD en total, con 9 USD para RF-41, 1 USD para las dos rutas web y 2 USD para infraestructura. La segunda sesión se limitó a 6,73 USD para RF-41 y 0,90 USD para la demo dentro del mismo presupuesto.

### Funciones sin requisito asignado

Estas funciones de la ola 10 no tienen un requerimiento identificable en la tabla.

| Función | Archivos principales | Estado |
|---|---|---|
| Selector de motor y reversión | [`application-ola10.yml`](../src/main/resources/application-ola10.yml) | Sin requisito asignado. Decisión pendiente. |
| Aprovisionamiento del M20 con Terraform | [`operator10b.py`](../langgraph/terraform/operator10b.py) y [`terraform`](../langgraph/terraform) | Sin requisito asignado. Decisión pendiente. |
| Relevo, respaldo y clon de PostgreSQL 18 | [`propio.py`](../langgraph/pg/propio.py), [`respaldo.py`](../langgraph/pg/respaldo.py) y [`relevo.py`](../langgraph/pg/relevo.py) | Sin requisito asignado. Decisión pendiente. |
| Supervisor de la demo y arranque desde el archivo privado | [`demo_local.py`](../langgraph/demo_local.py) y [`demo_env.py`](../langgraph/demo_env.py) | Sin requisito asignado. Decisión pendiente. |
| Control de gasto y presupuesto | [`Presupuesto10G`](../src/test/java/cloud/bigfito/rag/evaluacion/Presupuesto10G.java) y [`presupuesto.py`](../langgraph/evaluacion/presupuesto.py) | Sin requisito asignado. Decisión pendiente. La fila RF-41 lo enlaza como control de gasto. |
| Visor de arquitectura | [`wellmart-roc-architecture.html`](wellmart-roc-architecture.html) | Sin requisito asignado. Decisión pendiente. |

## Estabilización local previa a la migración a Atlas

La evidencia histórica de v1.0.2 reúne las comprobaciones sobre
`d4242f7` de datos y permisos antes y después de RF-47, las pruebas de RF-45 y la
referencia de rendimiento para la ola 8 (RF-64).
La medición local de RF-41 se separa de la última corrida con el proveedor real.

## Cierre del alcance local · 14 de diciembre de 2026

El balance histórico de 7A reúne los 37 casos aplicables y las correcciones de INC-001 a INC-006. El informe histórico de 7B registra la evaluación con Claude real, el ensayo de demostración y la revisión de identidad visual.

El informe histórico de 7C y 7D distingue la evaluación completa de las repeticiones dirigidas y documenta el ensayo funcional y las consultas en [Compass](compass-7d.md). RF-42 permanece cerrado con la verificación funcional de 7D.

El [cierre de RF-41](cierre-rf41.md) consolida las 30 respuestas de la versión local, incluidas las dos que requirieron una nueva lectura del juez. La auditoría y los resultados por caso acompañan el informe.

## Integración de la ola 6 · 13 de diciembre de 2026

Los tres frentes se unieron sin conflictos en `codex/roc6-integracion`, con base en
`main` en `6255e4b`. La aceptación técnica se refiere a la rama de integración.

| Frente | Requerimiento | Entrega | Integración |
|---|---|---|---|
| A · Criterios de identificación | RF-65 | `9d0753c` | `1b2f17d` |
| B · Actividad del agente en el servidor | RF-63 | `e1432f5` | `44931ba` |
| C · Interfaz del chat | RF-63 | `dee32c9` | `1b206da` |

- **Maven y Node.** Pasaron 971 pruebas unitarias y de capa web, 130 de integración
  con los servicios locales y 36 de JavaScript. Se excluyó únicamente el método de alta de
  `AccesoIntegracionIT` que escribe contraseñas temporales en disco.
- **Chromium.** Pasaron 34 escenarios del chat y 18 de identificación. Se usaron páginas
  de Thymeleaf y respuestas de MockMvc con modelo simulado. Las pruebas de red reprodujeron
  cortes, conflictos, reconexiones y reenvíos. Se verificaron la recuperación de fuentes,
  el borrador, las cancelaciones, la precisión de las marcas de tiempo y el envío sin JavaScript.
- **Alcance.** RF-63 mantiene su carácter opcional. El seguimiento histórico de 7A
  recoge los recorridos con el modelo real.

## Integración de la ola 5 · 13 de diciembre de 2026

En `codex/roc5-integracion`, desde `main` en `582feca`, se unieron los tres frentes sin conflictos.

| Frente | Requerimientos | Entrega | Integración |
|---|---|---|---|
| A · Memoria y conversación natural | RF-55 y RF-56 | `d18cd99` | `1a5c350` |
| B · Menú y políticas | RF-58, RF-61 y RF-62 | `fe81a97` | `b4a334f` |
| C · Chat | RF-51 | `d7b16dd` | `2416c94` |

- **RF-41**. La primera simulación obtuvo 29 de 30. En Q21 el agente pidió el folio, aunque
  la pregunta trataba sobre el seguimiento acordado en una conversación anterior.
  La corrección `34e7388` distingue ese caso de una consulta de estado actual.
  La segunda simulación acertó las 30 sin omisiones.
  En las 19 preguntas con fuentes documentales, la búsqueda híbrida obtuvo Recall@3 de
  18/19 y MRR de 0,7807. En Q06 faltó un grupo entre los tres primeros resultados.
  Esta evaluación utilizó servicios de datos locales, con el copiloto y el juez simulados.
- **Pruebas**. Pasaron 942 pruebas unitarias y de capa web, 130 de integración y
  13 de JavaScript. Se excluyó únicamente el método de alta de `AccesoIntegracionIT`
  que escribe contraseñas temporales en disco, igual que en la ola 4.
- **Chromium**. Sobre páginas generadas por MockMvc pasaron 60 casos de chat con respuestas
  simuladas y ocho recorridos del menú con datos del catálogo local. Se abrió
  `FAQ-COMP-001` y su vínculo a `/politicas/POL-PEDI-001#seccion-1`, con y sin JavaScript
  a 320, 1023, 1024 y 1440 px. El usuario de la prueba era simulado.

## Integración de la ola 4 · 13 de diciembre de 2026

En `codex/roc4-integracion` se unieron RF-57 (`ce6ca0c`), RF-52 a RF-54 (`390982a`) y RF-59 y RF-60 (`c3fbf0f`).
En una copia aislada pasaron 723 pruebas unitarias y 129 de integración. Se excluyó el caso
de alta de operadores de `AccesoIntegracionIT` que escribe contraseñas temporales en disco.
En Chromium, con y sin JavaScript, se comprobó la continuidad del chat al consultar una FAQ
y la decisión única sobre el resumen desde dos pestañas. Se usaron un cliente y un agente
simulados en esa comprobación.

Corte del 13 de diciembre de 2026 para RF-57 en `codex/roc4-kimi`. Pasaron 643 pruebas
unitarias y las 125 de integración ejecutadas en la repetición. Se excluyó el alta de operadores
que escribe contraseñas temporales en disco. La primera ejecución agotó la espera de 20 segundos
para encontrar una memoria vencida en el índice de búsqueda de MongoDB.

## ✅ Lista de comprobación de una entrega

Ninguna entrega se sube sin pasar estos pasos, en este orden:

1. **Compila y pasan sus pruebas unitarias:** `.\mvnw.cmd test`.
2. **Pasa la integración:** `.\mvnw.cmd -Pintegracion verify`, una entrega a la vez, porque la
   base es compartida.
3. **No incluye secretos:** ni `.env`, ni contraseñas, ni claves, ni carpetas de datos entre
   los archivos por subir.
4. **Cumple sus requerimientos:** se comprueba cada criterio de aceptación. Las pruebas nuevas
   deben fallar cuando se rompe el código a propósito.
5. **Lo que una prueba automática no ve, se mide:** la pantalla en el navegador, el corte real
   de un servicio o una pregunta con Claude real.
6. **El commit dice qué requerimientos toca** y esta tabla se actualiza.

## 📖 Cómo leer la tabla

- **Avance.** *En curso* indica implementación parcial en revisión. *Diseñado*: está en el documento base, sin código. *Construido*: el código está
  unido, pero falta comprobar algún criterio. *Probado*: sus criterios se comprobaron.
- **Estado.** Es el del documento base, versión 0.61. *Probado* y *Cerrado* corresponden a la versión en que se verificaron los criterios. El resumen conserva esos cierres históricos. La aceptación de la ola 10 se sigue por separado en la sección inicial.
- **Código y prueba.** Son los archivos principales, no todos.

## 📊 Resumen

| Estado | Requerimientos |
|---|---:|
| Cerrado | 64 |
| Aprobados como opcionales, sin implementación prevista (RF-40 y RF-68) | 2 |
| Unido a otro requerimiento | 2 |
| **Total** | **68** |

## 🗂️ Tabla

| Req. | Qué pide | Código | Prueba | Avance | Estado | En qué se basa |
|---|---|---|---|---|---|---|
| RF-01 | Consultar al copiloto en lenguaje natural | [`ConversacionController`](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java)<br>[`home.html`](../src/main/resources/templates/home.html) | [`ConversacionControllerTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/ConversacionControllerTests.java)<br>[`Fase1IntegracionIT`](../src/test/java/cloud/bigfito/rag/Fase1IntegracionIT.java) | Probado | Cerrado | Conversación de varios turnos, citas y rastro revisados en el navegador. |
| RF-02 | Decidir el camino que sigue cada petición | [`CopilotoService`](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java)<br>[`ConversacionMemoriaService`](../src/main/java/cloud/bigfito/rag/service/memoria/ConversacionMemoriaService.java)<br>[`MotorTurno`](../src/main/java/cloud/bigfito/rag/service/orquestacion/MotorTurno.java) · [Grafo](../langgraph/servicio/graph.py) | [`CopilotoHerramientasTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/CopilotoHerramientasTests.java)<br>[`TopeHerramientasTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/TopeHerramientasTests.java)<br>[Pedido v2](../src/test/java/cloud/bigfito/rag/aceptacion/PedidoV2Tests.java) | Probado | Cerrado | El cierre original corresponde al motor Java. En 10F, I5 verificó las rutas de conocimiento y pedido con el proveedor simulado. |
| RF-03 | Recordar la conversación en curso | [`ConversacionMemoriaService`](../src/main/java/cloud/bigfito/rag/service/memoria/ConversacionMemoriaService.java)<br>[`MongoSessionRepository`](../src/main/java/cloud/bigfito/rag/repository/memoria/MongoSessionRepository.java)<br>[Admisión](../src/main/java/cloud/bigfito/rag/service/ejecucion/AdmisionDurable.java) | [`MemoriaIntegracionIT`](../src/test/java/cloud/bigfito/rag/MemoriaIntegracionIT.java)<br>[`TurnosMemoriaTests`](../src/test/java/cloud/bigfito/rag/service/memoria/TurnosMemoriaTests.java)<br>[Admisión durable](../src/test/java/cloud/bigfito/rag/service/ejecucion/AdmisionDurableTests.java) | Probado | Cerrado | En 10F se cotejaron el cierre único, la recuperación y la caducidad de 30 días. |
| RF-04 | Conservar datos útiles del cliente entre sesiones | [`MemoriaClienteService`](../src/main/java/cloud/bigfito/rag/service/memoriacliente/MemoriaClienteService.java)<br>[`DecisionMemoriaService`](../src/main/java/cloud/bigfito/rag/service/memoriacliente/DecisionMemoriaService.java)<br>[`MongoMemoriaClienteRepository`](../src/main/java/cloud/bigfito/rag/repository/memoriacliente/MongoMemoriaClienteRepository.java) | [`MemoriaClienteIntegracionIT`](../src/test/java/cloud/bigfito/rag/MemoriaClienteIntegracionIT.java)<br>[`MemoriaClienteMedicionIT`](../src/test/java/cloud/bigfito/rag/MemoriaClienteMedicionIT.java)<br>[`VerificadorMemoriaTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/VerificadorMemoriaTests.java) | Probado | Cerrado | Q20 y Q21 aciertan con Claude real. |
| RF-05 | Recuperar políticas y FAQs por significado | [`BusquedaConocimientoService`](../src/main/java/cloud/bigfito/rag/service/busqueda/BusquedaConocimientoService.java)<br>[`MongoConocimientoBusquedaRepository`](../src/main/java/cloud/bigfito/rag/repository/busqueda/MongoConocimientoBusquedaRepository.java) | [`Fase1IntegracionIT`](../src/test/java/cloud/bigfito/rag/Fase1IntegracionIT.java)<br>[`EvaluacionCorpusIT`](../src/test/java/cloud/bigfito/rag/evaluacion/EvaluacionCorpusIT.java) | Probado | Cerrado | — |
| RF-06 | Cargar políticas y FAQs en la base de conocimiento | [`cargar_base_conocimiento.py`](../knowledge-base/carga/cargar_base_conocimiento.py)<br>[`cargar_mongodb.js`](../knowledge-base/carga/cargar_mongodb.js) | [`verificar_mongodb.py`](../knowledge-base/carga/verificar_mongodb.py)<br>[`03-prueba-indices.js`](../data-models/mongodb-model/03-prueba-indices.js) | Probado | Cerrado | — |
| RF-07 | Consultar el estado de un pedido | [`PedidoHerramientas`](../src/main/java/cloud/bigfito/rag/service/copiloto/herramientas/PedidoHerramientas.java)<br>[`CopilotoPedidoRepository`](../src/main/java/cloud/bigfito/rag/repository/copiloto/herramientas/CopilotoPedidoRepository.java) | [`PedidoHerramientasTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/herramientas/PedidoHerramientasTests.java)<br>[`ClientesPedidosIntegracionIT`](../src/test/java/cloud/bigfito/rag/ClientesPedidosIntegracionIT.java) | Probado | Cerrado | — |
| RF-08 | Responder solo con información respaldada por los datos | [`VerificadorRespuesta`](../src/main/java/cloud/bigfito/rag/service/copiloto/VerificadorRespuesta.java)<br>[`EsquemaRespuesta`](../src/main/java/cloud/bigfito/rag/service/copiloto/EsquemaRespuesta.java) | [`VerificadorRespuestaTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/VerificadorRespuestaTests.java)<br>[`VerificadorDatoTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/VerificadorDatoTests.java) | Probado | Cerrado | Tres corridas reales: ninguna frase contradice su fuente. Los descartes se ven en el rastro. Tras el fallo de Q27 en la [primera corrida de 10G](../langgraph/10G-VENTANA.md#primera-corrida-y-correcciones), `VerificadorRespuesta` descarta las obligaciones de escalamiento sin respaldo en frases de enlace. La actualización 10I (I21) conserva esas regresiones. |
| RF-09 | Limitar las acciones que puede ejecutar el agente | [`07-usuarios-y-roles.js`](../data-models/mongodb-model/07-usuarios-y-roles.js)<br>[`03-rol-solo-lectura.sql`](../data-models/postgresql-model/03-rol-solo-lectura.sql) | [`SeguridadRf09IT`](../src/test/java/cloud/bigfito/rag/SeguridadRf09IT.java) | Probado | Cerrado | SeguridadRf09IT verificó permisos locales. El ensayo 8D comprobó los de Atlas (`wellmart_app` y `bigfito`). S05 pasó las 66 comprobaciones con el rol restringido. Q29 y Q30 pasaron con el modelo real. En 10J, el control reforzado de Q30 acreditó el folio y la titularidad ajena con una sola llamada a `detalle_pedido`. |
| RF-10 | Mostrar qué hizo el agente en cada turno | [`ConstructorRastro`](../src/main/java/cloud/bigfito/rag/model/conversacion/rastro/ConstructorRastro.java)<br>[`OfuscadorRastro`](../src/main/java/cloud/bigfito/rag/model/conversacion/rastro/OfuscadorRastro.java)<br>[`trail.html`](../src/main/resources/templates/fragments/trail.html) | [`RastroEnConversacionTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/RastroEnConversacionTests.java)<br>[`OfuscadorRastroTests`](../src/test/java/cloud/bigfito/rag/model/conversacion/rastro/OfuscadorRastroTests.java) | Probado | Cerrado | Rastro por turno revisado en el navegador, con memorias, escalamiento y descartes. El registro también ofusca el folio. |
| RF-11 | Organizar en carpetas de la aplicación los documentos fuente de FAQs y de políticas | [`faqs`](../knowledge-base/fuentes/faqs)<br>[`policies`](../knowledge-base/fuentes/policies) | [`verificar_corpus.py`](../knowledge-base/verificar_corpus.py) | Probado | Cerrado | — |
| RF-12 | Contar con cinco documentos de FAQs, uno por categoría | [`faqs`](../knowledge-base/fuentes/faqs) | [`verificar_corpus.py`](../knowledge-base/verificar_corpus.py) | Probado | Cerrado | — |
| RF-13 | Dar a cada FAQ una estructura uniforme y una sola intención | [`faqs`](../knowledge-base/fuentes/faqs)<br>[`reglas-faqs.md`](../docs/reglas-faqs.md) | [`verificar_corpus.py`](../knowledge-base/verificar_corpus.py) | Probado | Cerrado | — |
| RF-14 | Mantener la trazabilidad y la vigencia de cada FAQ | [`faqs`](../knowledge-base/fuentes/faqs)<br>[`matriz-coherencia.md`](../knowledge-base/matriz-coherencia.md) | [`verificar_corpus.py`](../knowledge-base/verificar_corpus.py) | Probado | Cerrado | — |
| RF-15 | Cargar cada FAQ como un fragmento independiente | [`preparar_documentos.py`](../knowledge-base/carga/preparar_documentos.py) | [`verificar_mongodb.js`](../knowledge-base/carga/verificar_mongodb.js) | Probado | Cerrado | — |
| RF-16 | Contar con un corpus de políticas propio, separado de las FAQs | [`policies`](../knowledge-base/fuentes/policies) | [`verificar_corpus.py`](../knowledge-base/verificar_corpus.py) | Probado | Cerrado | — |
| RF-17 | Dar a cada política una estructura uniforme, dividida en reglas | [`policies`](../knowledge-base/fuentes/policies)<br>[`reglas-politicas.md`](../docs/reglas-politicas.md) | [`verificar_corpus.py`](../knowledge-base/verificar_corpus.py) | Probado | Cerrado | — |
| RF-18 | Controlar el ámbito, la vigencia y el estado de cada política | [`policies`](../knowledge-base/fuentes/policies) | [`verificar_corpus.py`](../knowledge-base/verificar_corpus.py) | Probado | Cerrado | — |
| RF-19 | Cargar cada regla de política como un fragmento trazable | [`preparar_documentos.py`](../knowledge-base/carga/preparar_documentos.py) | [`verificar_mongodb.js`](../knowledge-base/carga/verificar_mongodb.js) | Probado | Cerrado | — |
| RF-20 | Gobernar al agente con reglas propias, separadas de las políticas comerciales | [`instrucciones-sistema.txt`](../src/main/resources/prompts/instrucciones-sistema.txt)<br>[`CopilotoService`](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java) | [`CopilotoServiceTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/CopilotoServiceTests.java)<br>[`preguntas.json`](../src/test/resources/evaluacion/preguntas.json) | Probado | Cerrado | Reglas de pedidos, memoria y escalamiento ya incluidas. Evaluación real: 30 de 30. |
| RF-21 | Escalar las situaciones que el agente no debe resolver solo | [`DecisorEscalamiento`](../src/main/java/cloud/bigfito/rag/service/copiloto/DecisorEscalamiento.java)<br>[`MotivoEscalamiento`](../src/main/java/cloud/bigfito/rag/model/copiloto/MotivoEscalamiento.java)<br>[`escalation-notice.html`](../src/main/resources/templates/fragments/escalation-notice.html) | [`DecisorEscalamientoTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/DecisorEscalamientoTests.java)<br>[`DestinosEscalamientoIT`](../src/test/java/cloud/bigfito/rag/DestinosEscalamientoIT.java)<br>[`EscalamientoPantallaTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/EscalamientoPantallaTests.java) | Probado | Cerrado | Q22 y Q23 aciertan con Claude real. Aviso revisado a 1280 y 375 px. |
| RF-22 | Usar la zona horaria de la Ciudad de México en toda la aplicación | [`WellmartConfig`](../src/main/java/cloud/bigfito/rag/config/WellmartConfig.java)<br>[`06-actualizar-fechas.sql`](../data-models/postgresql-model/06-actualizar-fechas.sql) | [`FormateadorMarcaWellmartTests`](../src/test/java/cloud/bigfito/rag/model/conversacion/FormateadorMarcaWellmartTests.java)<br>[`WellmartPropertiesTests`](../src/test/java/cloud/bigfito/rag/config/WellmartPropertiesTests.java) | Probado | Cerrado | Detalle menor abierto: el texto «CST (UTC−06:00)» es fijo. |
| RF-23 | Elegir el tipo de búsqueda sobre políticas y FAQs: texto, semántica o híbrida | [`TipoBusqueda`](../src/main/java/cloud/bigfito/rag/model/busqueda/TipoBusqueda.java)<br>[`MongoConocimientoBusquedaRepository`](../src/main/java/cloud/bigfito/rag/repository/busqueda/MongoConocimientoBusquedaRepository.java) | [`MongoConocimientoBusquedaRepositoryTests`](../src/test/java/cloud/bigfito/rag/repository/busqueda/MongoConocimientoBusquedaRepositoryTests.java)<br>[`FuentesIntegracionIT`](../src/test/java/cloud/bigfito/rag/FuentesIntegracionIT.java) | Probado | Cerrado | El chat usa híbrida (RF-51). El selector está en FAQs y Políticas (RF-59 y RF-61). |
| RF-24 | Aplicar la guía de imagen corporativa en todas las pantallas | [`BRANDING.md`](../branding/BRANDING.md)<br>[`wellmart.css`](../src/main/resources/static/css/wellmart.css) | [`AccesoPantallaYNavegacionTests`](../src/test/java/cloud/bigfito/rag/controller/acceso/AccesoPantallaYNavegacionTests.java)<br>[`MargenesFuentesTests`](../src/test/java/cloud/bigfito/rag/controller/fuentes/MargenesFuentesTests.java) | Probado | Cerrado | Revisión histórica de 7B. Recursos locales, contraste, formato y paleta del chat. |
| RF-25 | Identificar al cliente al iniciar una conversación | [`ClienteController`](../src/main/java/cloud/bigfito/rag/controller/cliente/ClienteController.java)<br>[`ClienteService`](../src/main/java/cloud/bigfito/rag/service/cliente/ClienteService.java) | [`ClienteControllerTests`](../src/test/java/cloud/bigfito/rag/controller/cliente/ClienteControllerTests.java)<br>[`ConversacionClienteTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/ConversacionClienteTests.java) | Probado | Cerrado | Una consulta general no usa la memoria del cliente (`MemoriaClienteTurnoTests`). |
| RF-26 | Buscar y consultar directamente las políticas y las FAQs | — | — | — | Unido | Unido a RF-31. |
| RF-27 | Ejecutar la demostración en el entorno local | [`docker-compose.yml`](../docker-compose.yml)<br>[`DEMO-LOCAL.md`](../langgraph/DEMO-LOCAL.md) | [`03-prueba-indices.js`](../data-models/mongodb-model/03-prueba-indices.js)<br>[`06-prueba-memoria.js`](../data-models/mongodb-model/06-prueba-memoria.js)<br>[`09-prueba-operadores.js`](../data-models/mongodb-model/09-prueba-operadores.js) | Probado | Cerrado | El stack Compose vigente (`wellmart-rag-atlas-langgraph`) levanta únicamente `postgres` y `fechas`, junto con Atlas en `cluster-gcp-mx`. En el laboratorio histórico de Community, el script retirado `verificar-entorno.ps1` pasó sus 15 puntos con las pruebas de humo 03, 06 y 09. |
| RF-28 | Separar los datos personales de pantalla de las herramientas y la memoria aprobada. El texto libre se conserva (RF-28) | [`FiltroPrivacidadMemoria`](../src/main/java/cloud/bigfito/rag/service/memoriacliente/FiltroPrivacidadMemoria.java)<br>[`FormateadorDatosHerramienta`](../src/main/java/cloud/bigfito/rag/service/copiloto/herramientas/FormateadorDatosHerramienta.java) | [`PrivacidadHerramientasTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/herramientas/PrivacidadHerramientasTests.java)<br>[`FiltroPrivacidadCorpusIT`](../src/test/java/cloud/bigfito/rag/FiltroPrivacidadCorpusIT.java) | Probado | Cerrado | Folio ofuscado en el rastro y teléfonos ocultos en el resumen para escalar. En 10J, Q30 terminó con `NO_ENCONTRADO`, sin datos ni referencia, y la respuesta se abstuvo sin frases. |
| RF-29 | Iniciar sesión como agente de atención a clientes | [`SeguridadConfig`](../src/main/java/cloud/bigfito/rag/config/acceso/SeguridadConfig.java)<br>[`LoginController`](../src/main/java/cloud/bigfito/rag/controller/acceso/LoginController.java) | [`AccesoIntegracionIT`](../src/test/java/cloud/bigfito/rag/AccesoIntegracionIT.java) | Probado | Cerrado | — |
| RF-30 | Ver y buscar el historial de conversaciones del cliente identificado | [`HistorialController`](../src/main/java/cloud/bigfito/rag/controller/historial/HistorialController.java)<br>[`MongoHistorialRepository`](../src/main/java/cloud/bigfito/rag/repository/historial/MongoHistorialRepository.java) | [`HistorialIntegracionIT`](../src/test/java/cloud/bigfito/rag/HistorialIntegracionIT.java)<br>[`HistorialControllerTests`](../src/test/java/cloud/bigfito/rag/controller/historial/HistorialControllerTests.java)<br>[Historial en Atlas](../langgraph/integracion/test_historial_atlas.py) | Probado | Cerrado | Orden, páginas, búsqueda y foco revisados en el navegador. Desde `7287043`, la búsqueda semántica e híbrida por título usa `autoEmbed` sobre `metadata.title` en Atlas ([índices](../data-models/mongodb-model/04-memoria-colecciones-e-indices.js)). |
| RF-31 | Mostrar los resultados de una consulta en una página propia, paginada y ordenable | [`FuentesController`](../src/main/java/cloud/bigfito/rag/controller/fuentes/FuentesController.java)<br>[`FaqsController`](../src/main/java/cloud/bigfito/rag/controller/catalogo/FaqsController.java)<br>[`PoliticasController`](../src/main/java/cloud/bigfito/rag/controller/catalogo/PoliticasController.java) | [`FuentesIntegracionIT`](../src/test/java/cloud/bigfito/rag/FuentesIntegracionIT.java) | Probado | Cerrado | Desde la ola 5, los catálogos de FAQs y políticas sustituyen la pantalla de resultados. |
| RF-32 | Ver los pedidos del cliente y el resumen de un pedido | [`PedidoController`](../src/main/java/cloud/bigfito/rag/controller/pedido/PedidoController.java)<br>[`PedidoService`](../src/main/java/cloud/bigfito/rag/service/pedido/PedidoService.java) | [`PedidoControllerTests`](../src/test/java/cloud/bigfito/rag/controller/pedido/PedidoControllerTests.java)<br>[`ClientesPedidosIntegracionIT`](../src/test/java/cloud/bigfito/rag/ClientesPedidosIntegracionIT.java) | Probado | Cerrado | — |
| RF-33 | Eliminar lo que el copiloto guarda de un cliente | [`10-eliminar-datos-cliente.js`](../data-models/mongodb-model/10-eliminar-datos-cliente.js)<br>[`eliminar-datos-cliente.ps1`](../scripts/eliminar-datos-cliente.ps1) | [`06-prueba-memoria.js`](../data-models/mongodb-model/06-prueba-memoria.js) | Probado | Cerrado | Borrado comprobado en una copia aislada. Conserva a los demás clientes y admite repetición. En Atlas, [8H](../migration/8H-VERIFICACION.md#controles-de-servicio-y-aislamiento) hizo el recuento. La [ventana de 10G](../langgraph/10G-VENTANA.md#verificación-de-infraestructura-y-recuperación) comprobó el aborto transaccional con documentos conocidos. La validación 10J comprobó en Atlas el aborto y el borrado selectivo con clientes sintéticos. |
| RF-34 | Calcular todos los vectores de la misma forma | [`VoyageLocalEmbeddingsService`](../src/main/java/cloud/bigfito/rag/service/embeddings/VoyageLocalEmbeddingsService.java) | [`VoyageLocalEmbeddingsServiceTests`](../src/test/java/cloud/bigfito/rag/service/embeddings/VoyageLocalEmbeddingsServiceTests.java)<br>[`MemoriaClienteMedicionIT`](../src/test/java/cloud/bigfito/rag/MemoriaClienteMedicionIT.java) | Probado | Cerrado | En local, un servicio calcula todos los vectores. Desde `7287043`, Atlas genera con `autoEmbed` y `voyage-4` los vectores de FAQ, políticas, títulos y memorias. `VoyageLocalEmbeddingsService` y `EmbeddingsClientConfig` solo se activan fuera del perfil `atlas` (`@Profile("!atlas")`). RF-64 define la excepción. |
| RF-35 | Consultar el catálogo de productos | [`ProductoHerramientas`](../src/main/java/cloud/bigfito/rag/service/copiloto/herramientas/ProductoHerramientas.java) | [`CatalogoRf35IT`](../src/test/java/cloud/bigfito/rag/CatalogoRf35IT.java)<br>[`ProductoHerramientasTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/herramientas/ProductoHerramientasTests.java) | Probado | Cerrado | Q13 (precio) y Q24 (ingredientes sin ficha) aciertan con Claude real. En la ola 10, el [grafo](../langgraph/servicio/graph.py) dirige la consulta de productos por el nodo `EXECUTE_PRODUCT`. |
| RF-36 | Proteger las pantallas y la sesión del operador | [`SeguridadConfig`](../src/main/java/cloud/bigfito/rag/config/acceso/SeguridadConfig.java)<br>[`FiltroSesionLimpiaEnLogin`](../src/main/java/cloud/bigfito/rag/config/acceso/FiltroSesionLimpiaEnLogin.java) | [`SesionSeguridadTests`](../src/test/java/cloud/bigfito/rag/config/acceso/SesionSeguridadTests.java)<br>[`AccesoIntegracionIT`](../src/test/java/cloud/bigfito/rag/AccesoIntegracionIT.java) | Probado | Cerrado | — |
| RF-37 | Cerrar la sesión | [`SeguridadConfig`](../src/main/java/cloud/bigfito/rag/config/acceso/SeguridadConfig.java) | [`AccesoIntegracionIT`](../src/test/java/cloud/bigfito/rag/AccesoIntegracionIT.java) | Probado | Cerrado | — |
| RF-38 | Dar de alta a los operadores | [`AltaOperadoresService`](../src/main/java/cloud/bigfito/rag/service/acceso/AltaOperadoresService.java)<br>[`08-operadores-coleccion-e-indices.js`](../data-models/mongodb-model/08-operadores-coleccion-e-indices.js) | [`OperadoresYAltaTests`](../src/test/java/cloud/bigfito/rag/service/acceso/OperadoresYAltaTests.java)<br>[`09-prueba-operadores.js`](../data-models/mongodb-model/09-prueba-operadores.js) | Probado | Cerrado | — |
| RF-39 | Limitar los intentos fallidos de acceso | [`ControlIntentosAccesoService`](../src/main/java/cloud/bigfito/rag/service/acceso/ControlIntentosAccesoService.java)<br>[`FiltroBloqueoIntentosLogin`](../src/main/java/cloud/bigfito/rag/config/acceso/FiltroBloqueoIntentosLogin.java) | [`LimiteIntentosAccesoTests`](../src/test/java/cloud/bigfito/rag/service/acceso/LimiteIntentosAccesoTests.java) | Probado | Cerrado | — |
| RF-40 | Preparar el acceso para un ambiente que no sea local. Opcional | — | — | Diseñado | Aprobado | Sin implementación prevista. El acceso remoto queda fuera del alcance académico del laboratorio. |
| RF-41 | Comprobar con un conjunto de preguntas que el copiloto responde bien | [`EvaluacionAplicacion`](../src/test/java/cloud/bigfito/rag/evaluacion/EvaluacionAplicacion.java)<br>[`JuezEvaluacion`](../src/test/java/cloud/bigfito/rag/evaluacion/JuezEvaluacion.java)<br>[`preguntas.json`](../src/test/resources/evaluacion/preguntas.json)<br>[Control de gasto](../src/test/java/cloud/bigfito/rag/evaluacion/Presupuesto10G.java) | [`EvaluadorRespuestaTests`](../src/test/java/cloud/bigfito/rag/evaluacion/EvaluadorRespuestaTests.java)<br>[`EvaluacionCorpusIT`](../src/test/java/cloud/bigfito/rag/evaluacion/EvaluacionCorpusIT.java)<br>[Simulación 10G](../src/test/java/cloud/bigfito/rag/evaluacion/EnsayoLocal10GTests.java) | Probado | Cerrado | [Cierre local](cierre-rf41.md) con 30/30 tras completar dos dictámenes, 28/30 estrictos y 9/9 críticos. [8H con recuperación en Atlas](../migration/8H-VERIFICACION.md#rf-41-después-del-corte) obtuvo 30/30 estrictos, 9/9 críticos y cero citas no vigentes. Tras el [ensayo local de 10G](../langgraph/10G.md), LangGraph obtuvo [29/30](../langgraph/evidencia/10g/medicion-1.json) y [30/30](../langgraph/evidencia/10g/medicion-2.json) con el proveedor real. La segunda corrida aprobó automáticamente con 28 aciertos estrictos. Rige la alternativa B (v0.61) para las cinco muestras. El [cierre de 10H](../langgraph/10H-CIERRE.md) registra 5/5 coincidencias por corrida y acepta la segunda. La validación 10J repitió el banco con el control reforzado de Q30: 30/30, 9/9 críticos, cero citas no vigentes y 5/5 coincidencias en la revisión ciega. Sus agregados no están versionados en `langgraph/evidencia/`. |
| RF-42 | Contar con un guion para presentar la demostración | [`guion-demo.md`](../docs/guion-demo.md)<br>[Guion 10G](../langgraph/evaluacion/DEMOSTRACIONES.md) | Ensayo funcional de 7D · [Compass Web](compass-7d.md) | Probado | Cerrado | Ensayo funcional histórico 7D y [Compass Web](compass-7d.md). La prueba de borrado y la caída de vectores corresponden a 7B. El [informe del líder](../langgraph/10G-VENTANA.md) documenta el estado de las rutas web de conocimiento y pedido y la retirada de recursos. La demo actual usa el [guion de cinco escenarios](guion-presentacion.md) y la [guía de demo local](../langgraph/DEMO-LOCAL.md). |
| RF-43 | Impedir que una fuente no vigente llegue a una respuesta | [`FiltrosBusqueda`](../src/main/java/cloud/bigfito/rag/model/busqueda/FiltrosBusqueda.java)<br>[`BusquedaConocimientoService`](../src/main/java/cloud/bigfito/rag/service/busqueda/BusquedaConocimientoService.java) | [`BusquedaConocimientoServiceTests`](../src/test/java/cloud/bigfito/rag/service/busqueda/BusquedaConocimientoServiceTests.java)<br>[`Fase1IntegracionIT`](../src/test/java/cloud/bigfito/rag/Fase1IntegracionIT.java) | Probado | Cerrado | — |
| RF-44 | Aislar los datos de cada cliente e ignorar lo caducado | [`IdentificadorCliente`](../src/main/java/cloud/bigfito/rag/model/memoriacliente/IdentificadorCliente.java)<br>[`MongoMemoriaClienteRepository`](../src/main/java/cloud/bigfito/rag/repository/memoriacliente/MongoMemoriaClienteRepository.java) | [`MemoriaClienteRepositoryIT`](../src/test/java/cloud/bigfito/rag/repository/memoriacliente/MemoriaClienteRepositoryIT.java)<br>[`IdentificadorClienteTests`](../src/test/java/cloud/bigfito/rag/model/memoriacliente/IdentificadorClienteTests.java) | Probado | Cerrado | Memorias aisladas por cliente y caducidad comprobadas. |
| RF-45 | Comprobar la aplicación con pruebas automáticas | [`pom.xml`](../pom.xml) | [`ReglasPedidosRf45IT`](../src/test/java/cloud/bigfito/rag/ReglasPedidosRf45IT.java)<br>[`SeguridadRf09IT`](../src/test/java/cloud/bigfito/rag/SeguridadRf09IT.java)<br>[Aceptación de la ola 10](../src/test/java/cloud/bigfito/rag/aceptacion/) | Probado | Cerrado | El corte del 12 de diciembre tuvo 616 pruebas unitarias y 126 de integración. Los resultados de RF-57 figuran en la [integración de la ola 4](#integración-de-la-ola-4--13-de-diciembre-de-2026). La [regresión local de 10G](../langgraph/10G.md) se contabiliza aparte. |
| RF-46 | Construir una sola aplicación, con responsabilidades separadas | [`CopilotoService`](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java)<br>[`MemoriaClienteService`](../src/main/java/cloud/bigfito/rag/service/memoriacliente/MemoriaClienteService.java)<br>[Canal privado](../langgraph/servicio/channel.py) | [`CopilotoServiceTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/CopilotoServiceTests.java)<br>[`Fase1IntegracionIT`](../src/test/java/cloud/bigfito/rag/Fase1IntegracionIT.java)<br>[Interoperabilidad](../src/test/java/cloud/bigfito/rag/service/orquestacion/InteropGrafoTests.java) | Probado | Cerrado | En el cierre original, Java mantuvo separados los paquetes y solo tres clases usaron el cliente de Claude. En la ola 10 la aplicación conserva el negocio y el acceso a datos. El servicio Python solo dirige el grafo. |
| RF-47 | Comprobar el entorno con un solo comando | [`verificacion_posterior.py`](../migration/verificacion_posterior.py)<br>[`DEMO-LOCAL.md`](../langgraph/DEMO-LOCAL.md) | Casos históricos P02 y S06 (cierre de 7A) | Probado | Cerrado | Aclaración aprobada el 14 dic 2026: preservar los datos de la aplicación y limitar las pruebas 03, 06 y 09 a una base desechable exclusiva. El script histórico `verificar-entorno.ps1` del laboratorio Community fue retirado; las comprobaciones vigentes usan [`verificacion_posterior.py`](../migration/verificacion_posterior.py) y el supervisor de [`DEMO-LOCAL.md`](../langgraph/DEMO-LOCAL.md). [Precauciones](operacion-y-decisiones.md). |
| RF-48 | Aceptar cada entrega de código con la misma lista de comprobación | [`matriz-trazabilidad.md`](../docs/matriz-trazabilidad.md) | Caso histórico S06 y registro de cierre de 7A | Probado | Cerrado | Esta tabla. La lista de arriba se aplicó en cada entrega de las olas 2 y 3. |
| RF-49 | Avisar con claridad cuando un servicio falla | [`TiemposMongo`](../src/main/java/cloud/bigfito/rag/config/TiemposMongo.java)<br>[`ConversacionController`](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java)<br>[`error.html`](../src/main/resources/templates/error.html) | [`FallosServicioTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/FallosServicioTests.java)<br>[Cortes de 10F](../langgraph/integracion/cortes.py) | Probado | Cerrado | Se cortó la conexión real con MongoDB, PostgreSQL y el servicio de vectores. En 10F se probaron cortes del canal y la pérdida del acuse de cierre. |
| RF-50 | Recuperar del historial de la conversación activa lo que ya salió de la vista del modelo. Opcional | — | — | Diseñado | Unido | Su objetivo quedó en RF-55. No habrá búsqueda sobre los mensajes de la conversación. |
| RF-51 | Conversar con el agente de IA como en un chat tradicional | [`ConversacionController`](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java)<br>[`home.html`](../src/main/resources/templates/home.html)<br>[`chat.js`](../src/main/resources/static/js/chat.js)<br>[`chat.css`](../src/main/resources/static/css/chat.css) | [`ConversacionControllerTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/ConversacionControllerTests.java)<br>[`FallosServicioTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/FallosServicioTests.java)<br>[`chat.test.js`](../src/test/js/chat.test.js) | Probado | Cerrado | Se verificaron el envío progresivo, el POST sin JavaScript, el desplazamiento interno y el reintento sin duplicar turnos. La pantalla muestra «De esta conversación» al recibir un recuerdo verificado. |
| RF-52 | Iniciar la interacción al conectar al agente de IA | [`ConversacionController`](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java)<br>[`CopilotoService`](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java)<br>[`home.html`](../src/main/resources/templates/home.html) | [`ConexionAgenteControllerTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/ConexionAgenteControllerTests.java)<br>[`EventosConexionAgenteTests`](../src/test/java/cloud/bigfito/rag/service/memoria/EventosConexionAgenteTests.java) | Probado | Cerrado | A01 y B04 verificaron el saludo con Claude real con cliente y sin él. |
| RF-53 | Terminar la interacción al desconectar al agente de IA | [`ConversacionController`](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java)<br>[`ConversacionMemoriaService`](../src/main/java/cloud/bigfito/rag/service/memoria/ConversacionMemoriaService.java)<br>[`home.html`](../src/main/resources/templates/home.html) | [`ConexionAgenteControllerTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/ConexionAgenteControllerTests.java)<br>[`MemoriaClientePantallaTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/MemoriaClientePantallaTests.java) | Probado | Cerrado | A10, B09 y RF-42 verificaron la despedida y la decisión sobre el resumen en el chat. |
| RF-54 | Definir la identidad y la personalidad del agente en un documento propio | [`identidad-agente.md`](../src/main/resources/prompts/identidad-agente.md)<br>[`CopilotoService`](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java) | [`CopilotoServiceTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/CopilotoServiceTests.java) | Probado | Cerrado | P04 confirmó la carga de identidad y reglas. Se verificaron saludos, consultas y despedidas. |
| RF-55 | Recordar los mensajes anteriores a partir de los eventos de la conversación | [`ConversacionMemoriaService`](../src/main/java/cloud/bigfito/rag/service/memoria/ConversacionMemoriaService.java)<br>[`ResumenLocalConversacion`](../src/main/java/cloud/bigfito/rag/service/memoria/ResumenLocalConversacion.java) | [`TurnosMemoriaTests`](../src/test/java/cloud/bigfito/rag/service/memoria/TurnosMemoriaTests.java)<br>[`MemoriaIntegracionIT`](../src/test/java/cloud/bigfito/rag/MemoriaIntegracionIT.java) | Probado | Cerrado | Incluye RF-50. Se preservan los eventos originales y la ventana de 20/10 turnos. Se comprobaron los filtros de privacidad del resumen y la primera pregunta con un modelo simulado. |
| RF-56 | Conversar con naturalidad sin perder el respaldo de las respuestas | [`CopilotoService`](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java)<br>[`IntencionConversacion`](../src/main/java/cloud/bigfito/rag/service/copiloto/IntencionConversacion.java)<br>[`VerificadorRespuesta`](../src/main/java/cloud/bigfito/rag/service/copiloto/VerificadorRespuesta.java)<br>[`VistaFrase`](../src/main/java/cloud/bigfito/rag/model/conversacion/VistaFrase.java) | [`CopilotoServiceTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/CopilotoServiceTests.java)<br>[`VerificadorRespuestaTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/VerificadorRespuestaTests.java)<br>[`TurnosMemoriaTests`](../src/test/java/cloud/bigfito/rag/service/memoria/TurnosMemoriaTests.java)<br>[`Fase1IntegracionIT`](../src/test/java/cloud/bigfito/rag/Fase1IntegracionIT.java) | Probado | Cerrado | A05 y A06 distinguen capacidades de consultas comerciales. 8H obtuvo 30/30 estrictos. La simulación de 10G comprobó la denegación de Q30 sin exponer datos. La segunda medición real de 10G obtuvo 30/30 automáticos y 28/30 estrictos. |
| RF-57 | Elegir el campo por el que se busca al cliente | [`CriterioBusquedaCliente`](../src/main/java/cloud/bigfito/rag/model/cliente/CriterioBusquedaCliente.java)<br>[`ClienteService`](../src/main/java/cloud/bigfito/rag/service/cliente/ClienteService.java)<br>[`ClienteController`](../src/main/java/cloud/bigfito/rag/controller/cliente/ClienteController.java)<br>[`customer-profile.html`](../src/main/resources/templates/fragments/customer-profile.html)<br>[`identificar-cliente.js`](../src/main/resources/static/js/identificar-cliente.js) | [`CriterioBusquedaClienteTests`](../src/test/java/cloud/bigfito/rag/model/cliente/CriterioBusquedaClienteTests.java)<br>[`ClienteServiceTests`](../src/test/java/cloud/bigfito/rag/service/cliente/ClienteServiceTests.java)<br>[`ClienteControllerTests`](../src/test/java/cloud/bigfito/rag/controller/cliente/ClienteControllerTests.java)<br>[`ClientesPedidosIntegracionIT`](../src/test/java/cloud/bigfito/rag/ClientesPedidosIntegracionIT.java) | Probado | Cerrado | Se comprobaron los cinco campos, la validación previa a la consulta, la selección entre coincidencias y la caída de PostgreSQL. Chromium conservó el dato y retiró los resultados anteriores al cambiar de campo. Se revisaron seis anchos, teclado y uso sin JavaScript. |
| RF-58 | Separar FAQs y Políticas en el menú principal | [`navigation.html`](../src/main/resources/templates/fragments/navigation.html)<br>[`acceso.js`](../src/main/resources/static/js/acceso.js)<br>[`acceso.css`](../src/main/resources/static/css/acceso.css)<br>[`FuentesController`](../src/main/java/cloud/bigfito/rag/controller/fuentes/FuentesController.java) | [`AccesoPantallaYNavegacionTests`](../src/test/java/cloud/bigfito/rag/controller/acceso/AccesoPantallaYNavegacionTests.java)<br>[`FuentesControllerTests`](../src/test/java/cloud/bigfito/rag/controller/fuentes/FuentesControllerTests.java)<br>[`FuentesIntegracionIT`](../src/test/java/cloud/bigfito/rag/FuentesIntegracionIT.java) | Probado | Cerrado | Se verificaron las cinco opciones, el menú móvil, Escape, el foco y el acceso sin JavaScript. La ruta anterior redirige a `/faqs`. |
| RF-59 | Listar, ordenar y buscar todas las FAQs | [`FaqsController`](../src/main/java/cloud/bigfito/rag/controller/catalogo/FaqsController.java)<br>[`CatalogoFaqService`](../src/main/java/cloud/bigfito/rag/service/catalogo/CatalogoFaqService.java)<br>[`MongoCatalogoFaqRepository`](../src/main/java/cloud/bigfito/rag/repository/catalogo/MongoCatalogoFaqRepository.java)<br>[`faqs.html`](../src/main/resources/templates/faqs.html) | [`FaqsControllerTests`](../src/test/java/cloud/bigfito/rag/controller/catalogo/FaqsControllerTests.java)<br>[`MongoCatalogoFaqRepositoryTests`](../src/test/java/cloud/bigfito/rag/repository/catalogo/MongoCatalogoFaqRepositoryTests.java)<br>[`CatalogoFaqIT`](../src/test/java/cloud/bigfito/rag/CatalogoFaqIT.java) | Probado | Cerrado | Se verificaron el listado, la paginación, el orden y los tres modos de búsqueda en `/faqs`. En la ola 5 se comprobó el acceso por menú con y sin JavaScript. |
| RF-60 | Ver el documento completo de una FAQ | [`FaqsController`](../src/main/java/cloud/bigfito/rag/controller/catalogo/FaqsController.java)<br>[`faq-detalle.html`](../src/main/resources/templates/faq-detalle.html) | [`FaqsControllerTests`](../src/test/java/cloud/bigfito/rag/controller/catalogo/FaqsControllerTests.java)<br>[`CatalogoFaqIT`](../src/test/java/cloud/bigfito/rag/CatalogoFaqIT.java) | Probado | Cerrado | El detalle conserva la vista al volver al catálogo. En la ola 5 se comprobó el enlace a la sección de política con RF-62. |
| RF-61 | Listar, ordenar y buscar todas las políticas | [`PoliticasController`](../src/main/java/cloud/bigfito/rag/controller/catalogo/PoliticasController.java)<br>[`CatalogoPoliticaService`](../src/main/java/cloud/bigfito/rag/service/catalogo/CatalogoPoliticaService.java)<br>[`MongoCatalogoPoliticaRepository`](../src/main/java/cloud/bigfito/rag/repository/catalogo/MongoCatalogoPoliticaRepository.java)<br>[`politicas.html`](../src/main/resources/templates/politicas.html) | [`MongoCatalogoPoliticaRepositoryTests`](../src/test/java/cloud/bigfito/rag/repository/catalogo/MongoCatalogoPoliticaRepositoryTests.java)<br>[`CatalogoPoliticaBusquedaTests`](../src/test/java/cloud/bigfito/rag/service/catalogo/CatalogoPoliticaBusquedaTests.java)<br>[`FuentesIntegracionIT`](../src/test/java/cloud/bigfito/rag/FuentesIntegracionIT.java) | Probado | Cerrado | Se comprobó la agrupación por política, la paginación completa y la búsqueda por texto, semántica e híbrida con filtro de vigencia. |
| RF-62 | Ver el documento completo de una política | [`PoliticasController`](../src/main/java/cloud/bigfito/rag/controller/catalogo/PoliticasController.java)<br>[`politica-detalle.html`](../src/main/resources/templates/politica-detalle.html) | [`PoliticasControllerTests`](../src/test/java/cloud/bigfito/rag/controller/catalogo/PoliticasControllerTests.java)<br>[`TextosPoliticaTests`](../src/test/java/cloud/bigfito/rag/model/catalogo/TextosPoliticaTests.java)<br>[`FuentesIntegracionIT`](../src/test/java/cloud/bigfito/rag/FuentesIntegracionIT.java) | Probado | Cerrado | Se verificaron el detalle, el índice de secciones y el enlace desde la ficha de una FAQ. |
| RF-63 | Actividad del agente en tiempo real. Opcional | [`ServicioEjecucionAgente`](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java)<br>[`ConversacionController`](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java)<br>[`chat.js`](../src/main/resources/static/js/chat.js) | [`ActividadAgenteTests`](../src/test/java/cloud/bigfito/rag/service/actividad/ActividadAgenteTests.java)<br>[`actividad-agente.test.js`](../src/test/js/actividad-agente.test.js)<br>[Entradas durables](../src/test/java/cloud/bigfito/rag/aceptacion/EntradasDurablesTests.java) | Probado | Cerrado | [Contrato SSE y criterios](rf-63-actividad-agente.md). Se verificaron el aislamiento de los turnos, la cancelación y la recuperación con el servidor y la interfaz de la ola 6. En 10F se verificaron ambas entradas con ambos motores, la reconexión y la cancelación. |
| RF-64 | Migrar los datos y las búsquedas de MongoDB Community Server a MongoDB Atlas | [Índices](../data-models/mongodb-model/01-colecciones-e-indices.js) · [Carga](../knowledge-base/carga/cargar_base_conocimiento.py) · [Perfil](../src/main/resources/application-atlas.yml) · [Validación](../src/main/java/cloud/bigfito/rag/config/ValidacionAtlas.java) · [Verificación posterior](../migration/verificacion_posterior.py) | [MongoDB](../data-models/mongodb-model/tests/conocimiento.test.cjs) · [Java](../src/test/java/cloud/bigfito/rag/repository/busqueda/BusquedaAtlasTests.java) · [Python](../knowledge-base/carga/tests/test_carga.py) · [Perfiles](../src/test/java/cloud/bigfito/rag/config/PerfilesMongoTests.java) · [Verificación](../migration/tests/test_verificacion_posterior.py) · [autoEmbed](../src/test/java/cloud/bigfito/rag/config/AutoEmbedAtlasTests.java) | Probado | Cerrado | Ola 8. [Ficha técnica](rf-64-mongodb-atlas.md) y [verificación de 8H](../migration/8H-VERIFICACION.md#resultado-del-corte), que concilió 366 documentos, siete índices de búsqueda (`faq_search_index`, `faq_vector_index`, `policy_search_index`, `policy_vector_index`, `session_text_index`, `session_autoembed_index` y `memory_autoembed_index`) y tres TTL; RF-41 aprobó 30/30. Destino vigente: `cluster-gcp-mx.dehxap.mongodb.net` (`cluster-gcp-mx`), base `wellmart`, usuario admin `bigfito`, app `wellmart_app` y colección `usuario`. [Perfiles local y atlas](operacion-y-decisiones.md#elegir-el-destino). La ola 10 añade `agent_execution` y mantiene Atlas al volver a Java. Desde `7287043`, la memoria y el historial también usan `autoEmbed` en Atlas. `AutoEmbedAtlasTests` comprueba los servicios sin el cliente local. |
| RF-65 | Alinear en horizontal los criterios de búsqueda para identificar al cliente | [`identificar-cliente.css`](../src/main/resources/static/css/identificar-cliente.css) | [`ClienteControllerTests`](../src/test/java/cloud/bigfito/rag/controller/cliente/ClienteControllerTests.java)<br>[`ClienteServiceTests`](../src/test/java/cloud/bigfito/rag/service/cliente/ClienteServiceTests.java) | Probado | Cerrado | [Verificación en Chromium](rf-65-criterios-horizontales.md). Se comprobó la distribución en nueve anchos con y sin JavaScript, la selección única, el teclado y el foco. |
| RF-66 | Explicar las fuentes de la consulta y explorar las políticas y preguntas frecuentes por separado | [Panel de fuentes](../src/main/resources/templates/fragments/fuentes-consulta.html)<br>[ConversacionController](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java)<br>[chat.js](../src/main/resources/static/js/chat.js) | [ConversacionControllerTests](../src/test/java/cloud/bigfito/rag/controller/conversacion/ConversacionControllerTests.java)<br>[Fase1IntegracionIT](../src/test/java/cloud/bigfito/rag/Fase1IntegracionIT.java)<br>[Actividad del agente](../src/test/js/actividad-agente.test.js) | Probado | Cerrado | Ola 7. [Fuentes de la consulta](rf-66-fuentes-consulta.md). El operador distingue las citas de las demás coincidencias. |
| RF-67 | Mostrar la barra compacta del cliente identificado, propuesta B | [Perfil del cliente](../src/main/resources/templates/fragments/customer-profile.html)<br>[identificar-cliente.css](../src/main/resources/static/css/identificar-cliente.css)<br>[identificar-cliente.js](../src/main/resources/static/js/identificar-cliente.js) | [ClienteControllerTests](../src/test/java/cloud/bigfito/rag/controller/cliente/ClienteControllerTests.java) | Probado | Cerrado | Ola 7. [Barra compacta](rf-67-cliente-identificado.md). Nombre completo de hasta 100 caracteres y contacto desplegable. |
| RF-68 | Migrar PostgreSQL 18 local a Cloud SQL para PostgreSQL 18 en Google Cloud | — | — | Diseñado | Aprobado | [OPCIONAL](#rf-68-migración-opcional-a-cloud-sql). Sin implementación prevista. PostgreSQL 18 permanece en local. |

## 🌊 Olas de desarrollo de RF-51 a RF-62

Cada ola tiene tres frentes que pueden construir tres agentes a la vez. Dos frentes de la misma
ola no modifican los mismos archivos.

| Ola | Frente | Requerimientos | Archivos principales | Espera a |
|---|---|---|---|---|
| 4 | A. Conexión e identidad del agente | RF-52, RF-53, RF-54 | `CopilotoService`, `ConversacionController`, `ConversacionMemoriaService`, `CierreConversacionService`, `home.html` | — |
| 4 | B. Catálogo de FAQs | RF-59, RF-60 | `BusquedaConocimientoService` y archivos nuevos | — |
| 4 | C. Búsqueda del cliente | RF-57 | `ClienteController`, `ClienteService`, `CriterioBusquedaCliente`, `customer-profile.html` | — |
| 5 | A. Memoria y conversación natural | RF-55, RF-56 | `CopilotoService`, `ConversacionMemoriaService`, `VerificadorRespuesta`, `instrucciones-sistema.txt` | RF-52, RF-54 |
| 5 | B. Menú y catálogo de políticas | RF-58, RF-61, RF-62 | `navigation.html`, `FuentesController`, `BusquedaConocimientoService` y archivos nuevos | RF-59, RF-60 |
| 5 | C. Pantalla de chat | RF-51 | `home.html`, `ConversacionController`, `copilot-response.html`, `chat-message.html`, estilos y scripts | RF-52, RF-53, RF-57 |

- La ola 5 partió de la integración verificada de la ola 4.
- Cada agente trabaja en su propia carpeta y su propia rama. Las pruebas de integración se
  ejecutan de una en una, porque la base es compartida.
- RF-55 define el dato que marca una frase «De esta conversación» y RF-51 lo muestra. El nombre
  de ese dato se fija en los dos encargos.
- Se repitió RF-41 en recuperación y simulación. La evaluación posterior con el modelo real se documentó en 7B.

## Ola 6 · Identificación del cliente y actividad del agente

### RF-65 · Criterios de búsqueda en horizontal

Los cinco criterios de «Buscar por» comparten una fila siempre que quepan. En pantallas
estrechas, las opciones completas pasan a la línea siguiente. Se conserva el comportamiento de RF-57. La [ficha de RF-65](rf-65-criterios-horizontales.md)
incluye la captura original y los resultados de la verificación.

### RF-63 · Actividad del agente en tiempo real (opcional)

La ola 6 activó RF-63 tras la integración de RF-51, RF-55 y RF-56. El servidor emite
eventos de actividad y el chat muestra el resultado completo tras la verificación de RF-08.
La [ficha de RF-63](rf-63-actividad-agente.md) documenta la recuperación de un turno
y la diferencia entre el canal temporal y el rastro guardado de RF-10.

Implementación en [`home.html`](../src/main/resources/templates/home.html) y [`chat.js`](../src/main/resources/static/js/chat.js) (estados: trabajando, vista expandida, actividad fallida, turno cancelado y reconectando).

## Ola 7 · Fuentes y cliente identificado

El 13 de diciembre de 2026 se aprobaron dos rediseños funcionales para `/home`.
[RF-66](rf-66-fuentes-consulta.md) explica la recuperación de fuentes, distingue las citadas
y permite recorrer cada colección por separado. [RF-67](rf-67-cliente-identificado.md)
adopta la propuesta B con nombre completo, acceso a pedidos y contacto desplegable.
Ambos se verificaron en la aplicación local.

## Ola 8 · MongoDB Atlas

[RF-64](rf-64-mongodb-atlas.md) cerró el 14 de diciembre de 2026. La aplicación selecciona `atlas` por omisión y PostgreSQL 18 permanece en local dentro del stack Compose `wellmart-rag-atlas-langgraph` (servicios `postgres` y `fechas`). El destino operativo actual en Atlas es `cluster-gcp-mx.dehxap.mongodb.net` (`cluster-gcp-mx`), base `wellmart`, usuario administrador `bigfito`, usuario de aplicación `wellmart_app` y colección de operadores `usuario`.

En Atlas, RF-64 adapta RF-05, RF-06 y RF-34. En la ola 8 inicial, `faq` y `policy` usaban `autoEmbed` con `voyage-4` mientras títulos y memorias conservaban `voyage-4-nano`. Desde `7287043`, Atlas genera también esos vectores con `autoEmbed` y `voyage-4` mediante los siete índices `faq_search_index`, `faq_vector_index`, `policy_search_index`, `policy_vector_index`, `session_text_index`, `session_autoembed_index` y `memory_autoembed_index`. La [guía operativa](operacion-y-decisiones.md#elegir-el-destino) distingue los perfiles de la aplicación, los scripts y las pruebas.

El plan histórico de migración estableció las pruebas y la reversión (verificado en [8H](../migration/8H-VERIFICACION.md)). En la etapa 8C se comprobaron las 87 FAQ y las 227 secciones de políticas en Atlas, y en 8D se validaron los roles de aplicación y alta. La reversión a Community corresponde a la ola 8. En la ola 10 se cambia de motor sobre Atlas (véase [guía de demo local](../langgraph/DEMO-LOCAL.md)).

## RF-68 Migración opcional a Cloud SQL

El 14 de diciembre de 2026 se aprobó clasificar RF-68 como **OPCIONAL**. La ola 9 queda fuera del plan de ejecución. Se retiraron sus recursos de preparación. PostgreSQL 18 permanece en local. Los criterios de aceptación se conservan en el documento base histórico `wellmart-mongodb-rag-v1.docx` como referencia y quedan fuera del cierre obligatorio.

## Fuera del cierre local

El 14 de diciembre de 2026 se aprobó clasificar RF-40 como opcional. Wellmart es una empresa ficticia y el laboratorio tiene fines académicos. El acceso desde otros entornos queda fuera del plan de trabajo y no condiciona el cierre del proyecto. Los controles locales de acceso siguen vigentes.
