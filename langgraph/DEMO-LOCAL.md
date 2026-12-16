# Demostración local de Wellmart con LangGraph

Esta guía sirve para volver a abrir la demo en el equipo ya preparado. El clúster
`bigcluster-langgraph` del proyecto `02-PRJ-SA-LANGGRAPH` permanece encendido
al cerrar la aplicación.

## Arranque

### Con el archivo privado de la raíz

En este equipo, el lanzador puede validar la identidad del M20 con el estado
local de Terraform sin una consola de aprovisionamiento abierta. Requiere
Docker Desktop, Ubuntu WSL2, clases compiladas y el operador existente
`demo.langgraph`. Mantén el archivo `.env` fuera de Git. El archivo
`application.yml` es compartido y contiene las referencias de configuración.

| Variable de `.env` | Uso |
|---|---|
| `MONGODB_ATLAS_PASSWORD` | Contraseña de base de datos de `wellmart_app` en el M20. Obligatoria para iniciar. |
| `ANTHROPIC_API_KEY` | Clave de Anthropic para iniciar el servicio de chat. |
| `WELLMART_DEMO_PASSWORD` | Opcional. Si se deja vacía, se pide por consola para verificar el login. |
| `MONGODB_ATLAS_SETUP_PASSWORD` | Solo para los recorridos E2E. Contraseña de base de datos de `ola10_setup`. Déjala vacía fuera de las pruebas. |

Usa una línea por variable, sin comillas. El supervisor `--env` acepta las
contraseñas de base de datos literales o codificadas para URI. Para incluir
una secuencia literal como `%40`, codifica el signo de porcentaje como `%25`
y codifica todos los caracteres reservados una sola vez. Escribe la clave
de Anthropic y la del operador tal cual. La cuenta de servicio de Terraform
es independiente de estos usuarios. Si se perdieron las contraseñas efímeras
al cerrar la sesión que creó el clúster, habrá que restablecerlas en Atlas
antes de iniciar. Editar `.env` no modifica las credenciales de Atlas.
Si el M20 devuelve el código 18, verifica la correspondencia entre cada
contraseña y su usuario de base de datos. El supervisor genera el acceso
de lectura de PostgreSQL en memoria.

Desde una consola de PowerShell en la raíz, ejecuta

```powershell
.\langgraph\.venv\Scripts\python.exe -I -B .\langgraph\demo_local.py --env
```

Mantén abierta la ventana. Para los dos recorridos con consumo de Anthropic
descritos más abajo, una vez en estado `LISTA`, se pueden usar estos comandos
en lugar de las solicitudes a la consola de Terraform. Ejecuta cada uno una
sola vez por supervisor y revisa el informe antes del siguiente.

```powershell
.\langgraph\.venv\Scripts\python.exe -I -B .\langgraph\demo_e2e.py --env
.\langgraph\.venv\Scripts\python.exe -I -B .\langgraph\demo_e2e.py --env --clientes
```

### Con la sesión de aprovisionamiento abierta

Antes del primer arranque, comprueba si existe `data/postgres/18`. Si falta,
[restaura el clon](#respaldo-y-recuperación) antes de iniciar los servicios.
Si ya existe, conserva los datos y continúa con el arranque habitual.

1. Comprueba que Docker Desktop y WSL (Ubuntu) están disponibles. Mantén abierta
   la sesión de Atlas. Si ya ves **Wellmart | Demo local LangGraph**, pasa al
   paso 3.
2. Desde la raíz del repositorio, en otra ventana de PowerShell sin elevar, ejecuta

   ```powershell
   powershell.exe -NoProfile -File .\langgraph\terraform\solicitar.ps1 -Operacion run -Bloque aplicacion
   ```

   `OLA10 RUN_OK` confirma que se lanzó el supervisor. Espera a que habilite los
   campos. El supervisor comprueba el destino contra Terraform, el corpus, la
   compilación de la aplicación y las dependencias. Cada supervisor reserva
   su archivo de estado para evitar que otro proceso lo reemplace.
3. Introduce la clave de API de Anthropic y la contraseña de `demo.langgraph`
   en los campos ocultos. La primera vez elige una contraseña de al menos 12
   caracteres y hasta 72 bytes UTF-8. En los siguientes arranques usa la misma.
   El supervisor solo guarda el hash BCrypt en Atlas y conserva la cuenta entre
   sesiones. Una contraseña distinta no reemplaza la anterior.
4. Pulsa **Iniciar aplicación**. El supervisor usa el Compose de la raíz para
   iniciar PostgreSQL 18 y fechas. Comprueba el clon antes de
   generar en memoria la clave de lectura de Java e inicia LangGraph.
   Espera la confirmación del inicio de sesión y
   abre [Wellmart](http://127.0.0.1:8081/login). Las consultas al asistente usan
   la API real y pueden generar cargos. Si el supervisor indica que falta confirmar
   el acceso al modelo, el inicio de sesión por sí solo no acredita ese acceso.

En esta modalidad, `.env` solo necesita el destino y los perfiles `atlas,ola10`.
Mantén los secretos fuera del chat y de los comandos. Para consultar la
etapa actual sin exponer credenciales, lee `target/ola10-demo-estado.json`.

La aplicación usa el puerto 8081, el clon aislado en 55432 y el canal mTLS en 8765. Todos escuchan en la interfaz local.
Para una nueva demo persistente, antes del aprovisionamiento se puede definir
`proteger_cluster = true` en el archivo local ignorado
`langgraph/terraform/demo.auto.tfvars`. El operador bloquea la baja al detectar
protección en el estado o en Atlas. No admite cambios arbitrarios del clúster.

## Servicios propios

El proyecto Compose `wellmart-roc-atlas` tiene sus propios contenedores y red.
El supervisor no consulta ni administra `mongodb-search`. MongoDB sigue en Atlas.
PostgreSQL 18 guarda la base `wellmart_ola10` en el montaje de directorio
`./data/postgres:/var/lib/postgresql`. El contenedor usa
`PGDATA=/var/lib/postgresql/18/docker`, que corresponde a
`data/postgres/18/docker` en el equipo.

Quedan retirados los volúmenes `wellmart-roc-ola10_pgdata` (ensayo de 10B)
y `wellmart-roc-atlas_pgdata` (montaje anterior de la demo), así como las
carpetas `data/embeddings`, `data/mongo` y `data/mongot` del laboratorio local.

El servicio `fechas` solo tiene acceso al socket Unix del PostgreSQL de esta
demo. Ejecuta `06-actualizar-fechas.sql` al arrancar y cada hora. Toma el día de
Ciudad de México y conserva el límite del 31 de mayo de 2027 de la promoción.
La comprobación de arranque admite los cambios de fechas previstos y compara
el resto de los datos con la firma guardada al restaurar.

Para comprobar solo la infraestructura local desde la raíz, con Docker Desktop
activo, ejecuta

```powershell
docker compose --env-file .env.example up -d --wait
docker compose --env-file .env.example ps
docker compose --env-file .env.example down
```

Estos comandos no necesitan credenciales de Atlas. El supervisor también puede
arrancar los servicios directamente. El único puerto publicado por Compose es 55432.
Evita ejecutar al mismo tiempo el ensayo histórico de 10B,
que reservaba el mismo puerto de PostgreSQL.

## Embeddings automáticos en Atlas

El M20 usa `autoEmbed` con `voyage-4` para `faq.content`, `policy.content`,
`session.metadata.title` y `customer_memory.content`. La aplicación envía
`query.text` a Atlas. Los filtros de cliente y vigencia se aplican dentro
de la búsqueda y al comprobar los resultados. El perfil Atlas funciona sin GGUF
ni servidor local de embeddings.

Los índices se actualizan de forma asíncrona. Una preferencia recién aprobada
puede tardar unos segundos en aparecer en una consulta semántica. La prueba
`clientes-e2e` espera su indexación antes de abrir el siguiente turno.

**El M20 actual ya está migrado.** Solo para una instalación anterior del mismo
proyecto, con la aplicación cerrada y la sesión local de Atlas disponible,
el siguiente bloque actualiza las definiciones existentes y hace opcional el
vector histórico de memoria. Conserva los documentos, las restricciones y el TTL.

```powershell
powershell.exe -NoProfile -File .\langgraph\terraform\solicitar.ps1 -Operacion prepare -Bloque autoembed
```

Para verificar con las clases de prueba compiladas y el classpath de la demo,
usa el siguiente bloque. Crea una sesión y una preferencia sintéticas, comprueba
búsqueda semántica, híbrida, aislamiento y caducidad, y retira esos dos registros.
Usa la inferencia de Atlas sin llamar a Anthropic. Los informes locales son
`target/atlas-autoembed.json` y `target/atlas-autoembed-prueba.json`.

```powershell
powershell.exe -NoProfile -File .\langgraph\terraform\solicitar.ps1 -Operacion run -Bloque probar-autoembed
```

La comprobación del 15 de diciembre de 2026 conservó las 41 sesiones existentes
y verificó siete índices de búsqueda y tres TTL. La consulta de prueba alcanzó
0.849 para el título y 0.721 para la preferencia. Los umbrales siguen en 0.69
y 0.66, respectivamente. Esta comprobación puntual no recalibra los umbrales
sobre el banco completo de consultas.

## Respaldo y recuperación

Ejecuta los comandos desde la raíz en PowerShell. Cada respaldo guarda una
instantánea del esquema `retail` en un archivo `.dump` y sus controles en un
`.json` del mismo nombre. Conserva ambos en `data/backups/`, fuera de Git.
Guarda otra copia del par fuera del equipo para poder recuperarte si falla el disco.

### Respaldar el clon de la demo

Con **el PostgreSQL propio encendido**, ejecuta el comando antes de cerrar
la demo o de bajar los servicios de Compose.

```powershell
python.exe -B langgraph/pg/respaldo.py exportar-local
```

La instantánea refleja el estado de `wellmart_ola10` en ese momento, incluidos
los cambios locales. El par lleva el prefijo `wellmart-ola10-` y la fecha y hora UTC.
El clon funciona de forma independiente del proyecto hermano.

### Restaurar en un destino nuevo

Con los servicios de destino detenidos, comprueba que **no exista
`data/postgres/18`**. El script acepta `data/postgres/` ausente, vacío o con
solo `.gitkeep`. Si contiene otros archivos o carpetas, conserva el destino y
revisa su contenido antes de continuar. Para reanudar una demo ya preparada basta con el [arranque](#arranque).

Copia el par de confianza a `data/backups/` del destino. Si falta la imagen,
descárgala con `docker pull postgres:18.7`. En el comando siguiente sustituye
`<ruta>` por la ruta real del `.dump` entre comillas. El script busca el
`.json` junto a él.

```powershell
python.exe -B langgraph/pg/respaldo.py restaurar <ruta>
```

La restauración comprueba el SHA-256 del archivo y compara los datos restaurados,
incluidas las fechas, con la instantánea. Recupera datos, vistas, índices,
restricciones y secuencias, y crea su propio lector sin importar roles ni permisos
del origen. Espera la confirmación antes de arrancar. Si falla, revisa el destino
antes de reintentar. El arranque normal no carga datos de ejemplo.

### Respaldo opcional del proyecto hermano

Solo si necesitas una instantánea de `wellmart.retail` del proyecto hermano
`mongodb-search`, con su PostgreSQL encendido, ejecuta

```powershell
python.exe -B langgraph/pg/respaldo.py exportar
```

Esta operación lee el origen y genera un par `wellmart-AAAAMMDDThhmmssZ.dump`
y `wellmart-AAAAMMDDThhmmssZ.json`. No sincroniza
las bases ni forma parte del arranque o del respaldo habitual de la demo.

## Prueba opcional con consumo de Anthropic

Con la demo en estado `LISTA`, el siguiente comando abre Chromium con un operador
temporal, conecta una conversación sin cliente identificado y envía Q01 y Q02
del banco de evaluación. El saludo y las respuestas pueden generar cargos.
Ejecuta el comando solo cuando quieras hacer una nueva prueba de pago.

```powershell
powershell.exe -NoProfile -File .\langgraph\terraform\solicitar.ps1 -Operacion run -Bloque aplicacion-e2e
```

El guion verifica los eventos SSE, las citas, la recarga y el cierre en Atlas.
Retira el operador temporal y deja el historial sintético sujeto a la caducidad
de la aplicación. El informe local `target/demo-e2e-<pid>.json` contiene controles
y tiempos, sin credenciales ni texto de la conversación. Las rondas no miden
tokens ni el importe facturado. El guion evita repetir el envío en el mismo
proceso del supervisor. Ante un fallo, revisa primero la evidencia existente.

### Pedidos y memoria personalizada

Con autorización de consumo y la demo en estado `LISTA`, se puede ejecutar
el recorrido de clientes por separado. Reserva los clientes sintéticos 2 y 10
para la prueba. Ambos deben empezar sin memorias.

```powershell
powershell.exe -NoProfile -File .\langgraph\terraform\solicitar.ps1 -Operacion run -Bloque clientes-e2e
```

Dos operadores temporales prueban en paralelo la aprobación y el descarte.
En una conversación nueva, el primer operador comprueba el pedido `WM-0011`
y la preferencia aprobada. En otra pestaña busca por título la conversación
de aprobación en modo semántico e híbrido. Ambos resultados deben incluir
el enlace de la sesión exacta. Después cambia al otro cliente y verifica
que el asistente deniegue el acceso y que el reenvío no duplique el turno.

El guion comprueba el origen de la preferencia y retira únicamente el documento
de prueba. Al finalizar, revisa `target/clientes-e2e-<pid>.json`. Los campos
`ok`, `retirada` y `estado_inicial` deben ser verdaderos. Para los índices
de memoria e historial comprueba también `autoembed`, `historial_autoembed`,
`historial_semantica` e `historial_hibrida`. Los cuatro hilos
sintéticos permanecen sujetos a la caducidad de la aplicación. Ante una
interrupción, comprueba el estado de las sesiones y la memoria en Atlas antes
de reintentar. Evita el borrado por cliente, que también elimina su historial.

## Validación previa al merge

El [procedimiento de 10J](10J.md) incluye dos controles adicionales. El bloque
`rf33` utiliza exclusivamente datos temporales y comprueba el aborto y la
eliminación selectiva en Atlas. El bloque `revision10j` requiere una ventana
sin conversaciones activas, vuelve a pedir las dos credenciales en memoria
y pausa la aplicación local para evaluar el banco completo con Anthropic.
Espera la reapertura de la demo antes de usar el navegador. El clúster permanece
encendido durante el relevo.

## Cierre y reinicio

Mantén abierta la ventana de la demo durante las pruebas. Para finalizar, pulsa
**Detener demo y restaurar servicios** y espera a que el supervisor confirme la
restauración. El supervisor cierra la aplicación y retira los contenedores
que creó. Mantiene los servicios propios que ya estaban activos y conserva
los datos de PostgreSQL. Evita reiniciar Docker durante el cierre.

La identidad temporal para la comunicación segura con LangGraph dura siete días
desde el arranque de los servicios locales. Para renovarla, cierra y vuelve a
abrir la demo. Si se perdió la sesión de Atlas, revisa el acceso al M20 existente
antes de reiniciar. No hace falta eliminar el clúster.
