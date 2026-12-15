# 10E.0 · Diseño de aceptación sin infraestructura

```mermaid
flowchart LR
    F[POST /home] --> C[ConversacionController]
    S[POST /home/ejecuciones] --> C
    C --> E[ServicioEjecucionAgente]
    E --> J[CopilotoService]
    C --> J
    J --> A[Asesores Spring AI]
    A --> P[Proveedor sintético]
    A --> H[Herramientas Java]
    A --> B[Bitácora Spring AI]
    J --> B
    E --> R[Reproducción SSE]
    D[Pasos v2] --> J
    T[Admisión y conciliación] --> X[Repositorio simulado]
```

Las [pruebas Java](../../src/test/java/cloud/bigfito/rag/aceptacion/) observan los POST, las rondas, los argumentos de lectura, la bitácora y los eventos públicos. El [pedido v2](../10A-CONTRATO.md#ejemplo-sintético-de-pedido) usa una solicitud `reqA`, una lectura autorizada y una segunda ronda. El folio sintético WM-0010 queda dentro de Java. El UUID del ejemplo identifica el intercambio privado, nunca un envío del operador.

El motor Java sirve de referencia. La bitácora en memoria pertenece a Spring AI. No hay servidor web, almacenamiento MongoDB, SQL ni proveedor externo. La regresión del banco se complementa con [InteropGrafoTests](../../src/test/java/cloud/bigfito/rag/service/orquestacion/InteropGrafoTests.java), que abre el canal real desde Java hacia Python en WSL. Después de dos turnos de contrato simultáneos, la prueba envía un pedido desde MockMvc a través de LangGraph, Spring AI y la admisión D3-C, con proveedor y repositorios simulados. Comprueba dos rondas, una lectura de pedido, la pregunta y el cierre confirmado. El servidor de esta prueba solo acepta tráfico de bucle local.

## Matriz de cobertura local

La columna de pendientes refleja el corte de 10E. Los resultados posteriores y los límites de cada prueba están en el [informe de integración 10F](../10F.md).

Los nombres de método empiezan por el identificador de [PRUEBAS.md](../PRUEBAS.md). Cada fila describe lo que comprueba la prueba. Los resultados de ejecución se registran en la integración.

| Caso | Prueba y observaciones locales | Pendiente para 10F |
|---|---|---|
| I1 | `EntradasTurnoTests` cruza el formulario con SSE, dos operadores y el mismo UUID en conversaciones distintas. Comprueba la identidad del servidor, el historial del modelo, el turno de cada ronda y la limpieza de actividad. `PedidoV2Tests` intenta despachar desde otro hilo. | Ambos POST con el grafo activo y almacenamiento real, recuperación desde navegador y reutilización del receptor. |
| I2 | `EntradasTurnoTests` retiene el trabajador, repite la consulta recortada, exige 409 al competidor y recupera por ambas entradas. Cuenta dos rondas, una lectura y un par de mensajes. `AdmisionTurnoTests` pierde la confirmación de inserción y relee la clave. | Carrera de inserción real por índice único y recarga sin caché. |
| I3 | `EntradasTurnoTests` cancela antes del arranque, durante la segunda ronda y después del guardado. Comprueba marca única, descarte del borrador y exclusión del sucesor. `PedidoV2Tests` revoca el permiso tras validar y antes de ejecutar. | Carrera transaccional entre cancelación y respuesta, aborto y confirmación incierta de la marca. |
| I4 | `EntradasTurnoTests` usa el corte de suscripciones de Java y dos GET con distintos `Last-Event-ID`. Coteja los eventos entregados con el sufijo publicado. Inyecta timeout de modelo y comprueba reenvío y nuevo intento. `AdmisionTurnoTests` distingue 84 999 ms de 85 s. | Cortar una conexión real del navegador, detener Python y medir latencias y plazos de extremo a extremo. |
| I5 | `MemoriaTurnoTests` contrapone fusión y semántica en 0,666 y 0,667 y distingue seguimiento de cambio de tema. `PedidoV2Tests` compara los hechos de los pasos 4–7 del [ejemplo común](../servicio/pedido.json), normalizando solo la referencia opaca. Sin documentos, verifica el dato propio sin citas documentales. El pedido ajeno o anónimo termina sin segunda ronda. | Búsqueda e índices Atlas, cita vigente en consulta mixta y pertenencia efectiva en las vistas SQL. |
| I6 | `MemoriaTurnoTests` obtiene una propuesta del flujo real, comprueba aprobación, descarte, reenvío, autorización y ausencia de propuesta en texto ordinario. Inspecciona el contexto de hilos nuevos y el filtro y fecha enviados al controlador de datos al renovar por 12 meses. | La lectura de preferencias usa resultados sintéticos por cliente. Validar el filtro efectivo de vencidos aún presentes y los 30 días desde el último mensaje en Atlas. |
| I7 | `MemoriaTurnoTests` fuerza compactación con cuatro turnos y ventana de uno, reconstruye las vistas por identificador y excluye mensajes sintéticos. `AdmisionTurnoTests` exige conciliación ante desenlace desconocido y comprueba las claves de pregunta y cierre en el lote de fallo. | B8–B11 por ambas entradas, atomicidad de las tres colecciones, reserva sin renovación y recuperación ante caída de proceso. |
| I8 | `EntradasTurnoTests` intenta suplantar al cliente y operador y recuperar o cancelar una ejecución ajena. `PedidoV2Tests` comprueba propiedad del hilo y referencia opaca. Los ataques al protocolo los cubre [el equipo del canal](../../src/test/java/cloud/bigfito/rag/service/orquestacion/canal/CanalGrafoTests.java). | Repetir rechazos en el enlace integrado y revisar trazas de ambos procesos. |
| I9 | `AdmisionTurnoTests` pierde la confirmación del cierre, relee el terminal, reconstruye el servicio y cambia de motor al admitir otro envío. `PedidoV2Tests` continúa desde las operaciones v2 al ciclo Java en la misma conversación. | Reversión real por configuración y reinicio con el mismo Atlas. Contrastar cortes durante generación y después de aceptar `FINISH` con el resultado persistido. |

[EntradasDurablesTests](../../src/test/java/cloud/bigfito/rag/aceptacion/EntradasDurablesTests.java) complementa I2, I3 e I7 con reenvío desde un índice vacío, cancelación previa al trabajo y ausencia de éxito público cuando falta la confirmación de cierre. El reinicio del servicio se simula creando otra instancia en el mismo proceso. El catálogo en memoria de Node verifica los filtros de borrado y la definición de índices. Las carreras y transacciones reales corresponden a 10F.

## Reproducción

Desde la raíz, el selector para el build del responsable de integración es `-Dtest=EntradasTurnoTests,PedidoV2Tests,MemoriaTurnoTests,AdmisionTurnoTests,EntradasDurablesTests`. Las pruebas de entrada usan MockMvc sin filtros de seguridad ni renderizado del navegador. El banco usa por reflexión el constructor de pruebas con `Executor` de paquete para controlar el arranque. Los fallos de escritura y las lecturas de recuperación se inyectan en el repositorio, dejando que `AdmisionDurable` tome las decisiones.

La pregunta de demostración sin folio activa una aclaración en Java. El control `i5SinFolio` exige que no se consulte el pedido. La variante con WM-0010 permite alcanzar la herramienta y detener el modelo en las barreras previstas.
