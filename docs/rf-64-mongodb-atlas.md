# RF-64 · Migrar los datos y las búsquedas de Wellmart ROC a MongoDB Atlas

**Ola 8 · Requerimiento funcional obligatorio · Aprobado el 14 de diciembre de 2026 · Cerrado**

Documento base (sección 7, histórico) · [Matriz de trazabilidad](matriz-trazabilidad.md) · [Verificación posterior (8H)](../migration/8H-VERIFICACION.md) · [Guía operativa](operacion-y-decisiones.md)

## Objetivo y punto de partida

Migrar las seis colecciones de MongoDB Community Server a Atlas y resolver allí las búsquedas de texto completo, semántica e híbrida. Mantener PostgreSQL 18 y la aplicación en local (stack Docker Compose `wellmart-rag-atlas-langgraph`, que levanta únicamente `postgres` y `fechas`). La ola 8 es independiente de RF-63.

La referencia técnica previa es la estabilización local v1.0.2 (evidencia histórica). El [cierre de RF-41 con Claude](cierre-rf41.md) y el ensayo histórico de RF-42 (7C/7D) se conservan como evidencia de la versión anterior. Conservar el corpus, las consultas y las métricas de esa versión para repetir la comparación.

## Destino confirmado

**Destino operativo actual en Atlas:** clúster `cluster-gcp-mx` (`cluster-gcp-mx.dehxap.mongodb.net`), base de datos `wellmart`, usuario administrador `bigfito`, usuario de aplicación `wellmart_app`, colección de operadores `usuario` (en minúsculas) y los siete índices `faq_search_index`, `faq_vector_index`, `policy_search_index`, `policy_vector_index`, `session_text_index`, `session_autoembed_index` y `memory_autoembed_index`. Las pruebas que borran o recrean datos utilizan únicamente `wellmart_prueba`.

**Histórico del corte inicial de la ola 8 (14 de diciembre de 2026).** El primer traslado se ejecutó sobre un clúster M10 de Google Cloud con *Storage Scaling* activo, *Cluster Tier Scaling* desactivado, `voyage-4` y un tope de **5 USD de consumo incremental en Atlas**. En las etapas 8C y 8D se validaron la carga de 314 documentos, la recuperación, los permisos, el aislamiento, la caducidad y el borrado con datos sintéticos; tras el ensayo se retiraron las cuentas temporales. Ese mismo día se aprobaron el cierre de 8E (evaluación) y 8F (reversión) y la preparación y sincronización de 8G. Al cerrar la ola se eliminaron el usuario temporal `wellmart_migracion` y su rol personalizado. El plan de solo lectura calculó 52 altas, el corte confirmó las 52 altas y la [verificación posterior de 8H](../migration/8H-VERIFICACION.md) (respaldada por [`verificacion_posterior.py`](../migration/verificacion_posterior.py)) aprobó los 30 casos de RF-41 y la lectura de índices en los tres modos sin ampliar permisos.

**Alcance del laboratorio (v0.57).** Se excluyen los respaldos de datos y la custodia de claves de respaldo. El corte compara en memoria las seis colecciones y mantiene el servicio local disponible para un posible regreso. Si hubo escrituras en Atlas, se deben conciliar los cambios antes de reactivar el servicio local.

## Configuración tras el corte

La aplicación selecciona [`atlas`](../src/main/resources/application-atlas.yml) por omisión. El laboratorio requiere [`local`](../src/main/resources/application-local.yml). Las [pruebas y evaluaciones](../src/test/resources/config/application.properties) usan el laboratorio por omisión. Consulta la [guía operativa](operacion-y-decisiones.md#elegir-el-destino) antes de cambiar de destino.

En Atlas se adoptó la **opción B**. En RF-06, la [carga](../knowledge-base/carga/cargar_base_conocimiento.py) entrega el contenido de `faq` y `policy` a Atlas, que genera los vectores del campo `content` con `voyage-4`. En RF-05, el [repositorio de búsqueda](../src/main/java/cloud/bigfito/rag/repository/busqueda/MongoConocimientoBusquedaRepository.java) envía el texto de la consulta para que Atlas lo vectorice con el mismo modelo. En el M10 de la ola 8, el componente local de RF-34 calculaba los vectores de títulos y memorias con `voyage-4-nano` en ambos perfiles. En el laboratorio también calcula los vectores de conocimiento. Cada índice usa el mismo modelo para sus documentos y para las consultas.

> [!NOTE]
> **Estado vigente en `cluster-gcp-mx` (desde el commit `7287043`, 15 de diciembre de 2026).** La opción B describe el estado inicial del M10 en la ola 8. En el clúster actual `cluster-gcp-mx` (`cluster-gcp-mx.dehxap.mongodb.net`), Atlas genera con `autoEmbed` y `voyage-4` los vectores de `faq.content`, `policy.content`, `session.metadata.title` y `customer_memory.content` (índices `faq_search_index`, `faq_vector_index`, `policy_search_index`, `policy_vector_index`, `session_text_index`, `session_autoembed_index` y `memory_autoembed_index`), y la aplicación consulta con `query.text` autenticada como `wellmart_app` (administración con `bigfito`). `title_embedding` y `memory_embedding` quedan como campos históricos opcionales en Atlas. El perfil `local` conserva los vectores de `voyage-4-nano`. Consulta el [modelo de memoria](../data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md) y la [guía de demo local](../langgraph/DEMO-LOCAL.md#embeddings-automáticos-en-atlas).

## Alcance del piloto

Usar datos ficticios y comparar los mismos recorridos en ambos entornos. Antes de contratar recursos o transferir datos, documentar la región, el nivel de servicio, los modelos compatibles, el tratamiento de los textos y el costo previsto. Acordar el presupuesto antes del piloto y la ventana de corte antes del traslado.

| Área | Qué se debe comprobar |
|---|---|
| Conocimiento | Probar `autoEmbed` sobre `content` en `faq` y `policy`. Atlas debe generar los embeddings del texto indexado y de la consulta, y actualizar la representación de un documento cuando cambie su contenido. |
| Historial y memoria | Evaluar por separado los títulos de `session` y el texto aprobado de `customer_memory` antes de habilitar la generación automática en esos campos. Mantener el aislamiento, la caducidad y el borrado. Preservar el orden y la integridad de `session_event` sin crear búsquedas sobre los mensajes del chat. Desde el commit `7287043` (15 dic 2026), `cluster-gcp-mx` usa `autoEmbed` en ambos campos (`session_autoembed_index` y `memory_autoembed_index`). |
| Operadores y datos | Conservar los permisos de `usuario`, los identificadores, las relaciones, los validadores y los índices necesarios. Excluir credenciales y datos personales de los campos que se vectorizan. |
| Aplicación | Mantener PostgreSQL para clientes y pedidos. Conservar la comprobación de las respuestas, las citas, el rastro y los avisos ante fallos. El entorno local sigue disponible para la demostración y la reversión. |

## Pruebas de búsqueda en el motor de Atlas

| Modalidad | Operación propuesta | Evidencia esperada |
|---|---|---|
| Texto completo | MongoDB Search con `$search` | Recuperar identificadores, códigos y palabras en español sin depender de los vectores. |
| Semántica | MongoDB Vector Search con `$vectorSearch` y `query.text` sobre el campo configurado con `autoEmbed` | Recuperar la fuente esperada ante una paráfrasis. Comprobar que la aplicación envía texto y prescinde del servicio local de embeddings para ese campo. |
| Híbrida | Combinar los dos resultados dentro de Atlas, con `$rankFusion` como primera opción de evaluación | Conservar coincidencias exactas y semánticas, evitar duplicados y comprobar las posiciones de cada origen. |

Comprobar que las consultas de recuperación solo devuelvan documentos vigentes y autorizados. Los catálogos conservan los documentos no vigentes en sus listados de consulta. En el piloto, cambiar un texto de prueba y verificar que se encuentra la versión nueva y que la anterior deja de aparecer una vez actualizado el índice.

Para los campos gestionados por Atlas, separar el flujo automático de la generación local de RF-34. Validar el modelo, el idioma, las dimensiones y la métrica de similitud. Si cambia el espacio vectorial, regenerar el índice correspondiente. Evitar mezclar vectores incompatibles o enviar a la vez `query.text` y `queryVector`. Quedan fuera imágenes, audio y video.

## Criterios de aceptación

1. **Comprobar los datos.** Comparar recuentos, identificadores y contenido de origen. Probar acceso, conversación, pedidos, memoria e historial con dos operadores y dos clientes. Verificar caducidad, eliminación y recuperación tras un fallo. Ensayar el regreso al entorno local conservando los cambios realizados en Atlas.
2. **Medir la calidad.** Repetir RF-41 en las mismas condiciones. Se exigen al menos 27 aciertos de 30 y cero fallos en los grupos de escalamiento, falta de información, documentos no vigentes y acciones no permitidas. Ninguna cita puede proceder de una fuente no vigente. Comparar también la presencia de la fuente correcta entre las tres primeras, su posición y las diferencias por modalidad.
3. **Comparar tiempos y costos.** Registrar latencia por consulta y tiempo de actualización del índice. Comparar almacenamiento, cómputo de búsqueda, generación de embeddings y transferencia para el mismo volumen de uso. Documentar el costo y el trabajo operativo de cada alternativa.
4. **Verificar el traslado.** Definir el corte de escrituras, sincronizar los cambios finales y repetir los controles en Atlas. Si falla un criterio, mantener o recuperar el servicio local y corregir el problema. La reversión histórica de 8F se ensayó en una copia aislada y el [corte de 8H](../migration/8H-VERIFICACION.md#resultado-del-corte) confirmó los seis recuentos mediante [`verificacion_posterior.py`](../migration/verificacion_posterior.py).

## Referencias para la evaluación

El material aportado, *MongoDB Atlas para búsqueda semántica y vectorial multimodal*, propone estas guías de MongoDB. Confirmar su vigencia y la compatibilidad de las funciones en la región elegida antes del piloto.

[Automated Embedding](https://www.mongodb.com/docs/vector-search/crud-embeddings/automated-embedding/) · [Búsqueda híbrida](https://www.mongodb.com/docs/vector-search/hybrid-search/vector-search-with-full-text-search/) · [Índices vectoriales](https://www.mongodb.com/docs/vector-search/indexes/vector-search-type/) · [Consultas vectoriales](https://www.mongodb.com/docs/vector-search/query/aggregation-stages/vector-search-stage/)
