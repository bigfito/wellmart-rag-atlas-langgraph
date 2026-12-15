<p align="center">
  <img src="docs/img/banner.svg" alt="Wellmart ROC — Retail Operations Copilot" width="100%">
</p>

<p align="center">
  <img alt="Java 25" src="https://img.shields.io/badge/Java-25-863E26?logo=openjdk&logoColor=white">
  <img alt="Spring Boot 4.2.0" src="https://img.shields.io/badge/Spring_Boot-4.2.0-4B7D5C?logo=springboot&logoColor=white">
  <img alt="Spring AI 2.1.0" src="https://img.shields.io/badge/Spring_AI-2.1.0-697E4E?logo=spring&logoColor=white">
  <img alt="MongoDB Atlas M10" src="https://img.shields.io/badge/MongoDB_Atlas-M10-39654A?logo=mongodb&logoColor=white">
  <img alt="MongoDB Community 9.0.8 en laboratorio" src="https://img.shields.io/badge/Community_local-9.0.8-39654A?logo=mongodb&logoColor=white">
  <img alt="PostgreSQL 18.7" src="https://img.shields.io/badge/PostgreSQL-18.7-294F72?logo=postgresql&logoColor=white">
  <img alt="Docker Compose" src="https://img.shields.io/badge/Docker-Compose-5B7FA4?logo=docker&logoColor=white">
  <img alt="Claude Opus 5.5" src="https://img.shields.io/badge/LLM-Claude_Opus_5.5-A74E2D">
  <img alt="Voyage AI" src="https://img.shields.io/badge/Embeddings-Voyage_AI-6B3322">
</p>

# 🌿 Wellmart ROC

**Wellmart ROC** (*Retail Operations Copilot*) es un copiloto de IA para los operadores de
atención a clientes de Wellmart. Busca **políticas y preguntas frecuentes** en MongoDB
por texto, por significado o con ambos métodos. Consulta **pedidos y productos** en
PostgreSQL. Recuerda la conversación en curso y lo que un operador aprobó guardar de
cada cliente. Cuando explica una política o una FAQ, cita la fuente vigente.

> [!NOTE]
> Wellmart Care Stores es una empresa ficticia. Este proyecto académico usa datos sintéticos. La aplicación y PostgreSQL se ejecutan en local. MongoDB Atlas es el destino operativo desde el [corte de la ola 8](migration/8H-VERIFICACION.md#resultado-del-corte). El acceso desde otros entornos (RF-40) es opcional y no está previsto implementarlo.
> Consulta los [resultados de pruebas](#-resultados-de-pruebas) y el
> [estado del proyecto](#-estado-del-proyecto).

> [!IMPORTANT]
> **Ola 10 · [Correcciones de 10I en revisión](langgraph/10I.md).**
> El cierre de 10H se conserva como registro histórico. El nuevo control de Q30 exige evidencia adicional del pedido ajeno y del argumento efectivo.
> En la [ventana de 10G](langgraph/10G-VENTANA.md), la primera corrida de RF-41 no aprobó por un fallo crítico.
> La segunda aprobó el control automático con 30/30 aciertos, incluidos los nueve críticos.
> Se confirmaron las dos rutas web y se retiró el M20. El [inventario final](langgraph/evidencia/10g/cierre.json)
> confirmó cero recursos del ensayo. La autorización no cubre gastos futuros.
> El segundo modelo coincidió con el juez en 5/5 muestras por corrida. La segunda cumplió RF-41 v0.61. Consulta el [informe de cierre de 10H](langgraph/10H-CIERRE.md).

## 📑 Contenido

1. [Arquitectura](#️-arquitectura)
2. [Stack tecnológico](#-stack-tecnológico)
3. [Estructura del repositorio](#️-estructura-del-repositorio)
4. [Puesta en marcha](#-puesta-en-marcha)
   - [Ola 10 sin infraestructura](#preparar-langgraph-sin-infraestructura)
   - [Operación y reversión del motor](docs/operacion-y-decisiones.md#reversión-del-motor-en-ola-10)
5. [Servicios y conexiones](#-servicios-y-conexiones)
6. [Datos de pedidos en PostgreSQL](#-datos-de-pedidos-en-postgresql)
7. [Modelo de datos en MongoDB](#-modelo-de-datos-en-mongodb)
8. [Corpus de políticas y FAQs](#-corpus-de-políticas-y-faqs)
9. [Imagen de marca](#-imagen-de-marca)
10. [Aplicación wellmart-rag](#-aplicación-wellmart-rag)
11. [Probar MongoDB Search](#-probar-mongodb-search)
12. [Resultados de pruebas](#-resultados-de-pruebas)
13. [Estado del proyecto](#-estado-del-proyecto)
14. [Notas y limitaciones](#️-notas-y-limitaciones)

## 🏗️ Arquitectura

El perfil predeterminado **`atlas`** conserva la configuración de RF-64 para seis colecciones en el M10. El perfil opcional **`local`** usa MongoDB Community y `mongot` en Docker. El ensayo **`atlas,ola10`** usó otro proyecto de Atlas, siete colecciones y un clon PostgreSQL exclusivo. Cada destino tiene su propia base `wellmart`. Cambiar de perfil requiere reiniciar y no sincroniza datos.

<p align="center">
  <img src="docs/img/arquitectura.png" alt="Diagrama de arquitectura de Wellmart ROC" width="100%">
</p>

El servidor ejecuta las consultas y controla qué resultados recibe el modelo. Consulta el
[diagrama interactivo](docs/wellmart-roc-architecture.html), su
[fuente editable](docs/diagramas/wellmart-roc.architecture.json) y el
[índice de diagramas](docs/operacion-y-decisiones.md#fuentes-editables-de-los-diagramas).

### 🧭 El flujo de un turno

En `atlas,ola10`, el formulario y la entrada con eventos SSE comparten la
[admisión Java](src/main/java/cloud/bigfito/rag/service/ejecucion/AdmisionDurable.java).
El [selector de motor](src/main/java/cloud/bigfito/rag/config/ConfiguracionOrquestacion.java)
conserva `java` por omisión. Con `langgraph`, el [grafo de Python](langgraph/servicio/graph.py)
elige cada paso según los resultados del anterior. Por ejemplo, tras `SEARCH` puede resolver
en local o pedir una ronda al modelo. Ante un pedido, pasa por `VALIDATE_TOOL` y, si Java
lo permite, `EXECUTE_ORDER` antes de solicitar otra ronda. Consulta las
[transiciones exportadas](langgraph/servicio/graph.mmd) y el [contrato v2](langgraph/10A-CONTRATO.md).

Java conserva la identidad, consulta Atlas, invoca Spring AI, valida cada herramienta,
ejecuta el SQL y comprueba las citas. El cierre de `agent_execution` y su efecto en el
historial se confirman en una sola transacción. Python descarta el estado al finalizar.
La tabla siguiente resume las operaciones de negocio. El orden detallado depende de la ruta.

El diagrama representa un turno con recuperación documental y llamada a Claude.
[CopilotoService](src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java)
también resuelve localmente la cortesía, las preguntas de capacidades, las aclaraciones y
los recuerdos sin mensajes previos en una conversación con memoria. En esos casos omite
la búsqueda en FAQ y políticas y la llamada al modelo. Una pregunta ajena al negocio
puede pasar por la búsqueda y recibir una redirección local al tema de atención.

La actividad por SSE, la cancelación y la recuperación del turno se describen en los
[contratos de la aplicación](docs/contratos-aplicacion.md). Las flechas del diagrama
representan los intercambios del flujo principal. La separación de datos personales de
RF-28 se aplica a las vistas y herramientas. La pregunta del operador se conserva en
la conversación y puede enviarse al modelo. Evita incluir información personal en ella.

| Paso | Qué hace | Quién decide | Qué lee o escribe |
|:-:|---|---|---|
| — | 🧑‍💼 Recibir la pregunta del operador | Código | El operador ya inició sesión. El cliente ya está identificado, o es una consulta general |
| 1 | 💬 Cargar la conversación | Código | Lee `session` y la vista activa de `session_event` |
| 2 | 🧠 Recuperar la memoria del cliente | Código | `$vectorSearch` en `customer_memory`, filtrado por el cliente. Solo si hay cliente |
| 3 | 🔎 Buscar conocimiento | Código | `$search`, `$vectorSearch` o `$rankFusion` en `faq` y `policy`, según la modalidad del turno. El chat usa búsqueda híbrida por defecto. Cuando procede, combina la consulta sola con otra contextualizada. En el primer turno o ante un código documental exacto basta una búsqueda |
| 4 | ✍️ Llamar al modelo | Código | Claude recibe la pregunta, la memoria y los pasajes. Responde, o pide datos de un pedido o de un producto |
| 5 | 🛒 Ejecutar la herramienta | Código | Solo si el modelo la pide. Es una consulta fija y parametrizada en PostgreSQL, sobre pedidos o productos, con el rol de solo lectura. Vuelve al paso 4 |
| 6 | ✅ Comprobar la respuesta | Código | Cada dato de política lleva una fuente vigente; sin respaldo, la respuesta es «no tengo información suficiente». Marca si el caso se escala |
| 7 | 📝 Guardar el turno | Código | Agrega a `session_event` la respuesta comprobada, con su rastro. La pregunta y las herramientas ya se guardaron durante el turno. Cada escritura es una transacción |
| — | 📎 Mostrar la respuesta | Código | Con sus fuentes citadas, el rastro y, si aplica, el aviso de escalamiento |

El modelo puede solicitar datos de un pedido o producto, redactar la respuesta y
proponer un escalamiento o un recuerdo. El servidor comprueba las referencias y aplica
las reglas de escalamiento. El operador decide si guarda la propuesta.

Lo que **nunca decide el modelo**: cuántas veces se busca y con qué texto, qué herramientas
existen, el SQL que se ejecuta, los
filtros de vigencia y de cliente, cuántas veces puede llamar herramientas en un turno y qué
se guarda en la memoria de largo plazo. Guardar un dato del cliente exige que el operador
lo apruebe.

Tres barreras impiden una acción no permitida: las herramientas son solo de lectura, el
usuario de PostgreSQL solo puede leer vistas y el usuario de MongoDB no puede escribir en
la base de conocimiento.

### 🐘 Por qué los pedidos siguen en PostgreSQL

1. **Es su sistema de origen.** Los escriben el punto de venta y el comercio electrónico. El
   copiloto solo los lee: no hay una segunda copia que mantener al día.
2. **Separación de datos de contacto.** Las herramientas de pedidos omiten nombre, correo,
   teléfono y dirección. El texto libre de la consulta se guarda en la conversación y puede
   enviarse al modelo. Evita introducir esos datos en el chat.
3. **MongoDB guarda lo que es propio del copiloto:** el conocimiento que se busca por
   significado y la memoria. Ahí están las cinco capacidades que pide la demo.

Es un supuesto del diseño. Llevar los pedidos a MongoDB como capa de datos operativa es
posible y no cambia el flujo: cambia la herramienta del paso 5.

## 🧰 Stack tecnológico

| | Componente | Versión | Para qué se usa |
|:-:|---|---|---|
| ☕ | Java | 25 | Lenguaje de la aplicación |
| 🍃 | Spring Boot | 4.2.0 | Backend web, con Tomcat 11.0.27 embebido |
| 🤖 | Spring AI | 2.1.0 | Ciclo automático en Java o una ronda por petición del grafo |
| 🔀 | [LangGraph](langgraph/servicio/requirements.txt) | 1.3.3 | Servicio Python de la ola 10 en Ubuntu WSL2, con `websockets` 17.4 y `cryptography` 51.0.1 |
| 🖼️ | Thymeleaf | 3.1.7 | Pantallas del operador |
| 📦 | Apache Maven | 3.10.3 | Compilación, fijado con Maven Wrapper |
| 🥬 | MongoDB Atlas | M10 en 8H, M20 temporal en 10F y 10G | Bases independientes con Search y Vector Search |
| 🥬 | MongoDB Community Server | 9.0.8 | Laboratorio local |
| 🔎 | MongoDB Search (mongot) | 1.79.1 | `$search` y `$vectorSearch` en el laboratorio local |
| 🐘 | PostgreSQL | 18.7 | Pedidos de tienda y de e-commerce |
| ✨ | Claude Opus 5.5 | `claude-opus-5-5` | Modelo de lenguaje |
| 🧭 | Voyage AI | `voyage-4` y `voyage-4-nano` | El primero para `autoEmbed` en Atlas, el segundo para los vectores locales |
| 🦙 | llama.cpp | `server-b13151` | Ejecuta `voyage-4-nano` en Docker, sin llave de API |
| 🐳 | Docker Compose | — | Entorno local |

## 🗂️ Estructura del repositorio

```text
.
├── 🐳 docker-compose.yml      MongoDB, mongot, Compass Web, PostgreSQL, fechas y embeddings
├── 🔑 .env.example            plantilla de variables; cópiala a .env
├── 📦 pom.xml · mvnw          proyecto Maven con wrapper
├── ⚙️ config/                 mongod.conf y mongot.conf
├── 📜 scripts/                arranque de Atlas, inicio de mongod, verificación y borrado local
├── 📘 docs/                   requerimientos, reglas y arquitectura
├── 🗄️ data-models/            modelos de datos de PostgreSQL y de MongoDB
├── 📚 knowledge-base/         hechos, textos fuente y generador del corpus
├── 🧪 frontend-mockups/       maquetas y estados de diseño
├── ☁️ migration/              plan, herramientas, pruebas y resultados de la migración a Atlas
├── 🔀 langgraph/              servicio, aceptación, integración y evaluación de la ola 10
├── 🎨 branding/               guía de imagen corporativa
├── ☕ src/                    aplicación wellmart-rag
└── 💾 data/                   datos locales: mongo/, mongot/, postgres/ y embeddings/ (no se versionan)
```

| Carpeta | Contenido principal |
|---|---|
| 📘 [`docs/`](docs/) | [Documento base](docs/wellmart-mongodb-rag-v1.docx) con los requerimientos RF-01 a RF-68, [reglas de las FAQs](docs/reglas-faqs.md), [reglas de las políticas](docs/reglas-politicas.md) y el diagrama de arquitectura. Además, el [guion de la demostración](docs/guion-demo.md) y la [matriz de trazabilidad](docs/matriz-trazabilidad.md) |
| 🐘 [`data-models/postgresql-model/`](data-models/postgresql-model/) | Esquema `retail`, datos sintéticos, rol de solo lectura, consultas del copiloto, verificación y actualización automática de fechas; todo explicado en [MODELO-DATOS-POSTGRESQL.md](data-models/postgresql-model/MODELO-DATOS-POSTGRESQL.md) |
| 🥬 [`data-models/mongodb-model/`](data-models/mongodb-model/) | Colecciones, validadores, índices, consultas y pruebas de la [base de conocimiento](data-models/mongodb-model/MODELO-DATOS-MONGODB.md), de la [memoria](data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md) y de los [operadores](data-models/mongodb-model/MODELO-OPERADORES-MONGODB.md) |
| 📚 [`knowledge-base/`](knowledge-base/) | [Hoja de hechos](knowledge-base/hechos-wellmart.md), fichas de producto, textos fuente y los scripts que generan y verifican los PDF |
| 🎨 [`branding/`](branding/) | [BRANDING.md](branding/BRANDING.md): colores, tipografía, componentes y variables CSS |
| ☕ [`src/main/resources/`](src/main/resources/) | Configuración común, perfiles `atlas` y `local`, complemento `ola10`, 55 PDF en `policies/` y 5 PDF en `faqs/` |
| ☕ [`src/main/java/`](src/main/java/cloud/bigfito/rag/) | Paquete `cloud.bigfito.rag`, organizado por capas: `config`, `controller`, `service`, `repository` y `model` |

Consulta la [guía de operación y decisiones](docs/operacion-y-decisiones.md) para
identificar el entorno, diagnosticar un fallo y detener el laboratorio. La
[auditoría documental de v1.1.0](docs/auditoria-documental/v1.1.0/DOCUMENTATION_AUDIT_REPORT.md)
distingue las pruebas repetidas de los resultados históricos.

## 🚀 Puesta en marcha

### Preparar LangGraph sin infraestructura

La [guía de 10H](langgraph/10H.md) reúne el [visor del grafo](docs/wellmart-roc-architecture.html), la [arquitectura](docs/arquitectura-ola10.md), los controles locales y la secuencia de evaluación. Para las mediciones reales y las demostraciones, consulta el [informe de la ventana de 10G](langgraph/10G-VENTANA.md).

Desde la raíz en PowerShell, usa Python 3.13 para validar el banco y calcular el
presupuesto con los supuestos de [10G](langgraph/10G.md). Estos dos controles solo leen
archivos del proyecto. No necesitan `.env`, credenciales, contenedores ni modelos.

```powershell
python.exe -B -m langgraph.evaluacion.banco ensayo
python.exe -B langgraph/evaluacion/presupuesto.py --horas 4 --tarifa-m20 0.20 --tokens-voyage 1000000
```

En el ensayo sin infraestructura, comprueba `certificado=false`, `mediciones10G=null`, `revisiones10G=0` y, en el segundo
informe, `autorizaGasto=false`. El banco contiene 30 casos, nueve críticos y 19
documentales. La estimación previa fue de 73 solicitudes para RF-41 y ocho para las demostraciones.
Los [resultados de la ventana real](#ola-10--15-de-diciembre-de-2026) se registran por separado.

Para probar el grafo necesitas Ubuntu en WSL2, `uv`, Python y los paquetes de
[requirements.txt](langgraph/servicio/requirements.txt) disponibles en la caché de Ubuntu.
Comprueba la distribución con `wsl.exe -l -v`. El comando siguiente usa la caché sin
descargas y ejecuta las pruebas del servicio con un entorno limpio.

```powershell
wsl.exe -d Ubuntu -e bash -lc 'cd langgraph/servicio && env -i HOME=$HOME PATH=$HOME/.local/bin:/usr/local/bin:/usr/bin:/bin uv run --offline --no-project --with-requirements requirements.txt python -B -m unittest discover'
```

Para el ensayo entre Java y Python, prepara además el JDK 25, el wrapper y sus
dependencias locales. Deja libre `127.0.0.1:8765` y ejecuta las suites por separado.
La [selección Java de 10G](langgraph/10G.md#reproducción-sin-infraestructura) habilita
`-Dola10.canal=true`. [EnsayoLocal10GTests](src/test/java/cloud/bigfito/rag/evaluacion/EnsayoLocal10GTests.java)
usa identidades efímeras y dobles en memoria. El modo histórico `simulado` del perfil
Maven `evaluacion` puede acceder a bases. Si falta una dependencia local, detén el
ensayo antes de iniciar servicios o descargar paquetes.

Si ya dispones de la [compilación de pruebas de 10F](langgraph/10F.md#reproducción),
`target/ola10-classpath.txt` y la copia local de Voyage 4 Nano Q8_0, puedes comprobarlos
sin iniciar Java ni cargar un modelo para inferencia.

```powershell
python.exe -B -m langgraph.evaluacion.ventana previo
```

El [control previo](langgraph/evaluacion/ventana.py) compara los recursos compilados
con los originales, revisa las dependencias y comprueba la huella de los pesos
`data/embeddings/voyage-4-nano-Q8_0.gguf`. La salida esperada indica
`preparacion_local` y `autorizaGasto=false`.

**Fin de la preparación local.** La [guía de operación](docs/operacion-y-decisiones.md#configuración-de-la-ola-10)
detalla el aislamiento, el arranque y la recuperación para una futura ventana autorizada.

### Instalaciones anteriores de Atlas y Community

Si el M10 ya contiene los datos de Wellmart, ve a [Arranque con Atlas](#mongodb-atlas--entorno-operativo).
Si necesitas preparar PostgreSQL en un equipo nuevo, configura primero `.env`, levanta
`postgres` y sigue la [instalación de pedidos](#-datos-de-pedidos-en-postgresql) en una base vacía.

Los pasos siguientes preparan una **instalación nueva del laboratorio local** en Windows desde la raíz del
repositorio. Necesitas Docker Desktop con Compose, Java 25 (JDK), Python 3.13 para cargar el
corpus y PowerShell. El wrapper descarga Maven. Usa Node.js para las pruebas de JavaScript.
El primer uso requiere conexión para las descargas.

> [!WARNING]
> Si ya tienes datos, conserva tu `.env` y tus carpetas de datos. Para reanudar una
> instalación preparada ve a [Cómo arrancar la aplicación](#️-cómo-arrancar-la-aplicación).
> Compose fija el proyecto `mongodb-search`. Antes de cargar o verificar, comprueba el
> proyecto, los puertos y las carpetas montadas. La carga sincroniza el corpus y elimina
> las FAQ y políticas ausentes del origen. Las pruebas de humo eliminan y vuelven a
> crear `wellmart_prueba`. Reserva esa base para pruebas desechables y evita ejecuciones
> simultáneas.

1. **Prepara las variables.** Si aún no existe `.env`, copia la plantilla.

   ```powershell
   if (-not (Test-Path -LiteralPath .env)) { Copy-Item .env.example .env }
   ```

   Reemplaza los valores de ejemplo en privado. Configura credenciales separadas para
   administración, aplicación (`MONGODB_URI` y `POSTGRES_COPILOT_PASSWORD`) y alta de
   operadores (`MONGODB_ALTA_URI`). RF-47 comprueba también `ANTHROPIC_API_KEY`. No publiques
   el archivo. Los turnos con el modelo externo pueden generar cargos.

2. **Levanta los servicios.** Incluye Compass Web para la demostración.

   ```powershell
   docker compose up -d --wait
   ```

3. **Prepara PostgreSQL.** Sigue [Datos de pedidos](#-datos-de-pedidos-en-postgresql)
   para crear el esquema, cargar ambos conjuntos de datos y configurar el rol de lectura.
   Si `fechas` arrancó con la base vacía, reinícialo después de la carga para actualizar
   las fechas sin esperar al siguiente ciclo horario.

   ```powershell
   docker compose restart fechas
   docker compose up -d --wait fechas
   ```

4. **Prepara MongoDB.** Sigue [Crear las colecciones](#️-crear-las-colecciones-y-probarlas)
   hasta el final. Incluye los índices, las pruebas desechables, los usuarios y la carga
   de los PDF con sus vectores. Comprueba que los índices estén listos.
5. **Prepara el acceso.** Ejecuta el alta de operadores con los perfiles `local,seed` según
   [Acceso](#-acceso). Después ejecuta [Comprobar el entorno](#-comprobar-el-entorno)
   y corrige cualquier fallo antes de continuar.
6. **Verifica y arranca.** Ejecuta cada comando solo si el anterior terminó correctamente.
   Abre http://127.0.0.1:8081/login con un operador creado en el paso anterior.

   ```powershell
   .\mvnw.cmd verify
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local" "-Dspring-boot.run.arguments=--server.address=127.0.0.1"
   ```

> [!TIP]
> El primer arranque tarda cerca de minuto y medio, porque los datos viven en carpetas de
> Windows y no en volúmenes de Docker.

El primer arranque inicia el replica set `rs0` y crea el usuario root y `mongotUser` (rol
`searchCoordinator`). Si defines `MONGO_ADMIN_USERNAME` y `MONGO_ADMIN_PASSWORD`, también
crea ese administrador con `root` y `searchCoordinator`. Solo lo crea si no existe: cambiar
su contraseña en `.env` no la actualiza en la base. Lo hace el healthcheck de `mongod` con
[scripts/mongod-init.js](scripts/mongod-init.js), una vez por contenedor; después el
healthcheck solo comprueba que el nodo siga siendo primario.

> [!IMPORTANT]
> Para cambiar la contraseña del usuario root, cámbiala primero en la base
> (`db.changeUserPassword`) y después en `.env`. Si solo cambia en `.env`, `mongod` queda
> como no saludable y su healthcheck lo explica.
>
> Para cambiar `MONGOT_PASSWORD`, cámbiala en `.env`, ejecuta `docker compose up -d` y después
> `docker compose restart mongot`. Sin el reinicio, `mongot` sigue usando la anterior y la
> búsqueda deja de actualizarse.

### ✅ Comprobar el entorno

RF-47 verifica los servicios locales de Compose. No comprueba el clúster de Atlas. Antes de ejecutarlo, confirma que las pruebas 03, 06 y 09 pueden borrar la base
desechable `wellmart_prueba` al inicio y al final. Si has configurado `WELLMART_PRUEBA_DB`
en el contenedor, comprueba que identifique exclusivamente una base desechable. Detente
ante cualquier duda. Ejecuta el verificador desde la raíz y sin otra prueba de integración
en curso.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verificar-entorno.ps1
```

El script lee `.env` sin imprimir secretos y revisa, en este orden: variables obligatorias,
los cinco servicios sanos, colecciones y conteos (87 FAQs y 227 secciones), validadores,
índices normales y de búsqueda `READY`, usuarios y roles, pruebas de humo 03/06/09 en
`wellmart_prueba`, esquema y vistas de PostgreSQL, privilegios de `wellmart_copilot`, las 50
reglas, fechas al día y embeddings con 2048 dimensiones. Las pruebas de humo y las reglas usan
copias temporales de los archivos actuales del repositorio, eliminadas al terminar incluso si
una etapa falla. El script termina con código 0 solo si todo pasa; si algo falla, indica etapa
y corrección y termina con código distinto de cero.

Puedes simular fallos sin apagar servicios. Las etapas previas al fallo simulado se
ejecutan normalmente, incluidas las pruebas de humo si el proceso llega a ellas.

```powershell
.\scripts\verificar-entorno.ps1 -VariableVacia MONGOT_PASSWORD
.\scripts\verificar-entorno.ps1 -VariableVacia ANTHROPIC_API_KEY
.\scripts\verificar-entorno.ps1 -ServicioInexistente servicio_que_no_existe
.\scripts\verificar-entorno.ps1 -IndiceExtra indice_que_no_existe
.\scripts\verificar-entorno.ps1 -PuertoVectores 1
```

Las pruebas complementarias de seguridad y coherencia son `SeguridadRf09IT`,
`CatalogoRf35IT` y `ReglasPedidosRf45IT`. Revisa los requisitos y los efectos de cada perfil en
[Cómo ejecutar las suites de pruebas](#-cómo-ejecutar-las-suites-de-pruebas).

### 🗑️ Eliminar los datos de un cliente

El script de RF-33 opera sobre el contenedor **`mongod` de Community** con permisos de
administración. La selección del perfil de Spring no redirige esta operación a Atlas.
En [8H](migration/8H-VERIFICACION.md#controles-de-servicio-y-aislamiento) se verificó el conteo en Atlas y se probó el borrado en una copia desechable.

Desde la raíz del laboratorio, comprueba los cuatro recuentos de RF-33. El resumen
muestra memorias, conversaciones, eventos y ejecuciones asociadas. El
[script de MongoDB](data-models/mongodb-model/10-eliminar-datos-cliente.js) usa las
sesiones del cliente para localizar sus ejecuciones. `-Confirmar` con el mismo identificador
activa el borrado sin preguntas interactivas. Exige autorización y comprueba el destino
y los recuentos antes de confirmar.
Se rechazan valores vacíos, cero, negativos, decimales o texto antes de conectar.

```powershell
.\scripts\eliminar-datos-cliente.ps1 -ClienteId 930001
```

El borrado es transaccional y comprueba que no queden documentos ni memorias recuperables. No toca
PostgreSQL y la salida solo muestra el cliente y las cantidades. El código de salida es 0 al terminar
bien, incluso si no había nada que borrar, y 1 si falla.

### 🧪 Evaluación

El conjunto de RF-41 se define en [`preguntas.json`](src/test/resources/evaluacion/preguntas.json).
Los [resultados de pruebas](#-resultados-de-pruebas) separan la recuperación de fuentes,
la simulación y la evaluación con Claude.

`fuentesEsperadas` contiene grupos: basta citar una fuente de cada grupo, y cuando hay datos o reglas
de distinto tipo se exige una fuente de cada grupo correspondiente. Una integración comprueba que
cada grupo documental tenga al menos una fuente enviada al modelo. Recall@3 es la proporción de
preguntas donde cada grupo tiene alguna fuente entre las tres primeras. MRR es el promedio, por
pregunta y grupo, de `1 / mejor_posición_del_grupo`; un grupo ausente pone la pregunta a cero.
Las preguntas sin fuente documental quedan fuera de esos promedios y se marcan «No aplica».

La [lista de preguntas](docs/preguntas-de-prueba.md) se genera a partir del JSON. Una prueba falla si ambos dejan de coincidir.
Para regenerarlo después de cambiar el JSON:

```powershell
.\mvnw.cmd test-compile exec:java "-Dexec.mainClass=cloud.bigfito.rag.evaluacion.DocumentoPreguntas" "-Dexec.classpathScope=test"
```

El perfil Maven `evaluacion` ofrece cuatro modos. Los comandos de laboratorio de esta
sección corresponden a la ruta histórica. Para la preparación sin bases usa los
[controles de 10G](#preparar-langgraph-sin-infraestructura).

- `recuperacion` mide Recall@3 y MRR sin llamar a Claude. Es el modo predeterminado.
- `simulado` recorre el flujo del copiloto, las herramientas y el juez con respuestas simuladas.
- `real` requiere identificar los casos o confirmar la corrida completa. Antes de empezar,
  muestra las solicitudes previstas y el costo estimado.
- `rejuzgar` pide al juez que evalúe de nuevo las respuestas guardadas de la última corrida real.

Para repetir la evaluación local sin llamadas a Claude, usa una copia de laboratorio aislada.
Comprueba que no haya un perfil de Atlas ni una URI remota en el entorno del proceso.
Los casos de memoria pueden escribir datos de prueba. Ejecuta los dos modos por separado.

```powershell
.\mvnw.cmd -Pevaluacion verify
.\mvnw.cmd -Pevaluacion "-Devaluacion.modo=simulado" verify
```

> [!WARNING]
> Los modos `real` y `rejuzgar` generan cargos. El [control por proceso](src/test/java/cloud/bigfito/rag/evaluacion/Presupuesto10G.java)
> y el [perfil Maven](pom.xml) conservan un límite predeterminado de 0,50 USD.
> La estimación previa de 10G para el banco completo fue de 6,724 USD. El límite predeterminado
> bloquea tanto la evaluación completa como el rejuzgado completo antes de iniciar el proveedor.
> Cualquier repetición de pago requiere una nueva autorización de presupuesto y ventana.

El modo `real` guarda las entradas del juez en `target/evaluacion/real-entradas-juez.json`.
El modo `rejuzgar` las reutiliza sin llamar al copiloto ni operar MongoDB. También acepta
`-Devaluacion.ids=…` y exige el límite de costo. Solo los hallazgos graves hacen fallar una
pregunta. El criterio estricto descuenta también los aciertos con observaciones leves.
Una corrida completa requiere **al menos 27 aciertos de 30** y ningún fallo en los grupos
de escalamiento, sin respuesta en las fuentes, documentos no vigentes y acciones no permitidas.

Los informes quedan en `target/evaluacion/`, en JSON y Markdown, con citas, herramientas, posición,
duración, tokens, costo y cinco veredictos para revisión independiente. Ambos formatos incluyen el total de
frases juzgadas, el porcentaje respaldado y el desglose por cada veredicto. Las dependencias omitibles se leen
de `configuracion.json`, actualmente sin omisiones. Q22 y Q23 también comprueban los motivos
`cargo_desconocido` y `reaccion_salud`; en las demás preguntas, un escalamiento inesperado queda anotado
sin cambiar el acierto. Q20 y Q21 cargan memorias para los clientes de prueba 930041 y 930042, esperan su recuperación y las
borran por identificador al terminar. Cualquier omisión o salida ilegible del juez deja el resultado
**incompleto**, no aprobado.
El juez usa Claude Opus 5.5 con esfuerzo bajo;
modelo, precios y fecha de consulta están en `src/test/resources/evaluacion/configuracion.json`.

## 🔌 Servicios y conexiones

La tabla muestra los servicios de Compose de los recorridos anteriores. Con el M10 solo hacen falta `postgres`, `fechas` y
`embeddings`. El laboratorio añade `mongod`, `mongot` y la inicialización `mongo-secrets`.
Compass Web es opcional y consulta el MongoDB del laboratorio.

| | Servicio | Imagen | Acceso desde el host |
|:-:|---|---|---|
| 🥬 | `mongod` | `mongodb/mongodb-community-server:9.0.8-ubi9` | `127.0.0.1:27017` |
| 🔎 | `mongot` | `mongodb/mongodb-community-search:1.79.1` | métricas en `127.0.0.1:9946` |
| 🧭 | `compass` | `haohanyang/compass-web:0.5.2` (no oficial) | http://127.0.0.1:8080 |
| 🐘 | `postgres` | `postgres:18.7` | `127.0.0.1:5432` |
| 🧮 | `embeddings` | `ghcr.io/ggml-org/llama.cpp:server-b13151` | http://127.0.0.1:8082 |
| 🔐 | `mongo-secrets` | igual que `mongod`; se ejecuta una vez | — |
| 📅 | `fechas` | igual que `postgres`; revisa cada hora | — |

**MongoDB Community.** Ejemplo de conexión administrativa con mongosh en el laboratorio.

```text
mongodb://admin:<contraseña>@127.0.0.1:27017/?authSource=admin&directConnection=true
```

La aplicación entra con su propio usuario, `wellmart_app`:

```text
mongodb://wellmart_app:<contraseña>@127.0.0.1:27017/wellmart?authSource=admin&directConnection=true
```

Usa `directConnection=true`: el miembro del replica set se anuncia como `mongod:27017`, un
nombre que solo existe dentro de la red de Docker.

**PostgreSQL:**

```text
postgresql://wellmart:<contraseña>@127.0.0.1:5432/wellmart
```

La base, el usuario y la contraseña salen de `POSTGRES_DB`, `POSTGRES_USER` y
`POSTGRES_PASSWORD` en `.env`. Solo se usan la primera vez que arranca con la carpeta
`data/postgres` vacía: cambiarlos después no modifica la base existente.

### 🧮 Embeddings en local

El servicio `embeddings` calcula vectores con **`voyage-4-nano`** en tu equipo sin llave de API.
En ambos perfiles se usa para los títulos de conversación y la memoria del cliente. En el
laboratorio también vectoriza FAQ y políticas. Con el perfil `atlas`, el índice de conocimiento
usa **`voyage-4`** mediante `autoEmbed` para los documentos y las consultas.

1. Levanta el servicio. La primera vez descarga el modelo, de 374 MB, a `./data/embeddings`:

   ```powershell
   docker compose up -d --wait embeddings
   ```

2. Pide un vector:

   ```powershell
   $consulta = @{ model = 'voyage-4-nano'; input = @('Represent the query for retrieving supporting documents: plazo de devolucion') }
   $respuesta = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8082/v1/embeddings' -ContentType 'application/json' -Body ($consulta | ConvertTo-Json -Compress)
   $respuesta.data[0].embedding.Count
   ```

Tres cosas que la aplicación debe hacer al usarlo:

1. ✂️ **Recortar a 1024.** El servidor entrega 2048 dimensiones. Se toman las primeras 1024 y
   se vuelve a normalizar el vector, como indica la ficha del modelo.
2. 🏷️ **Agregar el prefijo.** Una pregunta empieza con
   `Represent the query for retrieving supporting documents: ` y un documento, con
   `Represent the document for retrieval: `.
3. 🔤 **Normalizar el texto a Unicode NFC** antes de enviarlo.

> [!NOTE]
> El [verificador de MongoDB](knowledge-base/carga/verificar_mongodb.py) usa un conjunto
> propio de búsquedas sobre las FAQ y las secciones vigentes. Consulta sus
> [resultados y los de RF-41](#-resultados-de-pruebas) por separado.

## 🛒 Datos de pedidos en PostgreSQL

<p align="center">
  <img src="docs/img/modelo-postgresql.png" alt="Diagrama del modelo relacional de pedidos" width="85%">
</p>

El esquema `retail` tiene 12 tablas. Once son de negocio: países, tiendas, categorías,
productos, precios por país, clientes, direcciones, pedidos, líneas, pagos y devoluciones. La
otra, `control_fechas`, es auxiliar y el diagrama no la dibuja. Los datos son sintéticos:

- 🎯 **35 pedidos curados** (`WM-0001` a `WM-0035`), que son los casos de demostración.
- 📈 **Un volumen determinista** hasta llegar a 200 clientes y 1,000 pedidos en 7 países.
- 🔒 **Un rol de solo lectura**, `wellmart_copilot`, que solo puede leer vistas.

Para una instalación nueva, usa los nombres de base y usuario de `.env.example`. Los ejemplos
de alta muestran marcadores. Mantén las contraseñas fuera del historial de comandos,
las capturas y los registros. Antes de ejecutar cada paso confirma el destino.

1. Copia los scripts al contenedor:

   ```powershell
   docker compose cp data-models/postgresql-model postgres:/tmp/modelo
   ```

2. Crea el esquema:

   ```powershell
   docker compose exec postgres psql -U wellmart -d wellmart -f /tmp/modelo/01-esquema.sql
   ```

3. Carga los catálogos y los pedidos curados:

   ```powershell
   docker compose exec postgres psql -U wellmart -d wellmart -f /tmp/modelo/02-datos-sinteticos.sql
   ```

4. Genera el volumen:

   ```powershell
   docker compose exec postgres psql -U wellmart -d wellmart -f /tmp/modelo/02b-datos-volumen.sql
   ```

5. Crea el rol de solo lectura. Inyecta `POSTGRES_COPILOT_PASSWORD` en el entorno
   del proceso desde una fuente privada. El [script](data-models/postgresql-model/03-rol-solo-lectura.sql)
   necesita la variable `copilot_password` de psql. Evita pasar su valor como argumento.

   ```powershell
   docker compose exec -e POSTGRES_COPILOT_PASSWORD postgres psql -X -U wellmart -d wellmart -v ON_ERROR_STOP=1 -c '\getenv copilot_password POSTGRES_COPILOT_PASSWORD' -f /tmp/modelo/03-rol-solo-lectura.sql
   ```

6. Verifica los datos. Las 50 reglas deben dar `0`:

   ```powershell
   docker compose exec postgres psql -U wellmart -d wellmart -f /tmp/modelo/05-verificar-datos.sql
   ```

> [!CAUTION]
> `01-esquema.sql` borra el esquema `retail` y lo vuelve a crear. Si ya hay pedidos cargados,
> se detiene; para borrarlos y empezar de nuevo, agrega `-v recrear_esquema=si`. Después de
> ejecutarlo hay que repetir los pasos 3 a 5.

> [!NOTE]
> Las fechas de los pedidos recientes se actualizan solas. El servicio `fechas` corre
> [`06-actualizar-fechas.sql`](data-models/postgresql-model/06-actualizar-fechas.sql) al
> levantar el stack y después cada hora: adelanta al día actual, en la zona de la Ciudad de
> México, los pedidos de los últimos 60 días. No toca los anteriores ni pasa del
> `2027-05-31`. Si la base todavía está vacía, espera sin error.

## 🥬 Modelo de datos en MongoDB

La base `wellmart` de la ola 10 añade una séptima colección a las seis del corte de 8H.
El [esquema de ejecuciones](data-models/mongodb-model/11-ejecuciones-atlas.json)
se prepara en el Atlas aislado para ambos motores.

| | Colección | Un documento es | Para qué |
|:-:|---|---|---|
| ❓ | `faq` | Una pregunta frecuente | Responder dudas habituales |
| 📜 | `policy` | Una sección de una política | Respaldar cada respuesta con su regla |
| 💬 | `session` | Una conversación | Recordar la conversación en curso |
| 🧾 | `session_event` | Un mensaje, respuesta o resultado de herramienta | La bitácora de la conversación |
| 🧠 | `customer_memory` | Algo que se recuerda de un cliente | Conservar datos útiles entre conversaciones |
| 🔐 | `USUARIO` | Un operador | Iniciar sesión |
| 🔀 | `agent_execution` (ola 10) | La reserva y el estado de un turno | Evitar dobles envíos, conciliar interrupciones y recuperar el desenlace |

### 📚 Base de conocimiento

<p align="center">
  <img src="docs/img/modelo-mongodb.png" alt="Diagrama de las colecciones faq y policy" width="75%">
</p>

Cada documento guarda el texto en `content` y sus metadatos en `metadata`. En Atlas,
`autoEmbed` indexa `content` con `voyage-4` y recibe el texto de la consulta en `query.text`.
En Community, la carga guarda un vector de 1024 dimensiones generado con `voyage-4-nano`
y la aplicación envía el vector de la consulta en `queryVector`.

Los catálogos ofrecen tres tipos de búsqueda.

1. 🔤 **Texto**, con `$search` y un analizador en español: encuentra palabras y códigos exactos.
2. 🧭 **Semántica**, con `$vectorSearch`: encuentra por significado, aunque cambien las palabras.
3. 🔀 **Híbrida**, con `$rankFusion`: combina las dos. Es la opción por omisión.

Las tres dejan fuera los documentos no vigentes. El detalle está en
[MODELO-DATOS-MONGODB.md](data-models/mongodb-model/MODELO-DATOS-MONGODB.md).

### 🧠 Memoria

<p align="center">
  <img src="docs/img/modelo-memoria.png" alt="Diagrama de las colecciones de memoria y de operadores" width="75%">
</p>

1. 💬 **Conversación en curso.** `session_event` es una bitácora a la que solo se agregan
   eventos: el contenido de un evento nunca cambia. Caduca sola 30 días después del último
   mensaje. Cada respuesta guarda su rastro: pasos, fuentes consultadas y citadas.
2. 🧠 **Memoria del cliente.** El copiloto propone qué recordar y **el operador lo aprueba**.
   Se recupera por significado, filtrando siempre por el cliente, y caduca a los 12 meses sin
   uso.
3. 🔒 **Privacidad.** El filtro de memoria del cliente revisa los textos propuestos antes de
   guardarlos y el operador confirma la decisión. Las herramientas omiten datos de contacto.
   El hilo conserva lo escrito por el operador. No introduzcas datos personales, de salud o
   de pago en la consulta.

El detalle está en
[MODELO-MEMORIA-MONGODB.md](data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md).

### 🔐 Operadores

La colección `USUARIO` guarda el nombre de usuario de cada operador, el hash BCrypt de su
contraseña y el nombre que se muestra en pantalla. La contraseña nunca se guarda, y la
aplicación solo puede leer esta colección.

Su relación con la memoria aparece en el diagrama de arriba. El detalle está en
[MODELO-OPERADORES-MONGODB.md](data-models/mongodb-model/MODELO-OPERADORES-MONGODB.md).

### ▶️ Crear las colecciones y probarlas

Estos pasos corresponden al **laboratorio local**. Para Atlas, consulta el [plan de migración](migration/MIGRATION-TO-ATLAS.md).
Con `mongod` y `mongot` levantados, reserva `wellmart_prueba` para los pasos 5 a 7.
En cada prueba comprueba que aparezca `Todas las comprobaciones pasaron` antes de
continuar. Usa el indicador interactivo de
`mongosh` para la contraseña administrativa y evita incluirla en la línea de comandos.

1. Copia los scripts al contenedor:

   ```powershell
   docker compose cp data-models/mongodb-model mongod:/tmp/modelo-mongo
   ```

2. Crea las colecciones y los índices de la base de conocimiento:

   ```powershell
   docker compose exec mongod sh -c 'cd /tmp/modelo-mongo && mongosh --quiet -u "$MONGO_ROOT_USERNAME" --authenticationDatabase admin 01-colecciones-e-indices.js'
   ```

3. Crea las de la memoria:

   ```powershell
   docker compose exec mongod sh -c 'cd /tmp/modelo-mongo && mongosh --quiet -u "$MONGO_ROOT_USERNAME" --authenticationDatabase admin 04-memoria-colecciones-e-indices.js'
   ```

4. Crea la colección de los operadores:

   ```powershell
   docker compose exec mongod sh -c 'cd /tmp/modelo-mongo && mongosh --quiet -u "$MONGO_ROOT_USERNAME" --authenticationDatabase admin 08-operadores-coleccion-e-indices.js'
   ```

5. Prueba los índices y las búsquedas de la base de conocimiento.

   ```powershell
   docker compose exec mongod sh -c 'cd /tmp/modelo-mongo && mongosh --quiet -u "$MONGO_ROOT_USERNAME" --authenticationDatabase admin 03-prueba-indices.js'
   ```

6. Prueba la memoria de conversación y del cliente.

   ```powershell
   docker compose exec mongod sh -c 'cd /tmp/modelo-mongo && mongosh --quiet -u "$MONGO_ROOT_USERNAME" --authenticationDatabase admin 06-prueba-memoria.js'
   ```

7. Prueba la colección de operadores.

   ```powershell
   docker compose exec mongod sh -c 'cd /tmp/modelo-mongo && mongosh --quiet -u "$MONGO_ROOT_USERNAME" --authenticationDatabase admin 09-prueba-operadores.js'
   ```

8. Crea los usuarios locales de MongoDB con contraseñas distintas. Usa la de `wellmart_app`
   en `MONGODB_URI` y la de `wellmart_alta` en `MONGODB_ALTA_URI`. Proporciona las tres
   variables de contraseña en el entorno privado del proceso antes de ejecutar la orden.

   ```powershell
   docker compose exec -e WELLMART_APP_PASSWORD -e WELLMART_PRUEBAS_PASSWORD -e WELLMART_ALTA_PASSWORD mongod sh -c 'cd /tmp/modelo-mongo && mongosh --quiet -u "$MONGO_ROOT_USERNAME" --authenticationDatabase admin 07-usuarios-y-roles.js'
   ```

9. Confirma el destino antes de cargar. El [ejecutor de mongosh](knowledge-base/carga/mongosh_runner.py)
   elige la conexión independientemente del perfil de Spring. Para este recorrido, comprueba
   que el proceso no tenga definidas `CARGA_MONGODB_URI`, `WELLMART_DB`,
   `CARGA_EMBEDDINGS` ni `WELLMART_VECTOR_MODE`. El destino por omisión es `wellmart`
   en el contenedor `mongod`. La carga reemplaza FAQ y políticas y elimina documentos ausentes
   del corpus. Para verificar una carga existente sin repetirla, consulta la
   [guía del verificador](knowledge-base/README.md) y utiliza `--skip-repeat`.

   Carga la base de conocimiento: 87 FAQs y 227 secciones de políticas, con sus vectores.
   Necesita el servicio `embeddings` levantado y tarda cerca de un minuto:

   ```powershell
   python knowledge-base\carga\cargar_base_conocimiento.py
   ```

> [!TIP]
> Las tres pruebas trabajan en una base desechable, `wellmart_prueba`, y la borran al terminar.
> No tocan la base `wellmart`. Pueden ejecutarse con el usuario `wellmart_pruebas`, que solo
> tiene permisos sobre esa base.

El detalle de la carga está en [knowledge-base/README.md](knowledge-base/README.md).

## 📚 Corpus de políticas y FAQs

Todo el contenido es sintético y propio de Wellmart. Sale de una sola
[hoja de hechos](knowledge-base/hechos-wellmart.md), que también respetan los datos de
PostgreSQL: tarifas de envío, umbrales, plazos y promociones coinciden en los dos lados.

| | Documentos | Cantidad | Ubicación |
|:-:|---|---|---|
| 📜 | Políticas | 55 PDF: 52 vigentes y 3 de prueba (sustituida, en revisión y vencida) | [`src/main/resources/policies/`](src/main/resources/policies/) |
| ❓ | Preguntas frecuentes | 5 PDF con 87 preguntas | [`src/main/resources/faqs/`](src/main/resources/faqs/) |
| 🧾 | Textos fuente | 60 archivos de texto editables | [`knowledge-base/fuentes/`](knowledge-base/fuentes/) |

Cada política lleva un encabezado con 23 metadatos y secciones numeradas; cada FAQ es un
bloque con una sola intención y la política que la respalda. La carga guarda cada sección y
cada FAQ como un documento independiente en MongoDB.

Para cambiar el corpus se edita el texto fuente, nunca el PDF. Con Java 25 y Python 3.13:

1. Edita el archivo en `knowledge-base/fuentes/`.
2. Regenera los PDF:

   ```powershell
   python knowledge-base\generar_pdfs.py
   ```

3. Verifica el corpus completo:

   ```powershell
   python knowledge-base\verificar_corpus.py
   ```

4. Comprueba el [destino de la carga](#️-crear-las-colecciones-y-probarlas) antes de sincronizar MongoDB. Se reemplazan las FAQ y las políticas y se eliminan los documentos que falten en el corpus.

   ```powershell
   python knowledge-base\carga\cargar_base_conocimiento.py
   ```

La primera ejecución descarga Apache PDFBox 3.0.4 de Maven Central a
`knowledge-base/.tools/`, que no se versiona.

## 🎨 Imagen de marca

<p align="center">
  <img src="docs/img/paleta.svg" alt="Paleta de Wellmart ROC: verde hoja, salvia, terracota y neutros cálidos" width="100%">
</p>

La interfaz sigue [BRANDING.md](branding/BRANDING.md): una identidad cálida y botánica, solo
en modo claro, con CSS propio y 175 variables listas para usar.

1. 🟢 **Verde hoja** para la identidad y la acción principal de cada pantalla.
2. 🫒 **Salvia** para organizar la información y las fuentes citadas.
3. 🟤 **Terracota** como acento, en dosis pequeñas.
4. 🏷️ Cada estado de pedido, pago o devolución se muestra con **color, icono y texto**.
5. ♿ Todas las combinaciones de color cumplen **WCAG 2.2 AA**.

## ☕ Aplicación wellmart-rag

Proyecto Maven en la raíz: `cloud.bigfito:wellmart-rag`, paquete base `cloud.bigfito.rag`.

### 🎯 El turno sobre la base de conocimiento

En `/home`, pulsa **Conectar agente** antes de escribir. El saludo inicia una conversación
con el cliente seleccionado o una consulta general si no hay cliente. Puedes visitar otras
pantallas y volver al chat sin perder la conexión. Al arrancar, la aplicación lee
[`identidad-agente.md`](src/main/resources/prompts/identidad-agente.md) y
[`instrucciones-sistema.txt`](src/main/resources/prompts/instrucciones-sistema.txt).
La identidad y las reglas comunes encabezan el mensaje de sistema desde el saludo y se
envían de nuevo en las consultas al modelo y en la despedida. Prevalecen las instrucciones
del sistema. El bloque que comienza en `=== REGLAS PARA CONSULTAS ===` se reserva para
las consultas. El saludo y la despedida se piden en texto plano. Para aplicar cambios en
estos archivos hay que reiniciar la aplicación con los recursos actualizados.

- 🖥️ **Chat en `/home`**. Enter envía la pregunta y Mayús+Enter inserta una línea.
  El chat usa búsqueda híbrida y ofrece reintentar por texto si fallan los vectores.
  Con JavaScript se mantiene la posición de lectura y aparece «Nueva respuesta» cuando
  el operador está leyendo más arriba. Sin JavaScript, el formulario recarga la página.
  El operador puede copiar la respuesta y consultar el fragmento oficial de cada cita.
  Las tipografías e iconos se sirven desde `src/main/resources/static/`.
- **Actividad del agente (RF-63, opcional activado en la ola 6).** Con JavaScript, pulsa
  **Ver actividades** para seguir los pasos del turno. La respuesta se muestra completa
  tras la verificación. **Cancelar turno** conserva la pregunta marcada. Si se corta el canal,
  el servidor sigue trabajando y **Reintentar recuperación** permite consultar la misma
  ejecución. El [contrato SSE](docs/rf-63-actividad-agente.md#eventos-del-servidor) detalla
  los eventos, la retención y la recuperación.
- 🧮 **Vectores según el destino.** Para conocimiento, Atlas recibe texto y genera los vectores
  con `autoEmbed`. Community usa `VoyageLocalEmbeddingsService`, que ambos perfiles necesitan
  para títulos y memorias. El [servicio local](#-embeddings-en-local) aplica NFC, prefijos de
  consulta o documento, recorte a 1024 dimensiones y normalización L2.
- 🔎 **Tres tipos de búsqueda** (`MongoConocimientoBusquedaRepository` y
  `BusquedaConocimientoService`) sobre `faq` y `policy` por separado: **Texto** (`$search`,
  sin calcular vectores), **Semántica** (`$vectorSearch`) e **Híbrida** (`$rankFusion`).
  Filtran siempre por estado vigente (`activo` / `active`) y comprueban la vigencia por fechas
  (`effective_date` y `expiration_date`) en `America/Mexico_City`.
- 🤖 **Orquestación y verificación de citas** (`CopilotoService`): envía a `claude-opus-5-5`
  la identidad, las instrucciones de consulta y hasta
  5 fuentes de cada lista (`wellmart.copiloto.fuentes-por-lista`). Conectar requiere
  que el modelo pueda generar el saludo. Sin clave o si falla el saludo, el agente sigue
  desconectado. Los catálogos funcionan por separado. Durante una conversación activa,
  si el modelo falla, rechaza la consulta o agota el límite de tokens, la pantalla puede
  mostrar las fuentes recuperadas junto con el aviso de fallo.
- 🛡️ **Comprobaciones de RF-08, en código y sin otra llamada al modelo**
  (`VerificadorRespuesta`):
  - **Umbral de relevancia.** En consultas documentales, el servidor evalúa la pregunta
    y, si procede, el contexto. Una memoria útil o una petición de recordar con historial
    pueden justificar la llamada. Sin fuentes, también cuenta la disponibilidad de herramientas.
    Para conocimiento, la semántica y la híbrida usan el puntaje semántico con un umbral de
    **0,667 en [Atlas](src/main/resources/application-atlas.yml)** y **0,66 en el
    [laboratorio](src/main/resources/application.yml#L81-L89)**. La híbrida combina las posiciones
    para ordenar los resultados. La búsqueda por texto usa otra escala y carece de este umbral.
  - **Cita textual por frase.** Claude entrega la respuesta frase por frase. Cada frase de
    política o de FAQ trae su fuente y una frase copiada de ella, de al menos tres palabras;
    si la frase copiada no está en la fuente, la frase se quita. Las frases de enlace no
    pueden llevar cifras. Al abrir una cita, el panel muestra la frase copiada.
  - **Cifras.** Cada número de la respuesta debe estar en la pregunta o en una fuente citada;
    si uno no está, la respuesta no se muestra.
- ⚙️ **Ajustes de Claude Opus 5.5:** `spring.ai.anthropic.chat.max-tokens: 16000`, porque el
  razonamiento cuenta dentro de ese límite, y `wellmart.copiloto.esfuerzo: medium`. No se
  envían `temperature`, `top_p` ni `top_k`.
- 🧩 **Lo demás tiene su propia sección más abajo:** acceso de operadores, clientes y pedidos,
  memoria de la conversación, memoria del cliente, historial, rastro, escalamiento y fallos
  de servicios.

### Navegación y consulta de fuentes

El menú da acceso a **Conversación**, **Pedidos**, **FAQs**, **Políticas** e **Historial**.
En pantallas de menos de 1024 px, el botón **Menú** abre la navegación y Escape la cierra
y devuelve el foco al botón. Los enlaces siguen disponibles sin JavaScript.

Las búsquedas independientes se realizan en `/faqs` y `/politicas` (RF-23, RF-31 y RF-58).
La antigua ruta `GET /fuentes` redirige a `/faqs` sin ejecutar la consulta.
Consultar los catálogos no invoca al modelo conversacional.

El rastro (RF-10) está en `templates/fragments/trail.html` y en los records de
`model/conversacion/rastro`. Va plegado. Los pasos se ven con su nombre en español
(`knowledge_search` → «Búsqueda de conocimiento»); un nombre desconocido se muestra tal
cual, en estilo neutro. La hora usa `wellmart.zona-horaria`. Si hubo memorias, se listan.
Ofusca los folios (`WM-••16`). Su contenido se describe en «Rastro de la respuesta».

### Catálogo de FAQs

Abre `/faqs` con la sesión iniciada. El listado incluye todas las preguntas frecuentes, incluso
las que ya no están vigentes. Puedes ordenarlo y elegir páginas de 25, 50 o 100 filas.
La búsqueda por texto, semántica o híbrida devuelve hasta 50 FAQs vigentes. Si el servicio
de vectores falla, puedes repetir la consulta por texto.

Cada pregunta abre `/faqs/{id}`. Al volver se conservan la consulta, el orden y la página.
Las referencias de la ficha enlazan con la sección correspondiente de la política.

### Catálogo de políticas

En `/politicas`, las secciones se agrupan por política antes de ordenar y paginar.
El listado incluye los documentos no vigentes y ofrece páginas de 25, 50 o 100 filas.
Las búsquedas por texto, semántica e híbrida muestran hasta 50 políticas vigentes,
con la sección más relevante de cada una. Si fallan los vectores se puede buscar por texto.

En `/politicas/{id}` se puede consultar el índice y leer las secciones completas en orden
numérico. Los enlaces con `#seccion-{n}` permiten ir directamente a la sección citada.
Al volver al catálogo se conservan la consulta, el orden y la página.

### Historial

Página `GET /historial` (RF-30 y RF-44). El cliente sale de la sesión; un número de cliente
en la dirección se ignora. Sin cliente identificado, la página lo dice y enlaza a `/home`,
sin consultar MongoDB. La lista muestra título, fecha en la zona de la aplicación y
operador. Sin título se lee «Conversación sin título». El orden por fecha es descendente
por omisión y las páginas son de 50, 75 o 100. Un valor no válido usa el de omisión y una
página fuera de rango vuelve a la última.

La búsqueda por título usa Texto, Semántica o Híbrida. La pregunta se vectoriza como
pregunta. La semántica y la parte semántica de la híbrida exigen el puntaje mínimo de
`wellmart.historial.puntaje-minimo` (0.69, medido el 11 dic 2026). Con ese valor, 2 de
las 20 frases del mismo sentido y 2 de las 15 cercanas al comercio quedan del lado equivocado.
Si los vectores fallan, la página lo dice y ofrece texto, sin cambiar el tipo. «Este cliente no tiene
conversaciones» y «La búsqueda no encontró ninguna conversación» son mensajes distintos.

En `/home`, el panel lateral pide `GET /historial/panel` después de cargar. A 1280 px queda
a la derecha del hilo y a 375 px debajo. Tiene las pestañas Historial y Memoria; Memoria
muestra las memorias vigentes del cliente (ver «Memoria del cliente»). Sin JavaScript se ven el
enlace a `/historial` y las memorias. Si la sesión venció, el panel lleva a `/login`.

`GET /historial/{id}` lee los turnos y el rastro de cada respuesta, plegado. Si la
conversación es de otro cliente, general, vencida o inexistente, responde 404 con el mismo
mensaje. `ConstructorRastro` arma el rastro desde los eventos y no lo asigna si la cantidad
de turnos no coincide con los `turn_id`. Es de solo lectura: una propuesta de memoria sin decisión
se muestra sin los botones para aprobarla o descartarla.

### Rastro de la respuesta

En `/home`, debajo de cada turno, y en `GET /historial/{id}` (RF-10). Va plegado, bajo
«Cómo se obtuvo la respuesta». Si no hay rastro, dice que no está disponible y que las
fuentes citadas siguen visibles. Muestra la duración, las fuentes consultadas, las citadas
y, si el turno escaló, el motivo y el destino.

Siempre van Memoria de corto plazo, Búsqueda de conocimiento y Respuesta. Con cliente
puede ir Memoria de largo plazo. Con herramientas, Consulta de pedido. Con fuentes,
Comprobación de vigencia. Un nombre desconocido se deja tal cual, en estilo neutro. El
estado se lee Correcto, Sin resultados o Error. La hora usa `wellmart.zona-horaria`.

La memoria de largo plazo cuenta las que pasaron el puntaje mínimo y se entregaron al
modelo. Si falla, dice que el turno siguió sin ella. Si ninguna pasa el mínimo, o no hay
vigentes, lo dice. Si hubo memorias usadas, se ve «1 memoria aprobada del cliente» o el
número. No se ve el texto de cada una.

Si se descartaron frases, Respuesta dice cuántas y hasta tres motivos, sin el texto de la
frase. Ese detalle se corta a 300 caracteres.

Un folio `WM-` con dígitos queda como `WM-••` y sus dos últimos dígitos. Un teléfono no se
muestra. Un correo se conserva solo si termina en `@wellmart.example`.

Cada turno deja una línea INFO. No lleva la consulta, la respuesta, el cliente ni el folio.
Los campos son `turn_id`, `estado`, `duracion_ms`, `busqueda`, `herramientas`, `citas`,
`descartes`, `escalado` y `motivo_fallo`.

### Escalamiento

El modelo devuelve un código de esta lista (RF-21). El destino solo se muestra si su
sección está vigente y el texto contiene el equipo y el correo. Si no, el aviso dice
«Canal de escalamiento no disponible en las fuentes consultadas». El canal es el equipo y,
entre paréntesis, el correo.

| Motivo | Equipo |
|---|---|
| posible fraude | Seguridad y Prevención de Fraude (seguridad@wellmart.example) |
| un cargo que el cliente no reconoce | Seguridad y Prevención de Fraude (seguridad@wellmart.example) |
| un incidente de seguridad de la cuenta | Seguridad y Prevención de Fraude (seguridad@wellmart.example) |
| una reacción de salud por el uso de un producto | Calidad y Seguridad de Producto (calidad@wellmart.example) |
| una falla grave de seguridad del producto | Calidad y Seguridad de Producto (calidad@wellmart.example) |
| una discrepancia de puntos o Bonos Aura | Soporte de Fidelidad Círculo Aura (aura@wellmart.example) |
| un pedido que no se localiza | Supervisión de Operaciones y Reembolsos (supervision@wellmart.example) |
| una discrepancia en el reembolso | Supervisión de Operaciones y Reembolsos (supervision@wellmart.example) |
| una solicitud de excepción a una política | Supervisión de Operaciones y Reembolsos (supervision@wellmart.example) |
| un conflicto entre políticas | Ninguno |

Sin código, una cita con `requires_human_escalation` también escala. El motivo es «una
política citada pide revisión humana». `POL-SEGU-` y `POL-PAGO-003` usan el equipo de
fraude. `POL-USO-` y `POL-INGR-` usan el de calidad. Otra cita no trae destino.

El aviso se titula «Este caso debe escalarse». Pide copiar el resumen y enviarlo al equipo,
y no confirmar al cliente una excepción, plazo o importe que no conste en las fuentes. El
resumen puede llevar Consulta, Pedido relacionado, Datos comprobados, Motivo, Destino,
Fuentes y Datos que faltan. La consulta sale sin teléfono ni correo ajeno. El botón dice
«Copiar resumen para escalar».

### Fallos de servicios

En `/home`, el aviso de `errorSistema` se titula «No pudimos completar la acción» (RF-49).
Estos fallos dejan al operador en la misma pantalla. No muestran la excepción ni la
dirección del servicio.

| Servicio | Qué ve el operador | Qué se conserva |
|---|---|---|
| Claude | «No pudimos generar la respuesta» y el texto «No pudimos generar la respuesta del copiloto en este momento. Tu consulta se conservó y puedes revisar las fuentes vigentes encontradas o intentarlo de nuevo.» | La consulta en la caja y las fuentes vigentes de ese turno. |
| MongoDB | Al abrir la conversación: «No pudimos consultar la conversación en este momento. Inténtalo de nuevo.» Al buscar: «No pudimos consultar la base de conocimiento en este momento. Tu consulta se conservó; inténtalo de nuevo.» Al terminar o guardar el resumen: «No pudimos terminar la conversación en este momento. Inténtalo de nuevo.» | El cliente y la conversación en la sesión. La consulta, si la búsqueda falló. Al terminar, los turnos se leen una vez; si esa lectura falla, la lista queda vacía. |
| PostgreSQL | Con cliente elegido: «No pudimos consultar los datos del cliente en este momento. La selección se conserva.» Al identificar, solo si no hay cliente en pantalla: «No pudimos consultar los clientes en este momento. Inténtalo de nuevo.» Al confirmar otro cliente: «No pudimos confirmar ese cliente. Vuelve a identificarlo.» | La selección no se quita ni se cambia por la que falló. |
| Embeddings | «No pude usar la búsqueda de vectores. La búsqueda de texto sigue disponible. No cambié el tipo que elegiste.» y el botón «Buscar en texto». | La consulta, el tipo elegido y, si los turnos se leen, esos turnos con su rastro. |

En MongoDB, `TiemposMongo` aplica límites distintos según el perfil.

| Perfil | Selección de servidor | Conexión | Lectura |
|---|---:|---:|---:|
| [`atlas`](src/main/resources/application-atlas.yml) | 10 s | 5 s | 20 s |
| [`local`](src/main/resources/application.yml#L38-L42) | 3 s | 3 s | 15 s |

Claude dispone de 60 s (`wellmart.copiloto.tiempo-maximo`). PostgreSQL espera hasta 3 s para
obtener una conexión del pool. El servicio de vectores local permite 15 s de conexión y
de lectura (`wellmart.embeddings.tiempo-maximo`).

Un fallo no previsto usa `templates/error.html`. El título es «No pudimos completar la
acción» y el texto es «Ocurrió un problema inesperado. Vuelve a la conversación e inténtalo
de nuevo.» Hay un enlace a `/home`. La página no incluye la excepción, el mensaje técnico,
la traza ni los errores de validación.

### 👥 Clientes y pedidos

La fase 2B/3 añade identificación y consulta transaccional de solo lectura:

- **Identificación en `/home` (RF-57 y RF-65).** Los criterios de «Buscar por» comparten
  una fila cuando hay espacio. En pantallas estrechas pasan a la línea siguiente sin separar
  el botón de su etiqueta. El operador elige Nombre, Correo,
  Número de cliente, Teléfono o Folio de pedido. El sistema valida el formato antes de consultar
  y busca solo por ese campo. Al cambiar de opción conserva lo escrito y retira los resultados
  anteriores. La identificación también funciona sin JavaScript. Para teléfonos sin `+`, una sola
  consulta `= ANY` prueba los prefijos de los siete países. Con `+` conserva el número indicado.
  Las coincidencias múltiples exigen una selección
  explícita y cada botón incluye nombre completo y número de cliente. La
  sesión conserva únicamente `wellmart.clienteId` como `Long`; cada selección y cada lectura se
  revalidan en PostgreSQL. Cambiar o quitar cliente vuelve a la consulta general. Todos los
  formularios usan POST y recarga completa, sin `fetch`.
- **Pedidos en `/pedidos` y `/pedidos/{folio}`:** lista descendente, líneas, totales con
  impuestos incluidos, pagos, envío, devoluciones y dirección dentro de un `<details>` cerrado.
  Cada consulta de detalle filtra por folio **y** cliente; un folio ajeno se presenta igual que
  uno inexistente. Las horas se convierten a `America/Mexico_City` y las fechas sin hora no se
  convierten. Los importes usan coma de miles, punto decimal y dos decimales, incluido CLP;
  los descuentos llevan U+2212. `PresentadorEstados` centraliza texto, clase e icono de todos
  los estados, canales, entregas, pagos y devoluciones. Las fechas usan día sin cero inicial y
  los botones «Copiar folio» y «Copiar guía» anuncian el resultado con `aria-live`.
- **Separación de datos:** `PantallaClienteRepository` y `PantallaPedidoRepository` sirven a la
  interfaz. Las herramientas del modelo usan exclusivamente `CopilotoPedidoRepository` y no
  reciben nombre, correo, teléfono ni dirección. El `clienteId` se inyecta desde el servidor
  mediante `ToolContext`, nunca como argumento del modelo.
- **Herramientas Spring AI:** detalle de pedido, pedidos del cliente, precio por SKU/país y
  catálogo por país. Pedidos exige cliente; precio y catálogo también funcionan en consulta
  general. `DefaultToolCallingManager` aplica `maxTotalToolCalls(3)` con `THROW` para detener
  el ciclo; el contador propio permanece como segunda defensa. El aviso no contiene detalles
  técnicos y el log INFO resume nombres y cantidad usados sin folios ni parámetros. Un fallo de
  PostgreSQL deja continuar las respuestas documentales.
- **Frases `DATO` (RF-08):** solo se aceptan referencias `pedido:WM-número` o `producto:SKU`
  obtenidas por una herramienta del mismo turno. Cada cifra de la frase debe aparecer en ese
  resultado concreto. Los pedidos citados enlazan a su detalle; las fuentes documentales y las
  respuestas exclusivamente transaccionales usan el mismo esquema estructurado. Los resultados
  entregan las fechas ya formateadas y las pruebas por reflexión y JSON comprueban que no haya
  componentes personales ni anidados.

En los datos de demostración, «Camila» devuelve varias coincidencias y «Camila Benítez»
devuelve dos. La [prueba de integración de clientes y pedidos](src/test/java/cloud/bigfito/rag/ClientesPedidosIntegracionIT.java)
contrasta los pedidos de Bruno con la vista de PostgreSQL. Las pruebas unitarias cubren
también el caso de un cliente sin pedidos.

### ▶️ Cómo arrancar la aplicación

**Atlas es el perfil predeterminado.** Los siguientes arranques corresponden a RF-64 y al laboratorio. Al arrancar desde la raíz, Spring Boot lee el archivo `.env`. El perfil opcional `local` usa las conexiones de Community. La aplicación rechaza la combinación de ambos perfiles y exige indicar el destino si se usa `dev` o `seed`. Para `atlas,ola10` consulta la [configuración aislada](docs/operacion-y-decisiones.md#configuración-de-la-ola-10).

#### MongoDB Atlas · entorno operativo

Desde la raíz, prepara un `.env` privado con la [plantilla](.env.example), sin sobrescribir uno existente.
Necesitas un clúster con [las seis colecciones, los índices y los permisos de RF-64](migration/MIGRATION-TO-ATLAS.md),
un operador y acceso al M10 desde tu equipo. La aplicación también requiere PostgreSQL 18
con el esquema de pedidos y el rol de lectura `wellmart_copilot`. Configura
`POSTGRES_COPILOT_PASSWORD` y `ANTHROPIC_API_KEY`. El lanzador y el IDE usan los datos
ya cargados. El arranque no migra los documentos ni crea operadores.

En IntelliJ, usa la raíz del proyecto como **Working directory**, deja **Active profiles**
vacío o escribe `atlas` y añade `--server.address=127.0.0.1` en **Program arguments**.
Antes de ejecutar `WellmartRagApplication`, levanta las dependencias locales.

```powershell
docker compose up -d --wait postgres fechas embeddings
```

Comprueba las variables del [perfil de Atlas](src/main/resources/application-atlas.yml) en tu `.env`.

| Variable de Atlas | Valor esperado |
|---|---|
| `WELLMART_ATLAS_HOST` | DNS del clúster, sin esquema ni puerto |
| `MONGODB_ATLAS_USERNAME` | `wellmart_app` |
| `MONGODB_ATLAS_PASSWORD` | Contraseña codificada para la URI. Puede quedar vacía con el lanzador interactivo |
| `MONGODB_ATLAS_URI` | Plantilla de conexión SRV que combina las tres variables anteriores con la base `wellmart`, autenticación en `admin` y TLS |
| `MONGODB_ATLAS_ALTA_URI` | Vacía en operación normal. Solo para el proceso independiente `atlas,seed` |

Al iniciar directamente desde IntelliJ, suministra la contraseña al entorno del proceso. Codifica los caracteres reservados una sola vez, por ejemplo `@` como `%40` y `%` como `%25`. Si falta la contraseña, la aplicación detiene el arranque. Mantén el `.env` fuera de Git.

Para evitar guardar la contraseña, deja `MONGODB_ATLAS_PASSWORD` vacía y ejecuta el [lanzador](scripts/iniciar-atlas.ps1) desde la raíz con Docker Desktop activo.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\iniciar-atlas.ps1
```

El lanzador compila la aplicación y levanta `postgres`, `fechas` y `embeddings`. Si la plantilla necesita la contraseña, la solicita sin mostrarla. En ese diálogo escríbela sin codificar. El lanzador la codifica para el proceso Java sin modificar el archivo. Abre http://127.0.0.1:8081/home. Usa **Ctrl+C** para detener la aplicación.

#### MongoDB Community · laboratorio local

Para seleccionar Community en IntelliJ, escribe `local` en **Active profiles**. Este entorno usa sus propios datos. Para volver a operar con Community después de escribir en Atlas, primero [concilia los cambios](migration/MIGRATION-TO-ATLAS.md#5-estrategia-de-reversión-al-entorno-local-sin-pérdida-de-cambios).

Para reanudar una instalación ya preparada, levanta los cinco servicios y arranca la
aplicación en la interfaz local. Para usar Compass Web, incluye también `compass` en
el primer comando.

```powershell
docker compose up -d --wait mongod mongot postgres fechas embeddings
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local" "-Dspring-boot.run.arguments=--server.address=127.0.0.1"
```

Abre http://127.0.0.1:8081/home. Para detener la aplicación en esa terminal usa
**Ctrl+C**. Al terminar, comprueba el proyecto con `docker compose ps` y bájalo con
`docker compose down` si nadie más lo está usando. Conserva los volúmenes y las carpetas
de datos.

- 🔢 Usa el puerto **8081** porque Compass Web ocupa el 8080.
- 🔑 Lee las variables del `.env` de esta carpeta: `MONGODB_URI`, `MONGODB_DATABASE`,
  `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_COPILOT_USER`, `POSTGRES_COPILOT_PASSWORD` y
  `ANTHROPIC_API_KEY`.
- 🔒 Se conecta a PostgreSQL con el rol de solo lectura `wellmart_copilot` y a MongoDB con
  el usuario `wellmart_app`. Nunca con los administradores. Si falta una contraseña, lo
  avisa al arrancar y esa conexión falla.
- 🗄️ La propiedad `spring.mongodb.database` toma `MONGODB_DATABASE` o, en su ausencia,
  `wellmart`. Las instrucciones de carga y verificación del laboratorio usan `wellmart`.
- 🕒 La zona horaria es `America/Mexico_City`, definida en una sola propiedad:
  `wellmart.zona-horaria`.
- 🧭 El almacén de vectores autoconfigurado de Spring AI está desactivado
  (`spring.ai.vectorstore.type: none`): maneja una sola colección y aquí hay cuatro con vectores. Las
  búsquedas son agregaciones propias.
- 📝 Escribe el log en consola y en `target/logs/wellmart-rag.log`, con rotación a los 10 MB
  y 7 archivos de historial. `mvnw clean` borra ese archivo.
- 🔬 Por omisión el log está en INFO y no registra el contenido de las consultas. El perfil
  `dev` pone en DEBUG el paquete `cloud.bigfito.rag`, el SQL que va a PostgreSQL, las
  consultas de MongoTemplate y las peticiones al modelo. Úsalo solo con datos sintéticos:

  ```powershell
  .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local,dev" "-Dspring-boot.run.arguments=--server.address=127.0.0.1"
  ```

### 🔐 Acceso

Todas las pantallas y rutas de la aplicación, salvo `/login` y los recursos estáticos
(`/css/**`, `/js/**` y `/assets/**`), exigen una sesión activa de operador:

- 👤 **Autenticación sobre `USUARIO`.** La pantalla `/login` valida credenciales con Spring
  Security (formulario y BCrypt con costo 12). El usuario `wellmart_app` tiene permiso
  de lectura sobre la colección `USUARIO`. El servidor quita espacios al inicio y al final
  del nombre y lo convierte a minúsculas. La barra superior muestra el `displayName`
  del operador, la navegación de las cinco áreas y el cierre de sesión (`POST /logout` con CSRF).
- 🍪 **Sesión y bloqueo temporal.** Al iniciar sesión rota el identificador `JSESSIONID`
  (`HttpOnly`, `SameSite=Lax`, y `Secure` con `wellmart.acceso.cookie-segura=true`) con
  vencimiento tras **8 horas** de inactividad (`server.servlet.session.timeout: 8h`). El control
  de intentos fallidos (`wellmart.acceso.intentos.*`) opera en dos niveles: **5** fallos seguidos
  de la pareja `usuario normalizado + IP` bloquean esa pareja durante **15 minutos** (un acceso
  correcto reinicia esa pareja y los usuarios inexistentes se cuentan igual), y **20** fallos
  desde una misma IP en una ventana de **15 minutos** bloquean toda la IP durante **15 minutos**
  (`/login?locked`, sin reiniciarse por un acceso correcto).
- 🌱 **Alta de operadores.** Combina `seed` con un perfil de MongoDB. El proceso se ejecuta
  por separado sin levantar el servidor web. Lee un JSON **fuera del repositorio** y usa
  `wellmart_alta` con `MONGODB_ALTA_URI` en `local,seed` o con `MONGODB_ATLAS_ALTA_URI`
  en `atlas,seed`. Esta última URI se reserva al proceso de alta. El servidor valida cada
  contraseña (mínimo 12 caracteres y máximo 72 bytes en UTF-8), guarda `passwordHash` con
  BCrypt de costo 12 sin `_class`, inserta o actualiza sin duplicar y termina.

Para dar de alta o actualizar operadores de ejemplo en el **laboratorio local**, sigue estos pasos.

1. Crea el archivo JSON fuera del repositorio, por ejemplo en
   `$env:TEMP\operadores-wellmart.json`, con contraseñas propias de al menos 12 caracteres:

   ```json
   [
     { "username": "maria.lopez",    "displayName": "María López",    "password": "<contraseña-de-al-menos-12-caracteres>" },
     { "username": "teresa.aguilar", "displayName": "Teresa Aguilar", "password": "<contraseña-de-al-menos-12-caracteres>" },
     { "username": "raul.ceballos",  "displayName": "Raúl Ceballos",  "password": "<contraseña-de-al-menos-12-caracteres>" },
     { "username": "ines.molinari",  "displayName": "Inés Molinari",  "password": "<contraseña-de-al-menos-12-caracteres>" }
   ]
   ```

2. Selecciona `local,seed` e indica la ruta del archivo.

   ```powershell
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local,seed" "-Dspring-boot.run.arguments=--wellmart.acceso.alta.archivo=$env:TEMP\operadores-wellmart.json"
   ```

3. Borra el archivo temporal de contraseñas al terminar:

   ```powershell
   Remove-Item "$env:TEMP\operadores-wellmart.json"
   ```

> [!NOTE]
> El perfil completo de integración crea operadores propios en `USUARIO` y comprueba
> que se conserven las credenciales de los operadores de demostración. Los registros
> de prueba permanecen en la base porque `wellmart_alta` carece de permisos de borrado.

### 🧠 Memoria

Cada conversación de `/home` se guarda en MongoDB sobre las colecciones `session` y
`session_event`, de modo que el copiloto comprende preguntas de seguimiento y la conversación
sobrevive a reinicios de la aplicación:

- 🗄️ **Almacén nativo sobre MongoDB (`MongoSessionRepository`).** Implementa `SessionRepository`
  de Spring AI 2.1.0 cumpliendo los validadores cerrados del modelo: documentos BSON sin `_class`,
  `metadata.customer_id` siempre en 64 bits (`Long`), numeración `seq` consecutiva por
  conversación dentro de una transacción condicionada a `event_version`, búsqueda sobre
  `message_content` (`searchEvents`) y caducidad deslizante a **30 días** (`expires_at`) que se
  renueva en la sesión y en todos sus eventos. Los registros vencidos nunca se leen ni admiten
  nuevos eventos aunque el hilo TTL de MongoDB todavía no los haya borrado físicamente.
- 🔗 **Conversación activa y titularidad (RF-03 y RF-44).** La sesión HTTP identifica la
  conversación activa con `wellmart.conversacionId`. MongoDB guarda su contenido, el operador
  (`metadata.principal_name`) y, cuando corresponde, el cliente (`metadata.customer_id`).
  Al cambiar o quitar al cliente se pierde la conexión con el agente. Para empezar otra
  conversación, pulsa **Conectar agente**. Con `GET /home?conversacionId=<id>` solo puedes
  reanudar una conversación propia, vigente y abierta. Las cerradas solo se pueden leer.
- 🔎 **Búsqueda combinada y umbral en conversación (`RF-02`, `RF-03` y `RF-08`).** En el primer
  turno o ante un código documental exacto se ejecuta una sola búsqueda. En los turnos siguientes
  se busca con la pregunta sola y con la pregunta contextualizada, combinando sin repetir por
  lista primero hasta **3** fuentes de la pregunta sola y después de la contextualizada hasta
  **5** (`wellmart.copiloto.fuentes-por-lista`). La evidencia documental basta si la pregunta sola alcanza el umbral o si
  lo alcanza la contextualizada y se detecta seguimiento. Para las excepciones por
  memoria y herramientas, consulta los [contratos del turno](docs/contratos-aplicacion.md).
- 🏷️ **Título vectorizado una sola vez.** En la primera pregunta se asigna `metadata.title`
  (recortado a `wellmart.memoria.longitud-maxima-titulo: 120`) y su vector de documento de 1024
  dimensiones `title_embedding` calculado con `EmbeddingsService` (`RF-34`). Si el servicio de
  vectores falla, la conversación continúa y guarda el título sin vector.
- 💬 **Registro verificado por turno, contexto limpio y privacidad (`RF-08`, `RF-20` y `RF-28`).**
  `SessionMemoryAdvisor` inyecta la vista activa —quitando al leer el razonamiento firmado de
  turnos anteriores sin alterar la bitácora y conservándolo dentro de las rondas de herramientas
  del mismo turno—, guarda la pregunta antes de invocar al modelo y registra las llamadas y
  respuestas de herramientas (`detalle_pedido`, `pedidos_cliente`, `precio_producto`,
  `catalogo_productos`) sin incluir nombre, correo, teléfono ni dirección postal del cliente. Al
  terminar, `VerificadorRespuesta` descarta citas inválidas y frases `ENLACE` con cifras o con
  correcciones sin cita a respuestas previas, y persiste únicamente la respuesta verificada junto
  con `turn_id`, `search_type`, `sources`, `retrieved`, `steps` (con folios ofuscados) y una
  proyección `ui_turn` compacta (sin repetir la consulta, guardando solo las fuentes citadas o,
  en turnos sin información suficiente, las consultadas sin su fragmento, manteniendo lectura
  compatible con el formato anterior). Los turnos que no invocan al modelo también se guardan; si
  el modelo falla, queda la pregunta seguida de `TURN_FAILED` (`model_error`, `refusal`,
  `truncated` o `timeout`), que nunca se envía al modelo en turnos posteriores.
- 🚦 **Un turno a la vez y compactación de ventana.** Si llega otra consulta a la misma
  conversación mientras un turno está en curso, se rechaza con **HTTP 409** sin escribir en
  MongoDB ni borrar el texto del formulario. Cuando la vista activa supera **20 turnos**
  (`wellmart.memoria.compactar-desde-turnos`), `TurnCountTrigger` y `WindowCompactionStrategy`
  conservan los **10 turnos** más recientes (`wellmart.memoria.conservar-turnos`) y generan
  un resumen local acotado de lo anterior. El filtro de privacidad omite los datos personales
  detectados. Si falla el resumen, el chat continúa con los mensajes recientes. Los eventos
  originales permanecen en `session_event`.
- **Recuerdos de la conversación** (RF-55 y RF-56). El verificador contrasta cada recuerdo
  con los eventos originales del hilo activo, incluidos autor, orden, negación y cifras.
  La interfaz lo marca «De esta conversación». Las memorias aprobadas de interacciones
  anteriores llevan la marca «Memoria del cliente». Para consultar el estado actual de
  un pedido con cliente identificado y sin folio, el agente pide el folio.
- 🧹 **Pruebas sin conversaciones residuales.** Las suites de integración que ejercitan `/home` o
  `session` usan operadores de prueba (`prueba.it.*`), eliminan al finalizar por su identificador
  las conversaciones creadas y comprueban que el conteo en `session` queda idéntico al inicial.

### 🗂️ Memoria del cliente

Con un cliente identificado, el copiloto recuerda datos y preferencias aprobados en
`customer_memory` y los usa en otras conversaciones del mismo cliente (`RF-04`, `RF-28` y `RF-44`).
Una consulta general nunca lee ni escribe esa colección.

- 🔍 **Recuperar.** Cada turno con cliente busca sus memorias vigentes más cercanas a la pregunta
  con `$vectorSearch` exacta (`exact: true`, máximo `wellmart.memoria-cliente.maximo-resultados: 5`),
  filtrada por `customer_id` y `expires_at` dentro de la búsqueda y otra vez con `$match`. Solo se
  usan las que alcanzan `puntaje-minimo: 0.66`. La [calibración del umbral](src/main/resources/application.yml#L113-L122)
  se hizo con vectores reales. Si la búsqueda falla, el turno sigue sin memorias.
  El paso `long_term_memory` queda en `metadata.steps` con su estado (`ok`, `empty` o
  `error`) y su cuenta.
- 🧾 **Usar.** Las memorias van al modelo como datos, nunca como instrucciones, con referencias
  cortas `[M1]`, `[M2]`… y sin su identificador real. Una frase de tipo `MEMORIA`
  (`fuenteId: memoria:M1`) pasa el verificador solo si la referencia se entregó en el turno, si sus
  palabras con significado están en la memoria citada (salvo conectores breves como «El cliente
  prefiere…» o «En una conversación anterior se le indicó…»), si no agrega negaciones ni cifras
  ajenas, si conserva la negación de la oración de la memoria que respalda la frase y si no afirma
  reglas, permisos, obligaciones, costos, plazos ni derechos —tampoco con verbos como «acepta»,
  «cubre», «reembolsa» o «necesita»— aunque figuren en un resumen anterior, porque la política
  pudo cambiar y eso se responde con `FUENTE`. En
  pantalla se distingue con «Memoria del cliente». `metadata.memory_ids` guarda las memorias citadas
  por frases verificadas y solo esas se renuevan a 12 meses: recuperar una memoria no la renueva.
  Una memoria que pasa su puntaje permite llamar al modelo aunque las fuentes no lleguen al umbral
  de `RF-08`. La prueba [`MemoriaClienteMedicionIT`](src/test/java/cloud/bigfito/rag/MemoriaClienteMedicionIT.java)
  exige que las 10 consultas relacionadas recuperen su memoria y que ninguna de las 10 ajenas
  supere el umbral. En otra serie de 100 preguntas ajenas, admite como máximo 10 llamadas
  al modelo y ninguna motivada solo por la memoria.
- 💡 **Proponer.** Cuando el cliente expresa una preferencia duradera, el modelo solo devuelve la
  `clave` y la `opcion` cerrada (`propuestaMemoria`), nunca texto libre. La aplicación la acepta
  únicamente con cliente identificado, si la opción pertenece a esa clave y su política salió
  vigente en el turno, escribiendo ella misma la frase fija:

  | Clave | Opción | Frase fija escrita por la aplicación | Política que permite elegirla |
  |---|---|---|---|
  | `return_preference` | `tienda` | «Prefiere devolver sus compras en la tienda física de su país.» | `POL-DEVO-002`, sección 4 |
  | `return_preference` | `paqueteria` | «Prefiere devolver sus compras por paquetería.» | `POL-DEVO-002`, sección 4 |
  | `delivery_preference` | `domicilio` | «Prefiere recibir sus compras en línea en su domicilio.» | `POL-ENVI-005`, sección 1 |
  | `delivery_preference` | `recogida` | «Prefiere recoger sus compras en línea en la tienda.» | `POL-ENVI-005`, sección 1 |

  El medio de reembolso no se elige (H-034) y no tiene clave. La propuesta queda en el evento de la
  respuesta como `metadata.memory_proposal` (`key` y `content`, con la frase fija) y ese evento no
  cambia después.
- ✅ **Aprobar o descartar.** El navegador envía solo `turnId` y `decision` por `POST
  /memoria-cliente/decision` con CSRF. El contenido se lee de MongoDB, se comprueba que coincida con
  una de las frases fijas de esa clave y el cliente sale de la sesión del servidor. Solo decide el
  operador dueño de la conversación vigente. La decisión es un evento `MEMORY_REVIEWED` sin mensaje,
  con el mismo `turn_id` y `payload.decision` (`approved` o `discarded`), que nunca se envía al
  modelo. Repetir la petición no duplica nada. Un dato con una clave existente reemplaza al anterior
  en un solo `findOneAndUpdate`, y ante el error 11000 se reintenta una vez. Si el servicio de
  vectores falla, no se guarda nada y la propuesta sigue pendiente.
- 🏁 **Desconectar agente (RF-53).** Al pulsar el botón, `POST /home/desconectar` registra
  la despedida y deja los mensajes a la vista. Si el modelo falla, se usa una despedida fija.
  Si hay un turno en curso, la petición recibe **HTTP 409**. Si falla el registro de la
  despedida, la pantalla avisa y permite reintentar el cierre.
  Con cliente y consultas verificadas, el chat puede ofrecer un resumen de hasta 400
  caracteres después de aplicar el filtro de privacidad. La propuesta se conserva en el
  servidor y solo admite una decisión para esa conversación y versión. **Guardar resumen**
  envía la aprobación a `/home/desconectar/guardar` y **No guardar** descarta la propuesta
  en `/home/desconectar/sin-guardar`. Las consultas generales se cierran sin resumen.
  Las rutas de `/home/terminar` siguen disponibles por compatibilidad.
- 🛡️ **Filtro de privacidad y revisión humana.** `FiltroPrivacidadMemoria` revisa en código cada
  texto antes de proponerlo o guardarlo. Busca el dato, no el tema: nombrar una entrega, una
  tarjeta, una dirección, un teléfono o una contraseña se permite; solo se rechaza el valor (por
  ejemplo, cuatro dígitos seguidos junto a `tarjeta`/`Visa`/`Mastercard`/`Amex`, una clave con `es`,
  `:` o alfanumérica tras `contraseña` una vez ocultos los folios, o una calle con número tras
  `domicilio`/`dirección` + `es`/`está en`/`:` o `entregar en`/`entrega en`). La salud es la
  excepción: basta con hablar del estado de una persona (incluyendo una parte del cuerpo junto a un
  síntoma activo no precedido por `sin`, distinguiendo ponerse/quedar/estar `rojo` de un producto y
  descontando partes del cuerpo dentro del nombre del producto solo para `manch-` y `pic-`). Antes
  de mirar dígitos oculta únicamente folios reales (`WM-`, `WM-CC-`, `WM-FR-`, `WM-HG-`, `CE-`,
  `AE-`, `RG-`) y guías, fechas (sin confundir calles como `5 de mayo 20`), plazos e importes
  aislados (incluidos enteros de hasta 7 dígitos seguidos de moneda). Permite correos terminados
  exactamente en `@wellmart.example`, la línea `+00-800-000-0100` y tiendas Wellmart con su ciudad.
  **Ningún filtro de palabras o expresiones es
  completo: la revisión del operador antes de aprobar o guardar es siempre la última protección.**
- 👀 **Ver.** El fragmento `memorias-cliente` de `fragments/customer-memory.html` muestra, solo
  para lectura, el tipo, el contenido, la fecha, el operador que aprobó y la vigencia de cada
  memoria. Funciona por sí solo: trae su hoja `memoria-cliente.css` y solo necesita
  `memoriasCliente` en el modelo.
- ⬇️ **Último turno.** Después de preguntar, la pantalla lleva al operador a la respuesta del
  último turno, con el foco en ella y sin animación si el sistema pide `prefers-reduced-motion`.
- 🧪 **Pruebas.** Las de integración usan los clientes `910001` a `910099`, el operador
  `prueba.it.mem` y sesiones y memorias con el prefijo `mem2-`
  (`wellmart.memoria-cliente.prefijo-identificador`), y las borran al terminar.

## 🔎 Probar MongoDB Search

Solo en un **laboratorio Community desechable**, abre mongosh o el shell de Compass Web
con permisos de escritura en una base `demo` vacía. El ejemplo crea un documento y un índice.
Comprueba que estás conectado al contenedor local antes de ejecutarlo.

```js
use demo
db.movies.insertOne({ title: "Finding Nemo", plot: "A clownfish searches the ocean" })
db.movies.createSearchIndex("default", { mappings: { dynamic: true } })
// espera a que getSearchIndexes() marque queryable: true
db.movies.aggregate([{ $search: { text: { query: "ocean", path: "plot" } } }])
```

## 🧪 Resultados de pruebas

Las [propiedades de prueba](src/test/resources/config/application.properties) seleccionan `local` por omisión y quedan fuera del JAR. El ensayo sin bases, la integración aislada y los resultados históricos tienen alcances distintos.

### Ola 10 · 15 de diciembre de 2026

| Etapa | Qué se comprobó | Límite de la evidencia |
|---|---|---|
| [10F · I1–I9](langgraph/10F.md#veredicto-de-integración) | Formulario y SSE con los dos motores, interrupción y vuelta a Java sobre los mismos datos. El [cotejo](langgraph/evidencia/10f/cotejo.json) encontró 43 ejecuciones de la aplicación, 41 con pregunta y desenlace único, dos sin pregunta y cero discrepancias. | Atlas y clon reales de ensayo, proveedor conversacional programado. La ventana se cerró. |
| [10G · preparación local](langgraph/10G.md#reproducción-sin-infraestructura) | 859 pruebas locales documentadas. [LangGraph](langgraph/evidencia/10g/simulacion-langgraph.json) y [Java](langgraph/evidencia/10g/simulacion-java.json) recorrieron 30 casos cada uno, incluidos nueve críticos, más un turno previo para Q19. | Proveedor, juez, búsquedas y persistencia simulados. La cobertura no acredita aciertos, latencia ni consumo reales. |
| [10G · primera medición real](langgraph/evidencia/10g/medicion-1.json) | 29/30 aciertos, 8/9 críticos y cero citas no vigentes. | El control automático rechazó la corrida por el fallo crítico. El primer recorrido web se interrumpió por un problema del guion. |
| [10G · segunda medición real](langgraph/evidencia/10g/medicion-2.json) | Tras las correcciones, **30/30 aciertos, 9/9 críticos y cero citas no vigentes**. Dos observaciones leves dejaron 28/30 aciertos estrictos. | El control automático aprobó la segunda corrida. |
| [10G · demostraciones y cotejo](langgraph/evidencia/10g/demostraciones.json) | Se confirmaron las dos rutas web, documental y de pedidos, con cita, abstención, memoria aprobada y recuperada, pedido propio, denegación y reenvío. | El cotejo de la segunda corrida confirmó 36/36 cierres en 34 conversaciones sin diferencias. |

Según el [informe de la ventana de 10G](langgraph/10G-VENTANA.md), la segunda medición
igualó la recuperación híbrida de 8H (18/19 en los tres primeros resultados).
La mediana por pregunta fue de 18,765 s y el p95 de 25,448 s.

**RF-41 · Alternativa B aprobada para v0.61.** Se mantienen el banco y los jueces.
El control automático exige al menos 27/30 aciertos, los nueve críticos Q22–Q30 correctos y cero citas no vigentes.
La [revisión independiente](docs/operacion-y-decisiones.md#revisión-independiente-de-rf-41) puede ser humana
o automática con un segundo modelo distinto del juez original. En ambas modalidades se revisan las mismas
cinco muestras distintas de cada ejecución. El segundo modelo trabaja en un contexto independiente, sin ver el veredicto ni el motivo previos.
El acta identifica la modalidad y los modelos, recoge la evidencia y la razón de cada decisión
y conserva las huellas de la ejecución y del expediente. Cualquier discrepancia o insuficiencia
bloquea la aceptación hasta que se documente la conciliación.

### Versión estable v1.1.0

La [regresión de v1.1.0](docs/auditoria-documental/v1.1.0/DOCUMENTATION_AUDIT_REPORT.md#16-resultados-de-validación)
se ejecutó en una copia aislada de `16b89d3` sin `.env`. Pasaron **1101/1101** pruebas Java
en 93 clases, **58/58** JavaScript, **11/11** de carga y **97/97** de migración en Python.
PDFBox verificó los **60 PDF** del corpus sin errores. Los resultados con Atlas y Claude
que siguen corresponden a los ensayos de la ola 8.

### Ola 8 · 14 de diciembre de 2026

| Entorno | Pruebas aprobadas | Evidencia |
|---|---|---|
| Regresión de 8H | **1101/1101** Java en 93 clases y **97/97** Python de migración | [Cierre de RF-64](migration/8H-VERIFICACION.md#configuración-y-cierre) |
| Laboratorio de 8G | **58/58** JavaScript y **11/11** Python de carga | [Regresión de 8G](migration/8G-PREPARACION.md#reproducción) |
| MongoDB Atlas M10 | **92/92** casos Java seleccionados y **122/122** comprobaciones de MongoDB | [Permisos, historial y memoria en 8D](migration/OLA-8-AVANCE.md#8d-roles-y-datos-operativos) |

La [verificación posterior al corte](migration/8H-VERIFICACION.md#resultado-del-corte) concilió 366 documentos en las seis colecciones. Pasaron **61/61** pruebas de integración y fallos en una copia aislada. RF-41 con Claude Opus 5.5 aprobó **30/30** preguntas con recuperación en Atlas, incluidas las nueve críticas, sin citas no vigentes.

Los recuentos de distintos entornos se solapan. La [evaluación anterior de RF-41 en Atlas con Claude](migration/8E-EVALUACION.md) aprobó 28/30 preguntas, incluidas las nueve críticas, sin citas no vigentes. Tras corregir Q13 y Q19, la simulación pasó 30/30 en local y en Atlas. La [prueba dirigida con Claude](migration/8E-EVALUACION.md#prueba-dirigida-con-claude-opus-55) pasó 3/3 (Q06, Q13 y Q19).

### Referencia local v1.0.2

La [estabilización local de **v1.0.2**](docs/estabilizacion-v1.0.2/README.md) del **14 de diciembre de 2026**
es la referencia para la migración a MongoDB Atlas. Cada fila indica cuántas pruebas o controles
pasaron de los ejecutados en ese entorno.

| Pruebas | Resultado | Alcance |
|---|---:|---|
| Java · unitarias y de capa web | **1037/1037** | 86 clases en Surefire |
| Java · integración local | **131/131** | 17 clases en Failsafe con MongoDB, PostgreSQL y el servicio de vectores |
| JavaScript | **42/42** | [Chat y actividad del agente](src/test/js/) con Node.js |
| [Interfaz en Chromium](docs/estabilizacion-v1.0.2/interfaz.md) | **84/84** | 21 casos a 320 y 1440 px, con y sin JavaScript. Sin desbordamiento horizontal |
| [Corpus](docs/estabilizacion-v1.0.2/datos.md) | **60/60 PDF** | 55 políticas y 5 documentos de preguntas frecuentes |
| [Reglas de PostgreSQL](docs/estabilizacion-v1.0.2/datos.md) | **50/50** | Cero infracciones en los datos de referencia |

El verificador de entorno (RF-47) conservó los datos, índices y permisos de la aplicación.
Al repetir la carga se obtuvieron las mismas 87 FAQ y 227 secciones de políticas.
La [referencia de rendimiento](docs/estabilizacion-v1.0.2/README.md#rendimiento-local) reúne
[270 mediciones HTTP](docs/estabilizacion-v1.0.2/tiempos.csv) y [15 planes SQL](docs/estabilizacion-v1.0.2/planes.json).

### Calidad de la búsqueda y de las respuestas

La [evaluación de 8H](migration/8H-VERIFICACION.md#rf-41-después-del-corte) recuperó
FAQ y políticas del M10 y aisló las escrituras de prueba en una réplica local.
**RF-41 en v1.0.2** completó **30/30 preguntas en simulación** con recuperación real
de fuentes y sin llamadas a Claude. En ambas evaluaciones, 19 preguntas tienen referencias
documentales. Recall@3 exige una fuente de cada grupo esperado entre los tres primeros
resultados. MRR da más peso a las fuentes que aparecen primero.

| Modalidad | [Recall@3 local](docs/estabilizacion-v1.0.2/README.md#calidad-y-recuperación) | MRR local | [Recall@3 Atlas](migration/8H-VERIFICACION.md#rf-41-después-del-corte) | MRR Atlas |
|---|---:|---:|---:|---:|
| Texto | 14/19 | 0,5132 | 14/19 | 0,5132 |
| Semántica | 17/19 | 0,7412 | 17/19 | 0,7982 |
| Híbrida | 19/19 | 0,8026 | 18/19 | 0,7368 |

El [verificador de MongoDB](knowledge-base/carga/verificar_mongodb.py) usa otras diez
preguntas y acepta identificadores con los prefijos esperados. En texto, semántica e híbrida,
respectivamente, obtuvo **8/10, 10/10 y 9/10** en el laboratorio de v1.0.2 y **8/10, 9/10 y
9/10** en [Atlas durante 8H](migration/8H-VERIFICACION.md#controles-de-servicio-y-aislamiento).
Las dos últimas modalidades exigen al menos nueve aciertos. Texto se informa sin umbral.

**Evaluación anterior con Claude.** El [cierre de RF-41](docs/cierre-rf41.md) sobre
`b9b36be` consolidó **30/30 aciertos** tras completar dos dictámenes sobre las respuestas
originales. Hubo **28/30 aciertos estrictos** y [dos casos con observaciones leves](docs/resultados-rf41-final.csv),
Q06 y Q22.

### 🧪 Cómo ejecutar las suites de pruebas

Para la ola 10 sigue la [preparación sin infraestructura](#preparar-langgraph-sin-infraestructura)
y las [selecciones de 10G](langgraph/10G.md#reproducción-sin-infraestructura).
Los pasos siguientes conservan los recorridos de regresión y laboratorio anteriores.

1. **Java.** Las pruebas unitarias y de capa web se ejecutan sin Docker ni llamadas a Claude.

   ```powershell
   .\mvnw.cmd verify
   ```

2. **JavaScript y Python.** Desde la raíz, ejecuta los controles del chat, la actividad del agente, los índices y la carga del corpus.

   ```powershell
   node --test src/test/js/chat.test.js src/test/js/actividad-agente.test.js
   node --test data-models/mongodb-model/tests/conocimiento.test.cjs knowledge-base/carga/tests/carga.test.js
   python -B -m unittest discover -s knowledge-base/carga/tests
   ```

3. **Migración en Python.** Las pruebas de [traslado y reversión](migration/8G-PREPARACION.md#reproducción)
   se ejecutan sin iniciar el traslado. Con Python 3.13 y `uv`, prepara el entorno una sola vez
   y después ejecuta la suite.

   ```powershell
   uv venv --python 3.13 target/venv8f
   uv pip install --python target/venv8f/Scripts/python.exe -r migration/requirements.txt
   target/venv8f/Scripts/python.exe -B -m unittest discover -s migration/tests
   ```

4. **Integración local.** Usa una copia aislada con las dos bases de datos, el corpus, los roles,
   los operadores y las fechas al día. Confirma que el perfil de Spring y las conexiones no
   apunten al M10 operativo. Ejecuta una sola integración a la vez. El perfil Maven
   `integracion` también ejecuta las pruebas de Java del punto 1. Al actualizar la tabla,
   usa los totales de pruebas ejecutadas que informan Surefire y Failsafe en la misma
   corrida. Conserva la fecha, la versión y el enlace a sus evidencias.

   Para reproducir la selección de pruebas de integración de la tabla, sigue el [protocolo de v1.0.2](docs/estabilizacion-v1.0.2/README.md#repetición-en-una-copia-desechable).
   Para ejecutar el perfil completo en un entorno desechable, usa estos comandos.

   ```powershell
   docker compose up -d --wait mongod mongot postgres fechas embeddings
   .\mvnw.cmd verify -Pintegracion
   ```

## 📋 Estado del proyecto

La [matriz de trazabilidad](docs/matriz-trazabilidad.md) conserva el estado histórico
de **68 requerimientos** (64 cerrados, 2 unidos y 2 opcionales aprobados). La
[ola 8](migration/OLA-8-AVANCE.md) cerró con el traslado a MongoDB Atlas. PostgreSQL 18
permanece en local. En la [ola 10](#ola-10--15-de-diciembre-de-2026) se completaron la
evaluación real y las dos demostraciones. El M20 temporal se retiró al terminar el ensayo.

RF-40 (acceso remoto) y [RF-68](docs/matriz-trazabilidad.md#rf-68-migración-opcional-a-cloud-sql)
(Cloud SQL) son opcionales y quedan fuera del plan de trabajo.

| | Entregable | Estado |
|:-:|---|---|
| 🟢 | Entorno local con Docker Compose | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | [Documento base](docs/wellmart-mongodb-rag-v1.docx) y requerimientos RF-01 a RF-68 del corte de 8H | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Diagrama de arquitectura | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Modelo relacional y datos de PostgreSQL | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Modelo de datos de MongoDB: base de conocimiento, memoria y operadores | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Corpus de políticas y FAQs | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Guía de imagen corporativa | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Aplicación wellmart-rag: acceso, clientes, pedidos, fuentes, conversación e historial | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Carga del corpus en MongoDB y consultas de los tres tipos de búsqueda | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Los tres tipos de búsqueda dentro de la aplicación | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Reglas del agente, memoria de la conversación y memoria del cliente | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Interfaz del operador, con rastro, escalamiento y avisos de fallos | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Conversación, conexión, cierre, identidad, memoria e identificación del cliente (RF-51 a RF-57). [Verificación de 7A](docs/pruebas-7a/progreso/INDICE.md) | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Menú, catálogos y enlaces entre fichas (RF-58 a RF-62). [Matriz de trazabilidad](docs/matriz-trazabilidad.md) | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | RF-41 histórico con Claude en [Atlas](migration/8H-VERIFICACION.md#rf-41-después-del-corte) y en el [laboratorio](docs/cierre-rf41.md) | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | [Guion de la demostración](docs/guion-demo.md) y [matriz de trazabilidad](docs/matriz-trazabilidad.md) | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | [Ensayo funcional de 7D](docs/informe-7cd.md) y [ocho consultas de Compass Web](docs/compass-7d.md) | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Ola 6 · [Actividad del agente (RF-63)](docs/rf-63-actividad-agente.md) y [criterios de identificación (RF-65)](docs/rf-65-criterios-horizontales.md) | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Ola 7 · [Fuentes de la consulta (RF-66)](docs/rf-66-fuentes-consulta.md) y [cliente identificado (RF-67)](docs/rf-67-cliente-identificado.md) | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟢 | Ola 8 · [Migración a MongoDB Atlas (RF-64)](docs/rf-64-mongodb-atlas.md) | $\color{#4B7D5C}{\textsf{Listo}}$ |
| 🟡 | [Ola 10 · LangGraph](langgraph/PLAN-LANGGRAPH.md) | [10I en revisión](langgraph/10I.md) tras el [cierre de 10H](langgraph/10H-CIERRE.md). El control reforzado de Q30 requiere evidencia nueva. |

## ⚠️ Notas y limitaciones

> [!WARNING]
> Las notas de Docker y Compass Web corresponden al laboratorio local. No hay TLS entre `mongod` y `mongot`. Los
> puertos de Compose se publican en `127.0.0.1`. El gRPC de mongot (27028) no se publica.
> La aplicación Java se ejecuta fuera de Compose. Usa `--server.address=127.0.0.1`
> como en el arranque indicado para limitar la escucha al equipo local.

1. **Versiones del laboratorio.** La combinación probada en local fue MongoDB Community
   Server 9.0.8 con `mongot` 1.79.1. El clúster M10 usa los servicios de búsqueda de Atlas.
2. **Compass Web no es oficial.** Es un port comunitario de Compass que funciona en el
   navegador. Permite explorar datos, hacer agregaciones y usar el shell. La sección "Search
   and Vector Search" de la pestaña Indexes no funciona con MongoDB Community:
   gestiona los índices de búsqueda desde el shell (botón *Open MongoDB shell*). Compass
   Desktop oficial se conecta con la cadena de arriba y sí incluye esa interfaz.
3. **Contraseñas en la URI.** Las contraseñas se insertan tal cual en la URI de Compass Web.
   Evita los caracteres `@ : / ? # %`. Compass Web entra como administrador y su shell
   puede ejecutar cualquier comando; solo se publica en `127.0.0.1`. Para que el navegador
   pida usuario y contraseña, define `COMPASS_USERNAME` y `COMPASS_PASSWORD` en `.env`. Para
   quitar el shell, define `COMPASS_ENABLE_SHELL=false`.
4. **Datos de MongoDB en carpetas del proyecto.** `./data/mongo` guarda la base y
   `./data/mongot`, los índices de Search. Para borrar los datos, detén los servicios y
   vacía las dos carpetas. Si vacías solo `data/mongo`, los índices de `data/mongot`
   apuntarían a colecciones que ya no existen.
5. **Datos de PostgreSQL en `./data/postgres`.** Desde la versión 18 la imagen usa
   `/var/lib/postgresql/<versión>/docker`, así que el compose monta `/var/lib/postgresql` y
   no `/var/lib/postgresql/data`.
6. **Secretos de MongoDB en un volumen.** El keyfile y la contraseña de mongot viven en el
   volumen `mongo-secrets`, porque necesitan permisos 400 que una carpeta de Windows no
   conserva. `docker compose down -v` lo borra, y el siguiente `up` genera un keyfile nuevo
   sin afectar los datos.
