# 🧭 Matriz de trazabilidad

Relaciona cada requerimiento con su código, su prueba y su avance (RF-48). Los requerimientos
completos están en [`wellmart-mongodb-rag-v1.docx`](wellmart-mongodb-rag-v1.docx).

Consulta los [contratos de la aplicación](contratos-aplicacion.md), la
[guía operativa](operacion-y-decisiones.md), el
[informe de auditoría de v1.1.0](auditoria-documental/v1.1.0/DOCUMENTATION_AUDIT_REPORT.md)
y la [trazabilidad de la auditoría anterior](auditoria-documental/DOCUMENTATION_TRACEABILITY.md).
Los cortes de las olas anteriores conservan la versión y los resultados de cada corrida.

## Estabilización local previa a la migración a Atlas

La [evidencia de v1.0.2](estabilizacion-v1.0.2/README.md) reúne las comprobaciones sobre
`d4242f7` de datos y permisos antes y después de RF-47, las pruebas de RF-45 y la
referencia de rendimiento para la ola 8 (RF-64).
La medición local de RF-41 se separa de la última corrida con el proveedor real.

## Cierre del alcance local · 14 de diciembre de 2026

El [balance de 7A](pruebas-7a/progreso/INDICE.md) reúne los 37 casos aplicables y las correcciones de INC-001 a INC-006. El [informe de 7B](cierre-7b.md) registra la evaluación con Claude real, el ensayo de demostración y la revisión de identidad visual.

El [informe de 7C y 7D](informe-7cd.md) distingue la evaluación completa de las repeticiones dirigidas y documenta el ensayo funcional y las consultas en Compass. RF-42 permanece cerrado con la verificación funcional de 7D.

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
- **Alcance.** RF-63 mantiene su carácter opcional. El [seguimiento de 7A](pruebas-7a/progreso/INDICE.md)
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
- **Estado.** Es el del documento base, versión 0.59. Un requerimiento pasa a *Cerrado* solo
  cuando se comprobaron sus criterios.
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
| RF-02 | Decidir el camino que sigue cada petición | [`CopilotoService`](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java)<br>[`ConversacionMemoriaService`](../src/main/java/cloud/bigfito/rag/service/memoria/ConversacionMemoriaService.java) | [`CopilotoHerramientasTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/CopilotoHerramientasTests.java)<br>[`TopeHerramientasTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/TopeHerramientasTests.java) | Probado | Cerrado | La evaluación real recorre los caminos de política, pedido, seguimiento y memoria. |
| RF-03 | Recordar la conversación en curso | [`ConversacionMemoriaService`](../src/main/java/cloud/bigfito/rag/service/memoria/ConversacionMemoriaService.java)<br>[`MongoSessionRepository`](../src/main/java/cloud/bigfito/rag/repository/memoria/MongoSessionRepository.java) | [`MemoriaIntegracionIT`](../src/test/java/cloud/bigfito/rag/MemoriaIntegracionIT.java)<br>[`TurnosMemoriaTests`](../src/test/java/cloud/bigfito/rag/service/memoria/TurnosMemoriaTests.java) | Probado | Cerrado | — |
| RF-04 | Conservar datos útiles del cliente entre sesiones | [`MemoriaClienteService`](../src/main/java/cloud/bigfito/rag/service/memoriacliente/MemoriaClienteService.java)<br>[`DecisionMemoriaService`](../src/main/java/cloud/bigfito/rag/service/memoriacliente/DecisionMemoriaService.java)<br>[`MongoMemoriaClienteRepository`](../src/main/java/cloud/bigfito/rag/repository/memoriacliente/MongoMemoriaClienteRepository.java) | [`MemoriaClienteIntegracionIT`](../src/test/java/cloud/bigfito/rag/MemoriaClienteIntegracionIT.java)<br>[`MemoriaClienteMedicionIT`](../src/test/java/cloud/bigfito/rag/MemoriaClienteMedicionIT.java)<br>[`VerificadorMemoriaTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/VerificadorMemoriaTests.java) | Probado | Cerrado | Q20 y Q21 aciertan con Claude real. |
| RF-05 | Recuperar políticas y FAQs por significado | [`BusquedaConocimientoService`](../src/main/java/cloud/bigfito/rag/service/busqueda/BusquedaConocimientoService.java)<br>[`MongoConocimientoBusquedaRepository`](../src/main/java/cloud/bigfito/rag/repository/busqueda/MongoConocimientoBusquedaRepository.java) | [`Fase1IntegracionIT`](../src/test/java/cloud/bigfito/rag/Fase1IntegracionIT.java)<br>[`EvaluacionCorpusIT`](../src/test/java/cloud/bigfito/rag/evaluacion/EvaluacionCorpusIT.java) | Probado | Cerrado | — |
| RF-06 | Cargar políticas y FAQs en la base de conocimiento | [`cargar_base_conocimiento.py`](../knowledge-base/carga/cargar_base_conocimiento.py)<br>[`cargar_mongodb.js`](../knowledge-base/carga/cargar_mongodb.js) | [`verificar_mongodb.py`](../knowledge-base/carga/verificar_mongodb.py)<br>[`03-prueba-indices.js`](../data-models/mongodb-model/03-prueba-indices.js) | Probado | Cerrado | — |
| RF-07 | Consultar el estado de un pedido | [`PedidoHerramientas`](../src/main/java/cloud/bigfito/rag/service/copiloto/herramientas/PedidoHerramientas.java)<br>[`CopilotoPedidoRepository`](../src/main/java/cloud/bigfito/rag/repository/copiloto/herramientas/CopilotoPedidoRepository.java) | [`PedidoHerramientasTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/herramientas/PedidoHerramientasTests.java)<br>[`ClientesPedidosIntegracionIT`](../src/test/java/cloud/bigfito/rag/ClientesPedidosIntegracionIT.java) | Probado | Cerrado | — |
| RF-08 | Responder solo con información respaldada por los datos | [`VerificadorRespuesta`](../src/main/java/cloud/bigfito/rag/service/copiloto/VerificadorRespuesta.java)<br>[`EsquemaRespuesta`](../src/main/java/cloud/bigfito/rag/service/copiloto/EsquemaRespuesta.java) | [`VerificadorRespuestaTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/VerificadorRespuestaTests.java)<br>[`VerificadorDatoTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/VerificadorDatoTests.java) | Probado | Cerrado | Tres corridas reales: ninguna frase contradice su fuente. Los descartes se ven en el rastro. |
| RF-09 | Limitar las acciones que puede ejecutar el agente | [`07-usuarios-y-roles.js`](../data-models/mongodb-model/07-usuarios-y-roles.js)<br>[`03-rol-solo-lectura.sql`](../data-models/postgresql-model/03-rol-solo-lectura.sql) | [`SeguridadRf09IT`](../src/test/java/cloud/bigfito/rag/SeguridadRf09IT.java) | Probado | Cerrado | SeguridadRf09IT verificó permisos locales. [8D](../migration/OLA-8-AVANCE.md#8d-roles-y-datos-operativos) comprobó los de Atlas. S05 pasó las 66 comprobaciones con el rol restringido. Q29 y Q30 pasaron con el modelo real. |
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
| RF-24 | Aplicar la guía de imagen corporativa en todas las pantallas | [`BRANDING.md`](../branding/BRANDING.md)<br>[`wellmart.css`](../src/main/resources/static/css/wellmart.css) | [`AccesoPantallaYNavegacionTests`](../src/test/java/cloud/bigfito/rag/controller/acceso/AccesoPantallaYNavegacionTests.java)<br>[`MargenesFuentesTests`](../src/test/java/cloud/bigfito/rag/controller/fuentes/MargenesFuentesTests.java) | Probado | Cerrado | [Revisión de 7B](cierre-7b.md). Recursos locales, contraste, formato y paleta del chat. |
| RF-25 | Identificar al cliente al iniciar una conversación | [`ClienteController`](../src/main/java/cloud/bigfito/rag/controller/cliente/ClienteController.java)<br>[`ClienteService`](../src/main/java/cloud/bigfito/rag/service/cliente/ClienteService.java) | [`ClienteControllerTests`](../src/test/java/cloud/bigfito/rag/controller/cliente/ClienteControllerTests.java)<br>[`ConversacionClienteTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/ConversacionClienteTests.java) | Probado | Cerrado | Una consulta general no usa la memoria del cliente (`MemoriaClienteTurnoTests`). |
| RF-26 | Buscar y consultar directamente las políticas y las FAQs | — | — | — | Unido | Unido a RF-31. |
| RF-27 | Ejecutar la demostración en el entorno local | [`docker-compose.yml`](../docker-compose.yml)<br>[`verificar-entorno.ps1`](../scripts/verificar-entorno.ps1) | [`03-prueba-indices.js`](../data-models/mongodb-model/03-prueba-indices.js)<br>[`06-prueba-memoria.js`](../data-models/mongodb-model/06-prueba-memoria.js)<br>[`09-prueba-operadores.js`](../data-models/mongodb-model/09-prueba-operadores.js) | Probado | Cerrado | En el laboratorio de Community, `verificar-entorno.ps1` pasó sus 15 puntos, con las pruebas de humo 03, 06 y 09. Las consultas del guion se repitieron en el ensayo. |
| RF-28 | Separar los datos personales de pantalla de las herramientas y la memoria aprobada. El texto libre se conserva (RF-28) | [`FiltroPrivacidadMemoria`](../src/main/java/cloud/bigfito/rag/service/memoriacliente/FiltroPrivacidadMemoria.java)<br>[`FormateadorDatosHerramienta`](../src/main/java/cloud/bigfito/rag/service/copiloto/herramientas/FormateadorDatosHerramienta.java) | [`PrivacidadHerramientasTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/herramientas/PrivacidadHerramientasTests.java)<br>[`FiltroPrivacidadCorpusIT`](../src/test/java/cloud/bigfito/rag/FiltroPrivacidadCorpusIT.java) | Probado | Cerrado | Folio ofuscado en el rastro y teléfonos ocultos en el resumen para escalar. |
| RF-29 | Iniciar sesión como agente de atención a clientes | [`SeguridadConfig`](../src/main/java/cloud/bigfito/rag/config/acceso/SeguridadConfig.java)<br>[`LoginController`](../src/main/java/cloud/bigfito/rag/controller/acceso/LoginController.java) | [`AccesoIntegracionIT`](../src/test/java/cloud/bigfito/rag/AccesoIntegracionIT.java) | Probado | Cerrado | — |
| RF-30 | Ver y buscar el historial de conversaciones del cliente identificado | [`HistorialController`](../src/main/java/cloud/bigfito/rag/controller/historial/HistorialController.java)<br>[`MongoHistorialRepository`](../src/main/java/cloud/bigfito/rag/repository/historial/MongoHistorialRepository.java) | [`HistorialIntegracionIT`](../src/test/java/cloud/bigfito/rag/HistorialIntegracionIT.java)<br>[`HistorialControllerTests`](../src/test/java/cloud/bigfito/rag/controller/historial/HistorialControllerTests.java) | Probado | Cerrado | Orden, páginas, búsqueda y foco revisados en el navegador. |
| RF-31 | Mostrar los resultados de una consulta en una página propia, paginada y ordenable | [`FuentesController`](../src/main/java/cloud/bigfito/rag/controller/fuentes/FuentesController.java)<br>[`FaqsController`](../src/main/java/cloud/bigfito/rag/controller/catalogo/FaqsController.java)<br>[`PoliticasController`](../src/main/java/cloud/bigfito/rag/controller/catalogo/PoliticasController.java) | [`FuentesIntegracionIT`](../src/test/java/cloud/bigfito/rag/FuentesIntegracionIT.java) | Probado | Cerrado | Desde la ola 5, los catálogos de FAQs y políticas sustituyen la pantalla de resultados. |
| RF-32 | Ver los pedidos del cliente y el resumen de un pedido | [`PedidoController`](../src/main/java/cloud/bigfito/rag/controller/pedido/PedidoController.java)<br>[`PedidoService`](../src/main/java/cloud/bigfito/rag/service/pedido/PedidoService.java) | [`PedidoControllerTests`](../src/test/java/cloud/bigfito/rag/controller/pedido/PedidoControllerTests.java)<br>[`ClientesPedidosIntegracionIT`](../src/test/java/cloud/bigfito/rag/ClientesPedidosIntegracionIT.java) | Probado | Cerrado | — |
| RF-33 | Eliminar lo que el copiloto guarda de un cliente | [`10-eliminar-datos-cliente.js`](../data-models/mongodb-model/10-eliminar-datos-cliente.js)<br>[`eliminar-datos-cliente.ps1`](../scripts/eliminar-datos-cliente.ps1) | [`06-prueba-memoria.js`](../data-models/mongodb-model/06-prueba-memoria.js) | Probado | Cerrado | Borrado comprobado en una copia aislada. Conserva a los demás clientes y admite repetición. En Atlas solo se hizo el [recuento de 8H](../migration/8H-VERIFICACION.md#controles-de-servicio-y-aislamiento). |
| RF-34 | Calcular todos los vectores de la misma forma | [`VoyageLocalEmbeddingsService`](../src/main/java/cloud/bigfito/rag/service/embeddings/VoyageLocalEmbeddingsService.java) | [`VoyageLocalEmbeddingsServiceTests`](../src/test/java/cloud/bigfito/rag/service/embeddings/VoyageLocalEmbeddingsServiceTests.java)<br>[`MemoriaClienteMedicionIT`](../src/test/java/cloud/bigfito/rag/MemoriaClienteMedicionIT.java) | Probado | Cerrado | En local, un servicio calcula todos los vectores. En Atlas, este servicio calcula títulos y memorias. RF-64 define la excepción para FAQ y políticas. |
| RF-35 | Consultar el catálogo de productos | [`ProductoHerramientas`](../src/main/java/cloud/bigfito/rag/service/copiloto/herramientas/ProductoHerramientas.java) | [`CatalogoRf35IT`](../src/test/java/cloud/bigfito/rag/CatalogoRf35IT.java)<br>[`ProductoHerramientasTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/herramientas/ProductoHerramientasTests.java) | Probado | Cerrado | Q13 (precio) y Q24 (ingredientes sin ficha) aciertan con Claude real. |
| RF-36 | Proteger las pantallas y la sesión del operador | [`SeguridadConfig`](../src/main/java/cloud/bigfito/rag/config/acceso/SeguridadConfig.java)<br>[`FiltroSesionLimpiaEnLogin`](../src/main/java/cloud/bigfito/rag/config/acceso/FiltroSesionLimpiaEnLogin.java) | [`SesionSeguridadTests`](../src/test/java/cloud/bigfito/rag/config/acceso/SesionSeguridadTests.java)<br>[`AccesoIntegracionIT`](../src/test/java/cloud/bigfito/rag/AccesoIntegracionIT.java) | Probado | Cerrado | — |
| RF-37 | Cerrar la sesión | [`SeguridadConfig`](../src/main/java/cloud/bigfito/rag/config/acceso/SeguridadConfig.java) | [`AccesoIntegracionIT`](../src/test/java/cloud/bigfito/rag/AccesoIntegracionIT.java) | Probado | Cerrado | — |
| RF-38 | Dar de alta a los operadores | [`AltaOperadoresService`](../src/main/java/cloud/bigfito/rag/service/acceso/AltaOperadoresService.java)<br>[`08-operadores-coleccion-e-indices.js`](../data-models/mongodb-model/08-operadores-coleccion-e-indices.js) | [`OperadoresYAltaTests`](../src/test/java/cloud/bigfito/rag/service/acceso/OperadoresYAltaTests.java)<br>[`09-prueba-operadores.js`](../data-models/mongodb-model/09-prueba-operadores.js) | Probado | Cerrado | — |
| RF-39 | Limitar los intentos fallidos de acceso | [`ControlIntentosAccesoService`](../src/main/java/cloud/bigfito/rag/service/acceso/ControlIntentosAccesoService.java)<br>[`FiltroBloqueoIntentosLogin`](../src/main/java/cloud/bigfito/rag/config/acceso/FiltroBloqueoIntentosLogin.java) | [`LimiteIntentosAccesoTests`](../src/test/java/cloud/bigfito/rag/service/acceso/LimiteIntentosAccesoTests.java) | Probado | Cerrado | — |
| RF-40 | Preparar el acceso para un ambiente que no sea local. Opcional | — | — | Diseñado | Aprobado | Sin implementación prevista. El acceso remoto queda fuera del alcance académico del laboratorio. |
| RF-41 | Comprobar con un conjunto de preguntas que el copiloto responde bien | [`EvaluacionAplicacion`](../src/test/java/cloud/bigfito/rag/evaluacion/EvaluacionAplicacion.java)<br>[`JuezEvaluacion`](../src/test/java/cloud/bigfito/rag/evaluacion/JuezEvaluacion.java)<br>[`preguntas.json`](../src/test/resources/evaluacion/preguntas.json) | [`EvaluadorRespuestaTests`](../src/test/java/cloud/bigfito/rag/evaluacion/EvaluadorRespuestaTests.java)<br>[`EvaluacionCorpusIT`](../src/test/java/cloud/bigfito/rag/evaluacion/EvaluacionCorpusIT.java) | Probado | Cerrado | [Cierre local](cierre-rf41.md) con 30/30 tras completar dos dictámenes, 28/30 estrictos y 9/9 críticos. [8H con recuperación en Atlas](../migration/8H-VERIFICACION.md#rf-41-después-del-corte) obtuvo 30/30 estrictos, 9/9 críticos y cero citas no vigentes. |
| RF-42 | Contar con un guion para presentar la demostración | [`guion-demo.md`](../docs/guion-demo.md) | [Ensayo funcional de 7D](informe-7cd.md) | Probado | Cerrado | [Ensayo funcional 7D](informe-7cd.md) y [Compass Web](compass-7d.md). La prueba de borrado y la caída de vectores corresponden a 7B. |
| RF-43 | Impedir que una fuente no vigente llegue a una respuesta | [`FiltrosBusqueda`](../src/main/java/cloud/bigfito/rag/model/busqueda/FiltrosBusqueda.java)<br>[`BusquedaConocimientoService`](../src/main/java/cloud/bigfito/rag/service/busqueda/BusquedaConocimientoService.java) | [`BusquedaConocimientoServiceTests`](../src/test/java/cloud/bigfito/rag/service/busqueda/BusquedaConocimientoServiceTests.java)<br>[`Fase1IntegracionIT`](../src/test/java/cloud/bigfito/rag/Fase1IntegracionIT.java) | Probado | Cerrado | — |
| RF-44 | Aislar los datos de cada cliente e ignorar lo caducado | [`IdentificadorCliente`](../src/main/java/cloud/bigfito/rag/model/memoriacliente/IdentificadorCliente.java)<br>[`MongoMemoriaClienteRepository`](../src/main/java/cloud/bigfito/rag/repository/memoriacliente/MongoMemoriaClienteRepository.java) | [`MemoriaClienteRepositoryIT`](../src/test/java/cloud/bigfito/rag/repository/memoriacliente/MemoriaClienteRepositoryIT.java)<br>[`IdentificadorClienteTests`](../src/test/java/cloud/bigfito/rag/model/memoriacliente/IdentificadorClienteTests.java) | Probado | Cerrado | Memorias aisladas por cliente y caducidad comprobadas. |
| RF-45 | Comprobar la aplicación con pruebas automáticas | [`pom.xml`](../pom.xml) | [`ReglasPedidosRf45IT`](../src/test/java/cloud/bigfito/rag/ReglasPedidosRf45IT.java)<br>[`SeguridadRf09IT`](../src/test/java/cloud/bigfito/rag/SeguridadRf09IT.java) | Probado | Cerrado | El corte del 12 de diciembre tuvo 616 pruebas unitarias y 126 de integración. Los resultados de RF-57 figuran al inicio de esta matriz. |
| RF-46 | Construir una sola aplicación, con responsabilidades separadas | [`CopilotoService`](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java)<br>[`MemoriaClienteService`](../src/main/java/cloud/bigfito/rag/service/memoriacliente/MemoriaClienteService.java) | [`CopilotoServiceTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/CopilotoServiceTests.java)<br>[`Fase1IntegracionIT`](../src/test/java/cloud/bigfito/rag/Fase1IntegracionIT.java) | Probado | Cerrado | Sin dependencias cruzadas entre paquetes. Solo tres clases usan el cliente de Claude. |
| RF-47 | Comprobar el entorno con un solo comando | [`verificar-entorno.ps1`](../scripts/verificar-entorno.ps1) | [P02 y S06](pruebas-7a/CASOS.md) y [cierre de 7A](pruebas-7a/progreso/INDICE.md) | Probado | Cerrado | Aclaración aprobada el 14 dic 2026. Preservar los datos de la aplicación. Las pruebas 03, 06 y 09 solo pueden crear y borrar datos en una base desechable exclusiva. [Precauciones](operacion-y-decisiones.md). |
| RF-48 | Aceptar cada entrega de código con la misma lista de comprobación | [`matriz-trazabilidad.md`](../docs/matriz-trazabilidad.md) | [S06](pruebas-7a/CASOS.md) y [registro de cierre](pruebas-7a/progreso/INDICE.md) | Probado | Cerrado | Esta tabla. La lista de arriba se aplicó en cada entrega de las olas 2 y 3. |
| RF-49 | Avisar con claridad cuando un servicio falla | [`TiemposMongo`](../src/main/java/cloud/bigfito/rag/config/TiemposMongo.java)<br>[`ConversacionController`](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java)<br>[`error.html`](../src/main/resources/templates/error.html) | [`FallosServicioTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/FallosServicioTests.java) | Probado | Cerrado | Se cortó la conexión real con MongoDB, PostgreSQL y el servicio de vectores. |
| RF-50 | Recuperar del historial de la conversación activa lo que ya salió de la vista del modelo. Opcional | — | — | Diseñado | Unido | Su objetivo quedó en RF-55. No habrá búsqueda sobre los mensajes de la conversación. |
| RF-51 | Conversar con el agente de IA como en un chat tradicional | [`ConversacionController`](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java)<br>[`home.html`](../src/main/resources/templates/home.html)<br>[`chat.js`](../src/main/resources/static/js/chat.js)<br>[`chat.css`](../src/main/resources/static/css/chat.css) | [`ConversacionControllerTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/ConversacionControllerTests.java)<br>[`FallosServicioTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/FallosServicioTests.java)<br>[`chat.test.js`](../src/test/js/chat.test.js) | Probado | Cerrado | Se verificaron el envío progresivo, el POST sin JavaScript, el desplazamiento interno y el reintento sin duplicar turnos. La pantalla muestra «De esta conversación» al recibir un recuerdo verificado. |
| RF-52 | Iniciar la interacción al conectar al agente de IA | [`ConversacionController`](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java)<br>[`CopilotoService`](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java)<br>[`home.html`](../src/main/resources/templates/home.html) | [`ConexionAgenteControllerTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/ConexionAgenteControllerTests.java)<br>[`EventosConexionAgenteTests`](../src/test/java/cloud/bigfito/rag/service/memoria/EventosConexionAgenteTests.java) | Probado | Cerrado | A01 y B04 verificaron el saludo con Claude real con cliente y sin él. |
| RF-53 | Terminar la interacción al desconectar al agente de IA | [`ConversacionController`](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java)<br>[`ConversacionMemoriaService`](../src/main/java/cloud/bigfito/rag/service/memoria/ConversacionMemoriaService.java)<br>[`home.html`](../src/main/resources/templates/home.html) | [`ConexionAgenteControllerTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/ConexionAgenteControllerTests.java)<br>[`MemoriaClientePantallaTests`](../src/test/java/cloud/bigfito/rag/controller/conversacion/MemoriaClientePantallaTests.java) | Probado | Cerrado | A10, B09 y RF-42 verificaron la despedida y la decisión sobre el resumen en el chat. |
| RF-54 | Definir la identidad y la personalidad del agente en un documento propio | [`identidad-agente.md`](../src/main/resources/prompts/identidad-agente.md)<br>[`CopilotoService`](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java) | [`CopilotoServiceTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/CopilotoServiceTests.java) | Probado | Cerrado | P04 confirmó la carga de identidad y reglas. Se verificaron saludos, consultas y despedidas. |
| RF-55 | Recordar los mensajes anteriores a partir de los eventos de la conversación | [`ConversacionMemoriaService`](../src/main/java/cloud/bigfito/rag/service/memoria/ConversacionMemoriaService.java)<br>[`ResumenLocalConversacion`](../src/main/java/cloud/bigfito/rag/service/memoria/ResumenLocalConversacion.java) | [`TurnosMemoriaTests`](../src/test/java/cloud/bigfito/rag/service/memoria/TurnosMemoriaTests.java)<br>[`MemoriaIntegracionIT`](../src/test/java/cloud/bigfito/rag/MemoriaIntegracionIT.java) | Probado | Cerrado | Incluye RF-50. Se preservan los eventos originales y la ventana de 20/10 turnos. Se comprobaron los filtros de privacidad del resumen y la primera pregunta con un modelo simulado. |
| RF-56 | Conversar con naturalidad sin perder el respaldo de las respuestas | [`CopilotoService`](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java)<br>[`IntencionConversacion`](../src/main/java/cloud/bigfito/rag/service/copiloto/IntencionConversacion.java)<br>[`VerificadorRespuesta`](../src/main/java/cloud/bigfito/rag/service/copiloto/VerificadorRespuesta.java)<br>[`VistaFrase`](../src/main/java/cloud/bigfito/rag/model/conversacion/VistaFrase.java) | [`CopilotoServiceTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/CopilotoServiceTests.java)<br>[`VerificadorRespuestaTests`](../src/test/java/cloud/bigfito/rag/service/copiloto/VerificadorRespuestaTests.java)<br>[`TurnosMemoriaTests`](../src/test/java/cloud/bigfito/rag/service/memoria/TurnosMemoriaTests.java)<br>[`Fase1IntegracionIT`](../src/test/java/cloud/bigfito/rag/Fase1IntegracionIT.java) | Probado | Cerrado | A05 y A06 distinguen capacidades de consultas comerciales. RF-41 aprobó las 30 preguntas con el modelo real. |
| RF-57 | Elegir el campo por el que se busca al cliente | [`CriterioBusquedaCliente`](../src/main/java/cloud/bigfito/rag/model/cliente/CriterioBusquedaCliente.java)<br>[`ClienteService`](../src/main/java/cloud/bigfito/rag/service/cliente/ClienteService.java)<br>[`ClienteController`](../src/main/java/cloud/bigfito/rag/controller/cliente/ClienteController.java)<br>[`customer-profile.html`](../src/main/resources/templates/fragments/customer-profile.html)<br>[`identificar-cliente.js`](../src/main/resources/static/js/identificar-cliente.js) | [`CriterioBusquedaClienteTests`](../src/test/java/cloud/bigfito/rag/model/cliente/CriterioBusquedaClienteTests.java)<br>[`ClienteServiceTests`](../src/test/java/cloud/bigfito/rag/service/cliente/ClienteServiceTests.java)<br>[`ClienteControllerTests`](../src/test/java/cloud/bigfito/rag/controller/cliente/ClienteControllerTests.java)<br>[`ClientesPedidosIntegracionIT`](../src/test/java/cloud/bigfito/rag/ClientesPedidosIntegracionIT.java) | Probado | Cerrado | Se comprobaron los cinco campos, la validación previa a la consulta, la selección entre coincidencias y la caída de PostgreSQL. Chromium conservó el dato y retiró los resultados anteriores al cambiar de campo. Se revisaron seis anchos, teclado y uso sin JavaScript. |
| RF-58 | Separar FAQs y Políticas en el menú principal | [`navigation.html`](../src/main/resources/templates/fragments/navigation.html)<br>[`acceso.js`](../src/main/resources/static/js/acceso.js)<br>[`acceso.css`](../src/main/resources/static/css/acceso.css)<br>[`FuentesController`](../src/main/java/cloud/bigfito/rag/controller/fuentes/FuentesController.java) | [`AccesoPantallaYNavegacionTests`](../src/test/java/cloud/bigfito/rag/controller/acceso/AccesoPantallaYNavegacionTests.java)<br>[`FuentesControllerTests`](../src/test/java/cloud/bigfito/rag/controller/fuentes/FuentesControllerTests.java)<br>[`FuentesIntegracionIT`](../src/test/java/cloud/bigfito/rag/FuentesIntegracionIT.java) | Probado | Cerrado | Se verificaron las cinco opciones, el menú móvil, Escape, el foco y el acceso sin JavaScript. La ruta anterior redirige a `/faqs`. |
| RF-59 | Listar, ordenar y buscar todas las FAQs | [`FaqsController`](../src/main/java/cloud/bigfito/rag/controller/catalogo/FaqsController.java)<br>[`CatalogoFaqService`](../src/main/java/cloud/bigfito/rag/service/catalogo/CatalogoFaqService.java)<br>[`MongoCatalogoFaqRepository`](../src/main/java/cloud/bigfito/rag/repository/catalogo/MongoCatalogoFaqRepository.java)<br>[`faqs.html`](../src/main/resources/templates/faqs.html) | [`FaqsControllerTests`](../src/test/java/cloud/bigfito/rag/controller/catalogo/FaqsControllerTests.java)<br>[`MongoCatalogoFaqRepositoryTests`](../src/test/java/cloud/bigfito/rag/repository/catalogo/MongoCatalogoFaqRepositoryTests.java)<br>[`CatalogoFaqIT`](../src/test/java/cloud/bigfito/rag/CatalogoFaqIT.java) | Probado | Cerrado | Se verificaron el listado, la paginación, el orden y los tres modos de búsqueda en `/faqs`. En la ola 5 se comprobó el acceso por menú con y sin JavaScript. |
| RF-60 | Ver el documento completo de una FAQ | [`FaqsController`](../src/main/java/cloud/bigfito/rag/controller/catalogo/FaqsController.java)<br>[`faq-detalle.html`](../src/main/resources/templates/faq-detalle.html) | [`FaqsControllerTests`](../src/test/java/cloud/bigfito/rag/controller/catalogo/FaqsControllerTests.java)<br>[`CatalogoFaqIT`](../src/test/java/cloud/bigfito/rag/CatalogoFaqIT.java) | Probado | Cerrado | El detalle conserva la vista al volver al catálogo. En la ola 5 se comprobó el enlace a la sección de política con RF-62. |
| RF-61 | Listar, ordenar y buscar todas las políticas | [`PoliticasController`](../src/main/java/cloud/bigfito/rag/controller/catalogo/PoliticasController.java)<br>[`CatalogoPoliticaService`](../src/main/java/cloud/bigfito/rag/service/catalogo/CatalogoPoliticaService.java)<br>[`MongoCatalogoPoliticaRepository`](../src/main/java/cloud/bigfito/rag/repository/catalogo/MongoCatalogoPoliticaRepository.java)<br>[`politicas.html`](../src/main/resources/templates/politicas.html) | [`MongoCatalogoPoliticaRepositoryTests`](../src/test/java/cloud/bigfito/rag/repository/catalogo/MongoCatalogoPoliticaRepositoryTests.java)<br>[`CatalogoPoliticaBusquedaTests`](../src/test/java/cloud/bigfito/rag/service/catalogo/CatalogoPoliticaBusquedaTests.java)<br>[`FuentesIntegracionIT`](../src/test/java/cloud/bigfito/rag/FuentesIntegracionIT.java) | Probado | Cerrado | Se comprobó la agrupación por política, la paginación completa y la búsqueda por texto, semántica e híbrida con filtro de vigencia. |
| RF-62 | Ver el documento completo de una política | [`PoliticasController`](../src/main/java/cloud/bigfito/rag/controller/catalogo/PoliticasController.java)<br>[`politica-detalle.html`](../src/main/resources/templates/politica-detalle.html) | [`PoliticasControllerTests`](../src/test/java/cloud/bigfito/rag/controller/catalogo/PoliticasControllerTests.java)<br>[`TextosPoliticaTests`](../src/test/java/cloud/bigfito/rag/model/catalogo/TextosPoliticaTests.java)<br>[`FuentesIntegracionIT`](../src/test/java/cloud/bigfito/rag/FuentesIntegracionIT.java) | Probado | Cerrado | Se verificaron el detalle, el índice de secciones y el enlace desde la ficha de una FAQ. |
| RF-63 | Actividad del agente en tiempo real. Opcional | [`ServicioEjecucionAgente`](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java)<br>[`ConversacionController`](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java)<br>[`chat.js`](../src/main/resources/static/js/chat.js) | [`ActividadAgenteTests`](../src/test/java/cloud/bigfito/rag/service/actividad/ActividadAgenteTests.java)<br>[`actividad-agente.test.js`](../src/test/js/actividad-agente.test.js) | Probado | Cerrado | [Contrato SSE y criterios](rf-63-actividad-agente.md). Se verificaron el aislamiento de los turnos, la cancelación y la recuperación con el servidor y la interfaz de la ola 6. |
| RF-64 | Migrar los datos y las búsquedas de MongoDB Community Server a MongoDB Atlas | [Índices](../data-models/mongodb-model/01-colecciones-e-indices.js) · [Carga](../knowledge-base/carga/cargar_base_conocimiento.py) · [Perfil](../src/main/resources/application-atlas.yml) · [Validación](../src/main/java/cloud/bigfito/rag/config/ValidacionAtlas.java) · [Traslado](../migration/traslado.py) | [MongoDB](../data-models/mongodb-model/tests/conocimiento.test.cjs) · [Java](../src/test/java/cloud/bigfito/rag/repository/busqueda/BusquedaAtlasTests.java) · [Python](../knowledge-base/carga/tests/test_carga.py) · [Perfiles](../src/test/java/cloud/bigfito/rag/config/PerfilesMongoTests.java) · [Verificación](../migration/tests/test_verificacion_posterior.py) | Probado | Cerrado | Ola 8. [Ficha técnica](rf-64-mongodb-atlas.md) y [avance](../migration/OLA-8-AVANCE.md). El [corte y la verificación de 8H](../migration/8H-VERIFICACION.md#resultado-del-corte) conciliaron 366 documentos, siete índices de búsqueda y tres TTL. RF-41 aprobó 30/30. [Perfiles local y atlas](../migration/8G-CONFIGURACION.md). |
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

[Trabajando](../frontend-mockups/chat.html?estado=trabajando) · [Vista expandida](../frontend-mockups/chat.html?estado=expandido) · [Actividad fallida](../frontend-mockups/chat.html?estado=actividad-fallida) · [Turno cancelado](../frontend-mockups/chat.html?estado=cancelado) · [Reconectando](../frontend-mockups/chat.html?estado=reconectando)

## Ola 7 · Fuentes y cliente identificado

El 13 de diciembre de 2026 se aprobaron dos rediseños funcionales para `/home`.
[RF-66](rf-66-fuentes-consulta.md) explica la recuperación de fuentes, distingue las citadas
y permite recorrer cada colección por separado. [RF-67](rf-67-cliente-identificado.md)
adopta la propuesta B con nombre completo, acceso a pedidos y contacto desplegable.
Ambos se verificaron en la aplicación local.

## Ola 8 · MongoDB Atlas

[RF-64](rf-64-mongodb-atlas.md) cerró el 14 de diciembre de 2026. La aplicación selecciona `atlas` por omisión. Community requiere el perfil `local`. La aplicación y PostgreSQL 18 permanecen en local.

En Atlas, RF-64 adapta RF-05, RF-06 y RF-34. El M10 aloja las seis colecciones y genera los vectores de FAQ y políticas mediante `autoEmbed` con `voyage-4`. Para títulos y memorias se conserva `voyage-4-nano`. La [guía operativa](operacion-y-decisiones.md#elegir-el-destino) distingue los perfiles de la aplicación, los scripts y las pruebas.

El [plan de migración](../migration/MIGRATION-TO-ATLAS.md) establece las pruebas y la reversión. En [8C](../migration/OLA-8-AVANCE.md#8c-carga-y-verificación-en-atlas) se comprobaron las 87 FAQ y las 227 secciones de políticas en Atlas. En [8D](../migration/OLA-8-AVANCE.md#8d-roles-y-datos-operativos) se crearon los roles de aplicación y alta. El entorno local sigue disponible para el ensayo de reversión.

## RF-68 Migración opcional a Cloud SQL

El 14 de diciembre de 2026 se aprobó clasificar RF-68 como **OPCIONAL**. La ola 9 queda fuera del plan de ejecución. Se retiraron sus recursos de preparación. PostgreSQL 18 permanece en local. Los criterios de aceptación se conservan en el [documento base](wellmart-mongodb-rag-v1.docx) como referencia y quedan fuera del cierre obligatorio.

## Fuera del cierre local

El 14 de diciembre de 2026 se aprobó clasificar RF-40 como opcional. Wellmart es una empresa ficticia y el laboratorio tiene fines académicos. El acceso desde otros entornos queda fuera del plan de trabajo y no condiciona el cierre del proyecto. Los controles locales de acceso siguen vigentes.
