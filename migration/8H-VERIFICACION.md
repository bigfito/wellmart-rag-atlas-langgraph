# 8H · Verificación posterior al traslado de RF-64

**8H completada el 14 de diciembre de 2026.** Se cumplieron los [criterios de RF-64](../docs/rf-64-mongodb-atlas.md#criterios-de-aceptación).

```mermaid
flowchart LR
    A[Capturas estables] --> B[Conciliación de datos e índices]
    C[RF-41 en copia aislada] --> D[Contraste de dictámenes con fuentes]
    B --> E[Decisión del responsable]
    D --> E
    F[Permisos y recorridos de aplicación] --> E
```

## Resultado del corte

El 14 de diciembre de 2026 se autorizó el corte de la opción B. La ventana de 45 minutos comenzó a las 19:00:52 de Ciudad de México. A las 19:09:44 terminó la verificación de los datos. Antes de las 19:11:26 la aplicación ya atendía en la interfaz local del puerto 8081 con el perfil `atlas`. El origen Community quedó detenido. PostgreSQL 18, fechas y el servicio de vectores para títulos y memorias siguieron en local.

| Colección | Documentos previos en Atlas | Altas | Total conciliado |
|---|---:|---:|---:|
| `faq` | 87 | 0 | 87 |
| `policy` | 227 | 0 | 227 |
| `USUARIO` | 0 | 12 | 12 |
| `session` | 0 | 6 | 6 |
| `session_event` | 0 | 32 | 32 |
| `customer_memory` | 0 | 2 | 2 |
| **Total** | **314** | **52** | **366** |

Se leyó el origen en una réplica efímera en memoria con el directorio original montado en solo lectura. La transacción insertó las 52 altas previstas, sin actualizaciones ni bajas. Las lecturas de verificación conciliaron tipos BSON, relaciones, identificadores, caducidad y contenido según la opción B. Se comprobaron siete índices de búsqueda en `READY` y tres TTL. Cada modo empleó una lectura nueva del conector del M10 para los índices de búsqueda con los permisos mínimos de 8G. El recuento final en Atlas volvió a dar 366.

### Controles de servicio y aislamiento

- Se comprobaron los permisos efectivos de aplicación, alta y migración. Con la cuenta de aplicación en Atlas se recuperaron los seis títulos por texto y por vector, y las dos memorias por vector. El inicio de sesión devolvió HTTP 200 en el servicio operativo.
- El verificador del corpus pasó sin errores con `--skip-repeat`. En diez consultas acertó ocho por texto, nueve por semántica y nueve por híbrida. Para el ensayo se suministró la conexión por entrada estándar y se usó la lectura del conector en lugar de la consulta directa de índices que Atlas restringe.
- RF-33 solo contó documentos en Atlas. En una copia desechable aislada se verificó el borrado de dos memorias, seis conversaciones y 32 eventos. En ese entorno pasaron 61 pruebas de integración y fallos. Dos operadores con clientes distintos completaron en paralelo el acceso, la consulta de pedidos, historial y catálogos y el cierre de sesión.
- Se retiraron las réplicas y redes de prueba. El laboratorio conserva sus datos originales. Para un retorno operativo hay que conciliar primero las escrituras posteriores al corte conforme al [plan de reversión](MIGRATION-TO-ATLAS.md#5-estrategia-de-reversión-al-entorno-local-sin-pérdida-de-cambios).

### RF-41 después del corte

La evaluación real con Claude Opus 5.5 recuperó FAQ y políticas del M10 por medio del repositorio de la aplicación. El entorno de prueba separó las escrituras de conversaciones y memorias en la réplica local aislada. Las preguntas sintéticas quedaron fuera de la base operativa. La simulación y la corrida real aprobaron 30 de 30. En la real se aprobaron los nueve casos críticos, sin omisiones ni citas no vigentes. Las 128 frases evaluadas tuvieron respaldo. Se cotejaron Q01, Q05, Q14, Q18 y Q27 con sus fuentes, reglas o herramientas. El validador de RF-41 aceptó el informe, las entradas del juez y las cinco revisiones.

La recuperación entre las 19 preguntas con referencia acertó 14 por texto, 17 por semántica y 18 por híbrida. Los MRR respectivos fueron 0,5132, 0,7982 y 0,7368. La híbrida dejó fuera la referencia de Q06. La mediana por pregunta fue de 15,49 s y el percentil 95 de 23,87 s.

El [desglose por pregunta](8h-rf41.csv) suma 793 590 tokens de entrada, 45 140 de salida y 4,077160 USD estimados. El contador independiente incluyó también las solicitudes auxiliares. Registró **69 de 100 solicitudes**, 823 861 tokens de entrada y 46 002 de salida, por **4,215484 USD estimados** de los 6,50 USD autorizados. Los dos importes se solapan. El informe completo y las entradas del juez se mantienen privados.

### Configuración y cierre

Pasaron 97 pruebas Python de migración y 1101 pruebas Java en 93 clases, incluidas 40 de configuración. El [lanzador de Atlas](../scripts/iniciar-atlas.ps1) solicita la contraseña cuando falta en la plantilla del `.env` de la raíz. Se comprobó el bloqueo del puerto ocupado y, con un proceso de prueba, la transmisión de credenciales ficticias. Tras la integración se comprobó el arranque desde la raíz sin perfil explícito, la autenticación en Atlas y la lectura de las seis colecciones. El perfil `local` queda reservado al laboratorio.

**Cierre de RF-64 · 14 de diciembre de 2026.** Se eliminó de Atlas el usuario temporal `wellmart_migracion`. Tras confirmar que ningún usuario tenía asignado el rol personalizado del mismo nombre, también se eliminó ese rol. Se verificó que las demás cuentas conservaron sus asignaciones y su alcance. Los dos roles personalizados restantes, `wellmart_app` y `wellmart_alta`, mantuvieron sus permisos. El M10 volvió al estado `IDLE` y la página de inicio de sesión respondió con HTTP 200.

El responsable descartó la conciliación de facturación de Atlas como tarea de la ola 8. El límite incremental autorizado fue de 5 USD. El importe facturado quedó sin determinar. El presupuesto de Claude se contabilizó por separado.

## Procedimiento de verificación

### Controles antes de reanudar escrituras

**Verificación con los permisos actuales.** Tras el traslado, obtener una lectura nueva de los índices de búsqueda del M10 y enviarla por entrada estándar a `python -B -m migration.traslado verificar --indices-atlas-stdin`. Seguir el [procedimiento del conector](8G-OPERACION.md#índices-de-búsqueda-con-el-conector). Mantener la identidad temporal para verificar los TTL y los documentos. No reutilizar la lectura de `plan` o `aplicar`.

La [verificación de solo lectura](verificacion_posterior.py) recibe clientes distintos para las dos bases `wellmart`. La persona que ejecuta el traslado debe confirmar el M10, el origen local, la configuración TLS y los permisos conforme a la [guía de configuración](8G-CONFIGURACION.md). La identidad de lectura necesita `find` en ambas bases sobre las seis colecciones y enumerarlas con `authorizedCollections`. En el destino se requiere `listIndexes`. Para los índices de búsqueda se admite la lectura del conector o el acceso directo con `listSearchIndexes`. Mantener estos permisos separados de la identidad normal de la aplicación.

- La consulta directa y la lectura del conector exigen siete índices de búsqueda consultables y en estado `READY`. Verifica `autoEmbed` de texto con `voyage-4` sobre `content` en FAQ y políticas. Los vectores de títulos y memorias conservan 1024 dimensiones y similitud coseno. Rechaza índices de búsqueda adicionales y verifica tres índices TTL sin filtros parciales y con caducidad absoluta. El estado de los índices no acredita la actualización del último documento.
- El modo `verificar` exige dos lecturas coincidentes de cada base, repite el control de índices y aplica la [aceptación de la opción B](aceptacion_traslado.py). Retorna únicamente los seis conteos conciliados. Mantener suspendidas las escrituras, pues la lectura doble no congela el origen ni detiene la caducidad automática.
- Si una comprobación falla, detener la aceptación. Conciliar las diferencias antes de repetir la lectura. Mantener disponible el origen local según el [plan de reversión](MIGRATION-TO-ATLAS.md#5-estrategia-de-reversión-al-entorno-local-sin-pérdida-de-cambios).

## Evidencia independiente de RF-41

Ejecutar las treinta preguntas después del traslado, sobre una copia aislada y con presupuesto autorizado. Conservar en privado los archivos `real.json` y `real-entradas-juez.json` generados por [EvaluacionAplicacion](../src/test/java/cloud/bigfito/rag/evaluacion/EvaluacionAplicacion.java). Identificar en el acta la ejecución, la copia de origen y quién hizo la revisión. No publicar los archivos del juez.

Para cada elemento de `muestrasJuez`, cotejar la frase y su dictamen con la fuente correspondiente o el evento de herramienta del turno. Registrar por separado la huella devuelta por `huella_muestra(muestra)`, el booleano `confirmado` y una `justificacion` escrita por quien revisó. Registrar cinco filas distintas. Una discrepancia requiere conciliación antes de continuar. El validador no genera confirmaciones.

```python
from migration.verificacion_posterior import verificar_rf41

resultado = verificar_rf41(informe_real, entradas_juez, acta["revisiones"])
```

Los dos primeros argumentos son los objetos JSON completos. Se cotejan los identificadores Q01 a Q30, el texto y los grupos del [banco de preguntas](../src/test/resources/evaluacion/preguntas.json), las respuestas, posiciones, herramientas y citas. Se recalculan los aciertos y se exigen al menos 27, los nueve críticos Q22 a Q30 correctos, cero citas no vigentes y las cinco revisiones vinculadas. Un informe parcial, simulado o sin acta no acredita el cierre. La huella vincula una revisión al contenido de la muestra. Acreditar su autoría, el origen de los archivos y que corresponden al traslado actual requiere control independiente.

## Controles en el entorno autorizado

1. Comprobar el acceso y las restricciones de cada rol. Verificar el corpus con [verificar_mongodb.py](../knowledge-base/carga/verificar_mongodb.py) y `--skip-repeat` tras confirmar el perfil y el destino. Consultar [RF-33](../data-models/mongodb-model/10-eliminar-datos-cliente.js) solo en modo conteo, sin `WELLMART_CONFIRMAR`.
2. Comprobar en la copia aislada el acceso de dos operadores, dos clientes, pedidos, conversaciones, memoria, historial, vigencias, eliminación y recuperación ante fallos. Verificar cada modalidad de búsqueda y el contenido recuperado después de sincronizar.
3. Registrar recuentos, resultados, incidencias y decisión del responsable. Los controles de lectura y las pruebas unitarias por sí solos no autorizan el corte ni el cierre.

## Pruebas sin conexión

Con las [dependencias de migración](requirements.txt) instaladas, ejecutar desde la raíz del proyecto en PowerShell

```powershell
target/venv8f/Scripts/python.exe -B -m unittest migration.tests.test_verificacion_posterior
```
