# Modelo de datos de MongoDB — operadores de Wellmart ROC

Base `wellmart` en MongoDB Atlas (`cluster-gcp-mx.dehxap.mongodb.net`). Una colección: `usuario` (en minúsculas), con los operadores que inician sesión (RF-29 y RF-38).

La base de conocimiento está en [MODELO-DATOS-MONGODB.md](MODELO-DATOS-MONGODB.md) y la
memoria, en [MODELO-MEMORIA-MONGODB.md](MODELO-MEMORIA-MONGODB.md).

Son los usuarios **de la aplicación**. Los usuarios **de MongoDB** (`wellmart_app` y los
demás) no están aquí: los crea [07-usuarios-y-roles.js](07-usuarios-y-roles.js).

## Colección `usuario`

Un documento por operador.

| Campo | Tipo | Oblig. | Notas |
|---|---|:-:|---|
| `_id` | ObjectId | sí | |
| `username` | texto | sí | Con lo que entra el operador. Único. De 3 a 64 caracteres: letras sin acento en minúsculas, números, punto, guion y guion bajo. Empieza con letra o número |
| `passwordHash` | texto | sí | Hash BCrypt con factor de costo 12, sin el prefijo `{bcrypt}`. Nunca la contraseña |
| `displayName` | texto | sí | Nombre que se muestra en pantalla |

```json
{
  "_id": "… ObjectId …",
  "username": "ana.operadora",
  "passwordHash": "… hash BCrypt de 60 caracteres …",
  "displayName": "Ana Operadora"
}
```

El documento es **cerrado**: el validador rechaza cualquier otro campo. Eso incluye un campo
`password` y el campo `_class` que Spring Data agrega por omisión.

## Relación con la memoria

El `username` es el dueño de cada conversación y quien aprueba cada memoria:

| Campo | Colección |
|---|---|
| `metadata.principal_name` | `session` |
| `metadata.approved_by` | `customer_memory` |

El diagrama con las cuatro colecciones es [modelo-memoria.html](modelo-memoria.html).

La aplicación convierte lo que escribe el operador a minúsculas y le quita los espacios de
los extremos antes de buscarlo. MongoDB no comprueba esta relación: si se borra un operador,
sus conversaciones siguen hasta que caducan.

## Índice

| Colección | Índice | Para qué |
|---|---|---|
| `usuario` | `usuario_username`: `username`, único | Encontrar al operador al entrar e impedir dos con el mismo nombre de usuario |

## Quién puede hacer qué

| Usuario de MongoDB | En `usuario` puede | Para qué |
|---|---|---|
| `wellmart_app` | Leer | Comprobar la contraseña al entrar |
| `wellmart_alta` | Leer, agregar y modificar | El alta de operadores (perfil `seed`) |
| `bigfito` (administrador en Atlas) | Todo | Crear la colección y borrar operadores |

La aplicación habitual solo lee `usuario`. El alta utiliza `wellmart_alta` en un proceso separado. En Atlas (`cluster-gcp-mx`) se combina `atlas,seed` con `MONGODB_ATLAS_ALTA_URI` (el modo histórico de Community usaba `local,seed` con `MONGODB_ALTA_URI`, aunque `docker-compose.yml` ya no levanta `mongod`). Nunca suministres la credencial de alta de Atlas al proceso habitual. Consulta [application-atlas.yml](../../src/main/resources/application-atlas.yml) y la [guía de operación y decisiones](../../docs/operacion-y-decisiones.md).

## Scripts

El script `09` elimina y recrea la base de prueba. Confirmar que `WELLMART_PRUEBA_DB`
designa una base desechable y exclusiva (por omisión `wellmart_prueba`) y usar `wellmart_pruebas`.

| Archivo | Qué hace |
|---|---|
| [08-operadores-coleccion-e-indices.js](08-operadores-coleccion-e-indices.js) | Crea la colección con su validador y su índice. Se puede repetir: no borra documentos. No da de alta a nadie |
| [07-usuarios-y-roles.js](07-usuarios-y-roles.js) | Da a `wellmart_app` la lectura de `usuario` y crea `wellmart_alta` |
| [09-prueba-operadores.js](09-prueba-operadores.js) | Prueba la colección en la base desechable `wellmart_prueba` y la borra |

```text
mongosh "<uri de administrador>" 08-operadores-coleccion-e-indices.js
mongosh "<uri>" 09-prueba-operadores.js
```

## Qué está comprobado y qué no

Comprobado en MongoDB Community 9.0.8, en un contenedor aparte y vacío:

- `08` se ejecuta dos veces sin error y no borra operadores.
- `09` pasa sus 20 comprobaciones con el usuario `wellmart_pruebas`.
- `wellmart_app` lee `usuario`, pero no puede agregar, modificar ni borrar.
- `wellmart_alta` lee, agrega y modifica. No puede borrar ni leer otras colecciones.

En la instalación inicial, `08` y `07` dejaron `usuario` vacía. El contenido depende de las
altas posteriores. El script `09` valida la forma de los hashes con datos simulados.
[OperadoresYAltaTests](../../src/test/java/cloud/bigfito/rag/service/acceso/OperadoresYAltaTests.java)
comprueba por separado la codificación BCrypt con contraseñas generadas durante la prueba.

## Construido después

- El alta de operadores (RF-38) y el inicio de sesión (RF-29) ya están programados y cerrados: `AltaOperadoresService` y `SeguridadConfig`.
