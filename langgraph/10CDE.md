# Ola 10 · Grafo, servicios y aceptación local

El usuario aprobó D2-C y D3-C tras revisar [10B](10B-RESULTADOS.md). Este corte comprende todo el trabajo de 10C, 10D y 10E verificable sin infraestructura activa. El despliegue, las pruebas con almacenes reales y la integración en vivo quedan para revisión antes de 10F. El trabajo comparte la rama local `codex/ola10-10cde` y separa la propiedad por directorios para conservar los cambios locales de 10B.

## Diseño 10C.0, 10D.0 y 10E.0

```mermaid
flowchart LR
    POST[Formulario] --> A[Admisión Java]
    SSE[Inicio SSE] --> A
    A --> R[(agent_execution)]
    A --> M{Motor del turno}
    M -->|java| J[Spring AI automático]
    M -->|langgraph| W[Canal WSS con TLS mutuo]
    W <--> P[StateGraph Python]
    W --> O[Operaciones Java por paso]
    O --> H[Búsqueda, memoria y herramientas]
    J --> C[Cierre transaccional]
    O --> C
    C --> R
    C --> B[(session y session_event)]
    C --> V[Vista y eventos SSE]
```

| Frente | Entradas y salidas | Archivos y comprobaciones |
|---|---|---|
| 10C | `START` y hechos tipados del [contrato v2](10A-CONTRATO.md) producen `STEP`, `FINISH` o error. Python descarta el estado al terminar. | `servicio/`. Comprobar rutas, giro entre herramientas, tope de 16 peticiones, cancelación y privacidad. Exportar el grafo compilado. |
| 10D | La identidad, consulta, permisos y fuentes se quedan en Java. Solo las señales permitidas salen por el canal. La confirmación precede al acuse. | `service/orquestacion`, `service/copiloto`, `service/actividad`, memoria, ejecución, repositorios, controlador y modelo de datos. Verificar autorización, terminal único, reenvío y fallo antes de producir efectos. |
| 10E | Fixtures sintéticas para los escenarios [I1–I9](PRUEBAS.md). El ejemplo de pedido del contrato es el intercambio de referencia. | `src/test` y `aceptacion/`. Comprobar casos negativos, regresión y compatibilidad entre procesos. Registrar por separado los criterios que requieren Atlas, el clon SQL, el modelo o el navegador. |

La configuración inicial conserva Java. El cambio al motor del grafo debe fallar de forma explícita si faltan los requisitos de identidad, seguridad o destino. Las pruebas locales usan dobles de dependencias y conexiones de bucle local con identidad de vida corta. No se usa un servidor local de MongoDB.

## Resultado local del 15 de diciembre de 2026

Se completó el alcance local de los tres frentes. El siguiente punto de decisión es **10F**, antes de reactivar bases o aprovisionar Atlas. La [matriz I1–I9](aceptacion/COBERTURA.md) identifica qué se puede concluir hoy y lo que debe comprobarse con infraestructura.

| Frente | Entrega | Evidencia |
|---|---|---|
| 10C | [StateGraph compilado](servicio/graph.py) y [servidor Python](servicio/channel.py). Cada conexión atiende un turno y descarta su estado. | 26 pruebas. El [diagrama exportado](servicio/graph.mmd) coincide con la salida del grafo instalado. |
| 10D | [MotorTurno](../src/main/java/cloud/bigfito/rag/service/orquestacion/MotorTurno.java) y [admisión](../src/main/java/cloud/bigfito/rag/service/ejecucion/AdmisionDurable.java) compartidos por formulario y SSE. El [repositorio de ejecución](../src/main/java/cloud/bigfito/rag/repository/ejecucion/MongoEjecucionRepository.java) comprueba titularidad y versión al cerrar. | Pruebas Java con límites, cortes, cancelación y pérdida del acuse. El [esquema](../data-models/mongodb-model/11-ejecuciones-atlas.json) se consume desde el preparador de Atlas. |
| 10E | [Banco de aceptación](../src/test/java/cloud/bigfito/rag/aceptacion/) y [prueba entre procesos](../src/test/java/cloud/bigfito/rag/service/orquestacion/InteropGrafoTests.java). | 700 pruebas Java en 45 clases, incluidas 24 de aceptación. 24 pruebas de preparación y 11 de scripts de datos. Junto con 10C suman **761 pruebas** sin fallos ni omisiones en la selección ejecutada. |

La prueba entre procesos abre dos conexiones simultáneas con el [pedido de referencia](servicio/pedido.json). Después entra por el controlador de ejecuciones en MockMvc. LangGraph elige los pasos y Spring AI procesa dos rondas, una lectura autorizada del pedido y una respuesta verificada. El controlador, la admisión, el cliente WSS, TLS mutuo, el grafo y la lógica de negocio son reales. El proveedor, las consultas externas y las operaciones del repositorio usan datos sintéticos. El éxito de este recorrido no demuestra un commit de Atlas.

La regresión encontró tres problemas de prueba. Se separó la aclaración por falta de folio del pedido con folio. Se interpretó el espacio opcional de SSE tras el campo de datos. Se esperó a que WSL expusiera el puerto al host antes del primer envío. Ninguna corrección añade reintentos del modelo. También se comprobó el permiso dentro de las operaciones Java si se rompe el canal antes de aceptar el cierre.

## Configuración y límites

- El perfil adicional `ola10` requiere `atlas`, el host aislado `bigcluster-langgraph`, la base `wellmart` y PostgreSQL en `127.0.0.1:55432/wellmart_ola10` con el rol de lectura. Se rechazan `local` y `seed`. El perfil ordinario conserva la ruta anterior.
- El [selector](../src/main/resources/application-ola10.yml) usa `java` por omisión. Con `WELLMART_ORQUESTACION_MOTOR=langgraph` se exige el bundle SSL `orquestacion`, identidad de cliente y autoridad de confianza. El servidor exige el identificador URI `urn:wellmart:orquestacion:java`. La prueba genera identidades efímeras en memoria. Las identidades del despliegue quedan fuera del repositorio.
- El motor queda fijo durante el turno. El canal y el servicio comprueban el plazo antes de iniciar más trabajo. Se reservan los últimos 5 de 90 segundos para el cierre. Una llamada externa ya en curso podría tardar más. Se descartan sus resultados tardíos.
- D3-C supone **una JVM propietaria por entorno**. La recuperación concilia una reserva sin propietario local. Antes de desplegar varias réplicas habría que coordinar la propiedad entre procesos. La aplicación solo encuentra, inserta y actualiza ejecuciones. El borrado por cliente requiere la identidad de mantenimiento y se ejecuta en la transacción de eliminación.
- La reversión prevista cambia el motor a `java` conservando `atlas,ola10`, las colecciones y sus índices. Una caída del canal nunca cambia el motor de un turno en curso.

## Reproducción local

Ejecutar desde la raíz con el JDK y los paquetes ya instalados. La prueba de interoperabilidad usa WSL2 Ubuntu y el puerto 8765 libre. Ejecutar las suites por separado. El selector Maven excluye los ensayos que requieren servicios externos.

```powershell
.\mvnw.cmd -o -q "-Dola10.canal=true" "-Dtest=ActividadAgenteTests,TurnosMemoriaTests,ConexionAgenteControllerTests,DecisionMemoriaServiceTests,BusquedaConocimientoServiceTests,ValidacionAtlasTests,TurnoGrafoTests,AdmisionMemoriaTests,AristasTests,CanalGrafoTests,EntradasTurnoTests,MemoriaTurnoTests,InteropGrafoTests,BancoB12Test,AdmisionDurableTests,CierreEjecucionTests,AdmisionTurnoTests,PedidoV2Tests,**/service/copiloto/**/*Tests,**/controller/conversacion/*Tests,EventosConexionAgenteTests,MemoriaClienteTurnoTests,EntradasDurablesTests,ConfiguracionOrquestacionTests" test
wsl.exe -d Ubuntu -e bash -lc 'cd langgraph/servicio && env -i HOME=$HOME PATH=$HOME/.local/bin:/usr/local/bin:/usr/bin:/bin uv run --offline --no-project --with-requirements requirements.txt python -B -m unittest discover'
wsl.exe -d Ubuntu -e bash -lc 'set -o pipefail; cd langgraph/servicio && env -i HOME=$HOME PATH=$HOME/.local/bin:/usr/local/bin:/usr/bin:/bin uv run --offline --no-project --with-requirements requirements.txt python -B graph.py | diff --strip-trailing-cr -q graph.mmd -'
langgraph\.venv\Scripts\python.exe -B -m unittest discover -s langgraph/terraform
langgraph\.venv\Scripts\python.exe -B langgraph/terraform/prepare.py --manifest
node.exe --test "data-models/mongodb-model/tests/*.test.cjs"
git diff --check
```

## Decisión previa a 10F

1. Revisar esta evidencia. Para otro ensayo, verificar primero el relevo de PostgreSQL y el volumen existente. Mantener el origen fuera del circuito.
2. Tras la autorización de 10F, preparar las identidades y el despliegue aislado. Aprovisionar Atlas con Terraform dentro de una ventana máxima de 48 horas. Verificar el corpus conservado, roles, validadores e índices antes de generar tráfico.
3. Probar ambos POST y el navegador, carreras de escritura, reinicio real, caducidad, compactación, borrado y reversión con los mismos datos. Comprobar que un corte no duplica el trabajo y que el último resultado coincide con la bitácora.
4. En 10G medir el proveedor real y RF-41. En 10H cerrar documentación, diagramas y entrega. El [plan](PLAN-LANGGRAPH.md) conserva una estimación de 3 a 6 jornadas-persona para estas tres fases, sujeta a los hallazgos en vivo.
