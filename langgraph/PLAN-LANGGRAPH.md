# Wellmart ROC Atlas · Plan de incorporación de LangGraph

**Estado del 14 de diciembre de 2026 · En revisión. Desarrollo en pausa por indicación de Adolfo Orozco.**

La alternativa B está elegida. **Esperar una instrucción expresa del usuario antes de escribir código, preparar entornos, ejecutar pruebas o iniciar agentes de implementación.** Abrir el proyecto en otra sesión, leer este documento o comentar el diseño no levanta la pausa.

| Decisión | Estado |
|---|---|
| Repositorio | [bigfito/wellmart-roc-atlas](https://github.com/bigfito/wellmart-roc-atlas), público, rama principal `main` |
| Base | [Primer commit e66ac14](https://github.com/bigfito/wellmart-roc-atlas/commit/e66ac14d7810ac9576fc049fe495d1d53656e228), 927 archivos idénticos a [wellmart-roc@365f5de](https://github.com/bigfito/wellmart-roc/commit/365f5de7720530e4e178b34e78b601df242ee49e), historial independiente |
| Dirección aprobada | LangGraph oficial en un servicio Python. Spring Boot conserva la interfaz y los servicios Java. Spring AI conserva la integración con el modelo. |
| Por revisar | Contrato interno, transporte, límites de ejecución, pruebas y secuencia de entrega. Ninguna fase de implementación está aceptada. |
| Responsables | Adolfo decide el alcance y autoriza el inicio. El líder técnico mantiene este plan, reparte tareas, revisa evidencias y acepta las entregas. |

## 1. Resultado esperado

Durante una demostración en vivo, el operador formula una pregunta en lenguaje natural. El equipo puede seguir las decisiones en el grafo realmente ejecutado, abrir la fuente de la respuesta y explicar qué estado persiste entre turnos.

El reto se considerará cubierto cuando se demuestren los cinco puntos siguientes.

1. **Orquestación.** LangGraph decide qué nodo ejecutar según el estado. La traza distingue las decisiones del grafo, las propuestas del modelo y las comprobaciones del servidor. Envolver todo el turno Java en un nodo único sería insuficiente.
2. **Continuidad.** Un segundo turno recupera el contexto del primero mediante `session` y `session_event`. Se explica la identificación del hilo, su caducidad y el tratamiento de fallos.
3. **Memoria duradera.** Una conversación nueva recupera una preferencia aprobada de `customer_memory`. Otra persona o un dato rechazado, ajeno o vencido quedan fuera del contexto.
4. **Dos rutas distintas.** Mostrar una consulta de conocimiento y otra que use una preferencia previa o una herramienta de pedido autorizada. Acreditar la diferencia con las transiciones observadas.
5. **Búsqueda semántica real.** El nodo de recuperación invoca el servicio Java que ejecuta `$vectorSearch` en Atlas. Mostrar índice, modelo, campo, dimensiones verificadas, filtros y límites. Seguir los fragmentos hasta la cita y demostrar qué ocurre sin evidencia útil.

## 2. Arquitectura propuesta para revisión

```mermaid
flowchart LR
    UI[Operador en el navegador] --> J[Spring Boot y control del turno]
    J --> G[LangGraph oficial en Python]
    G -->|Operación permitida y referencia de turno| A[Servicios internos de Java]
    A -->|Resultado del paso| G
    G -->|Resultado del flujo| J
    A --> M[(MongoDB Atlas)]
    A --> S[Spring AI y Claude]
    A --> P[(PostgreSQL en lectura)]
    J -->|Respuesta y actividad| UI
```

**Java** mantiene la autenticación, el cliente identificado, los permisos, las reservas, la cancelación y las escrituras. El navegador sigue usando las rutas existentes. Java conserva los filtros de vigencia, las reglas de relevancia y los validadores de citas. El modelo puede proponer herramientas dentro del límite actual de tres llamadas por turno.

**Python** mantiene el estado transitorio del grafo y decide la siguiente operación. Recibe solo los datos necesarios para ese paso. La propuesta inicial evita entregar a Python credenciales de las bases de datos o del modelo. Los servicios internos deben autenticar las solicitudes y validar cada operación contra el turno activo.

**MongoDB Atlas** conserva la base `wellmart`, las colecciones e índices actuales. El modelo de conocimiento sigue siendo `voyage-4` sobre `content`. Los títulos y memorias conservan su vectorización local. Se reutilizará la [persistencia de conversación y memoria](../data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md) y se comprobará su equivalencia funcional para este caso antes de proponer otro almacén de estado.

### Flujo de un turno

```mermaid
flowchart TD
    A[Validar operador y reservar turno] --> B[Leer hilo y memoria autorizada]
    B --> C{Qué requiere la pregunta}
    C -->|Conocimiento| D[Buscar en Atlas mediante Java]
    C -->|Pedido o producto| E[Validar y consultar herramienta]
    C -->|Contexto o conversación| F[Preparar contexto permitido]
    C -->|Fuera de alcance| H[Responder con el límite aplicable]
    D --> I{Evidencia suficiente}
    I -->|Sí| F
    I -->|Hace falta un pedido autorizado| E
    I -->|Faltan datos| H
    E --> F
    F --> G[Redactar y verificar citas]
    G -->|Válida| K[Evaluar propuesta de memoria]
    G -->|Sin respaldo| H
    H --> L[Registrar desenlace único]
    K --> L
    L --> N[Mostrar respuesta y fuentes]
```

La aprobación de una memoria corresponde al operador. En cada paso se comprobará si el turno sigue activo. Un error técnico, una abstención por falta de evidencia y una cancelación son desenlaces distintos. La ruta de fallo debe conservar la pregunta cuando corresponda y evitar efectos tardíos.

## 3. Organización y dependencias

**Estimación previa a la prueba de concepto · 6 a 10 jornadas-persona en total.** Es una referencia de esfuerzo. El líder revisará la estimación tras 10B, considerando latencia, volumen de cambios y capacidad de revisión. Aún no hay fecha de entrega comprometida.

```mermaid
flowchart LR
    R[Revisión del plan e inicio autorizado] --> A[10A Diseño y contratos]
    A --> B[10B Prueba de concepto]
    B --> C[10C Grafo Python]
    B --> D[10D Servicios Java]
    B --> E[10E Pruebas y fallos]
    C --> F[10F Integración]
    D --> F
    E --> F
    F --> G[10G Evaluación con Atlas]
    G --> H[10H Evidencia y entrega]
```

| Fase | Trabajo y responsable | Condición de salida |
|---|---|---|
| 10A · Diseño | Líder y arquitecto. Definir contrato de turno, autenticación interna, rutas, tiempo máximo, cancelación, errores y propiedad de escrituras. | Diagrama y contratos revisados. Resolver cómo preservar el contexto Java y cómo impedir dobles escrituras antes de programar. |
| 10B · Prueba de concepto | Tres subagentes, cada uno en su área. Resolver la pregunta de plazo de devolución con datos sintéticos y dependencias simuladas. | Pasan B1–B3 y una prueba entre procesos que demuestre una transición real. Medir el coste de comunicación y decidir si se amplía. |
| 10C · Grafo | Agente 1. Implementar estado, nodos, rutas de memoria, conocimiento, herramientas, fin y error en `langgraph/`. | Pruebas de transiciones, grafo exportado a partir de la implementación y trazas sin datos personales. |
| 10D · Java | Agente 2. Separar operaciones reutilizables de la coordinación de [CopilotoService](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java#L370). Integrar formulario y SSE. | Autoridad de usuario y cliente en Java, herramientas limitadas, memoria y citas verificadas. Compatibilidad de ambas rutas de entrada. |
| 10E · Pruebas | Agente 3. Preparar casos independientes de aislamiento, reenvío, caída, cancelación, latencia, permisos y caducidad. | Evidencia reproducible de I1–I6, incluyendo fallos provocados y su detección. |
| 10F · Integración | Líder. Unificar los tres frentes, configurar el servicio local en Compose, comparar con el flujo Java y ensayar reversión. | Regresión aceptada, un único desenlace por turno y retorno comprobado al flujo anterior sin migrar datos. |
| 10G · Evaluación | Líder y agente 3. Ejecutar con permisos y presupuesto vigentes las dos rutas en vivo y la evaluación RF-41. | Al menos 27/30, los nueve críticos, cero citas no vigentes y cinco revisiones. Comparar recuperación, latencia y consumo con 8H. |
| 10H · Entrega | Líder y arquitecto. Actualizar documento base, matriz, README, diagramas y guion en este repositorio. | Las evidencias reproducen el grafo real. Publicar solo material revisado y libre de secretos. Conservar la presentación en local. |

**Ruta crítica.** 10A y 10B preceden a los tres frentes paralelos. El último frente aceptado habilita 10F. Los resultados de 10G condicionan 10H. Si una entrega falla, se devuelve a su responsable con un caso reproducible.

### Encargos tras recibir autorización

| Responsable | Skills locales | Propiedad y límites |
|---|---|---|
| Líder técnico | `project-manager`, `solution-architect`, `revision-documental` | Plan, contratos compartidos, Compose, integración, revisiones y publicación. |
| Agente 1 | `python-developer` | Servicio Python, dependencias y pruebas unitarias del grafo. |
| Agente 2 | `java-developer` | Adaptadores Java, Spring AI, control del turno y pruebas de servicio. |
| Agente 3 | `java-developer`, `python-developer` | Pruebas de contrato e integración independientes. Informa fallos sin relajar las verificaciones. |

Cada fase de código comenzará con una tarea de diseño **.0** que delimite archivos, diagrama, entradas, salidas y comprobaciones. El líder fijará primero un contrato común y ejemplos sintéticos para trabajar en paralelo. Cada agente recibirá dos o tres tareas concretas en una sesión nueva, con rutas y líneas, casos límite y una petición de respuesta breve y ahorro de tokens. Ningún agente publicará cambios por su cuenta.

La revisión comprobará las diferencias, el estilo, las pruebas y los fallos intencionales. El líder verificará navegador, integración y regresión. Se abrirán ramas independientes con prefijo `codex/` en el proyecto nuevo cuando comience la implementación.

## 4. Decisiones que debe resolver 10A

| Riesgo | Propuesta de control | Evidencia para decidir |
|---|---|---|
| Pérdida de contexto al cambiar de proceso | Correlacionar ejecución, conversación y turno en el servidor. Evaluar si Java puede ejecutar cada paso en el hilo dueño del turno o si debe reconstruir el ámbito explícitamente. | Prueba con dos operadores y reutilización de hilos. Revisar `ThreadLocal` en actividad y memoria. |
| Reenvío o respuesta tardía | Identificar cada operación, revisar la versión del turno y conservar en Java la decisión terminal. Evitar reintentos automáticos del modelo o escrituras con resultado incierto. | Cancelación simultánea, doble envío y desconexión SSE. Un solo efecto por acción. |
| Servicios internos expuestos | Aislar la comunicación, autenticar ambos extremos y limitar operaciones por turno. Rechazar identidades, consultas SQL o MQL libres procedentes del modelo. | Contrato que deniegue operaciones no previstas y no registre credenciales ni conversaciones. |
| Latencia o indisponibilidad | Medir cada salto y acordar el límite total. Proponer un selector de orquestación independiente de los perfiles de MongoDB. | Comparación de mediana y percentil 95. Reversión entre turnos sin repetir automáticamente uno ya iniciado. |
| Dos copias contra los mismos datos | Revisar en privado el destino de Atlas, el proyecto Compose, los puertos y los volúmenes antes de arrancar. Aislar las escrituras de evaluación. | Registro de destinos y permisos sin valores sensibles. El clon no hereda archivos locales de conexión. |

## 5. Estado del trabajo y reanudación

- **Completado:** repositorio público separado, identidad del árbol verificada, revisión inicial de puntos de integración y [matriz de aceptación](PRUEBAS.md).
- **Pendiente de revisión:** este plan y las decisiones de 10A. Los borradores exploratorios retirados antes de la revisión no acreditan ninguna fase.
- **Próximo paso:** revisar el plan con Adolfo. Esperar su indicación para iniciar la parte técnica. Sin autorización de gasto para esta etapa, las pruebas futuras con consumo quedan pendientes.
- **En cada cierre:** registrar aquí fase, responsable, revisión de Git, entorno, pruebas, riesgos, decisión y siguiente acción. Las cifras de [8H](../migration/8H-VERIFICACION.md#rf-41-después-del-corte) pertenecen a la aplicación de origen.

### Mensaje para una sesión nueva de Codex

> Trabaja exclusivamente en el proyecto abierto de Wellmart ROC Atlas. Lee `langgraph/PLAN-LANGGRAPH.md` y `langgraph/PRUEBAS.md`. Verifica que el remoto sea `bigfito/wellmart-roc-atlas`. Asume la coordinación técnica y resume el estado y las decisiones de 10A. Mantén la implementación en pausa hasta que yo la autorice expresamente. No arranques servicios, no uses credenciales ni generes consumo.
