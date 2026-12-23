# Corpus documental sintético — Wellmart ROC (`knowledge-base/`)

Este directorio contiene la especificación factual maestra, las fuentes editables en texto plano, los scripts deterministas de generación y verificación con **Apache PDFBox 3.0.4** y la matriz de coherencia numérica del corpus RAG de **Wellmart Care Stores**.

## Estructura

- `hechos-wellmart.md`: fuente única de verdad con todos los hechos comerciales y operativos numerados (`H-001` a `H-061`), la fecha única de referencia del corpus (`2026-12-10`) y el glosario de valores internos de `01-esquema.sql` al lenguaje del cliente.
- `fichas-producto.md`: fichas ampliadas de los 4 productos citados en `faq-producto.pdf` (`WM-CC-2401`, `WM-CC-2403`, `WM-FR-3101` y `WM-HG-4201`), alineadas con `02-datos-sinteticos.sql`.
- `fuentes/policies/*.txt`: 55 archivos fuente editables de políticas (52 activas del catálogo + 3 políticas de prueba: `pol-devo-011.txt` en `superseded`, `pol-prom-006.txt` en `expired` y `pol-envi-006.txt` en `under_review`).
- `fuentes/faqs/*.txt`: 5 archivos fuente editables de preguntas frecuentes (`faq-producto.txt`, `faq-proceso-de-compra.txt`, `faq-devoluciones.txt`, `faq-descuentos.txt` y `faq-programa-de-fidelidad.txt`).
- `tools/PdfBoxHelper.java`: herramienta Java que utiliza Apache PDFBox 3.0.4 para renderizar PDF de una sola columna con tipografía Unicode libre incrustada (**Liberation Sans**, **Noto Sans** o **DejaVu Sans**), sin ligaduras tipográficas, sin división silábica, sin rutas ni usuarios locales en metadatos, y para extraer el texto exacto con `PDFTextStripper`.
- `generar_pdfs.py`: script que compila `PdfBoxHelper.java` y regenera de forma determinista todos los PDF en `src/main/resources/policies/` y `src/main/resources/faqs/`.
- `verificar_corpus.py`: script que extrae el texto y los metadatos directamente de cada PDF generado con Apache PDFBox (sin leer `fuentes/`) y ejecuta todas las validaciones estructurales, referenciales y de contenido.
- `matriz-coherencia.md`: trazabilidad de cada hecho numérico hacia las secciones de política y FAQs donde aparece.
- `carga/`: scripts de extracción PDFBox, vectorización local con `voyage-4-nano`, carga transaccional en MongoDB (`cargar_base_conocimiento.py`) y verificación integral sobre la base `wellmart` (`verificar_mongodb.py`).
- `.gitignore`: excluye los directorios locales de herramientas y archivos intermedios con vectores (`.tools/`, `.carga/`).

## Requisitos

- **Java 25** (`java` y `javac` disponibles en `PATH`).
- **Python 3.13** (`python` disponible en `PATH`; solo utiliza la biblioteca estándar).
- Una tipografía TrueType Unicode de licencia libre instalada en el sistema (`LiberationSans-Regular.ttf`, `NotoSans-Regular.ttf` o `DejaVuSans.ttf`).
- En la primera ejecución, si `knowledge-base/.tools/pdfbox-app.jar` no existe, los scripts descargan automáticamente `pdfbox-app-3.0.4.jar` desde Maven Central dentro de `knowledge-base/.tools/`.

## Cómo regenerar los PDF

Desde la raíz del proyecto:

```powershell
python knowledge-base\generar_pdfs.py
```

El generador limpia cualquier PDF huérfano en `src/main/resources/policies/` y `src/main/resources/faqs/` (conservando `.gitkeep`) y produce salidas binarias deterministas a partir de `knowledge-base/fuentes/`.

## Cómo ejecutar la verificación del corpus

Desde la raíz del proyecto:

```powershell
python knowledge-base\verificar_corpus.py
```

Opciones adicionales útiles:

```powershell
# Imprimir en consola el texto íntegro devuelto por Apache PDFBox para uno o más PDF:
python knowledge-base\verificar_corpus.py --print-extracted src\main\resources\policies\pol-devo-001.pdf

# Evaluar el corpus contra una fecha de referencia distinta sin editar código:
python knowledge-base\verificar_corpus.py --reference-date 2026-12-10
```

El script termina con código de salida `0` únicamente cuando los **55 PDF de políticas** y los **5 PDF de FAQs** superan todos los controles de conteo, nombres de archivo, orden y presencia de etiquetas, tipos y niveles de autoridad, vigencias, conteo de palabras por sección (60 a 150), integridad de citas hacia políticas `active` y hacia `02-datos-sinteticos.sql`, tipografía libre incrustada, ausencia de ligaduras o división silábica, dominios bajo `wellmart.example`, ausencia de marcas reales prohibidas (con excepción de PayPal) y conteo exacto de estados documentales de prueba.

## Carga y verificación en MongoDB (`wellmart`)

> **Entorno operativo actual (`cluster-gcp-mx`).** El `docker-compose.yml` de la raíz (`wellmart-rag-atlas-langgraph`) administra únicamente `postgres` 18.7 y `fechas`; los servicios locales `mongod`, `mongot` y `embeddings` fueron retirados. En MongoDB Atlas (`cluster-gcp-mx.dehxap.mongodb.net`, base `wellmart`), la base de conocimiento almacena el corpus **bilingüe (`es`/`en`)** con **174 FAQs** (87 `es` + 87 `en`) y **454 secciones de políticas** (227 `es` + 227 `en`), indexadas con `autoEmbed` (`voyage-4`) en `faq_vector_index` y `policy_vector_index`, y con `faq_search_index` y `policy_search_index` para búsqueda de texto. Los PDF en `src/main/resources/{faqs,policies}/` contienen el corpus fuente en español y quedan excluidos del JAR en `pom.xml`.

En el antiguo modo local (que requería un Compose independiente con `mongod`, `mongot` y `embeddings`), los scripts de `knowledge-base/carga/` leen directamente los 60 PDF en español de `src/main/resources/{faqs,policies}/` con Apache PDFBox, calculan vectores de 1024 dimensiones (`double`, norma unitaria) mediante `voyage-4-nano`, aseguran los validadores e índices con `data-models/mongodb-model/01-colecciones-e-indices.js` y sincronizan de forma atómica y repetible las colecciones `faq` (87 documentos `es`) y `policy` (227 secciones `es`) en la base `wellmart` sin leer `.env`.

> **La sincronización local reemplaza datos.** `WELLMART_DB` elige la base y toma `wellmart` por omisión. [El cargador](carga/cargar_mongodb.js) sustituye documentos por
> identificador y elimina de `faq` y `policy` los que faltan en el corpus. La transacción
> cubre los documentos. La preparación de índices y validadores ocurre antes. Confirma el
> servidor y conserva una copia recuperable si hay cambios que deban sobrevivir.

Si operas un laboratorio local independiente con `mongod`, `mongot` y `embeddings` activos, comprueba primero que la terminal usa el destino y el proveedor locales antes de ejecutar:

```powershell
if ($env:CARGA_MONGODB_URI -or ($env:CARGA_EMBEDDINGS -and $env:CARGA_EMBEDDINGS -ne 'local')) {
    throw 'Revisa el destino y el proveedor de vectores antes de cargar.'
}
python knowledge-base\carga\cargar_base_conocimiento.py
```

Para comprobar el contenido sin volver a escribir las colecciones, usa `--skip-repeat`.
Se verifican los conteos, las normas vectoriales, los tipos BSON, las relaciones, la
fidelidad frente a los PDF, la vigencia, los índices y las tres modalidades de búsqueda.
Esta operación también calcula vectores para las consultas de prueba.

```powershell
python knowledge-base\carga\verificar_mongodb.py --skip-repeat
```

Para comprobar además la repetibilidad en un destino preparado para sobrescritura, omite
`--skip-repeat`. El [verificador](carga/verificar_mongodb.py) ejecutará de nuevo la carga
completa, incluidas las eliminaciones, y comparará los resultados.

### Preparar el corpus para Atlas sin subir datos

La especificación de [RF-64](../docs/rf-64-mongodb-atlas.md) y la [verificación posterior al corte](../migration/8H-VERIFICACION.md) documentan el traslado a Atlas. La base operativa `wellmart` en `cluster-gcp-mx.dehxap.mongodb.net` ya contiene el corpus bilingüe (`es`/`en`); evita repetir la carga sobre `wellmart`.
Para comprobar la extracción del corpus fuente en español en un proceso independiente, desde la raíz del repositorio:

```powershell
python -B -c "import os, runpy, sys; os.environ['CARGA_EMBEDDINGS']='atlas_autoembed'; sys.path.insert(0, 'knowledge-base/carga'); runpy.run_module('preparar_documentos', run_name='__main__')"
```

La preparación regenera los archivos intermedios de `knowledge-base/.carga/` sin vectores manuales. Espera 87 FAQ y 227 secciones (`es`). Este paso no crea índices ni ejecuta consultas. Los índices de `content` en Atlas (`faq_vector_index` y `policy_vector_index`) generan los embeddings con `voyage-4`.

En modo `atlas_autoembed`, la carga inicial solo admite `faq` y `policy` vacías en `wellmart`. La verificación de esa base exige `--skip-repeat`. Reserva la repetición y los cambios de prueba para `wellmart_prueba` con permisos limitados a esa base (o con la identidad administrativa `bigfito` sobre un destino desechable autorizado).

### Cargar otro servidor de MongoDB

Los perfiles de Spring y las variables de la aplicación no seleccionan el servidor de los scripts Python. Los pasos siguientes se limitan a un destino de laboratorio autorizado. Para Atlas, el ejemplo exige `atlas_autoembed` y una base desechable exclusiva, aunque sea el mismo clúster.

Para otro servidor, configura las variables en el entorno del proceso mediante un gestor
de secretos. Evita escribir la URI con credenciales en el historial de comandos.

| Variable | Para qué |
|---|---|
| `CARGA_MONGODB_URI` | URI del destino, obligatoria para Atlas. Usar una identidad autorizada para las colecciones e índices en la base prevista. El modo local sin URI usa el contenedor `mongod`. |
| `CARGA_EMBEDDINGS` | `local` por omisión, `atlas_autoembed` para los índices administrados de Atlas. El modo experimental `voyage` llama a un servicio externo y no se usa en RF-64. |
| `WELLMART_DB` | `wellmart` por omisión. Usar `wellmart_prueba` exclusivamente para pruebas desechables. |
| `CARGA_EMBEDDINGS_URL` | Solo si el servicio local no está en el puerto 8082: `http://127.0.0.1:<puerto>/v1/embeddings` |

```powershell
if (-not $env:CARGA_MONGODB_URI) { throw 'Falta la URI de destino.' }
if ($env:WELLMART_DB -ne 'wellmart_prueba') { throw 'Reserva wellmart_prueba para este ensayo.' }
if ($env:CARGA_MONGODB_URI -match 'mongodb\.net' -and $env:CARGA_EMBEDDINGS -ne 'atlas_autoembed') {
    throw 'Comprueba el modo de carga de Atlas.'
}
python knowledge-base\carga\cargar_base_conocimiento.py
if ($LASTEXITCODE -ne 0) { throw 'Falló la carga.' }
python knowledge-base\carga\verificar_mongodb.py --skip-repeat
```

Con `CARGA_MONGODB_URI`, `mongosh` se ejecuta en un contenedor desechable. El proveedor `local` requiere un servicio `embeddings` independiente para cargar y consultar. Con `atlas_autoembed` la consulta de conocimiento envía texto al índice de Atlas. La dimensión por sí sola no garantiza compatibilidad entre modelos. Consulta el [modelo documental](../data-models/mongodb-model/MODELO-DATOS-MONGODB.md) y las [comprobaciones posteriores al traslado](../migration/8H-VERIFICACION.md).
