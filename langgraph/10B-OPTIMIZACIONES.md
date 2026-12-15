# 10B · Optimizaciones sin infraestructura activa

**15 de diciembre de 2026 · Listo para revisión.** Pasaron las 21 pruebas locales. Se redujo el tiempo de ejecución del grafo en memoria y se reconstruyó el corpus original desde los PDF del repositorio. La aprobación de D2-C y D3-C sigue pendiente de una prueba integrada. No se aprovisionó Atlas ni se consultó el clúster original. PostgreSQL permaneció detenido. Los cambios de Java se limitan al prototipo de `src/test`.

## Resultado medido en LangGraph

[El grafo](poc/graph.py) se compila una vez por proceso. Cada invocación recibe su propio canal, identificador, contador y presupuesto. La prueba intercaló 24 turnos y verificó que las referencias, rutas y decisiones permanecen separadas. También verificó la recuperación del siguiente turno tras cancelación y entrada inválida.

| Recorrido | Pasos | Mediana compilando por turno | Mediana reutilizando | p95 compilando por turno | p95 reutilizando |
|---|---:|---:|---:|---:|---:|
| FAQ | 6 | 13,36 ms | 3,06 ms | 15,54 ms | 3,67 ms |
| Pedido | 10 | 15,61 ms | 5,09 ms | 20,36 ms | 5,67 ms |

[Medición reproducible](poc/medir_grafo.py) y [140 filas archivadas](evidencia/B12-grafo-local.csv). Se alternaron las dos variantes de la misma topología. Por combinación se excluyeron cinco calentamientos y se conservaron 30 observaciones. El p95 corresponde al segundo tiempo más lento. El ensayo empleó LangGraph en Ubuntu WSL2 con mensajes controlados en memoria. Excluye WSS, JVM, PostgreSQL, MongoDB, proveedor de conversación y embeddings. El ahorro local de unos 10 ms no basta para explicar las demoras de segundos de la [serie anterior](10B-RENDIMIENTO.md).

## Qué cambió en el prototipo

| Componente | Cambio | Garantía y límite |
|---|---|---|
| [Cierre en Java](../src/test/java/cloud/bigfito/rag/ola10/Atlas10B.java) | Un conteo de preguntas por intento de transacción. Si falta la pregunta se inserta una sola vez cuando corresponde. | Dos preguntas provocan aborto. Se mantiene la comprobación del propietario, la versión y el estado. Una reserva fallida sin pregunta no agrega mensajes ni renueva la conversación. |
| Caducidad | El terminal normal recibe su fecha al cambiar de estado. Las renovaciones masivas filtran los documentos que ya tienen la fecha final. Se omite la actualización de eventos si el hilo estaba vacío antes del cierre. | El último mensaje sigue determinando los 30 días. El asesor y el cierre pueden renovar eventos históricos dos veces. Se conserva esa protección ante una caída entre ambos. Se medirán las modificaciones efectivas por separado. |
| Confirmación incierta | Al fallar un turno de B12 con reserva, se releen su estado y los eventos. Solo se considera confirmada la respuesta si la ejecución y la pareja pregunta–respuesta concuerdan. | Si la lectura no resuelve la duda, la serie se detiene para revisión. No se vuelve a invocar al modelo. Una falla durante la búsqueda, antes de la pregunta, permite cerrar la reserva propia como fallida. La excepción de commit se simuló con dobles del controlador. |
| Presupuesto de tiempo | Reloj monotónico desde la admisión. El mensaje inicial del grafo recibe el presupuesto que queda. A los 85 s se bloquean nuevas operaciones de búsqueda, modelo o herramientas y a los 90 s se rechaza un nuevo cierre normal. | El límite no interrumpe de forma instantánea una operación que el controlador ya envió. Los plazos reales y los reintentos requieren verificación integrada. |

### Corpus independiente

El [preparador](terraform/prepare.py) extrae texto de los 60 PDF versionados mediante PDFBox 3.0.4, ordena los documentos por `_id` y comprueba la huella SHA-256 del BSON antes de abrir el cliente. El [operador](terraform/operator10b.py) ya no lee el archivo de entorno del proyecto hermano ni construye una URI de origen.

| Colección | Documentos | Coincidencia con el [corte de 10B](10B.md#copia-verificada-en-atlas) |
|---|---:|---|
| FAQ | 87 | Exacta |
| Políticas | 227 | Exacta |

La política vencida de control se agrega únicamente en la futura preparación de Atlas. Los documentos se procesan en memoria. La primera extracción descargó la dependencia pública PDFBox desde Maven Central con el mecanismo del repositorio. Para repetir sin red debe existir `knowledge-base/.tools/pdfbox-app.jar`. El comando `--corpus` se detiene si falta.

## Banco B12

- **Separación de carga.** [Mediciones](../src/test/java/cloud/bigfito/rag/ola10/Mediciones.java) espera que terminen las 16 preparaciones antes de medir. Verifica la vuelta después de que regresen todos los turnos. Los ensayos admiten uno o cuatro trabajadores. Una desviación deja el proceso con código de error y conserva los resultados escritos.
- **Cronómetros equivalentes.** Las cuatro variantes terminan al volver del cierre confirmado. La apertura WSS excluye el ámbito de memoria. El acuse se mide aparte. La traza de consola y la comprobación de paso duplicado permanecen en el ensayo funcional.
- **Sonda de Atlas.** El [lanzador](poc/run.py) ejecuta un proceso Java de solo lectura antes del banco directo. Registra ping y, para cada colección, lectura por identificador, texto, vector con `query.text` e híbrida. Un error o una respuesta vacía bloquea el inicio de la carga directa antes de usar PostgreSQL o WSL. La serie aislada emplea una señal controlada y prescinde del archivo de puntajes de una ejecución anterior.
- **Trazabilidad.** [TrazaB12](../src/test/java/cloud/bigfito/rag/ola10/TrazaB12.java) registra tiempo UTC, duración, fase de fallo, rondas, llamadas, intentos de transacción, confirmaciones y conteos de documentos. Cada muestra se identifica por vuelta, ruta, historial y caso. No se guardan mensajes, identificadores de sesión, respuestas de negocio, argumentos ni credenciales.
- **Interrupciones.** Un escritor independiente registra las fases en `.fases`. [El resumen](poc/resultados.py) distingue filas completas, intentos con una marca sin fila final y combinaciones sin registro. Omite percentiles de una serie incompleta. Una terminación forzada puede perder marcas aún en cola. La última marca escrita es un límite inferior del progreso.

### Interpretación de las nuevas columnas

Los CSV expresan las duraciones en nanosegundos. Las columnas antiguas conservan sus nombres y el informe histórico sigue reproduciéndose. Las nuevas duraciones se solapan.

| Columnas | Interpretación |
|---|---|
| `preparar`, `verificar`, `ack` | Fuera del tiempo funcional. |
| `busqueda`, `faq`, `policy` | Tiempo de recuperación y sus dos llamadas a repositorio. La sonda desglosa modalidades. |
| `modelo`, `pregunta`, `herramienta`, `jdbc` | La llamada automática puede englobar la herramienta. La del ciclo explícito la mide aparte. JDBC mide la consulta de pedido en ambas rutas. |
| `ttl_pregunta`, `previos_match`, `previos_mod` | Actualizaciones que el controlador observa durante el guardado de la pregunta. Los intentos pueden incluir trabajo que se revirtió. |
| `leer_sesion`, `terminal`, `contar`, `insertar`, `sesion`, `ttl_eventos`, `ttl_ejecuciones` | Operaciones dentro del cierre. Los tiempos acumulan intentos. Los conteos `*_match` y `*_mod` del cierre corresponden al último cuerpo de transacción. |
| `pool`, `commit_pregunta`, `commit`, `comandos`, `intentos`, `commits` | El observador del controlador síncrono mide obtención de conexiones y comandos de confirmación. La instrumentación de estos eventos se debe contrastar con Atlas. |
| `renovados`, `conciliacion` | Ejecuciones con la fecha final y resultado de la relectura tras un error. Los conteos finales no equivalen a escrituras físicas. |

## Comprobaciones locales

| Pruebas | Resultado | Alcance |
|---|---:|---|
| [Java](../src/test/java/cloud/bigfito/rag/ola10/BancoB12Test.java) | 12/12 | Barreras de las 36 vueltas con uno y cuatro trabajadores, cronómetros, cortes, sonda, TTL, duplicados, propietario y confirmación incierta simulada. |
| [LangGraph](poc/test_graph.py) | 2/2 | Ejecución concurrente, cancelación y aislamiento del contexto sin sockets. |
| [Lanzador e informes](poc/test_banco.py) | 4/4 | Control previo fallido, serie incompleta, columnas nuevas y reproducción histórica. |
| [Corpus](terraform/test_corpus.py) | 3/3 | Huellas, detección de modificaciones y rechazo antes de conectar. |

Desde la raíz, con herramientas y dependencias locales ya instaladas, se pueden repetir las pruebas sin bases de datos.

```powershell
.\mvnw.cmd -o -q -Dtest=BancoB12Test test
python.exe -B langgraph/poc/test_banco.py
langgraph\.venv\Scripts\python.exe -B langgraph/terraform/test_corpus.py
langgraph\.venv\Scripts\python.exe -B langgraph/terraform/prepare.py --corpus
wsl.exe -d Ubuntu -e bash -lc "env LANGSMITH_TRACING=false LANGCHAIN_TRACING_V2=false uv run --offline --no-project --with-requirements langgraph/poc/requirements.txt python -B langgraph/poc/test_graph.py"
wsl.exe -d Ubuntu -e bash -lc "env LANGSMITH_TRACING=false LANGCHAIN_TRACING_V2=false uv run --offline --no-project --with-requirements langgraph/poc/requirements.txt python -B langgraph/poc/medir_grafo.py"
```

## Punto de revisión

La medición local no valida el presupuesto de +500 ms de p95 ni resuelve los fallos de búsqueda de Atlas. En la [preparación de la segunda ejecución](10B-ETAPA-1.md) se sustituyó el identificador fijo de baja por un vínculo por despliegue y se retiró la ruta de contingencia de los tres servidores. La conciliación del lote interrumpido pertenece al ensayo anterior.

Después de la revisión, la secuencia propuesta es comprobar la identidad y el mecanismo de baja del nuevo destino, validar el corpus y los índices, ejecutar `sonda`, comparar `coste-aislado` y `coste` con un trabajador y repetir con `coste-aislado-4` y `coste-4` solo si el control es estable. Se deberá contrastar el registro del controlador con operaciones reales, simular una confirmación incierta en Atlas y revisar las métricas de E/S por minuto. La fase 10C sigue pendiente.
