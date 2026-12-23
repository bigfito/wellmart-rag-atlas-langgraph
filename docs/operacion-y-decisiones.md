# Operar Wellmart ROC con Atlas o en el laboratorio local

**Demo actual con LangGraph y Atlas.** Sigue la [guía de la demo](../langgraph/DEMO-LOCAL.md). MongoDB Atlas corre en el clúster `cluster-gcp-mx` (`cluster-gcp-mx.dehxap.mongodb.net`), base `wellmart`, cuenta de aplicación `wellmart_app`, cuenta administrativa `bigfito`, colección de operadores `usuario` e índices `faq_search_index`, `faq_vector_index`, `policy_search_index`, `policy_vector_index`, `session_text_index`, `session_autoembed_index` y `memory_autoembed_index`. El Compose de la raíz usa `wellmart-rag-atlas-langgraph` (solo `postgres` 18.7 en `127.0.0.1:55432`, base `wellmart_ola10`, y `fechas`) y monta `./data/postgres:/var/lib/postgresql`. El clon queda en `data/postgres/18/docker` y los [respaldos](../langgraph/DEMO-LOCAL.md#respaldo-y-recuperación) en `data/backups/` (`.dump` y `.json` fuera de Git). El supervisor opera sin intervenir en el proyecto hermano.

**Histórico de 10G · ensayo en Atlas concluido y M20 de esa ventana retirado.** La [ventana de 10G](../langgraph/10G-VENTANA.md) confirmó las dos rutas web y la segunda medición de RF-41 obtuvo la aprobación automática. El [cierre](../langgraph/evidencia/10g/cierre.json) confirmó cero clústeres y cero recursos de Terraform. El clon quedó detenido y los tres servicios del proyecto hermano se restauraron. La autorización del ensayo no cubre gastos futuros.

La [integración anterior de 10F](../langgraph/10F.md#cierre-y-siguiente-decisión) terminó con su clúster retirado y el clon detenido, con su volumen conservado en aquel cierre. Desde entonces se retiraron `wellmart-roc-ola10_pgdata` (ensayo de 10B) y `wellmart-roc-atlas_pgdata` (demo anterior al montaje de directorio). La [simulación inicial de 10G](../langgraph/10G.md) se puede reproducir con los [controles sin infraestructura](../README.md#preparar-langgraph-sin-infraestructura).

El [corte a Atlas](../migration/8H-VERIFICACION.md#resultado-del-corte) estableció Atlas como destino operativo. El laboratorio histórico v1.0.2 fue la referencia previa a la migración. Para preparar un equipo nuevo sigue el [README](../README.md). Para consultar parámetros, estados HTTP o eventos de un turno usa los [contratos MVC y SSE](contratos-aplicacion.md).

## Elegir el destino

Selecciona el entorno antes de iniciar procesos. Las bases MongoDB se llaman `wellmart` en todos los destinos. Comprueba el proyecto, el host y los perfiles efectivos sin imprimir la URI. La selección de perfil no sincroniza los datos.

| Ejecución | MongoDB | Dependencias locales |
|---|---|---|
| [Ensayo local de 10G](../src/test/java/cloud/bigfito/rag/evaluacion/EnsayoLocal10GTests.java) | Repositorios en memoria | Java, WSL2 y grafo de prueba. Proveedor, juez y SQL simulados |
| `atlas,ola10` con motor `langgraph` o `java` | Clúster Atlas `cluster-gcp-mx` (`cluster-gcp-mx.dehxap.mongodb.net`), base `wellmart`, siete colecciones (incluida `usuario`), `wellmart_app` (admin `bigfito`) y `autoEmbed` de Voyage 4 | Stack `wellmart-rag-atlas-langgraph`: `postgres` 18.7 (`127.0.0.1:55432`, base `wellmart_ola10`) y `fechas`. WSS privado solo con el grafo |
| Aplicación sin perfil explícito o con `atlas` | Atlas (`cluster-gcp-mx.dehxap.mongodb.net`, base `wellmart`) con los cuatro índices `autoEmbed` (`faq_vector_index`, `policy_vector_index`, `session_autoembed_index`, `memory_autoembed_index`) por TLS. La [plantilla](../.env.example) compone `MONGODB_ATLAS_URI` con el DNS, `wellmart_app` y la contraseña de Atlas. | `postgres` y `fechas` (`wellmart-rag-atlas-langgraph`) |
| Aplicación con `local` | Community mediante `MONGODB_URI`. | Laboratorio histórico independiente del Compose actual |
| [Pruebas y evaluaciones](../src/test/resources/config/application.properties) | Local por omisión. Revisar cualquier selección explícita de perfil. | Según el alcance de la prueba |

El [lanzador de Atlas](../scripts/iniciar-atlas.ps1) lee la configuración de la raíz y solicita la contraseña si se deja vacía en la plantilla. Reserva `atlas,seed` o `local,seed` para el alta autorizada de operadores en `usuario`. Consulta la [configuración tras el corte de RF-64](rf-64-mongodb-atlas.md#configuración-tras-el-corte). Un retorno histórico a Community requiere conciliar datos y queda fuera de la reversión del motor.

## Configuración de la ola 10

Las instrucciones de preparación y reversión que siguen documentan el ensayo con relevo exclusivo. Para la demo actual usa el [supervisor](../langgraph/DEMO-LOCAL.md#arranque). El relevo y la conservación del volumen de ensayo correspondían al entorno histórico.

Antes de abrir otra ventana, revisa el [presupuesto](../langgraph/10G.md#presupuesto-para-revisión), la duración autorizada y el procedimiento de retirada. El máximo de 48 horas desde la creación incluye la limpieza. Las cuatro horas de la calculadora son un supuesto. Si falta autorización o no se puede acreditar el aislamiento, detén el procedimiento aquí.

### Preparar el entorno autorizado

El procedimiento de RF-41 (ver el [lanzador de evaluación](../langgraph/evaluacion/ventana.py) y el [cierre de 10H](../langgraph/10H-CIERRE.md)) exige una copia limpia. Ejecuta el banco antes de las demostraciones. La sesión ordinaria tiene deshabilitada la operación de pago.

1. **Verificar el clon existente.** El [relevo de PostgreSQL](../langgraph/pg/relevo.py) exige uso excluyente. Registra qué servicios del proyecto hermano están activos, detenlos antes de iniciar el clon y comprueba volumen, identidad, firma, puerto y las seis vistas. Verifica pedido propio, denegación del mismo folio a otro cliente y precio por SKU y país. Conserva el volumen y el corte de los PDF. Evita volver a clonar o consultar el origen.
2. **Comprobar Atlas.** Usa un proyecto independiente, acceso restringido a la IP autorizada y roles separados de preparación (`bigfito`) y aplicación (`wellmart_app`). Compara con el inventario inicial registrado en [10F](../langgraph/10F.md). Se comprobaron 87 FAQ, 227 secciones y un control vencido adicional, cinco colecciones operativas vacías (incluyendo `usuario` con los operadores autorizados), siete índices de búsqueda (`faq_search_index`, `faq_vector_index`, `policy_search_index`, `policy_vector_index`, `session_text_index`, `session_autoembed_index`, `memory_autoembed_index`) y 19 ordinarios sin contar `_id`. Revisa las firmas, los validadores y la disponibilidad de los índices antes de admitir tráfico.
3. **Aislar los procesos.** Inyecta la configuración solo en los procesos correspondientes. Mantén las credenciales fuera de archivos, argumentos, trazas y artefactos. Evita heredar la configuración del M10 o activar `dev`. El [supervisor de 10F](../langgraph/integracion/ensayo.py) utilizó vectores locales en `127.0.0.1:18082` para títulos y memorias y un proveedor conversacional simulado. La recuperación documental usa `voyage-4` en Atlas. En la ventana de 10G se evaluó la calidad con el proveedor real autorizado.
4. **Arrancar un único propietario.** Con `langgraph`, inicia primero el servicio privado y comprueba su identidad. Con cualquiera de los dos motores, usa una sola JVM de aplicación, acceso web restringido al bucle local y el filtro de autenticación activo. Detén la aplicación antes de ceder el entorno al evaluador. Dos JVM podrían tratar como huérfanas las reservas de la otra.

| Parámetro | Valor que debe comprobarse |
|---|---|
| Perfiles de Spring | `atlas,ola10` explícitos. [ConfiguracionOrquestacion](../src/main/java/cloud/bigfito/rag/config/ConfiguracionOrquestacion.java) rechaza `local` y `seed` junto con `ola10` y rechaza `langgraph` fuera de este ensayo. |
| [Atlas](../src/main/resources/application-atlas.yml) | `WELLMART_ATLAS_HOST` apuntando a `cluster-gcp-mx.dehxap.mongodb.net` (clúster `cluster-gcp-mx`, forma `cluster-gcp-mx.<id>.mongodb.net`). `MONGODB_ATLAS_URI` debe usar el mismo host y `wellmart_app` por TLS (administración y pruebas E2E con `bigfito`). Base `wellmart`, colección `usuario`, modo `atlas-auto-embed` y `MONGODB_ATLAS_ALTA_URI` vacía. Véase [ValidacionAtlas](../src/main/java/cloud/bigfito/rag/config/ValidacionAtlas.java). |
| [Clon SQL](../src/main/resources/application-ola10.yml) | `jdbc:postgresql://127.0.0.1:55432/wellmart_ola10`, usuario `wellmart_copilot` de solo lectura y `OLA10_POSTGRES_COPILOT_PASSWORD` suministrada al proceso. |
| `wellmart.orquestacion.motor` | `WELLMART_ORQUESTACION_MOTOR` admite `java` por omisión o `langgraph`. La selección se mantiene durante todo el turno. Un corte del canal no cambia de motor. |
| [Canal privado](../langgraph/servicio/channel.py) | Java abre una conexión por turno a `wss://localhost:8765/v2/turnos` con subprotocolo `wellmart.turn.v2`. Python escucha en `127.0.0.1`. El bundle SSL `orquestacion` debe contener identidad de cliente y almacén de confianza. El certificado de cliente requiere uso `clientAuth` y SAN URI `urn:wellmart:orquestacion:java`. |

El [lanzador de pruebas](../langgraph/servicio/pipe.py) intercambia material efímero por un canal privado. Úsalo únicamente desde su supervisor, sin redirigir la salida a consola ni archivos. El [contrato v2](../langgraph/10A-CONTRATO.md) limita el intercambio a señales y referencias opacas. Java conserva preguntas, documentos, argumentos, resultados, identidad y permisos. Python decide las transiciones y descarta el estado al terminar.

### Seguir y recuperar un turno

El [controlador](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java) admite el formulario `POST /home` y el inicio progresivo `POST /home/ejecuciones`. Ambos pasan por la [admisión durable](../src/main/java/cloud/bigfito/rag/service/ejecucion/AdmisionDurable.java). El [esquema de Atlas](../data-models/mongodb-model/11-ejecuciones-atlas.json) impone una huella única por envío, un `turn_id` único y una sola reserva activa por conversación. `expires_at` sigue la caducidad de la sesión, de 30 días por defecto. El índice TTL limpia datos vencidos.

| Situación | Acción y resultado esperado |
|---|---|
| Reenvío o HTTP 409 | Conserva conversación, `envioId`, consulta y modalidad. Repetir el mismo envío recupera su ejecución. Si otro envío compite por la conversación, espera al desenlace y revisa el contexto antes de continuar. |
| Corte de SSE | Reanuda `GET /home/ejecuciones/{executionId}/eventos` con `Last-Event-ID`. Si el tramo ya caducó o se recortó (410), consulta `GET /home/ejecuciones/{executionId}` desde el mismo contexto. Un 202 indica que sigue en curso. Evita iniciar otro turno. |
| Cancelación | `POST /home/ejecuciones/{executionId}/cancelacion` compite con el cierre. Si ganó el guardado, comprueba el resultado tras el 409. Si ganó la cancelación, verifica un único terminal y el descarte de la respuesta tardía. |
| Fallo de WSS | Revisa la disponibilidad del puerto, el certificado de `localhost`, la autoridad, la identidad de cliente y el subprotocolo. Mantén TLS mutuo. Si se perdió el acuse final, relee el desenlace antes de decidir cómo proceder. |
| Límite o espera | El [protocolo](../langgraph/servicio/protocol.py) admite mensajes de hasta 16 KiB, 16 pasos, cuatro rondas de modelo y tres solicitudes de herramienta por turno. A los 85 s cesa el trabajo nuevo. Se reservan 5 s para cerrar dentro de los 90 s. Una llamada externa en curso puede tardar más. |

El [repositorio](../src/main/java/cloud/bigfito/rag/repository/ejecucion/MongoEjecucionRepository.java) comprueba titularidad, vigencia y versión. Confirma el estado terminal junto con su efecto en `session_event` antes del acuse. La cuenta de aplicación solo requiere `find`, `insert` y `update` en `agent_execution`. El [borrado por cliente](../data-models/mongodb-model/05-consultas-memoria.js) incluye las ejecuciones de sus conversaciones en la transacción y requiere una identidad de mantenimiento.

## Reversión del motor en ola 10

1. Suspende nuevas admisiones. Espera el cierre de los turnos en curso o solicita su cancelación. Comprueba los resultados y detén la JVM propietaria antes de iniciar otra. Un plazo vencido por sí solo no demuestra que el propietario haya desaparecido.
2. Conserva el mismo binario, `atlas,ola10`, el destino de Atlas, las siete colecciones con sus índices y el clon. Cambia únicamente `WELLMART_ORQUESTACION_MOTOR` a `java` en el proceso de reemplazo y reinicia. Quitar `ola10` también quitaría la admisión durable.
3. Recupera desde el mismo contexto la última ejecución confirmada y las interrumpidas. Al consultar una reserva huérfana, Java concilia `RUNNING` mediante `RECONCILING` y cierra con `FAILED` y motivo `INTERRUPTED` si sigue pendiente. No repitas la generación ni una herramienta. Si no había pregunta escrita, comprueba que no aparezcan mensajes nuevos.
4. Verifica un único desenlace por pregunta, cero reservas activas pendientes y un turno nuevo en el mismo historial con Java. Si el cotejo falla, mantén suspendidas las admisiones y conserva la evidencia saneada. Retira Python tras la comprobación. El caso I9 de [10F](../langgraph/10F.md#veredicto-de-integración) documenta este recorrido.

Al terminar la ventana, comprueba el inventario y retira operadores temporales y recursos de ensayo. Verifica la ausencia de clústeres y recursos administrados. Detén el clon antes de restaurar solo los servicios que estaban activos y comprueba su salud. Conserva su volumen y compara con el [cierre de 10F](../langgraph/10F.md#cierre-y-siguiente-decisión).

<a id="evidencia-pendiente-para-10g-y-10h"></a>

## Resultados de 10G y criterios de cierre de 10H

**Actualización posterior a 10H (criterio 10I).** Las mediciones siguientes corresponden al procedimiento original. El control actual exige para Q30 la comprobación previa del pedido ajeno y del argumento de la herramienta. Usar el [cotejo histórico](../langgraph/evaluacion/banco/README.md#cotejar-las-actas-existentes) para comprobar integridad sin otorgar una nueva aceptación.

| Evidencia de la ventana autorizada | Resultado |
|---|---|
| [Primera medición real](../langgraph/evidencia/10g/medicion-1.json) | 29/30 aciertos, 8/9 críticos y cero citas no vigentes. El fallo crítico impidió la aprobación automática. El guion interrumpió el primer recorrido web en la etapa 2. |
| [Segunda medición real](../langgraph/evidencia/10g/medicion-2.json) | Tras las correcciones, RF-41 superó el control automático con 30/30 aciertos, 9/9 críticos (Q22–Q30) y cero citas no vigentes. Dos observaciones leves dejaron 28/30 aciertos estrictos. |
| [Demostraciones y cotejo](../langgraph/evidencia/10g/demostraciones.json) | Se confirmaron las [dos rutas web](../langgraph/evaluacion/DEMOSTRACIONES.md) con cita, abstención, aprobación y recuperación de memoria, pedido propio, denegación y reenvío. El cotejo confirmó 36/36 cierres sin diferencias en 34 conversaciones. |

En la segunda medición, la recuperación a tres resultados igualó a [8H](../migration/8H-VERIFICACION.md#rf-41-después-del-corte) en texto (14/19), semántica (17/19) e híbrida (18/19). La mediana por pregunta subió a 18,765 s y el p95 a 25,448 s. El contador con auxiliares registró 68 solicitudes y un costo estimado de 3,683796 USD para ese banco. El total estimado de inferencia de ambas mediciones y ambos intentos web fue de 7,995676 USD. El contador con auxiliares ya incluye el subtotal por pregunta.

La segunda medición conserva `certificado=false` en el registro histórico. El [cotejo independiente](../langgraph/evidencia/10g/revision-independiente.json) confirmó 5/5 muestras por corrida. El [informe de cierre de 10H](../langgraph/10H-CIERRE.md) conserva el rechazo de la primera y la aceptación técnica de la segunda.

### Revisión independiente de RF-41

La alternativa B aprobada para v0.61 mantiene el banco, los jueces y los umbrales del control automático. Se exigen al menos 27/30 aciertos, los nueve críticos Q22–Q30 correctos y cero citas no vigentes.

1. **Verificar la ejecución.** Coteja los cuatro archivos según el [control del banco](../langgraph/evaluacion/banco/README.md). Usa las mismas cinco muestras distintas seleccionadas para esa ejecución, sin sustituirlas ni mezclar corridas. Conserva las huellas de la ejecución y del expediente.
2. **Revisar las muestras.** La revisión puede ser humana o automática. En la automática, usa un segundo modelo distinto del juez original y prepara un contexto independiente con la evidencia de cada muestra, sin mostrar el veredicto ni el motivo previos.
3. **Documentar y comparar.** Registra en el acta la modalidad, quién revisa y la identidad de los modelos que intervinieron, incluido el juez original. Para cada muestra, consigna la decisión, la evidencia que la respalda y la razón. Solo entonces compara los cinco dictámenes con los originales.
4. **Resolver diferencias.** La aceptación exige cinco confirmaciones. Cualquier discrepancia o insuficiencia bloquea la aceptación hasta que se documente la conciliación. Mantén privados los informes y el acta. Publica únicamente agregados revisados tras autorizar la entrega.

### Controles para futuras ejecuciones

El [control de gasto](../src/test/java/cloud/bigfito/rag/evaluacion/Presupuesto10G.java) parte de 0,50 USD y un máximo predeterminado de 100 llamadas por proceso. Bloquea nuevas peticiones si falta información de uso o se agota el saldo. Una respuesta larga puede superar la reserva. Controla aparte reintentos internos, demostraciones, procesos adicionales e infraestructura.

El [lanzador de evaluación](../langgraph/evaluacion/ventana.py) separa las comprobaciones locales de la corrida de pago y su revisión.

| Operación | Alcance |
|---|---|
| `previo` | Verifica el banco, los recursos compilados, el classpath y la huella de los pesos locales. Consulta el [comando sin infraestructura](../README.md#preparar-langgraph-sin-infraestructura). |
| `canal` | Tras `previo`, abre el grafo de prueba en WSL2 y comprueba con [PruebaCanal10G](../src/test/java/cloud/bigfito/rag/evaluacion/PruebaCanal10G.java) que Java acepta la identidad efímera y completa el pedido sintético por WSS. Requiere el puerto 8765 libre y las clases de prueba compiladas. No accede a bases ni al proveedor. |
| `rf41` | Requiere ventana y presupuesto aprobados. Comprueba `OLA10_RF41_USD` frente a la estimación del banco y al máximo de 9 USD del lanzador. Ejecuta primero la recuperación sin clave del proveedor, valida los resultados y vuelve a comprobar el destino antes de pasar al modo real. Crea un expediente privado por clúster bajo `target/10g/` y una plantilla de acta sin dictámenes. |
| `informe` | Tras completar el acta, comprueba el expediente y genera `comparacion-10g.md` en el directorio indicado. El informe acredita coherencia documental. La revisión independiente y las demostraciones se verifican por separado. |

Una nueva corrida requiere autorización específica de presupuesto y ventana. Aplica los mismos umbrales y el [procedimiento de revisión independiente](#revisión-independiente-de-rf-41) a las cinco muestras de esa corrida. Compara recuperación, latencia y consumo con 8H por alcance equivalente.

## Antes de una demostración

Las siguientes instrucciones corresponden al M10 de RF-64 y al laboratorio Community con su Compose histórico. Para la demo actual sigue la [guía de LangGraph](../langgraph/DEMO-LOCAL.md).

1. Identifica la copia con `git rev-parse --short HEAD`. Comprueba que `docker context show` apunta al motor previsto. Desde la raíz revisa `docker compose ps -a` y `docker compose config --services`. Evita publicar la configuración expandida porque puede contener credenciales.
2. Distingue una primera instalación de una reanudación. En la segunda conserva los datos, usuarios y secretos locales. El Compose actual usa el stack `wellmart-rag-atlas-langgraph` (solo `postgres` 18.7 y `fechas`), mientras que el laboratorio histórico definía su propio proyecto separado. Una rama o un worktree distinto no aísla puertos, bases ni volúmenes.
3. Comprueba el destino de las escrituras en la tabla siguiente. Reserva un entorno independiente y sin actividad concurrente para las pruebas de integración. Si no puedes confirmar el destino, detente antes de ejecutar el comando.
4. Para una instalación ya configurada, levanta los servicios según el README. Abre la aplicación con la dirección de escucha limitada al equipo local. Comprueba el acceso y los dos catálogos antes de conectar al agente. El saludo y las consultas al proveedor consumen cuota. Para una demostración sin llamadas nuevas utiliza los [resultados históricos](cierre-rf41.md).

## Qué puede cambiar cada operación

Los scripts de administración no seleccionan el destino mediante el perfil de Spring. El script PowerShell de RF-33 operaba sobre `mongod` del laboratorio histórico; en Atlas (`cluster-gcp-mx.dehxap.mongodb.net`, cuenta administrativa `bigfito`) las comprobaciones de aislamiento y borrado corresponden a [8H](../migration/8H-VERIFICACION.md#controles-de-servicio-y-aislamiento) y a los controles de la ola 10. Para la [carga](../knowledge-base/carga/mongosh_runner.py), verifica por separado `CARGA_MONGODB_URI`, `WELLMART_DB` y `CARGA_EMBEDDINGS`. En Atlas este último debe ser `atlas_autoembed`.

| Operación | Datos afectados y precaución | Comprobación |
|---|---|---|
| Pruebas de humo de MongoDB (RF-47) | Preserva los datos de `wellmart`. Las pruebas [03](../data-models/mongodb-model/03-prueba-indices.js), [06](../data-models/mongodb-model/06-prueba-memoria.js) y [09](../data-models/mongodb-model/09-prueba-operadores.js) crean y eliminan una base desechable exclusiva, también al comenzar. El resto de los datos queda fuera de ese permiso. | Confirmar el valor efectivo de `WELLMART_PRUEBA_DB` o el valor por omisión `wellmart_prueba`. Debe ser una base reservada sin datos que conservar y distinta de `wellmart`. Verificar el resultado de cada etapa y comparar los datos de negocio antes y después en la copia aislada. |
| [Corpus](../knowledge-base/README.md) | La carga reemplaza documentos y elimina los ausentes en `wellmart.faq` y `wellmart.policy`. La comprobación de repetibilidad vuelve a cargar por omisión. | Contrastar los PDF sin MongoDB con `python knowledge-base/verificar_corpus.py`. Para omitir la recarga usar `python knowledge-base/carga/verificar_mongodb.py --skip-repeat`. La prueba de repetibilidad queda sin ejecutar. |
| [Borrado RF-33](../scripts/eliminar-datos-cliente.ps1) | El recuento y la eliminación tienen efectos distintos. Mantener el modo de conteo hasta confirmar cliente, instancia y autorización. | Guardar solo recuentos saneados. Verificar que las conversaciones de otros clientes y los pedidos no cambien. |
| [Fechas](../data-models/postgresql-model/06-actualizar-fechas.sql) | El servicio `fechas` ajusta las fechas de pedidos. Un cambio concurrente altera una comparación de dos copias. | Comparar el mismo corte de `retail.control_fechas` y ejecutar las [50 reglas](../data-models/postgresql-model/05-verificar-datos.sql) con la cuenta de verificación. |

El aislamiento de las pruebas de humo (RF-47) es una condición operativa. El nombre configurable por sí solo no garantiza que la base esté vacía. Una interrupción puede dejar datos de prueba. Si el destino es dudoso, no repitas la ejecución para intentar limpiarlo.

## Diagnóstico y recuperación

| Síntoma | Qué revisar primero | Cómo confirmar la recuperación |
|---|---|---|
| No se puede iniciar sesión | En Atlas (`cluster-gcp-mx.dehxap.mongodb.net`), comprobar DNS, acceso de red, TLS y cuenta `wellmart_app`. En local, comprobar `mongod`. En ambos casos revisar el alta del operador en la colección `usuario` y el mensaje de bloqueo o caducidad. Evitar repetir el alta y los intentos de acceso sin diagnóstico. | El operador autorizado entra en Conversación y puede cerrar la sesión. |
| No aparece el saludo | Configuración del proveedor, disponibilidad y permiso de consumo. No compartir la clave ni el archivo local. | El catálogo funciona por separado. Con autorización, comprobar un único saludo al conectar y al recargar. |
| Falla la búsqueda semántica | En Atlas revisar los cuatro índices `autoEmbed` (`faq_vector_index`, `policy_vector_index`, `session_autoembed_index`, `memory_autoembed_index`), los de texto (`faq_search_index`, `policy_search_index`, `session_text_index`) y la [prueba de recuperación](../langgraph/DEMO-LOCAL.md#embeddings-automáticos-en-atlas). En Community revisar `embeddings`, `mongot` y los índices. Distinguir indisponibilidad de una lista vacía. | Probar la alternativa de texto y repetir la consulta semántica una vez recuperado el servicio. |
| Fallan clientes o pedidos | Estado de PostgreSQL y permisos sobre las seis vistas. La cuenta del copiloto es de lectura. | Repetir la consulta con un cliente sintético y confirmar que se mantiene el contexto. |
| Se interrumpen los eventos | Consultar la ejecución existente según [RF-63](rf-63-actividad-agente.md). Evitar enviar dos veces el turno. | Recuperar el resultado una vez y comprobar que no hay duplicados. |

El [registro](../src/main/resources/application.yml) se escribe en `target/logs/wellmart-rag.log`. Antes de una limpieza, conserva fuera del repositorio solo las evidencias necesarias, sin datos personales ni credenciales. Para comunicar un fallo usa la revisión, la hora, la etapa, la categoría de error y el resultado de la comprobación. No copies la pregunta del cliente ni el contenido del perfil de depuración.

Para detener la aplicación usa la consola o la configuración de ejecución que la inició. En una copia de uso exclusivo ejecuta `docker compose down` desde su raíz, sin borrar volúmenes. Confirma con `docker compose ps -a` y comprueba que se liberó el puerto de la aplicación. En el laboratorio histórico se conservaban los directorios de datos y el volumen de secretos. Para la demo actual sigue el [cierre del supervisor](../langgraph/DEMO-LOCAL.md#cierre-y-reinicio).

## Decisiones vigentes y alcance de los diagramas

El siguiente registro resume decisiones acreditadas en el repositorio. Las referencias originales conservan el detalle histórico.

| Decisión | Necesidad y alternativa | Consecuencia y fuente |
|---|---|---|
| D1. Pedidos en PostgreSQL | Evitar duplicar en MongoDB los pedidos y el catálogo relacional. | Consultas parametrizadas y rol limitado a vistas. El [modelo de pedidos](../data-models/postgresql-model/MODELO-DATOS-POSTGRESQL.md) explica las once tablas de negocio y la tabla auxiliar. |
| D2. Recuperación por perfil | Combinar texto y significado con índices por colección. El almacén de vectores genérico de una sola colección no cubre los cuatro campos. | Atlas usa `voyage-4` para conocimiento, títulos y memorias. El laboratorio histórico usaba `voyage-4-nano`. Las [consultas de conocimiento](../data-models/mongodb-model/MODELO-DATOS-MONGODB.md) y las de [memoria](../data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md) tienen filtros y usos distintos. Un cambio de modelo exige revisar índices y umbrales. |
| D3. Separación de datos | Separar las vistas de pantalla de los resultados que reciben las herramientas del modelo. | El texto libre del operador se conserva y puede enviarse al modelo. La regla de [RF-28](matriz-trazabilidad.md) no equivale a anonimización automática del texto. |
| D4. Migraciones independientes | Variar un motor por vez para atribuir los cambios observados. | [RF-64](rf-64-mongodb-atlas.md) mantiene la aplicación y PostgreSQL 18 en local tras la migración a Atlas. |
| D5. RF-68 opcional (14 dic 2026) | Concentrar el proyecto en los servicios de MongoDB. | [RF-68](matriz-trazabilidad.md#rf-68-migración-opcional-a-cloud-sql) queda aprobado como opcional, sin implementación prevista. Se retiraron los recursos de preparación de la ola 9. |
| Ola 10 · D2-C | Hacer visibles las decisiones entre rondas y conservar la autorización en Java. | El [grafo](../langgraph/servicio/graph.mmd) elige el siguiente nodo. [MotorTurno](../src/main/java/cloud/bigfito/rag/service/orquestacion/MotorTurno.java) controla los efectos en el hilo propietario. |
| Ola 10 · D3-C | Recuperar el resultado tras una interrupción sin duplicar escrituras. | [AdmisionDurable](../src/main/java/cloud/bigfito/rag/service/ejecucion/AdmisionDurable.java) y el cierre son compartidos por los dos motores. [I9](../langgraph/10F.md#veredicto-de-integración) verificó la vuelta a Java con una JVM a la vez. |

El [diagrama de arquitectura](wellmart-roc-architecture.html) representa un turno que consulta al modelo. El saludo, los turnos resueltos en local y el canal de actividad tienen recorridos diferentes. En los diagramas de datos, los campos y las relaciones dibujados son una selección. Para los validadores y restricciones completos consulta los scripts enlazados en cada modelo.

### Fuentes editables de los diagramas

| Diagrama | Fuente editable | Vista interactiva |
|---|---|---|
| Arquitectura | [wellmart-roc.architecture.json](diagramas/wellmart-roc.architecture.json) | [Flujo de un turno](wellmart-roc-architecture.html) |
| MongoDB | [modelo-documental.erd.json](diagramas/modelo-documental.erd.json) | [Políticas y preguntas frecuentes](../data-models/mongodb-model/modelo-documental.html) |
| MongoDB | [modelo-memoria.erd.json](diagramas/modelo-memoria.erd.json) | [Memoria y operadores](../data-models/mongodb-model/modelo-memoria.html) |
| PostgreSQL | [modelo-relacional.erd.json](diagramas/modelo-relacional.erd.json) | [Pedidos](../data-models/postgresql-model/modelo-relacional.html) |

Edita el JSON correspondiente y regenera la vista desde la raíz del repositorio. El campo `meta.output` identifica el HTML de destino. Git ignora el directorio de trabajo `.archify/` y los recibos de generación, que pueden contener rutas locales. Comprueba los archivos preparados con `git diff --cached --name-only` antes de publicar.

## Mantener las evidencias

Cuando cambie una ruta o una regla, actualiza los contratos, las pruebas y la [matriz](matriz-trazabilidad.md) en la misma entrega. Relaciona cualquier cambio de alcance aprobado con el documento base. Conserva el commit de cada corrida, sus exclusiones y su entorno. Si se modifica un diagrama, actualiza la fuente editable y comprueba que la vista HTML, la imagen del README y la copia del documento base correspondan a la misma revisión.
