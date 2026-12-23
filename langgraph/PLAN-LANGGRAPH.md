# Wellmart ROC Atlas · Plan de incorporación de LangGraph

**15 de diciembre de 2026 · 10J (validación previa al merge) · 10I (correcciones del PR #1) · [Cierre técnico de la ola 10](10H-CIERRE.md) · [Resultados de 10G](10G-VENTANA.md) · [Ensayo local](10G.md) · [10F](10F.md) · [Demo local](DEMO-LOCAL.md) · [Operación y decisiones](../docs/operacion-y-decisiones.md).**

La arquitectura base mantiene LangGraph en Python y los servicios de negocio en Java. Tras revisar 10B se adoptaron D2-C y D3-C para 10C–10E. Toda operación MongoDB de la ola 10 se realizó en Atlas. El ensayo real de 10G se ejecutó dentro de la ventana autorizada. El segundo banco superó el control automático y las dos demostraciones se verificaron en Chromium. La revisión independiente confirmó los cinco dictámenes de cada corrida y se aceptó la segunda conforme a RF-41 v0.61. 10I aplicó 23 correcciones del PR #1. La validación 10J repitió en el M20 el banco con el control reforzado de Q30, con 30/30 y 9/9 críticos, y comprobó RF-33. El PR #1 se integró en `main` mediante el commit `23d4573`.

**Material de referencia** · [Contrato interno v2](10A-CONTRATO.md) · [Validación B1–B12](PRUEBAS.md) · [Demo local](DEMO-LOCAL.md) · [Operación y decisiones](../docs/operacion-y-decisiones.md)

| Decisión | Estado |
|---|---|
| Repositorio | [bigfito/wellmart-roc-atlas](https://github.com/bigfito/wellmart-roc-atlas), público, rama principal `main` |
| Base | [Primer commit e66ac14](https://github.com/bigfito/wellmart-roc-atlas/commit/e66ac14d7810ac9576fc049fe495d1d53656e228), 927 archivos idénticos a [wellmart-roc@365f5de](https://github.com/bigfito/wellmart-roc/commit/365f5de7720530e4e178b34e78b601df242ee49e), historial independiente |
| Dirección aprobada | LangGraph oficial en un servicio Python. Spring Boot conserva la interfaz y los servicios Java. Spring AI conserva la integración con el modelo. |
| Validación 10J | Banco real, control RF-33 y regresión (10J). [PR #1](https://github.com/bigfito/wellmart-roc-atlas/pull/1) integrado en `main` el 15 de diciembre de 2026. |
| Revisión 10I | 23 correcciones y pruebas (10I). La revisión del PR precede al merge. El registro de 10G conserva su valor histórico. |
| Cierre técnico 10H | [Dos corridas](10G-VENTANA.md) y [dos actas automáticas independientes](10H-CIERRE.md). La segunda corrida cumple RF-41. |
| Responsables | Adolfo decide el alcance y autoriza el inicio. El líder técnico mantiene este plan, reparte tareas, revisa evidencias y acepta las entregas. |

## 1. Resultado esperado

Durante una demostración en vivo, el operador formula una pregunta en lenguaje natural. El equipo puede seguir las decisiones en el grafo realmente ejecutado, abrir la fuente de la respuesta y explicar qué estado persiste entre turnos.

El reto se considerará cubierto cuando se demuestren los cinco puntos siguientes.

1. **Orquestación.** LangGraph decide qué nodo ejecutar según el estado. La traza distingue las decisiones del grafo, las propuestas del modelo y las comprobaciones del servidor. Envolver todo el turno Java en un nodo único sería insuficiente.
2. **Continuidad.** Un segundo turno recupera el contexto del primero mediante `session` y `session_event`. Se explica la identificación del hilo, su caducidad y el tratamiento de fallos.
3. **Memoria duradera.** Una conversación nueva recupera una preferencia aprobada de `customer_memory`. Otra persona o un dato rechazado, ajeno o vencido quedan fuera del contexto.
4. **Rutas distintas.** Mostrar una consulta de conocimiento y otra que use una herramienta de pedido autorizada. Acreditar la diferencia con las transiciones observadas y la correlación entre rondas.
5. **Búsqueda semántica real.** El nodo de recuperación invoca el servicio Java que ejecuta `$vectorSearch` en Atlas. Mostrar índice, modelo, campo, dimensiones verificadas, filtros y límites. Seguir los fragmentos hasta la cita y demostrar qué ocurre sin evidencia útil.

## 2. Arquitectura de la ola 10

El diseño 10A (resumido en [Operación y decisiones](../docs/operacion-y-decisiones.md)) definió la arquitectura, el grafo, la cancelación y la recuperación. El [contrato v2](10A-CONTRATO.md) muestra un intercambio completo entre dos rondas del modelo.

**D2-C.** LangGraph decide cuándo invocar el modelo, validar una solicitud, ejecutar un nodo de pedido o producto, volver al modelo y verificar la respuesta. Java conserva los argumentos y resultados, valida cada permiso, aplica el límite global de tres herramientas y gestiona la memoria.

**D3-C.** Java admite y cierra el turno en `agent_execution`. Los eventos de conversación siguen en `session_event`. El cierre de la ejecución y su efecto en el historial se confirman en una transacción de Atlas. Para operar con `atlas,ola10` y LangGraph, el usuario de aplicación `wellmart_app` requiere permisos (`find`, `insert` y `update`) sobre `wellmart.agent_execution` en Atlas, además de las seis colecciones base (incluida `usuario` en minúsculas).

**Entorno.** La ola 10 reprodujo la estructura de `wellmart` en un proyecto y clúster exclusivo de Atlas, con datos sintéticos y permisos independientes. Los ensayos temporales tuvieron una ventana máxima de 48 horas desde su creación. El entorno actual de demo permanece en `cluster-gcp-mx` (`cluster-gcp-mx.dehxap.mongodb.net`), con usuario administrador `bigfito`, usuario de aplicación `wellmart_app`, base `wellmart`, colección `usuario` en minúsculas y los siete índices de búsqueda (`faq_search_index`, `faq_vector_index`, `policy_search_index`, `policy_vector_index`, `session_text_index`, `session_autoembed_index` y `memory_autoembed_index`); véase [DEMO-LOCAL.md](DEMO-LOCAL.md).

**PostgreSQL 18.** El proyecto Compose actual `wellmart-rag-atlas-langgraph` levanta únicamente `postgres` 18.7 en `127.0.0.1:55432` (base `wellmart_ola10`) y `fechas`, usando el [clon independiente](DEMO-LOCAL.md#servicios-propios) montado en `data/postgres/18/docker`. Las herramientas Java consultan las vistas del clon.

## 3. Organización y dependencias

**Alcance del cierre.** Las actas privadas se cotejaron con los expedientes originales. Se conserva la [evidencia agregada](evidencia/10g/revision-independiente.json). La publicación y la aceptación externa quedan fuera del cierre técnico.

```mermaid
flowchart LR
    R[Revisión del plan e inicio autorizado] --> A[10A Diseño y contratos]
    A --> V{Revisión con Adolfo}
    V -->|Ajustes| A
    V -->|Diseño aceptado e inicio autorizado| B[10B Prueba de concepto]
    B --> X{Revisión de D2 y D3}
    X -->|Ajustar| A
    X -->|Aceptación| C[10C Grafo Python]
    X -->|Aceptación| D[10D Servicios Java]
    X -->|Aceptación| E[10E Pruebas y fallos]
    C --> F[10F Integración]
    D --> F
    E --> F
    F --> G[10G Evaluación con Atlas]
    G --> H[10H Evidencia y entrega]
    H --> I[10I Correcciones y revisión del PR 1]
    I --> J[10J Validación previa al merge]
```

| Fase | Trabajo y responsable | Condición de salida |
|---|---|---|
| 10A · Diseño | Líder y arquitecto. Definir contrato de turno, autenticación interna, rutas, tiempo máximo, cancelación, errores y propiedad de escrituras. | Diagrama y contratos revisados. Resolver cómo preservar el contexto Java y cómo impedir dobles escrituras antes de programar. |
| 10B · Prueba de concepto | Grafo, adaptador Java, Atlas aislado y herramientas reales sobre el clon PostgreSQL. Proveedor conversacional simulado. | Acreditar aislamiento PG1–PG3 e informar B1–B12, veredicto individual por decisión, costo combinado y nueva estimación. Revisar la evidencia antes de ampliar. |
| 10C · Grafo | Agente 1. Implementar contexto, recuperación, ciclo de modelo y herramientas, verificación y cierre. | Transiciones comprobadas, grafo exportado y trazas sin información privada. |
| 10D · Java | Agente 2. Separar [CopilotoService](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java#L370) por operaciones. Integrar una ronda de Spring AI, autorización, contador del turno, persistencia transaccional, formulario y SSE. | Identidad y datos bajo control de Java. Ambas entradas comparten admisión, memoria y cierre. |
| 10E · Pruebas | Agente 3. Preparar los casos I1–I9 de aislamiento, reenvío, caída, cancelación, latencia, permisos, caducidad y reversión. | Evidencia reproducible de los casos disponibles y escenarios preparados para completar la integración en 10F. |
| 10F · Integración | Líder. Integrar servicio Python y Java con el perfil Atlas de pruebas. Ensayar reversión del motor conservando la nueva colección. | I1–I9 y regresión aceptados, un único desenlace por turno y recuperación al volver al motor Java. |
| 10G · Evaluación | Líder y agente 3. Ejecutar con permisos y presupuesto vigentes las dos rutas en vivo y la evaluación RF-41. | Al menos 27/30, los nueve críticos, cero citas no vigentes y cinco revisiones. Comparar recuperación, latencia y consumo con 8H. |
| 10H · Entrega | Líder y arquitecto. Actualizar documento base, matriz, README, diagramas y guion en este repositorio. | Las evidencias reproducen el grafo real. Publicar solo material revisado y libre de secretos. Conservar la presentación en local. |
| 10I · Correcciones | 23 hallazgos del PR #1. Seis frentes de implementación y revisión cruzada. | Regresión local, controles de recuperación y evidencia de Q30 y RF-33 diferenciada del informe histórico. Revisión de resultados antes del merge. |
| 10J · Validación | Banco real, control RF-33 y regresión en el M20 y el clon PostgreSQL 18. | RF-41 con el control reforzado de Q30, RF-33 en Atlas, revisión independiente y regresión local. Integración del PR #1 en `main`. |

**Ruta crítica.** La revisión de 10A y los resultados aceptados de 10B preceden a los tres frentes paralelos. El último frente aceptado habilita 10F. Los resultados de 10G condicionan 10H. Si una entrega falla, se devuelve a su responsable con un caso reproducible.

### Encargos tras recibir autorización

| Responsable | Skills locales | Propiedad y límites |
|---|---|---|
| Líder técnico | `project-manager`, `solution-architect`, `revision-documental` | Plan, contratos compartidos, Compose, integración, revisiones y publicación. |
| Agente 1 | `python-developer` | Servicio Python, dependencias y pruebas unitarias del grafo. |
| Agente 2 | `java-developer` | Adaptadores Java, Spring AI, control del turno y pruebas de servicio. |
| Agente 3 | `java-developer`, `python-developer` | Pruebas de contrato e integración independientes. Informa fallos sin relajar las verificaciones. |

Cada fase de código comenzará con una tarea de diseño **.0** que delimite archivos, diagrama, entradas, salidas y comprobaciones. El líder fijará primero un contrato común y ejemplos sintéticos para trabajar en paralelo. Cada agente recibirá dos o tres tareas concretas en una sesión nueva, con rutas y líneas, casos límite y una petición de respuesta breve y ahorro de tokens. Ningún agente publicará cambios por su cuenta.

La revisión comprobará las diferencias, el estilo, las pruebas y los fallos intencionales. El líder verificará navegador, integración y regresión. Los tres frentes locales comparten `codex/ola10-10cde` con archivos separados por responsable.

## 4. Decisiones de 10A

| Tema | Decisión de diseño | Casos de verificación |
|---|---|---|
| D1 · Contexto | Canal saliente por turno y ejecución en el hilo Java propietario. | B4 e I1 |
| D2 · C | LangGraph dirige el ciclo completo y Java valida cada efecto. | B1–B7, B12 e I5–I6 |
| D3 · C | `agent_execution` en Atlas, reserva por clave y cierre transaccional. | B8–B12, I2–I4 e I7 |
| D4 · Aislamiento | TLS mutuo, permisos por ejecución, proyecto Atlas de pruebas y clon PostgreSQL independiente. | PG1–PG3, B4, B7, B11 e I8 |
| D5 · Latencia y reversión | Plazo de 90 s y selector de motor con Atlas en ambas rutas. | B12, I4 e I9 |

## 5. Estado del trabajo y reanudación

| Fase | Responsable y base | Resultado y límite de evidencia |
|---|---|---|
| 10A · Segunda revisión | Codex, coordinación y arquitectura · `main` en `05252f9` · 14 de diciembre de 2026 | Actualizados D2-C, D3-C, diagramas, protocolo v2 y validación B1–B12. Revisión documental sin aprovisionar recursos ni ejecutar pruebas. |
| 10B · Revisión | Codex · rama `codex/ola10-10b` | Informe final de 10B (histórico). Pasaron PG1–PG3 y B1–B12 en el alcance del prototipo, con 2 304 turnos finales, cero fallos y 16/16 comparaciones dentro del presupuesto. D2-C y D3-C aceptadas para el siguiente corte. |
| 10C–10E · Revisión local | Codex · rama `codex/ola10-10cde` | Implementación y pruebas de 10C–10E (histórico) y [cobertura I1–I9](aceptacion/COBERTURA.md). El ensayo local se completó con 761 pruebas. |
| 10F · Integración | Codex · rama `codex/ola10-10f` | [Informe de integración](10F.md). Formulario y SSE verificados con ambos motores. Interrupción y reversión sobre los mismos datos. El cotejo de 43 ejecuciones de la aplicación encontró cero discrepancias. |
| 10G · Preparación local | Codex · rama `codex/ola10-10g` | [Cuatro frentes preparados](10G.md). Ambos motores recorrieron 30 casos con proveedor simulado. El ensayo precedió a la ventana de evaluación real. |
| 10G.5 y 10H · Trabajo local | Codex y cinco frentes en paralelo · rama `codex/ola10-10g` | Materiales, controles y auditoría previos a 10H (histórico). Se adelantaron los controles locales antes de activar infraestructura. |
| 10G · Ejecución real | Codex y cinco frentes en paralelo · rama `codex/ola10-10g` | [Resultados reales](10G-VENTANA.md). Primero 29/30 con fallo crítico en Q27. Tras corregir el control de enlaces, 30/30, 9/9 críticos, cero citas vencidas, dos rutas web y 36 cierres sin discrepancias. Retirada comprobada con cero clústeres y cero recursos de Terraform. |
| 10H · Cierre técnico | Codex y dos sesiones aisladas del segundo modelo | [RF-41 v0.61, alternativa B](10H-CIERRE.md). Coincidencia de 5/5 por corrida. Se mantuvo el rechazo por Q27 de la primera y se aceptó la segunda. |
| 10I · Correcciones | Codex y seis frentes · rama `codex/ola10-10g` desde el commit revisado `63f42ad` del PR #1 | 23 correcciones de 10I y 1 113 pruebas locales sin fallos. Q30 y RF-33 quedaron pendientes de evidencia real. |
| 10J · Validación y merge | Validación desde `1e974b3` · merge en `main` con `23d4573` | Resultados de 10J: 30/30, 9/9 críticos y cero citas no vigentes, revisión ciega 5/5, Q30 reforzado y RF-33 en el M20. Regresión local de 1 157 pruebas. Los agregados no están versionados en `evidencia/`. |

**Observaciones históricas de 10G.** Revisar los matices de Q04 y Q09 y el aumento de la mediana y del `p95` por pregunta respecto de 8H (calculado con `p95` en [metricas.py](evaluacion/banco/metricas.py)). Las cifras de [8H](../migration/8H-VERIFICACION.md#rf-41-después-del-corte) son históricas. Su réplica local queda excluida de la ola 10.

En cada cierre se registrarán fase, responsable, revisión de Git, entorno, pruebas, riesgos, decisión y siguiente acción.

### Mensaje para una sesión nueva de Codex

> Consulta [DEMO-LOCAL.md](DEMO-LOCAL.md), [10H-CIERRE.md](10H-CIERRE.md) y [Operación y decisiones](../docs/operacion-y-decisiones.md) antes de continuar. Conserva el clúster M20 de la demo (`cluster-gcp-mx.dehxap.mongodb.net`), el clon local del stack `wellmart-rag-atlas-langgraph` y los expedientes privados. Para presentar la aplicación, abre el [guion de cinco escenarios](../docs/guion-presentacion.md).
