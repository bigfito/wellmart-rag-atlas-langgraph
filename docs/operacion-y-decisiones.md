# Operar Wellmart ROC con Atlas o en el laboratorio local

El [corte a Atlas](../migration/8H-VERIFICACION.md#resultado-del-corte) estableció el M10 como destino operativo. El [laboratorio v1.0.2](estabilizacion-v1.0.2/README.md) es la referencia previa a la migración. Para preparar un equipo nuevo sigue el [README](../README.md). Para consultar parámetros, estados HTTP o eventos de un turno usa los [contratos MVC y SSE](contratos-aplicacion.md).

## Elegir el destino

Inicia la aplicación desde la raíz para que lea el `.env`. Comprueba el perfil efectivo y el destino antes de operar. Las dos bases se llaman `wellmart`. La selección de perfil no sincroniza los datos.

| Ejecución | MongoDB | Servicios de Compose |
|---|---|---|
| Aplicación sin perfil explícito o con `atlas` | M10 por TLS. La [plantilla](../.env.example) compone `MONGODB_ATLAS_URI` con el DNS, el usuario y la contraseña de Atlas. | `postgres`, `fechas` y `embeddings` |
| Aplicación con `local` | Community mediante `MONGODB_URI`. | Los tres anteriores más `mongod` y `mongot` |
| [Pruebas y evaluaciones](../src/test/resources/config/application.properties) | Local por omisión. Revisar cualquier selección explícita de perfil. | Según el alcance de la prueba |

El [lanzador](../scripts/iniciar-atlas.ps1) solicita la contraseña si se deja vacía en la plantilla. El inicio directo requiere que ya esté disponible. No combines ambos perfiles. Reserva `atlas,seed` o `local,seed` para el alta autorizada con la cuenta correspondiente. Consulta la [guía de configuración](../migration/8G-CONFIGURACION.md#perfiles-de-ejecución). Para volver a operar con Community después de escribir en Atlas, aplica el [procedimiento de reversión](../migration/MIGRATION-TO-ATLAS.md#5-estrategia-de-reversión-al-entorno-local-sin-pérdida-de-cambios).

## Antes de una demostración

1. Identifica la copia con `git rev-parse --short HEAD`. Comprueba que `docker context show` apunta al motor previsto. Desde la raíz revisa `docker compose ps -a` y `docker compose config --services`. Evita publicar la configuración expandida porque puede contener credenciales.
2. Distingue una primera instalación de una reanudación. En la segunda conserva los datos, usuarios y secretos locales. El [archivo de Compose](../docker-compose.yml) define el proyecto `mongodb-search`. Una rama o un worktree distinto no aísla sus puertos, bases ni volúmenes.
3. Comprueba el destino de las escrituras en la tabla siguiente. Reserva un entorno independiente y sin actividad concurrente para las pruebas de integración. Si no puedes confirmar el destino, detente antes de ejecutar el comando.
4. Para una instalación ya configurada, levanta los servicios según el README. Abre la aplicación con la dirección de escucha limitada al equipo local. Comprueba el acceso y los dos catálogos antes de conectar al agente. El saludo y las consultas al proveedor consumen cuota. Para una demostración sin llamadas nuevas utiliza los [resultados históricos](cierre-rf41.md).

## Qué puede cambiar cada operación

Los scripts de administración no seleccionan el destino mediante el perfil de Spring. RF-47 y el script PowerShell de RF-33 operan sobre `mongod` de Compose. En [8H](../migration/8H-VERIFICACION.md#controles-de-servicio-y-aislamiento) se verificó RF-33 en Atlas solo por recuento y se probó el borrado en una copia aislada. Para la [carga](../knowledge-base/carga/mongosh_runner.py), verifica por separado `CARGA_MONGODB_URI`, `WELLMART_DB` y `CARGA_EMBEDDINGS`. En Atlas este último debe ser `atlas_autoembed`.

| Operación | Datos afectados y precaución | Comprobación |
|---|---|---|
| [RF-47](../scripts/verificar-entorno.ps1) | Preserva los datos de la aplicación. Las pruebas [03](../data-models/mongodb-model/03-prueba-indices.js), [06](../data-models/mongodb-model/06-prueba-memoria.js) y [09](../data-models/mongodb-model/09-prueba-operadores.js) crean y eliminan una base desechable exclusiva, también al comenzar. El resto de los datos queda fuera de ese permiso. | Confirmar en el contenedor el valor efectivo de `WELLMART_PRUEBA_DB` o el valor por omisión `wellmart_prueba`. Debe ser una base reservada sin datos que conservar y distinta de la aplicación. Verificar el resultado de cada etapa y comparar los datos de negocio antes y después en la copia aislada. |
| [Corpus](../knowledge-base/README.md) | La carga reemplaza documentos y elimina los ausentes en `wellmart.faq` y `wellmart.policy`. La comprobación de repetibilidad vuelve a cargar por omisión. | Contrastar los PDF sin MongoDB con `python knowledge-base/verificar_corpus.py`. Para omitir la recarga usar `python knowledge-base/carga/verificar_mongodb.py --skip-repeat`. La prueba de repetibilidad queda sin ejecutar. |
| [Borrado RF-33](../scripts/eliminar-datos-cliente.ps1) | El recuento y la eliminación tienen efectos distintos. Mantener el modo de conteo hasta confirmar cliente, instancia y autorización. | Guardar solo recuentos saneados. Verificar que las conversaciones de otros clientes y los pedidos no cambien. |
| [Fechas](../data-models/postgresql-model/06-actualizar-fechas.sql) | El servicio `fechas` ajusta las fechas de pedidos. Un cambio concurrente altera una comparación de dos copias. | Comparar el mismo corte de `retail.control_fechas` y ejecutar las [50 reglas](../data-models/postgresql-model/05-verificar-datos.sql) con la cuenta de verificación. |

El aislamiento de RF-47 es una condición operativa. El nombre configurable por sí solo no garantiza que la base esté vacía. Una interrupción puede dejar datos de prueba. Si el destino es dudoso, no repitas la ejecución para intentar limpiarlo.

## Diagnóstico y recuperación

| Síntoma | Qué revisar primero | Cómo confirmar la recuperación |
|---|---|---|
| No se puede iniciar sesión | En Atlas, comprobar DNS, acceso de red, TLS y cuenta de aplicación. En local, comprobar `mongod`. En ambos casos revisar el alta del operador y el mensaje de bloqueo o caducidad. Evitar repetir el alta y los intentos de acceso sin diagnóstico. | El operador autorizado entra en Conversación y puede cerrar la sesión. |
| No aparece el saludo | Configuración del proveedor, disponibilidad y permiso de consumo. No compartir la clave ni el archivo local. | El catálogo funciona por separado. Con autorización, comprobar un único saludo al conectar y al recargar. |
| Falla la búsqueda semántica | Para FAQ y políticas en Atlas, revisar los índices y `autoEmbed`. Para el historial y las memorias, revisar también `embeddings`. En Community revisar `embeddings`, `mongot` y los índices. Distinguir indisponibilidad de una lista vacía. | Probar la alternativa de texto y repetir la consulta semántica una vez recuperado el servicio. |
| Fallan clientes o pedidos | Estado de PostgreSQL y permisos sobre las seis vistas. La cuenta del copiloto es de lectura. | Repetir la consulta con un cliente sintético y confirmar que se mantiene el contexto. |
| Se interrumpen los eventos | Consultar la ejecución existente según [RF-63](rf-63-actividad-agente.md). Evitar enviar dos veces el turno. | Recuperar el resultado una vez y comprobar que no hay duplicados. |

El [registro](../src/main/resources/application.yml) se escribe en `target/logs/wellmart-rag.log`. Antes de una limpieza, conserva fuera del repositorio solo las evidencias necesarias, sin datos personales ni credenciales. Para comunicar un fallo usa la revisión, la hora, la etapa, la categoría de error y el resultado de la comprobación. No copies la pregunta del cliente ni el contenido del perfil de depuración.

Para detener la aplicación usa la consola o la configuración de ejecución que la inició. En una copia de uso exclusivo ejecuta `docker compose down` desde su raíz, sin borrar volúmenes. Confirma con `docker compose ps -a` y comprueba que se liberó el puerto de la aplicación. Mantén los directorios de datos y el volumen de secretos para la siguiente sesión.

## Decisiones vigentes y alcance de los diagramas

El siguiente registro resume decisiones acreditadas en el repositorio. Las referencias originales conservan el detalle histórico.

| Decisión | Necesidad y alternativa | Consecuencia y fuente |
|---|---|---|
| D1. Pedidos en PostgreSQL | Evitar duplicar en MongoDB los pedidos y el catálogo relacional. | Consultas parametrizadas y rol limitado a vistas. El [modelo de pedidos](../data-models/postgresql-model/MODELO-DATOS-POSTGRESQL.md) explica las once tablas de negocio y la tabla auxiliar. |
| D2. Recuperación por perfil | Combinar texto y significado con índices por colección. El almacén de vectores genérico de una sola colección no cubre los cuatro campos. | Atlas usa `voyage-4` para conocimiento y el laboratorio usa `voyage-4-nano`. Ambos perfiles usan el segundo modelo en local para títulos y memorias. Las [consultas de conocimiento](../data-models/mongodb-model/MODELO-DATOS-MONGODB.md) y las de [memoria](../data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md) tienen filtros y usos distintos. Un cambio de modelo exige revisar índices y umbrales. |
| D3. Separación de datos | Separar las vistas de pantalla de los resultados que reciben las herramientas del modelo. | El texto libre del operador se conserva y puede enviarse al modelo. La regla de [RF-28](matriz-trazabilidad.md) no equivale a anonimización automática del texto. |
| D4. Migraciones independientes | Variar un motor por vez para atribuir los cambios observados. | [RF-64](rf-64-mongodb-atlas.md) mantiene la aplicación y PostgreSQL 18 en local tras la migración a Atlas. |
| D5. RF-68 opcional (14 dic 2026) | Concentrar el proyecto en los servicios de MongoDB. | [RF-68](matriz-trazabilidad.md#rf-68-migración-opcional-a-cloud-sql) queda aprobado como opcional, sin implementación prevista. Se retiraron los recursos de preparación de la ola 9. |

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