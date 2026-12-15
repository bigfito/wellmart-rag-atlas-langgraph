# Demostración local de Wellmart con LangGraph

Esta guía sirve para volver a abrir la demo en el equipo ya preparado, mientras
sigue abierta la sesión de PowerShell que aprovisionó el M20. El clúster
`bigcluster-langgraph` del proyecto `02-PRJ-SA-LANGGRAPH` permanece encendido
al cerrar la aplicación.

## Arranque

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
4. Pulsa **Iniciar aplicación**. El supervisor detiene los servicios activos del
   proyecto hermano e inicia el clon PostgreSQL 18, los embeddings locales y
   LangGraph. Espera la confirmación del inicio de sesión y
   abre [Wellmart](http://127.0.0.1:8081/login). Las consultas al asistente usan
   la API real y pueden generar cargos. Si el supervisor indica que falta confirmar
   el acceso al modelo, el inicio de sesión por sí solo no acredita ese acceso.

El archivo `.env` local define el destino y los perfiles `atlas,ola10`. Mantén
los secretos fuera de ese archivo, del chat y de los comandos. Para consultar la
etapa actual sin exponer credenciales, lee `target/ola10-demo-estado.json`.

La aplicación usa el puerto 8081, el clon aislado en 55432, el servicio de
embeddings en 18082 y el canal mTLS en 8765. Todos escuchan en la interfaz local.
Para una nueva demo persistente, antes del aprovisionamiento se puede definir
`proteger_cluster = true` en el archivo local ignorado
`langgraph/terraform/demo.auto.tfvars`. El operador bloquea la baja al detectar
protección en el estado o en Atlas. No admite cambios arbitrarios del clúster.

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
y la preferencia aprobada. Después cambia al otro cliente y verifica que
el asistente deniegue el acceso y que el reenvío no duplique el turno.

El guion comprueba el origen de la preferencia y retira únicamente el documento
de prueba. Al finalizar, revisa `target/clientes-e2e-<pid>.json`. Los campos
`ok`, `retirada` y `estado_inicial` deben ser verdaderos. Los cuatro hilos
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
restauración. Primero apaga la aplicación y los servicios de la demo. Después
vuelve a arrancar los contenedores de `mongodb-search` que estaban encendidos al
inicio. Evita reiniciar Docker o terminar el proceso por la fuerza durante el cierre.

La identidad temporal para la comunicación segura con LangGraph dura siete días
desde el arranque de los servicios locales. Para renovarla, cierra y vuelve a
abrir la demo. Si se perdió la sesión de Atlas, revisa el acceso al M20 existente
antes de reiniciar. No hace falta eliminar el clúster.
