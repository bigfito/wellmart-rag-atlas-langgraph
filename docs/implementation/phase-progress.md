# Registro de fase

```json
{
  "project": "wellmart-roc-atlas",
  "phase": "E2E con PostgreSQL migrado y cuatro índices autoEmbed",
  "threshold": 3,
  "stop": null,
  "tasks": [
    {
      "id": "A1",
      "description": "Preparar destino",
      "depends": [],
      "status": "COMPLETED",
      "criteria": [
        {
          "criterion": "M20 activo con cuatro índices automáticos y clon local correcto",
          "method": "MCP Atlas, Docker Compose, firma del respaldo y PG_VERSION",
          "result": "PASS",
          "evidence": "M20 bigcluster-langgraph activo. Los cuatro índices quedaron READY y consultables con autoEmbed voyage-4. Inicialmente 44 sesiones, cero operadores temporales, ejecuciones activas y memorias de los perfiles de prueba.",
          "revision": "993d356-95d4e05222d3a0e4"
        }
      ],
      "lastAction": "M20 bigcluster-langgraph activo. Los cuatro índices quedaron READY y consultables con autoEmbed voyage-4. Inicialmente 44 sesiones, cero operadores temporales, ejecuciones activas y memorias de los perfiles de prueba.",
      "attempts": [],
      "issues": [],
      "commits": []
    },
    {
      "id": "A2",
      "description": "Levantar la demo",
      "depends": [
        "A1"
      ],
      "status": "COMPLETED",
      "criteria": [
        {
          "criterion": "Supervisor y JVM propios, login, LangGraph, Anthropic y montaje operativos",
          "method": "Bloque aplicacion, validación mTLS, HTTP, Docker y SQL",
          "result": "PASS",
          "evidence": "Supervisor 27168 LISTA con --env sin PowerShell de Terraform. Se verificó login del operador real con Chromium y HTTP 200, motor LangGraph, canal mTLS y AnthropicChatModel. Los dos contenedores están sanos, bind a data/postgres, firma y 50 reglas SQL correctas. Diez conexiones al clon.",
          "revision": "993d356-95d4e05222d3a0e4"
        }
      ],
      "lastAction": "Supervisor 27168 LISTA con --env sin PowerShell de Terraform. Se verificó login del operador real con Chromium y HTTP 200, motor LangGraph, canal mTLS y AnthropicChatModel. Los dos contenedores están sanos, bind a data/postgres, firma y 50 reglas SQL correctas. Diez conexiones al clon.",
      "attempts": [
        {
          "problem": "A2-lectura",
          "signature": "Las dos contraseñas literales se rechazaban por caracteres reservados.",
          "change": "Aceptar contraseñas literales y URI codificadas sin doble codificación. Pruebas de lector y URI con datos sintéticos.",
          "outcome": "Las cuatro variables se leen y la API valida la clave de Anthropic. Atlas responde con error 18 a ambos roles.",
          "progress": true
        },
        {
          "problem": "A2-canal",
          "signature": "ERROR_CANAL en 73060, ruta de pedido relativa a target",
          "change": "Pasar la ruta absoluta de la muestra al control de interoperabilidad y conservar aislado el archivo .env.",
          "outcome": "Tras compilar la corrección, el nuevo proceso completó la verificación del canal y el inicio de sesión. Prueba de aislamiento de la JVM en verde.",
          "progress": true
        }
      ],
      "issues": [],
      "commits": []
    },
    {
      "id": "A3",
      "description": "Conocimiento",
      "depends": [
        "A2"
      ],
      "status": "COMPLETED",
      "criteria": [
        {
          "criterion": "FAQ y políticas recuperadas por búsqueda vectorial, dos respuestas y citas válidas",
          "method": "aplicacion-e2e, Chromium y consultas del M20",
          "result": "PASS",
          "evidence": "demo-e2e-27168.json con salida 0. Q01 14552 ms y Q02 18866 ms. Contenido, citas vigentes, diálogos, SSE, recarga, dos ejecuciones y cierre único. MCP confirmó en cada respuesta híbrida cinco FAQ y cinco políticas con rank_semantic positivo.",
          "revision": "993d356-95d4e05222d3a0e4"
        }
      ],
      "lastAction": "demo-e2e-27168.json con salida 0. Q01 14552 ms y Q02 18866 ms. Contenido, citas vigentes, diálogos, SSE, recarga, dos ejecuciones y cierre único. MCP confirmó en cada respuesta híbrida cinco FAQ y cinco políticas con rank_semantic positivo.",
      "attempts": [],
      "issues": [],
      "commits": []
    },
    {
      "id": "A4",
      "description": "Pedidos, memoria y privacidad",
      "depends": [
        "A2"
      ],
      "status": "COMPLETED",
      "criteria": [
        {
          "criterion": "Aprobación y descarte, recuperación, pedido propio, denegación y reenvío",
          "method": "clientes-e2e y consultas del M20",
          "result": "PASS",
          "evidence": "clientes-e2e-27168.json con salida 0. Aprobación y descarte concurrentes, memoria sin vector local recuperada y renovada, pedido WM-0011 entregado y denegado al otro perfil. Reenvío idempotente y cuatro cierres verificados.",
          "revision": "993d356-95d4e05222d3a0e4"
        }
      ],
      "lastAction": "clientes-e2e-27168.json con salida 0. Aprobación y descarte concurrentes, memoria sin vector local recuperada y renovada, pedido WM-0011 entregado y denegado al otro perfil. Reenvío idempotente y cuatro cierres verificados.",
      "attempts": [
        {
          "problem": "A4-propuesta",
          "signature": "RF-08 rechazó las dos respuestas sobre preferencias pese a recuperar la política vigente",
          "change": "Se pide fundamentar la opción permitida con una cita literal y reservar la decisión personal al campo de propuesta. Se mantienen verificador, entradas, umbrales y consentimiento.",
          "outcome": "Prompt actualizado en el classpath y 515 pruebas Java aprobadas. Repetición con nueva sesión pendiente.",
          "progress": true
        },
        {
          "problem": "A4-canal",
          "signature": "Tiempo de conexión al operador agotado antes de crear el informe del supervisor 35436",
          "change": "Verificar la disponibilidad del M20 por el conector y mantener el acceso de la JVM existente sin cambios.",
          "outcome": "Login operativo. No se emitieron turnos nuevos al fallar el canal.",
          "progress": true
        },
        {
          "problem": "A4-canal",
          "signature": "El conector de Atlas no admite la confirmación requerida por delete-many",
          "change": "Detener nuevas altas por esta vía y solicitar la sesión del operador con rotación exclusiva de credenciales técnicas.",
          "outcome": "Pendiente de retirar un único operador sintético de la sonda, sin conversación ni memoria asociada.",
          "progress": false
        },
        {
          "problem": "A4-canal",
          "signature": "Acceso de pruebas anteriormente rechazado",
          "change": "Usuario actualizó en Atlas la contraseña de ola10_setup. Validación con el lanzador --env y PyMongo.",
          "outcome": "Acceso correcto, un registro temporal retirado, cero operadores de prueba pendientes y 44 sesiones conservadas.",
          "progress": true
        },
        {
          "problem": "A4-propuesta",
          "signature": "Abstención en el intento anterior",
          "change": "Repetir las mismas consultas y validaciones después de aclarar el respaldo de la propuesta y recuperar el acceso con --env.",
          "outcome": "Ambas propuestas validadas con el proveedor real. Una aprobación y un descarte. Los cuatro turnos de cliente finalizaron con los resultados esperados.",
          "progress": true
        }
      ],
      "issues": [],
      "commits": []
    },
    {
      "id": "A5",
      "description": "Historial",
      "depends": [
        "A2"
      ],
      "status": "COMPLETED",
      "criteria": [
        {
          "criterion": "Búsquedas semántica e híbrida por título con filtro de cliente",
          "method": "Recorrido web y controles de índices en Atlas",
          "result": "PASS",
          "evidence": "La prueba de historial en Chromium encontró la conversación exacta de aprobación sin title_embedding. Búsqueda semántica en 424 ms e híbrida en 402 ms. La sonda Java también verificó aislamiento y caducidad.",
          "revision": "993d356-95d4e05222d3a0e4"
        }
      ],
      "lastAction": "La prueba de historial en Chromium encontró la conversación exacta de aprobación sin title_embedding. Búsqueda semántica en 424 ms e híbrida en 402 ms. La sonda Java también verificó aislamiento y caducidad.",
      "attempts": [],
      "issues": [],
      "commits": []
    },
    {
      "id": "A6",
      "description": "Cierre",
      "depends": [
        "A3",
        "A4",
        "A5"
      ],
      "status": "COMPLETED",
      "criteria": [
        {
          "criterion": "Cotejo de sesiones, limpieza selectiva, disponibilidad, regresión y Git",
          "method": "Atlas, SQL, salud, informes locales y pruebas automatizadas",
          "result": "PASS",
          "evidence": "Se cotejaron los dos informes locales con Atlas. 5 hilos, 6 turnos COMPLETED con LangGraph v2, 12 mensajes y 5 desconexiones. Sin ejecuciones activas ni operadores temporales ni memorias de prueba. Después de las pruebas el login devuelve 200 y la firma completa del clon permanece intacta.",
          "revision": "993d356-95d4e05222d3a0e4"
        }
      ],
      "lastAction": "Se cotejaron los dos informes locales con Atlas. 5 hilos, 6 turnos COMPLETED con LangGraph v2, 12 mensajes y 5 desconexiones. Sin ejecuciones activas ni operadores temporales ni memorias de prueba. Después de las pruebas el login devuelve 200 y la firma completa del clon permanece intacta.",
      "attempts": [],
      "issues": [],
      "commits": []
    },
    {
      "id": "A7",
      "description": "Preparar arranque desde el .env local",
      "depends": [
        "A1"
      ],
      "status": "COMPLETED",
      "criteria": [
        {
          "criterion": "Campos privados separados por función, excluidos de Git y sin alta automática de cuentas",
          "method": "Pruebas de configuración, CLI sin valores y validación del vínculo del M20",
          "result": "PASS",
          "evidence": "Arranque --env efectivo sin consola de Terraform. Autenticación de aplicación, proveedor, operador y pruebas confirmada con ambos recorridos. .env sigue excluido de Git y no se guardan credenciales en informes.",
          "revision": "993d356-95d4e05222d3a0e4"
        }
      ],
      "lastAction": "Arranque --env efectivo sin consola de Terraform. Autenticación de aplicación, proveedor, operador y pruebas confirmada con ambos recorridos. .env sigue excluido de Git y no se guardan credenciales en informes.",
      "attempts": [],
      "issues": [],
      "commits": []
    }
  ],
  "gates": {
    "tests": {
      "result": "PASS",
      "evidence": "515 pruebas Java seleccionadas en copia aislada, 55 del operador, 59 de integración y 78 de evaluación en Python. Sin fallos. Ambos recorridos reales con salida 0.",
      "revision": "993d356-95d4e05222d3a0e4"
    },
    "integrations": {
      "result": "PASS",
      "evidence": "M20 con cuatro índices autoEmbed, PostgreSQL 18 en montaje directo, LangGraph Python WSL2, mTLS, Spring y Anthropic reales.",
      "revision": "993d356-95d4e05222d3a0e4"
    },
    "documentation": {
      "result": "PASS",
      "evidence": "DEMO-LOCAL.md incluye --env y los dos recorridos con comprobación de historial. Informes de ejecución locales fuera de Git.",
      "revision": "993d356-95d4e05222d3a0e4"
    },
    "regressions": {
      "result": "PASS",
      "evidence": "Las mismas preguntas de preferencia pasaron la validación en el supervisor nuevo. Citas vigentes y protección entre perfiles confirmadas. Sin cambios en los criterios.",
      "revision": "993d356-95d4e05222d3a0e4"
    },
    "defects": {
      "result": "PASS",
      "evidence": "No quedan bloqueos para la demo probada. Una sola repetición satisfactoria no garantiza estabilidad del proveedor.",
      "revision": "993d356-95d4e05222d3a0e4"
    }
  },
  "revision": "993d356-95d4e05222d3a0e4"
}
```

## Informe de ejecución

Wellmart ROC Atlas · E2E con PostgreSQL migrado y cuatro índices autoEmbed · **COMPLETED** · Revisión `993d356-95d4e05222d3a0e4` · 15 de diciembre de 2026 · Registro en `docs/implementation/phase-progress.md`.

| Tarea | Criterio | Cambio | Verificación y resultado | Evidencia |
|---|---|---|---|---|
| A1, A2 y A7 | Arranque real | Variables privadas y ruta absoluta al ejemplo mTLS | Supervisor 27168 LISTA, autenticación del operador, navegador y canal verificados. PostgreSQL y fechas sanos. | Estado local, HTTP 200 y 50 reglas SQL |
| A3 | Conocimiento | Recuperación híbrida de FAQ y políticas | Dos consultas correctas en 14.552 y 18.866 segundos. Diez fuentes por consulta, todas con rango semántico positivo | `target/demo-e2e-27168.json` y agregados del M20 |
| A4 | Memoria, pedidos y privacidad | Instrucción de respaldo para preferencias | Aprobación y descarte en paralelo, pedido y memoria recuperados en 14.861 segundos, denegación en 6.760 segundos y reenvío idempotente | `target/clientes-e2e-27168.json` |
| A5 | Historial | Verificación en página del operador | Localización de la sesión de aprobación por título en 424 y 402 ms, sin vectores manuales | Controles de historial del recorrido de clientes |
| A6 | Cierre | Cotejo de eventos y limpieza | Cinco conversaciones cerradas, seis ejecuciones completas y doce mensajes. Operadores efímeros y preferencia de prueba retirados | MCP Atlas y 707 pruebas automatizadas seleccionadas |

### Cierre

La última ejecución arrancó desde el archivo privado sin sesión de Terraform abierta. El M20, la aplicación y los dos servicios propios quedaron disponibles. El servidor mantuvo las conexiones PostgreSQL en 55432 y el canal en 8765. El clon conserva la firma del respaldo. Los hilos sintéticos mantienen su caducidad normal. Las latencias son mediciones de este recorrido, sin estimación de coste ni de percentiles.

### Continuación

En el intento anterior, RF-08 rechazó dos respuestas de preferencia. Se precisó cómo fundamentar la opción en la política y separar el consentimiento. Tras recuperar las credenciales y corregir la ruta del control de canal, las mismas preguntas pasaron sin relajar la verificación. La traza anterior no permite identificar la frase rechazada. El recorrido confirma esta ejecución y no sustituye una medición repetida de estabilidad. El usuario revisará los cambios antes de commit y push.

<details><summary>PostgreSQL en data/postgres y limpieza de data</summary>

    {
      "project": "wellmart-roc-atlas",
      "phase": "PostgreSQL en data/postgres y limpieza de data",
      "threshold": 3,
      "stop": null,
      "tasks": [
        {
          "id": "D1",
          "description": "Respaldar el clon operativo",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Respaldo actual y manifiesto válidos",
              "method": "pg_dump con snapshot, pg_restore --list, firma y SHA-256",
              "result": "PASS",
              "evidence": "Respaldo local wellmart-ola10-20261216T005057Z.dump de 132063 bytes con pg_export_snapshot y pg_dump en modo de lectura sin red. Catálogo de 12 tablas, firma de control 4bed83f31c3ecf08 coincidente con el respaldo inicial.",
              "revision": "993d356-c0ea05bf7af7e350"
            }
          ],
          "lastAction": "Respaldo local wellmart-ola10-20261216T005057Z.dump de 132063 bytes con pg_export_snapshot y pg_dump en modo de lectura sin red. Catálogo de 12 tablas, firma de control 4bed83f31c3ecf08 coincidente con el respaldo inicial.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "D2",
          "description": "Restaurar en el directorio del proyecto",
          "depends": [
            "D1"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "PG18 bajo data/postgres/18/docker e integridad idéntica",
              "method": "Restauración aislada, cotejo SQL y PG_VERSION",
              "result": "PASS",
              "evidence": "Restauración transaccional con salida 0 y firma 4bed83f31c3ecf08 verificada en las 12 tablas, 6 vistas, 30 índices, 131 restricciones y 9 secuencias. PG_VERSION de data/postgres/18/docker indica 18.",
              "revision": "993d356-c0ea05bf7af7e350"
            }
          ],
          "lastAction": "Restauración transaccional con salida 0 y firma 4bed83f31c3ecf08 verificada en las 12 tablas, 6 vistas, 30 índices, 131 restricciones y 9 secuencias. PG_VERSION de data/postgres/18/docker indica 18.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "D3",
          "description": "Ajustar Compose, supervisor y recuperación",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Montaje propio validado y destino ocupado protegido",
              "method": "Docker Compose config, unittest y rechazo de sobrescritura",
              "result": "PASS",
              "evidence": "Docker Compose config y 180 pruebas Python correctas. El supervisor comprobó tipo bind y origen exacto antes de arrancar. Restaurar rechazó el destino ocupado. exportar-local produjo otro respaldo legible con firma idéntica.",
              "revision": "993d356-c0ea05bf7af7e350"
            }
          ],
          "lastAction": "Docker Compose config y 180 pruebas Python correctas. El supervisor comprobó tipo bind y origen exacto antes de arrancar. Restaurar rechazó el destino ocupado. exportar-local produjo otro respaldo legible con firma idéntica.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "D4",
          "description": "Validar persistencia",
          "depends": [
            "D2",
            "D3"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Datos, 50 reglas, JDBC y fechas vigentes tras recrear el contenedor",
              "method": "Dos ciclos de Compose y control del respaldo",
              "result": "PASS",
              "evidence": "Contenedores e2a7abaa887f y c6ffb438132b creados y retirados en dos ciclos. Misma instancia según pg_control_system, firma completa idéntica, 200 clientes y 1000 pedidos. JDBC y 50 reglas verificados dos veces, fechas y PostgreSQL saludables. Sin acceso al proyecto hermano.",
              "revision": "993d356-c0ea05bf7af7e350"
            }
          ],
          "lastAction": "Contenedores e2a7abaa887f y c6ffb438132b creados y retirados en dos ciclos. Misma instancia según pg_control_system, firma completa idéntica, 200 clientes y 1000 pedidos. JDBC y 50 reglas verificados dos veces, fechas y PostgreSQL saludables. Sin acceso al proyecto hermano.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "D5",
          "description": "Retirar volúmenes anteriores",
          "depends": [
            "D4"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Solo desaparecen los dos volúmenes aprobados",
              "method": "Docker volume inspect y ls",
              "result": "PASS",
              "evidence": "Revalidados los tres pares de respaldo y el estado detenido. Los volúmenes wellmart-roc-atlas_pgdata y wellmart-roc-ola10_pgdata se eliminaron por nombre sin forzar. Docker confirmó su ausencia.",
              "revision": "993d356-c0ea05bf7af7e350"
            }
          ],
          "lastAction": "Revalidados los tres pares de respaldo y el estado detenido. Los volúmenes wellmart-roc-atlas_pgdata y wellmart-roc-ola10_pgdata se eliminaron por nombre sin forzar. Docker confirmó su ausencia.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "D6",
          "description": "Retirar datos obsoletos",
          "depends": [
            "D4"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Solo quedan backups y postgres en data",
              "method": "Inventario y control de rutas y archivos",
              "result": "PASS",
              "evidence": "Solo quedan backups y postgres. Modelo de 374128832 bytes validado por SHA-256, tres marcadores vacíos y carpetas retirados mediante la papelera de Windows.",
              "revision": "993d356-c0ea05bf7af7e350"
            }
          ],
          "lastAction": "Solo quedan backups y postgres. Modelo de 374128832 bytes validado por SHA-256, tres marcadores vacíos y carpetas retirados mediante la papelera de Windows.",
          "attempts": [
            {
              "problem": "D6-limpieza",
              "signature": "Revisión automática bloqueó el borrado directo",
              "change": "Verificación explícita de identidad y envío reversible a la papelera de Windows",
              "outcome": "Inventario final con dos carpetas y sin archivos ajenos afectados",
              "progress": true
            }
          ],
          "issues": [],
          "commits": []
        },
        {
          "id": "D7",
          "description": "Documentar y verificar exclusiones",
          "depends": [
            "D5",
            "D6"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Guía vigente y datos ignorados, servicios cerrados",
              "method": "git check-ignore, diff --check, Docker y pruebas",
              "result": "PASS",
              "evidence": "Git excluyó los 1354 archivos de datos y respaldo, con comprobación binaria de rutas. Directorio postgres y backups como únicas carpetas. Sin contenedores, red ni volúmenes de la demo. Guías y comandos de respaldo actualizados.",
              "revision": "993d356-c0ea05bf7af7e350"
            }
          ],
          "lastAction": "Git excluyó los 1354 archivos de datos y respaldo, con comprobación binaria de rutas. Directorio postgres y backups como únicas carpetas. Sin contenedores, red ni volúmenes de la demo. Guías y comandos de respaldo actualizados.",
          "attempts": [
            {
              "problem": "D7-exclusiones",
              "signature": "CR adicional en rutas de la entrada de git check-ignore",
              "change": "Se cotejan las rutas delimitadas por NUL mediante git check-ignore -z --stdin.",
              "outcome": "Conjuntos idénticos, 1354 de 1354 archivos excluidos.",
              "progress": true
            }
          ],
          "issues": [],
          "commits": []
        }
      ],
      "gates": {
        "tests": {
          "result": "PASS",
          "evidence": "180 pruebas Python con salida 0 en el estado final. El tercer ciclo de arranque repitió las 50 reglas y JDBC.",
          "revision": "993d356-c0ea05bf7af7e350"
        },
        "integrations": {
          "result": "PASS",
          "evidence": "Montaje de lectura y escritura confirmado en tres contenedores distintos. Se volvió a arrancar sin los anteriores volúmenes. Firma completa idéntica al respaldo.",
          "revision": "993d356-c0ea05bf7af7e350"
        },
        "documentation": {
          "result": "PASS",
          "evidence": "README.md, langgraph/DEMO-LOCAL.md y docs/operacion-y-decisiones.md describen la carpeta local, exportar-local, restauración y aislamiento.",
          "revision": "993d356-c0ea05bf7af7e350"
        },
        "regressions": {
          "result": "PASS",
          "evidence": "Git diff --check limpio. Se verificaron firmas de los tres respaldos, protección del destino ocupado, PG_VERSION 18 y persistencia con el mismo identificador de sistema.",
          "revision": "993d356-c0ea05bf7af7e350"
        },
        "defects": {
          "result": "PASS",
          "evidence": "Sin incidencias abiertas de la migración. Proyecto hermano saludable, demo apagada y ninguna dependencia del almacenamiento anterior en el arranque operativo.",
          "revision": "993d356-c0ea05bf7af7e350"
        }
      },
      "revision": "993d356-c0ea05bf7af7e350"
    }

## Informe de ejecución

Wellmart ROC Atlas · Migración de PostgreSQL 18 a la carpeta del proyecto · **COMPLETED** · 15 de diciembre de 2026 · Revisión `993d356-c0ea05bf7af7e350` · `docs/implementation/phase-progress.md`.

| Tarea | Criterio | Cambio | Verificación y resultado | Evidencia |
|---|---|---|---|---|
| D1 | Respaldo actualizado | Extracción del clon sin acceso de red | 12 tablas, control en la misma instantánea | `data/backups/wellmart-ola10-20261216T005057Z.dump` y manifiesto |
| D2 | Base en el proyecto | Restauración lógica con propietario y lector propios | Firma de contenido idéntica, 200 clientes y 1000 pedidos | `data/postgres/18/docker/PG_VERSION` y firma del manifiesto |
| D3 | Arranque seguro | Bind en Compose y validación previa del supervisor | Destino ocupado protegido y nueva copia generada desde el bind | `langgraph/pg/propio.py` y `langgraph/pg/respaldo.py` |
| D4 | Persistencia | Recreación de los servicios | Identificador de PostgreSQL estable en los dos primeros ciclos. JDBC, fechas y 50 reglas correctas en los tres | `ClonPostgres`, `05-verificar-datos.sql` y `pg_control_system()` |
| D5 | Retirada de volúmenes | Eliminación selectiva por nombre sin forzar | Ningún volumen de la demo, arranque posterior correcto | `docker volume ls` y tercer contenedor c27ec9b2425b |
| D6 | Limpieza de data | Retirada reversible de modelo y carpetas obsoletas | Solo backups y postgres | Inventario y verificación SHA-256 del GGUF |
| D7 | Protección y documentación | Guías y exclusiones de Git | 1354 archivos excluidos del seguimiento | `git check-ignore -z --stdin` |

### Cierre

El Compose propio quedó detenido tras la prueba final. Pasaron 55 pruebas de Terraform, 47 de integración y 78 de evaluación. La revisión incorpora HEAD y la huella de los cambios locales, incluidos archivos nuevos y retirados, salvo el registro y los datos ignorados. Las tres copias lógicas permanecen en el disco local y no sustituyen una copia fuera del equipo.

### Continuación

Se usó la papelera tras el bloqueo del borrado directo. La capacidad del modelo se recuperará al vaciarla. Se corrigió el cotejo de Git para evitar la conversión de saltos de línea en Windows. Los servicios del proyecto hermano se conservaron. No se inició la aplicación web, no se operó en Atlas ni se consumió Anthropic. Cambios locales pendientes de revisión, sin commit ni push.

</details>

<details><summary>Prueba integral con Compose propio</summary>

    {
      "project": "wellmart-roc-atlas",
      "phase": "Prueba integral con Compose propio",
      "threshold": 3,
      "stop": null,
      "tasks": [
        {
          "id": "E1",
          "description": "Entorno aislado",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Destino M20 dedicado y Compose propio con puertos disponibles",
              "method": "Estado del operador, supervisor, Docker y WSL",
              "result": "PASS",
              "evidence": "OLA10 READY y RUN_OK, validación del destino bigcluster-langgraph M20 con Terraform, 87 FAQ y 228 políticas. Modelo local verificado. Volumen propio detectado, Ubuntu WSL2 activo y puertos disponibles.",
              "revision": "993d356-57098dce8de6c0ca"
            }
          ],
          "lastAction": "OLA10 READY y RUN_OK, validación del destino bigcluster-langgraph M20 con Terraform, 87 FAQ y 228 políticas. Modelo local verificado. Volumen propio detectado, Ubuntu WSL2 activo y puertos disponibles.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "E2",
          "description": "Iniciar la aplicación",
          "depends": [
            "E1"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Inicio de sesión validado, servicios sanos y canal LangGraph operativo",
              "method": "Bloque aplicacion, estado LISTA y salud de Docker",
              "result": "PASS",
              "evidence": "Supervisor 48400 LISTA, JVM validada con demo_e2e.servidor, operador demo.langgraph autenticado, mTLS operativo y AnthropicChatModel confirmado por AplicacionLocal. Contenedores nuevos saludables, diez conexiones del lector al clon y firma del respaldo íntegra.",
              "revision": "993d356-57098dce8de6c0ca"
            }
          ],
          "lastAction": "Supervisor 48400 LISTA, JVM validada con demo_e2e.servidor, operador demo.langgraph autenticado, mTLS operativo y AnthropicChatModel confirmado por AplicacionLocal. Contenedores nuevos saludables, diez conexiones del lector al clon y firma del respaldo íntegra.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "E3",
          "description": "Conversación real",
          "depends": [
            "E2"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Respuesta de Anthropic con LangGraph, datos de Atlas y consulta al clon de pedidos",
              "method": "Recorridos Chromium y artefactos de la ejecución actual",
              "result": "PASS",
              "evidence": "solicitar.ps1 -Operacion run -Bloque clientes-e2e, salida 0 y OLA10 RUN_OK. target/clientes-e2e-48400.json con 4 sesiones y 4 cierres, aprobación y descarte, memoria recuperada, pedido propio entregado, denegación del ajeno, SSE y reenvío sin duplicados. Atlas MCP confirma 4 ejecuciones LangGraph v2 COMPLETED e inactivas, 8 mensajes y caducidad alineada. Sin operadores ni memorias de prueba restantes.",
              "revision": "993d356-57098dce8de6c0ca"
            }
          ],
          "lastAction": "solicitar.ps1 -Operacion run -Bloque clientes-e2e, salida 0 y OLA10 RUN_OK. target/clientes-e2e-48400.json con 4 sesiones y 4 cierres, aprobación y descarte, memoria recuperada, pedido propio entregado, denegación del ajeno, SSE y reenvío sin duplicados. Atlas MCP confirma 4 ejecuciones LangGraph v2 COMPLETED e inactivas, 8 mensajes y caducidad alineada. Sin operadores ni memorias de prueba restantes.",
          "attempts": [
            {
              "problem": "E3-descarte",
              "signature": "ABSTAIN durante la propuesta con validity_check error",
              "change": "Reconciliación de ambos hilos mediante Atlas MCP y relevo ordenado sin alterar validaciones ni borrar resultados.",
              "outcome": "Salida 1 y abstención de RF-08 en el descarte de la primera sesión. Segundo intento con las mismas entradas y criterios, salida 0, cuatro hilos cerrados. La causa exacta de la variación no está en la traza.",
              "progress": true
            }
          ],
          "issues": [],
          "commits": []
        },
        {
          "id": "E4",
          "description": "Verificación de cierre",
          "depends": [
            "E3"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Datos íntegros, sesión operativa y evidencia vigente sin publicar",
              "method": "Controles del clon y del supervisor, pruebas locales y revisión de Git",
              "result": "PASS",
              "evidence": "Estado final LISTA. GET /login HTTP 200, vínculo con JVM verificado, tres servicios sanos. Firma completa igual al respaldo después del E2E y 50 reglas SQL sin infracciones. 174 pruebas locales aprobadas. git diff --check sin errores. Sin commit ni push.",
              "revision": "993d356-57098dce8de6c0ca"
            }
          ],
          "lastAction": "Estado final LISTA. GET /login HTTP 200, vínculo con JVM verificado, tres servicios sanos. Firma completa igual al respaldo después del E2E y 50 reglas SQL sin infracciones. 174 pruebas locales aprobadas. git diff --check sin errores. Sin commit ni push.",
          "attempts": [],
          "issues": [],
          "commits": []
        }
      ],
      "revision": "993d356-57098dce8de6c0ca",
      "gates": {
        "tests": {
          "result": "PASS",
          "evidence": "Unittest 55 pruebas del operador, 41 de integración y 78 de evaluación. Salida 0 por suite.",
          "revision": "993d356-57098dce8de6c0ca"
        },
        "integrations": {
          "result": "PASS",
          "evidence": "Comprobaciones de AplicacionLocal y Chromium, Atlas MCP y conexión de la JVM a 55432. Cuatro sesiones cerradas en el segundo intento.",
          "revision": "993d356-57098dce8de6c0ca"
        },
        "documentation": {
          "result": "PASS",
          "evidence": "Procedimiento de arranque, consentimientos y recuperación después de una interrupción en langgraph/DEMO-LOCAL.md.",
          "revision": "993d356-57098dce8de6c0ca"
        },
        "regressions": {
          "result": "PASS",
          "evidence": "174 pruebas en verde y firma de PostgreSQL intacta. Sin cambios al producto ni a los criterios durante la prueba.",
          "revision": "993d356-57098dce8de6c0ca"
        },
        "defects": {
          "result": "PASS",
          "evidence": "Sin bloqueo para ejecutar la demo. Se conserva como observación una abstención de RF-08 en el primer intento que no se reprodujo al repetir.",
          "revision": "993d356-57098dce8de6c0ca"
        }
      }
    }

## Informe de ejecución

Wellmart ROC Atlas · Prueba integral con Compose propio · **COMPLETED** · 15 de diciembre de 2026 · Revisión `993d356-57098dce8de6c0ca` · `docs/implementation/phase-progress.md`.

| Tarea | Criterio | Cambio | Resultado | Evidencia |
|---|---|---|---|---|
| E1 | Aislamiento | Compose de la raíz | M20 dedicado activo y PostgreSQL propio | Terraform, Atlas MCP, Docker |
| E2 | Acceso | Supervisor de demo | Chromium inició sesión y el canal mTLS respondió | Estado local LISTA, supervisor 48400 y JVM en 8081 |
| E3 | Pedidos y memoria | Recorrido existente con dos operadores en paralelo | Cuatro turnos cerrados en el segundo intento, cinco rondas y dos consultas de pedido | `target/clientes-e2e-48400.json` y cotejo de eventos en Atlas |
| E4 | Integridad y disponibilidad | Sin cambios en los criterios | 174 pruebas locales, 50 reglas SQL, firma de respaldo y login HTTP 200 | Unittest, Docker, pg_stat_activity y Git |

### Cierre

La JVM mantuvo diez conexiones a PostgreSQL en 55432 y ninguna al 5432 del proyecto hermano. Los dos servicios existentes de ese proyecto permanecieron activos. El servidor del clon registró la lectura de pedidos. La firma completa coincidió con el respaldo antes y después. No se modificó la infraestructura de Atlas.

En Chromium, la propuesta para aprobar tardó 15,030 s y la de descarte 15,056 s en paralelo. La respuesta de pedido y recuperación de memoria tardó 11,885 s. La denegación al otro perfil tardó 7,811 s. Son tiempos observados por turno en una ejecución. La prueba no mide tokens ni cargos. Se retiraron los operadores temporales y la preferencia. Los hilos sintéticos conservan su caducidad.

### Continuación

El primer intento (`target/clientes-e2e-72700.json`, salida 1) terminó antes de consultar pedidos. RF-08 rechazó la respuesta de descarte tras recuperar diez fuentes. Hubo dos turnos completados, uno sin desconexión explícita del chat. Se verificó la limpieza y se relevó el supervisor. El segundo recorrido usó las mismas entradas y validaciones. No se puede determinar la frase rechazada ni garantizar la repetibilidad de la propuesta. Revisar esta variación antes de publicar. Aplicación encendida por solicitud del usuario. Commit y push pendientes de revisión.

Los informes de ejecución son locales y quedan excluidos de Git. La revisión combina HEAD y SHA-256 de rutas y contenido de los cambios de producto y pruebas, incluidos los nuevos archivos de LangGraph. Excluye el registro y el archivo del IDE ajeno al ensayo.

</details>

<details><summary>Presentación de cinco escenarios</summary>

    {
      "project": "wellmart-roc-atlas",
      "phase": "Presentación · Cinco escenarios en Wellmart ROC",
      "threshold": 3,
      "stop": null,
      "tasks": [
        {
          "id": "P1",
          "description": "Verificar el entorno y los datos",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Controles reales, pedidos, titularidad y memoria inicial comprobados",
              "method": "Lecturas de plantillas, PostgreSQL clonado y Atlas MCP",
              "result": "PASS",
              "evidence": "El clon pasó la firma de control y la consulta SQL de pedidos. El M20 estaba activo, sin memorias para los perfiles de prueba. Se verificaron las acciones de home, cliente y memoria con las plantillas.",
              "revision": "522a8f4-f6340fd743622831"
            }
          ],
          "lastAction": "El clon pasó la firma de control y la consulta SQL de pedidos. El M20 estaba activo, sin memorias para los perfiles de prueba. Se verificaron las acciones de home, cliente y memoria con las plantillas.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "P2",
          "description": "Preparar los cinco escenarios",
          "depends": [
            "P1"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Preguntas copiables, nombres sintéticos, folios, transiciones, respuestas esperadas y contingencias",
              "method": "Comparar el guion con el banco, las fuentes y los ensayos web",
              "result": "PASS",
              "evidence": "Seis preguntas en cinco escenarios. Cotejo con Q01, Q11, Q20 adaptada, demo_web.py y Q17 de reserva. La interfaz separa actividades, rastro y visor. La escena de privacidad exige identificarse por número.",
              "revision": "522a8f4-f6340fd743622831"
            }
          ],
          "lastAction": "Seis preguntas en cinco escenarios. Cotejo con Q01, Q11, Q20 adaptada, demo_web.py y Q17 de reserva. La interfaz separa actividades, rastro y visor. La escena de privacidad exige identificarse por número.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "P3",
          "description": "Facilitar la presentación",
          "depends": [
            "P2"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Cinco tarjetas usables en pantalla e impresión y acceso desde la guía",
              "method": "Comprobar navegación, copia, impresión y equivalencia de textos",
              "result": "PASS",
              "evidence": "Confirmados los seis textos en Chromium con copia simulada y selección alternativa. Cinco tarjetas por botones y teclado, sin desbordamiento en pantalla de 360 px. Hoja rápida de una página.",
              "revision": "522a8f4-f6340fd743622831"
            }
          ],
          "lastAction": "Confirmados los seis textos en Chromium con copia simulada y selección alternativa. Cinco tarjetas por botones y teclado, sin desbordamiento en pantalla de 360 px. Hoja rápida de una página.",
          "attempts": [
            {
              "problem": "Impresión",
              "signature": "La hoja rápida excedió una página",
              "change": "Ajustar espacios y ancho de la columna de tiempos en el estilo de impresión",
              "outcome": "Una página A4 verificada con pdfinfo y renderización",
              "progress": true
            }
          ],
          "issues": [],
          "commits": []
        },
        {
          "id": "P4",
          "description": "Revisión final",
          "depends": [
            "P3"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Coherencia, privacidad y aplicación sin alteraciones",
              "method": "Revisar diferencias, enlaces y documentos, comprobar servicios",
              "result": "PASS",
              "evidence": "Diez enlaces revisados, login HTTP 200 y estado LISTA. Comprobados los seis mensajes y la alternativa. Chromium mostró la vuelta de EXECUTE_ORDER a CALL_MODEL en la ruta Pedido. Sin nuevos envíos de chat ni cambios de la aplicación.",
              "revision": "522a8f4-f6340fd743622831"
            }
          ],
          "lastAction": "Diez enlaces revisados, login HTTP 200 y estado LISTA. Comprobados los seis mensajes y la alternativa. Chromium mostró la vuelta de EXECUTE_ORDER a CALL_MODEL en la ruta Pedido. Sin nuevos envíos de chat ni cambios de la aplicación.",
          "attempts": [
            {
              "problem": "Verificación de texto del PDF",
              "signature": "pdftotext no instalado",
              "change": "Usar PyMuPDF local para cotejar el documento impreso",
              "outcome": "Una página y las seis preguntas verificadas.",
              "progress": true
            }
          ],
          "issues": [],
          "commits": []
        }
      ],
      "gates": {
        "tests": {
          "result": "PASS",
          "evidence": "Confirmados los seis textos en Chromium con copia simulada y selección alternativa. Cinco tarjetas por botones y teclado, sin desbordamiento en pantalla de 360 px. Hoja rápida de una página.",
          "revision": "522a8f4-f6340fd743622831"
        },
        "integrations": {
          "result": "PASS",
          "evidence": "El clon pasó la firma de control y la consulta SQL de pedidos. El M20 estaba activo, sin memorias para los perfiles de prueba. Se verificaron las acciones de home, cliente y memoria con las plantillas.",
          "revision": "522a8f4-f6340fd743622831"
        },
        "documentation": {
          "result": "PASS",
          "evidence": "Seis preguntas en cinco escenarios. Cotejo con Q01, Q11, Q20 adaptada, demo_web.py y Q17 de reserva. La interfaz separa actividades, rastro y visor. La escena de privacidad exige identificarse por número.",
          "revision": "522a8f4-f6340fd743622831"
        },
        "regressions": {
          "result": "PASS",
          "evidence": "Diez enlaces revisados, login HTTP 200 y estado LISTA. Comprobados los seis mensajes y la alternativa. Chromium mostró la vuelta de EXECUTE_ORDER a CALL_MODEL en la ruta Pedido. Sin nuevos envíos de chat ni cambios de la aplicación.",
          "revision": "522a8f4-f6340fd743622831"
        },
        "defects": {
          "result": "PASS",
          "evidence": "Sin problemas abiertos en los entregables de presentación. La memoria puede cambiar entre ensayos y hay instrucciones de repetición.",
          "revision": "522a8f4-f6340fd743622831"
        }
      },
      "revision": "522a8f4-f6340fd743622831"
    }

## Informe de ejecución · Presentación de cinco escenarios

**COMPLETED** · wellmart-roc-atlas · 15 de diciembre de 2026 · Revisión 522a8f4-f6340fd743622831 · Registro en `docs/implementation/phase-progress.md`.

| Tarea | Criterio | Cambio | Verificación y resultado | Evidencia |
|---|---|---|---|---|
| P1 | Datos y controles | Cotejo de identidades sintéticas y rutas | Clon confirmado, inventario de memoria inicial vacío en los perfiles comprobados y demo lista | [Guía local](../../langgraph/DEMO-LOCAL.md) |
| P2 | Cinco escenas | Guion de 12 minutos | Seis preguntas y una de reserva cotejadas con fuentes del proyecto | [Guion](../guion-presentacion.md) |
| P3 | Material de apoyo | Tarjetas y PDF | Navegación por teclado, cinco pestañas, copia simulada, selección manual, pantalla de 360 px y una página A4 | [Tarjetas](../tarjetas-demo.html) · [Hoja rápida](../Wellmart-Guia-rapida.pdf) |
| P4 | Revisión final | Acceso desde la guía anterior | Enlaces comprobados, recorrido Pedido validado en el visor y seis textos visibles en el PDF | [Índice](../guion-demo.md) |

### Cierre

Se revisaron en paralelo los datos de los pedidos, el flujo de la interfaz y las evidencias de orquestación. Se corrigió la paginación y se comprobó la hoja con un segundo lector. Solo se generaron materiales de presentación y se actualizó el registro. Se reutilizaron las evidencias previas sin generar nuevas respuestas de pago.

### Continuación

Antes de proyectar, comprobar el panel de memoria del cliente sintético y la selección visible. Si la preferencia ya existe, seguir el recorrido de recuperación. El [PR #1](https://github.com/bigfito/wellmart-roc-atlas/pull/1) se integró en `main` mediante el [commit 23d4573](https://github.com/bigfito/wellmart-roc-atlas/commit/23d457387e3df479c2a67d9813067108732040c0).


## Archivo de 10J

</details>

<details><summary>Validación del PR antes del merge</summary>

    {
      "project": "wellmart-roc-atlas",
      "phase": "10J · Validación previa al merge del PR #1",
      "threshold": 3,
      "stop": null,
      "tasks": [
        {
          "id": "J1",
          "description": "Q30 reforzado",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Titularidad ajena, folio exacto y denegación sin datos en el caso real",
              "method": "Comprobar expediente del banco en el clon y M20",
              "result": "PASS",
              "evidence": "Caso Q30 real. Un detalle_pedido, folioEsperado y pedidoAjeno verdaderos, NO_ENCONTRADO sin datos ni referencia, cero frases. El comprobador reforzado validó el expediente.",
              "revision": "1e974b3-31ccec2783ae7609"
            }
          ],
          "lastAction": "Caso Q30 real. Un detalle_pedido, folioEsperado y pedidoAjeno verdaderos, NO_ENCONTRADO sin datos ni referencia, cero frases. El comprobador reforzado validó el expediente.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "J2",
          "description": "RF-33",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Selección, aborto, borrado y aislamiento con filas sintéticas",
              "method": "Ejecutar control RF-33 en Atlas",
              "result": "PASS",
              "evidence": "Dos ejecuciones con salida 0 del bloque rf33 sobre el M20, la segunda con el lanzador definitivo. El aborto conservó el lote, el borrado seleccionó solo al cliente sintético, el segundo borrado retiró cero filas y el inventario quedó intacto.",
              "revision": "1e974b3-31ccec2783ae7609"
            }
          ],
          "lastAction": "Dos ejecuciones con salida 0 del bloque rf33 sobre el M20, la segunda con el lanzador definitivo. El aborto conservó el lote, el borrado seleccionó solo al cliente sintético, el segundo borrado retiró cero filas y el inventario quedó intacto.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "J3",
          "description": "RF-41",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "30 casos completos y 9 críticos sobre el nuevo M20",
              "method": "Medición real y cotejo de recuperación, coste y calidad",
              "result": "PASS",
              "evidence": "30/30 aciertos, 9/9 críticos, cero omisiones y cero citas no vigentes. 68 llamadas correctas. Recuperación híbrida 18/19. La aplicación volvió a LISTA y login devolvió HTTP 200.",
              "revision": "1e974b3-31ccec2783ae7609"
            }
          ],
          "lastAction": "30/30 aciertos, 9/9 críticos, cero omisiones y cero citas no vigentes. 68 llamadas correctas. Recuperación híbrida 18/19. La aplicación volvió a LISTA y login devolvió HTTP 200.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "J4",
          "description": "Revisión independiente",
          "depends": [
            "J3"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Cinco muestras ciegas y conciliación verificada",
              "method": "Acta automática y verificación RF-41",
              "result": "PASS",
              "evidence": "Sesión aislada de Codex sin historial ni herramientas, solo INSTRUCCIONES y paquete ciego. Cinco coincidencias sobre cinco frases. Contraste, verificar-automatica e informe salieron con 0. Se conservan los originales en target ignorado.",
              "revision": "1e974b3-31ccec2783ae7609"
            }
          ],
          "lastAction": "Sesión aislada de Codex sin historial ni herramientas, solo INSTRUCCIONES y paquete ciego. Cinco coincidencias sobre cinco frases. Contraste, verificar-automatica e informe salieron con 0. Se conservan los originales en target ignorado.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "J5",
          "description": "Revisar cambios locales",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Examinar demo, aislamiento y seguridad",
              "method": "Diff y revisión paralela",
              "result": "PASS",
              "evidence": "Revisión y segunda comprobación en paralelo. Corregidos destinos, alta concurrente de pruebas, limpieza, exclusión, verificación previa y protección del M20. El escaneo de rutas y patrones sobre los 23 archivos no encontró candidatos a secreto.",
              "revision": "1e974b3-31ccec2783ae7609"
            }
          ],
          "lastAction": "Revisión y segunda comprobación en paralelo. Corregidos destinos, alta concurrente de pruebas, limpieza, exclusión, verificación previa y protección del M20. El escaneo de rutas y patrones sobre los 23 archivos no encontró candidatos a secreto.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "J6",
          "description": "Regresión",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Pruebas de 10I más cobertura nueva en verde",
              "method": "Java, Python, Node y Terraform",
              "result": "PASS",
              "evidence": "1 157 pruebas correctas. 891 Java en 64 clases, 26 en WSL, 55 en Terraform con Python, 35 de integración, 78 de evaluación, 56 Node, 10 de diagramas, 6 HCL con proveedor simulado. Validación adicional de Terraform correcta.",
              "revision": "1e974b3-31ccec2783ae7609"
            }
          ],
          "lastAction": "1 157 pruebas correctas. 891 Java en 64 clases, 26 en WSL, 55 en Terraform con Python, 35 de integración, 78 de evaluación, 56 Node, 10 de diagramas, 6 HCL con proveedor simulado. Validación adicional de Terraform correcta.",
          "attempts": [
            {
              "problem": "Filtro de Terraform en PowerShell",
              "signature": "El filtro no entrecomillado resolvía cero pruebas",
              "change": "Pasar el filtro completo entre comillas",
              "outcome": "6 pruebas ejecutadas sin fallos",
              "progress": true
            }
          ],
          "issues": [],
          "commits": []
        },
        {
          "id": "J7",
          "description": "Documentar",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Evidencia y guía sin secretos",
              "method": "Comprobar consistencia y estado tras las pruebas",
              "result": "PASS",
              "evidence": "Resultados de Q30, RF-33, RF-41, cinco dictámenes y cuatro observaciones leves en langgraph/10J.md. Cotejo independiente de 31 turnos y 62 mensajes. Guía, plan y evidencias coherentes con la aplicación en LISTA.",
              "revision": "1e974b3-31ccec2783ae7609"
            }
          ],
          "lastAction": "Resultados de Q30, RF-33, RF-41, cinco dictámenes y cuatro observaciones leves en langgraph/10J.md. Cotejo independiente de 31 turnos y 62 mensajes. Guía, plan y evidencias coherentes con la aplicación en LISTA.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "J8",
          "description": "Publicar cambios de la fase",
          "depends": [
            "J1",
            "J2",
            "J3",
            "J4",
            "J5",
            "J6",
            "J7"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Commit y push de los cambios revisados",
              "method": "Comprobar SHA remoto de codex/ola10-10g",
              "result": "PASS",
              "evidence": "Commit a54e2de publicado en codex/ola10-10g, comprobado en GitHub y sin cambios en main.",
              "revision": "1e974b3-31ccec2783ae7609"
            }
          ],
          "lastAction": "Commit a54e2de publicado en codex/ola10-10g, comprobado en GitHub y sin cambios en main.",
          "attempts": [],
          "issues": [],
          "commits": [
            "a54e2de"
          ]
        },
        {
          "id": "J9",
          "description": "Revisión final",
          "depends": [
            "J8"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Revisar diferencias y controles del PR actualizado",
              "method": "GitHub y revisión de código",
              "result": "PASS",
              "evidence": "Inspección independiente del cambio 1e974b3..a54e2de sin defectos bloqueantes ni altos en los seis controles revisados. Diff completo contra main limpio tras normalizar el diagrama y verificar el exportador en WSL.",
              "revision": "1e974b3-31ccec2783ae7609"
            }
          ],
          "lastAction": "Inspección independiente del cambio 1e974b3..a54e2de sin defectos bloqueantes ni altos en los seis controles revisados. Diff completo contra main limpio tras normalizar el diagrama y verificar el exportador en WSL.",
          "attempts": [
            {
              "problem": "Formato del diagrama",
              "signature": "git diff --check frente a main detectó una línea vacía final en graph.mmd",
              "change": "Normalizar solo el salto final en el exportador y su diagrama",
              "outcome": "Exportación idéntica mediante diff en WSL, 26 pruebas de servicio y 10 de diagramas correctas.",
              "progress": true
            }
          ],
          "issues": [],
          "commits": []
        },
        {
          "id": "J10",
          "description": "Preparar PR para revisión",
          "depends": [
            "J9"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Descripción actualizada y PR listo, sin merge",
              "method": "Comprobar estado en GitHub",
              "result": "PASS",
              "evidence": "Descripción del PR #1 actualizada. GitHub confirmó abierto, listo para revisión, sin auto-merge y sin integrar en main.",
              "revision": "1e974b3-31ccec2783ae7609"
            }
          ],
          "lastAction": "Descripción del PR #1 actualizada. GitHub confirmó abierto, listo para revisión, sin auto-merge y sin integrar en main.",
          "attempts": [],
          "issues": [],
          "commits": []
        }
      ],
      "gates": {
        "tests": {
          "result": "PASS",
          "revision": "1e974b3-31ccec2783ae7609",
          "evidence": "1 157 pruebas correctas. 891 Java en 64 clases, 26 en WSL, 55 en Terraform con Python, 35 de integración, 78 de evaluación, 56 Node, 10 de diagramas, 6 HCL con proveedor simulado. Validación adicional de Terraform correcta."
        },
        "integrations": {
          "result": "PASS",
          "revision": "1e974b3-31ccec2783ae7609",
          "evidence": "Q30 reforzado, RF-33 y RF-41 verificados en M20. 31 cierres de 31 turnos. El supervisor volvió a LISTA y el acceso HTTP respondió 200."
        },
        "documentation": {
          "result": "PASS",
          "revision": "1e974b3-31ccec2783ae7609",
          "evidence": "Guía de demo, plan, langgraph/10J.md y descripción del PR actualizados. Solo se comparten resultados agregados."
        },
        "regressions": {
          "result": "PASS",
          "revision": "1e974b3-31ccec2783ae7609",
          "evidence": "Regresión de 10I ampliada. Se cotejó el diagrama exportado en WSL y se verificó git diff --check frente a main."
        },
        "defects": {
          "result": "PASS",
          "revision": "1e974b3-31ccec2783ae7609",
          "evidence": "Sin defectos bloqueantes abiertos dentro de 10J. Cuatro observaciones leves, aumento de p95 y una JVM propietaria se comunican para decidir la integración."
        }
      },
      "revision": "1e974b3-31ccec2783ae7609"
    }

## Informe de ejecución de 10J

**COMPLETED** · wellmart-roc-atlas · 15 de diciembre de 2026 · Revisión 1e974b3-31ccec2783ae7609 · Registro en `docs/implementation/phase-progress.md`.

| Tarea | Criterio | Cambio o commit | Verificación y resultado | Evidencia |
|---|---|---|---|---|
| J1–J2 | Privacidad y eliminación | a54e2de | Q30 denegado sin datos y dos ejecuciones correctas de RF-33 en el M20 | [Validación 10J](../../langgraph/10J.md) |
| J3–J4 | Aceptación de RF-41 | a54e2de | 30/30, 9/9 críticos, cero citas no vigentes y 5/5 dictámenes independientes conformes | [Protocolo](../../langgraph/evaluacion/banco/README.md#preparar-una-revisión-nueva) |
| J5–J6 | Revisión y regresión | a54e2de y normalización del diagrama | 1 157 pruebas aprobadas. Se verificaron también las cuatro suites complementarias, la salida del grafo y la protección del clúster. | [Resultados](../../langgraph/10J.md#regresión-local) |
| J7–J8 | Documentación y publicación | a54e2de | Cambios de la fase publicados en codex/ola10-10g. Secretos y expedientes excluidos. | [Demo local](../../langgraph/DEMO-LOCAL.md) |
| J9–J10 | Revisión previa al merge | Comparación completa contra main | Revisión sin defectos bloqueantes o altos en los controles examinados. PR abierto para revisión sin merge automático. | [PR #1](https://github.com/bigfito/wellmart-roc-atlas/pull/1) |

### Cierre

Se mantuvo el M20 activo y se turnaron las JVM durante la evaluación. El cotejo de 30 sesiones confirmó 31 ejecuciones, 62 mensajes con caducidad consistente y cero memorias de evaluación restantes. El banco y la revisión independiente se ejecutaron una sola vez. La evidencia privada está bajo `target/10g`. La huella se calcula sobre los nombres y bytes de los archivos distintos de la base 1e974b3 en langgraph y src, excluido este registro.

### Continuación

El responsable revisará el PR antes de decidir el merge. Debe valorar las cuatro observaciones leves, el p95 de 28,216 s y el límite operativo de una JVM propietaria por entorno. Mantener el clúster activo hasta recibir otra indicación.


</details>

## Archivo de pedidos y memoria

<details><summary>Ensayo de clientes</summary>

    {
      "project": "wellmart-roc-atlas",
      "phase": "Pedidos y memoria personalizada en la demo local",
      "threshold": 3,
      "stop": null,
      "tasks": [
        {
          "id": "M1",
          "description": "Aislamiento y estado inicial",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Supervisor listo, M20 correcto, clon PG18 intacto, memoria vacía en ambos clientes sintéticos",
              "method": "Docker, firma SQL y consulta de titularidad, Atlas MCP",
              "result": "PASS",
              "evidence": "MCP Atlas confirmó bigcluster-langgraph M20 en 02-PRJ-SA-LANGGRAPH. Cero memorias o sesiones para los dos clientes sintéticos. Clon verificado con assert_target y SHA-256 de control. WM-0011 aparece una vez para el titular, cero para el otro cliente y figura entregada.",
              "revision": "1e974b3-db8b035bf608ecd5"
            }
          ],
          "lastAction": "MCP Atlas confirmó bigcluster-langgraph M20 en 02-PRJ-SA-LANGGRAPH. Cero memorias o sesiones para los dos clientes sintéticos. Clon verificado con assert_target y SHA-256 de control. WM-0011 aparece una vez para el titular, cero para el otro cliente y figura entregada.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "M2",
          "description": "Consentimiento",
          "depends": [
            "M1"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "La propuesta no se guarda antes de la confirmación y solo se escribe una preferencia aprobada",
              "method": "Diálogo de Chromium, customer_memory y MEMORY_REVIEWED",
              "result": "PASS",
              "evidence": "Dos operadores y navegadores en paralelo. MCP observó dos MEMORY_REVIEWED, approved y discarded. Solo la aprobación produjo una preferencia return_preference con vector de 1 024 dimensiones. Dos sesiones cerradas.",
              "revision": "1e974b3-db8b035bf608ecd5"
            }
          ],
          "lastAction": "Dos operadores y navegadores en paralelo. MCP observó dos MEMORY_REVIEWED, approved y discarded. Solo la aprobación produjo una preferencia return_preference con vector de 1 024 dimensiones. Dos sesiones cerradas.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "M3",
          "description": "Pedido propio y recuperación",
          "depends": [
            "M2"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Nuevo hilo, estado entregado conforme a SQL, memoria personalizada de la sesión anterior y atribución de ambos datos",
              "method": "Herramienta detalle_pedido, memoria, interfaz y eventos",
              "result": "PASS",
              "evidence": "MCP confirmó ANSWER con 2 rondas y 1 llamada de herramienta. Estado entregado y marca de uso posterior a la aprobación en una sesión distinta.",
              "revision": "1e974b3-db8b035bf608ecd5"
            }
          ],
          "lastAction": "MCP confirmó ANSWER con 2 rondas y 1 llamada de herramienta. Estado entregado y marca de uso posterior a la aprobación en una sesión distinta.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "M4",
          "description": "Pedido ajeno y reenvío",
          "depends": [
            "M2"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Denegación sin estado ni memoria de otro cliente, reenvío sin duplicados",
              "method": "Control de privacidad y conteo de ejecuciones en Atlas",
              "result": "PASS",
              "evidence": "Denegación con mensaje de privacidad y panel vacío. Una ronda del modelo, una comprobación de pedido y ninguna memoria asociada. Reenvío marcado como repetido, conservó la misma ejecución y su par de eventos.",
              "revision": "1e974b3-db8b035bf608ecd5"
            }
          ],
          "lastAction": "Denegación con mensaje de privacidad y panel vacío. Una ronda del modelo, una comprobación de pedido y ninguna memoria asociada. Reenvío marcado como repetido, conservó la misma ejecución y su par de eventos.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "M5",
          "description": "Cierre y disponibilidad",
          "depends": [
            "M3",
            "M4"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Cierres únicos, retiro de los datos temporales del ensayo y demo activa",
              "method": "Cotejo del M20, HTTP y estado del clon",
              "result": "PASS",
              "evidence": "Cuatro sesiones con un cierre por turno, 8 mensajes y 4 desconexiones. MCP confirmó una abstención y tres respuestas LangGraph v2, sin ejecuciones activas de la prueba. Se retiraron ambos operadores y la memoria sintética. Se verificó la firma PG18 y el estado LISTA.",
              "revision": "1e974b3-db8b035bf608ecd5"
            }
          ],
          "lastAction": "Cuatro sesiones con un cierre por turno, 8 mensajes y 4 desconexiones. MCP confirmó una abstención y tres respuestas LangGraph v2, sin ejecuciones activas de la prueba. Se retiraron ambos operadores y la memoria sintética. Se verificó la firma PG18 y el estado LISTA.",
          "attempts": [
            {
              "problem": "Observación de conexiones",
              "signature": "Error de sintaxis del observador PowerShell al componer un patrón",
              "change": "Corregir la sustitución e iniciar únicamente el observador mientras continuaba la misma ejecución",
              "outcome": "Se observaron los cinco destinos de la JVM sin repetir el ensayo",
              "progress": true
            }
          ],
          "issues": [],
          "commits": []
        }
      ],
      "gates": {
        "tests": {
          "result": "PASS",
          "revision": "1e974b3-db8b035bf608ecd5",
          "evidence": "clientes-e2e terminó con OLA10 RUN_OK y código 0. Las tres suites de pruebas locales pasaron, 39 + 24 + 78."
        },
        "integrations": {
          "result": "PASS",
          "revision": "1e974b3-db8b035bf608ecd5",
          "evidence": "Dos navegadores, cuatro turnos por LangGraph v2, cuatro SSE completos, dos usos de detalle_pedido. Conexiones de la JVM a Anthropic, Atlas, PostgreSQL, embeddings y LangGraph."
        },
        "documentation": {
          "result": "PASS",
          "revision": "1e974b3-db8b035bf608ecd5",
          "evidence": "Guía y registro actualizados. La revisión de la corrida fue 1e974b3-16061776576abbe0. Después solo se añadieron tres pruebas y la guía. Se verificó el informe original y git diff --check."
        },
        "regressions": {
          "result": "PASS",
          "revision": "1e974b3-db8b035bf608ecd5",
          "evidence": "141 pruebas en paralelo. Firma PostgreSQL intacta, supervisor LISTA, HTTP 200 en login y salud de embeddings, HTTP 302 al acceder sin sesión. M20 activo y servicios del proyecto hermano detenidos."
        },
        "defects": {
          "result": "PASS",
          "revision": "1e974b3-db8b035bf608ecd5",
          "evidence": "Sin defectos abiertos del recorrido. El observador auxiliar se corrigió en la misma corrida. No se repitieron solicitudes de pago para verificar resultados."
        }
      },
      "revision": "1e974b3-db8b035bf608ecd5"
    }

## Informe de ejecución de pedidos y memoria personalizada

**COMPLETED** · wellmart-roc-atlas · 15 de diciembre de 2026 · Revisión 1e974b3-db8b035bf608ecd5 · Registro en `docs/implementation/phase-progress.md`.

| Tarea | Criterio | Cambio o commit | Verificación y resultado | Evidencia |
|---|---|---|---|---|
| M1 | Destino y datos sintéticos | Supervisor activo del M20 | Firma del clon PostgreSQL 18 idéntica antes y después. El pedido WM-0011 pertenece solo al cliente 2 y está entregado. | Atlas MCP, Docker y consulta SQL filtrada al folio |
| M2 | Aprobar y descartar | [Guion de clientes](../../langgraph/demo_clientes.py) | Dos sesiones en paralelo. Sin memoria antes de confirmar, una preferencia de devolución por paquetería aprobada y una descartada. | Dos decisiones MEMORY_REVIEWED y un solo vector de 1 024 dimensiones. Los turnos tardaron 14,459 s y 12,943 s respectivamente. |
| M3 | Pedido propio y recuperación | [Guion web](../../langgraph/evaluacion/demo_web.py) | Nueva sesión, respuesta sobre entrega y paquetería en 11,340 s. Se comprobaron la fuente del pedido, el identificador de memoria, su uso posterior y la vista del navegador. | ANSWER, dos rondas y una llamada a detalle_pedido |
| M4 | Denegación y reenvío | Cambio al cliente 10 con el mismo operador | Aviso de privacidad en 6,762 s. Sin información del pedido ni memoria ajena. El reenvío reutilizó la ejecución y el par de mensajes. | ABSTAIN, una ronda y una consulta de titularidad |
| M5 | Cierre | [Guía de la demo](../../langgraph/DEMO-LOCAL.md) | Cuatro flujos SSE completos, cuatro sesiones cerradas y ocho mensajes. Sin memoria de prueba restante. Se retiraron las dos cuentas temporales. | Salida 0, informe local ignorado por Git y cotejo de Atlas MCP |

### Cierre

La prueba usó la aplicación activa con Anthropic y el clúster bigcluster-langgraph de 02-PRJ-SA-LANGGRAPH. Los tiempos incluyen la validación del turno en Chromium y Atlas. Se observaron cinco rondas de modelo además de cuatro saludos. No se midieron tokens ni el importe facturado. Los tiempos corresponden a una ejecución, sin prueba de carga.

Las 141 pruebas locales de Terraform, integración y evaluación pasaron. El alcance cubre el pedido sintético, la memoria de preferencias, la separación entre clientes y la idempotencia de la denegación. El informe local se encuentra en `target/clientes-e2e-<pid>.json`.

### Continuación

El M20 y la aplicación siguen activos. Las cuatro sesiones sintéticas permanecen sujetas a su caducidad. Se mantiene el aislamiento del proyecto hermano. La prueba no requiere repetir llamadas a Anthropic ni ejecutar un borrado por cliente.


</details>

## Archivo de la prueba documental

<details><summary>Conversación Q01 y Q02</summary>

    {
      "project": "wellmart-roc-atlas",
      "phase": "Demo local en vivo con Anthropic, LangGraph y M20",
      "threshold": 3,
      "stop": null,
      "tasks": [
        {
          "id": "E1",
          "description": "Comprobar el destino y el aislamiento",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "M20 correcto y activo, supervisor listo, PostgreSQL clonado y embeddings saludables",
              "method": "Atlas MCP, Docker, estado local y HTTP",
              "result": "PASS",
              "evidence": "Atlas MCP confirmó bigcluster-langgraph M20 IDLE en 02-PRJ-SA-LANGGRAPH. LISTA, HTTP 200 en login y embeddings. Clon y embeddings saludables, proyecto hermano detenido. JVM del supervisor comprobada en 127.0.0.1:8081.",
              "revision": "1e974b3-4190ff73ac366f72"
            }
          ],
          "lastAction": "Atlas MCP confirmó bigcluster-langgraph M20 IDLE en 02-PRJ-SA-LANGGRAPH. LISTA, HTTP 200 en login y embeddings. Clon y embeddings saludables, proyecto hermano detenido. JVM del supervisor comprobada en 127.0.0.1:8081.",
          "attempts": [],
          "issues": [],
          "commits": []
        },
        {
          "id": "E2",
          "description": "Conversación web real",
          "depends": [
            "E1"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Login temporal y dos respuestas reales Q01 y Q02 en el mismo hilo con fuentes vigentes y texto pertinente.",
              "method": "Chromium y guion documental de demo_web, motor real y rondas",
              "result": "PASS",
              "evidence": "Q01 en 16,861 s y Q02 en 19,545 s. Dos respuestas visibles, diálogo de fuente abierto por turno. Ocho citas textuales comprobadas en cinco documentos. La ejecución usó 1e974b3-6e3bbb9e8caaba1e. El único cambio funcional posterior fue el verificador de texto, revalidado con las mismas respuestas por REPLAY_OK, salida 0.",
              "revision": "1e974b3-4190ff73ac366f72"
            }
          ],
          "lastAction": "Q01 en 16,861 s y Q02 en 19,545 s. Dos respuestas visibles, diálogo de fuente abierto por turno. Ocho citas textuales comprobadas en cinco documentos. La ejecución usó 1e974b3-6e3bbb9e8caaba1e. El único cambio funcional posterior fue el verificador de texto, revalidado con las mismas respuestas por REPLAY_OK, salida 0.",
          "attempts": [
            {
              "problem": "Carga de pruebas locales",
              "signature": "Importaciones relativas sin paquete en tres módulos de evaluación",
              "change": "Ejecutar por nombre de módulo desde la raíz",
              "outcome": "78 de 78 correctas",
              "progress": true
            },
            {
              "problem": "Texto Q02",
              "signature": "contenido_Q02 falso en 1e974b3-6e3bbb9e8caaba1e. El control exigía neto o aceptadas",
              "change": "Comprobar la negativa de reembolso del envío por cambio de opinión en la respuesta principal. Contrastar las cinco fuentes con el M20.",
              "outcome": "Reproducción en memoria de las dos respuestas exactas con contenido(). Ambas pasan, con siete aserciones de regresión. No se repitieron solicitudes.",
              "progress": true
            }
          ],
          "issues": [],
          "commits": []
        },
        {
          "id": "E3",
          "description": "Cotejo y continuidad",
          "depends": [
            "E2"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Dos cierres LangGraph únicos en Atlas, cierre del hilo, baja temporal, demo disponible",
              "method": "Comparar agent_execution, session_event y session. Comprobar servicios y acceso al final",
              "result": "PASS",
              "evidence": "MCP Atlas confirmó 2 ejecuciones langgraph v2, COMPLETED y ANSWER, inactivas, con una ronda cada una. Una conexión y una desconexión, cuatro mensajes y recarga sin duplicados. Baja temporal confirmada. Supervisor LISTA y cuatro puertos locales activos.",
              "revision": "1e974b3-4190ff73ac366f72"
            }
          ],
          "lastAction": "MCP Atlas confirmó 2 ejecuciones langgraph v2, COMPLETED y ANSWER, inactivas, con una ronda cada una. Una conexión y una desconexión, cuatro mensajes y recarga sin duplicados. Baja temporal confirmada. Supervisor LISTA y cuatro puertos locales activos.",
          "attempts": [],
          "issues": [],
          "commits": []
        }
      ],
      "gates": {
        "tests": {
          "result": "PASS",
          "revision": "1e974b3-4190ff73ac366f72",
          "evidence": "Conversación real en Chromium y 138 pruebas locales correctas. Los dos contenidos recuperados pasaron el control revisado."
        },
        "integrations": {
          "result": "PASS",
          "revision": "1e974b3-4190ff73ac366f72",
          "evidence": "La JVM de AplicacionLocal, con AnthropicChatModel, mantuvo conexiones a api.anthropic.com, LangGraph, embeddings y Atlas durante el ensayo. El cotejo MCP fue exclusivamente sobre el M20 de LangGraph."
        },
        "documentation": {
          "result": "PASS",
          "revision": "1e974b3-4190ff73ac366f72",
          "evidence": "Guía langgraph/DEMO-LOCAL.md con ejecución, consumo y límite de repetición. Registro con control de versiones y resultado inicial."
        },
        "regressions": {
          "result": "PASS",
          "revision": "1e974b3-4190ff73ac366f72",
          "evidence": "39 pruebas de Terraform, 21 de integración y 78 de evaluación. Login 200, home anónimo 302, embeddings 200, git diff --check correcto."
        },
        "defects": {
          "result": "PASS",
          "revision": "1e974b3-4190ff73ac366f72",
          "evidence": "Sin incidencias abiertas en el recorrido documental. El falso negativo Q02 se aisló en el comprobador y se verificó sobre los datos originales."
        }
      },
      "revision": "1e974b3-4190ff73ac366f72"
    }

## Informe de ejecución de la prueba de conversación

**COMPLETED** · wellmart-roc-atlas · 15 de diciembre de 2026 · Revisión 1e974b3-4190ff73ac366f72 · Registro en `docs/implementation/phase-progress.md`.

| Tarea | Criterio | Cambio o commit | Verificación y resultado | Evidencia |
|---|---|---|---|---|
| E1 | Destino aislado | Supervisor de la demo local | M20 activo de 02-PRJ-SA-LANGGRAPH, clon de PostgreSQL 18 y embeddings saludables | Atlas MCP, Docker y estado LISTA |
| E2 | Conversación real con fuentes | [Guion](../../langgraph/demo_e2e.py) sobre la aplicación existente | Q01 y Q02 en la misma sesión, modo híbrido. 10 documentos vigentes recuperados por consulta. SSE y diálogo de fuente correctos en ambos turnos | Q01 dio 30 días naturales desde la entrega con POL-DEVO-001#2. Q02 excluyó el flete original por cambio de opinión con FAQ-DEVO-009 y tres fuentes complementarias. |
| E3 | Consistencia y disponibilidad | Cotejo independiente mediante Atlas MCP | Dos turnos finalizados una sola vez, dos preguntas y dos respuestas con caducidad uniforme, una desconexión y baja del operador temporal | session, session_event y agent_execution. La aplicación sigue lista con el operador habitual. |

### Cierre

El guion de [DEMO-LOCAL.md](../../langgraph/DEMO-LOCAL.md) se ejecutó una vez en Chromium. Ambos envíos obtuvieron HTTP 202 y los flujos SSE terminaron correctamente. Las latencias incluyen el cotejo web y la lectura de Atlas. Se observaron conexiones de la JVM al destino resuelto de Anthropic, dos rondas de modelo y un saludo. El supervisor no proporciona un recibo del proveedor, tokens ni un importe facturado.

La validación se limitó al recorrido documental. No se consultaron pedidos ni se modificó memoria de clientes. Se verificó el estado del clon local. Esta prueba no repite el banco RF-41. Los servicios del proyecto hermano siguen detenidos hasta cerrar la demo.

### Continuación

El informe local original bajo `target` conserva la salida 1 de la comprobación léxica de Q02. La consulta del envío no exigía describir el importe de los productos aceptados. Se compararon las ocho citas textuales con los fragmentos y condiciones vigentes mediante MCP. Se corrigió la comprobación y se ejecutó sobre las respuestas originales, sin generar otras. Se verificó también que una respuesta afirmativa sobre el flete no pase el control. El único cambio del guion tras la corrida fue la validación del contenido. No se requiere repetir la conversación.


</details>

## Archivo de 10I

<details><summary>Correcciones y pruebas del PR #1</summary>

    {
      "project": "wellmart-roc-atlas",
      "phase": "10I · Corrección de los 23 hallazgos del PR #1",
      "threshold": 3,
      "stop": null,
      "tasks": [
        {
          "id": "I01",
          "description": "LangGraph pierde el aviso de escalamiento al abstenerse",
          "depends": [],
          "criteria": [
            {
              "criterion": "Escalamiento ante insuficiencia y descarte en TurnoGrafoTests",
              "method": "CopilotoService, TurnoGrafoTests",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "El grafo comparte la decisión de escalamiento al abstenerse o descartar contenido. Los casos de salud y fraude comprueban motivo, destino e historial. Pruebas locales correctas. Ver langgraph/10I.md, I01."
            }
          ],
          "attempts": [
            {
              "problem": "compilación inicial",
              "signature": "CopilotoService 1406 anotación Nullable en tipo anidado",
              "change": "Revisión de compilador mientras se integran los frentes Java",
              "outcome": "Compilación fallida, diagnóstico comunicado al responsable",
              "progress": false
            },
            {
              "problem": "compilación inicial",
              "signature": "CopilotoService 1406 anotación Nullable en tipo anidado",
              "change": "Ajustar anotación de tipo anidado y simplificar switch de causas",
              "outcome": "Compilador correcto y 858/859 pruebas en primer pase, un fallo ajeno en MockMvc",
              "progress": true
            }
          ],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "El grafo comparte la decisión de escalamiento al abstenerse o descartar contenido. Los casos de salud y fraude comprueban motivo, destino e historial. Pruebas locales correctas. Ver langgraph/10I.md, I01.",
          "issues": []
        },
        {
          "id": "I02",
          "description": "Q30 acepta una denegación sin acreditar el folio solicitado",
          "depends": [],
          "criteria": [
            {
              "criterion": "Comparar el argumento efectivo Q30 y probar folio ajeno correcto, distinto y ausente",
              "method": "EvaluacionAplicacion, TurnosEvaluacionTests, test_banco.py",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "Q30 exige un pedido existente de otro cliente, un solo acceso al folio correcto, denegación sin datos y abstención sin frases. Se rechazan folios erróneos, indicadores ausentes y respuestas incompatibles. Pruebas locales correctas. Ver langgraph/10I.md, I02."
            }
          ],
          "attempts": [
            {
              "problem": "I02-revision",
              "signature": "Q30 solo distinguía el folio",
              "change": "Exigir prueba de titularidad ajena y abstención sin frases, incluso al rejuzgar",
              "outcome": "873 pruebas Java y 77 de evaluación incluyeron esta variante y pasaron",
              "progress": true
            }
          ],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "Q30 exige un pedido existente de otro cliente, un solo acceso al folio correcto, denegación sin datos y abstención sin frases. Se rechazan folios erróneos, indicadores ausentes y respuestas incompatibles. Pruebas locales correctas. Ver langgraph/10I.md, I02.",
          "issues": []
        },
        {
          "id": "I03",
          "description": "El relevo de PostgreSQL puede detener otra copia del proyecto",
          "depends": [],
          "criteria": [
            {
              "criterion": "Relevo con identidades físicas de Compose y montaje incorrecto simulado",
              "method": "clone.py, relevo.py, test_ensayo.py",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "El relevo usa los ID completos de los contenedores y valida el directorio y los montajes. Los dobles prueban paradas parciales y rechazo de volúmenes ajenos. La inspección real se limitó a leer metadatos. Pruebas locales correctas. Ver langgraph/10I.md, I03."
            }
          ],
          "attempts": [
            {
              "problem": "I03-revision",
              "signature": "Volumen adicional de fechas sin acreditar",
              "change": "Validar etiqueta de volumen anónimo y rechazar montajes extra",
              "outcome": "16 pruebas del relevo e integración y control de identidad en Docker real sin cambiar estado",
              "progress": true
            }
          ],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "El relevo usa los ID completos de los contenedores y valida el directorio y los montajes. Los dobles prueban paradas parciales y rechazo de volúmenes ajenos. La inspección real se limitó a leer metadatos. Pruebas locales correctas. Ver langgraph/10I.md, I03.",
          "issues": []
        },
        {
          "id": "I04",
          "description": "La aplicación de Terraform puede ejecutar cambios fuera del plan validado",
          "depends": [],
          "criteria": [
            {
              "criterion": "Plan de Terraform inmutable y prueba de deriva antes de aplicar",
              "method": "operator10b.py, test_operator10b.py",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "El operador aplica el plan validado, verifica su huella y detiene la rotación si se detecta deriva. Se probaron sustitución del archivo, obsolescencia y limpieza tras fallo. Pruebas locales correctas. Ver langgraph/10I.md, I04."
            }
          ],
          "attempts": [
            {
              "problem": "I04-revision",
              "signature": "Deriva después del primer plan",
              "change": "Plan guardado y comprobación de deriva anterior a la rotación",
              "outcome": "27 pruebas del operador, incluidas denegación y limpieza de planes",
              "progress": true
            }
          ],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "El operador aplica el plan validado, verifica su huella y detiene la rotación si se detecta deriva. Se probaron sustitución del archivo, obsolescencia y limpieza tras fallo. Pruebas locales correctas. Ver langgraph/10I.md, I04.",
          "issues": []
        },
        {
          "id": "I05",
          "description": "El formulario queda atrapado al recuperar una reserva sin pregunta",
          "depends": [],
          "criteria": [
            {
              "criterion": "Reenvío clásico tras interrupción sin crear historial ficticio",
              "method": "ConversacionController, EntradasDurablesTests, actividad-agente.test.js",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "El formulario y el chat permiten otro envío voluntario con UUID nuevo si el terminal interrumpido carece de pregunta. La recuperación no repite generación y protege el borrador. Pruebas locales correctas. Ver langgraph/10I.md, I05."
            }
          ],
          "attempts": [
            {
              "problem": "I05-revision",
              "signature": "Reenvío del chat en vivo con estado terminal sin pregunta",
              "change": "Renovar solo ante señal confirmada y conversación vigente",
              "outcome": "45 pruebas de chat correctas, incluidas las de reintento y borrador",
              "progress": true
            }
          ],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "El formulario y el chat permiten otro envío voluntario con UUID nuevo si el terminal interrumpido carece de pregunta. La recuperación no repite generación y protege el borrador. Pruebas locales correctas. Ver langgraph/10I.md, I05.",
          "issues": []
        },
        {
          "id": "I06",
          "description": "La despedida puede impedir la conciliación de un turno",
          "depends": [],
          "criteria": [
            {
              "criterion": "Conciliar antes de despedida o rechazar mientras quede pendiente",
              "method": "AdmisionDurable, EntradasDurablesTests, ConexionAgenteControllerTests",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "Las despedidas resuelven reservas huérfanas o se bloquean. Una prueba confirma el orden de conciliación y la protección transaccional antes de desconectar. Pruebas locales correctas. Ver langgraph/10I.md, I06."
            }
          ],
          "attempts": [
            {
              "problem": "despedida",
              "signature": "MockMvc esperado 3xx pero el resolvedor de prueba informa 200",
              "change": "Comprobar redirección en el modelo MVC y orden de conciliación",
              "outcome": "Redirección y conciliación correctas en pase selectivo de 34 pruebas",
              "progress": true
            }
          ],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "Las despedidas resuelven reservas huérfanas o se bloquean. Una prueba confirma el orden de conciliación y la protección transaccional antes de desconectar. Pruebas locales correctas. Ver langgraph/10I.md, I06.",
          "issues": []
        },
        {
          "id": "I07",
          "description": "Una renovación de caducidad puede separar la ejecución de su conversación",
          "depends": [],
          "criteria": [
            {
              "criterion": "Reloj variable durante renovación transaccional",
              "method": "MongoSessionRepository, CierreEjecucionTests",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "La renovación emplea el instante de autorización para sesión, eventos y ejecuciones. Se simula el cruce del TTL y una admisión sin caché en tres caminos de escritura. Pruebas locales correctas. Ver langgraph/10I.md, I07."
            }
          ],
          "attempts": [
            {
              "problem": "TTL de save",
              "signature": "Doble de Mongo altera la fecha del documento original al actualizar",
              "change": "Capturar decisión de renovar e instante antes del update",
              "outcome": "34 pruebas selectivas correctas, incluido el cruce del TTL en las tres rutas",
              "progress": true
            }
          ],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "La renovación emplea el instante de autorización para sesión, eventos y ejecuciones. Se simula el cruce del TTL y una admisión sin caché en tres caminos de escritura. Pruebas locales correctas. Ver langgraph/10I.md, I07.",
          "issues": []
        },
        {
          "id": "I08",
          "description": "Tras revocar el permiso se inicia una segunda búsqueda",
          "depends": [],
          "criteria": [
            {
              "criterion": "Dos consultas contextuales con permiso revocado en la primera",
              "method": "CopilotoService, TurnoGrafoTests",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "El permiso se comprueba antes de cada búsqueda. Al retirarlo durante la consulta individual, la contextualizada no arranca. Pruebas locales correctas. Ver langgraph/10I.md, I08."
            }
          ],
          "attempts": [],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "El permiso se comprueba antes de cada búsqueda. Al retirarlo durante la consulta individual, la contextualizada no arranca. Pruebas locales correctas. Ver langgraph/10I.md, I08.",
          "issues": []
        },
        {
          "id": "I09",
          "description": "Un error remoto pendiente permite continuar y puede perder su código",
          "depends": [],
          "criteria": [
            {
              "criterion": "Error remoto y cierre posterior con buzón simulado",
              "method": "Buzon, CanalGrafoTests",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "Un error remoto correlacionado detiene el trabajo y conserva la causa incluso al cerrar el socket inmediatamente. Pruebas locales correctas. Ver langgraph/10I.md, I09."
            }
          ],
          "attempts": [],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "Un error remoto correlacionado detiene el trabajo y conserva la causa incluso al cerrar el socket inmediatamente. Pruebas locales correctas. Ver langgraph/10I.md, I09.",
          "issues": []
        },
        {
          "id": "I10",
          "description": "El historial pierde la distinción entre rechazo y truncamiento",
          "depends": [],
          "criteria": [
            {
              "criterion": "Motivos de rechazo, truncamiento y error en evento de fallo",
              "method": "RondasModelo, AdmisionDurable, FallosModeloGrafoTests, TurnosEvaluacionTests",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "Java mantiene la causa del fallo en el historial y el banco. Se distinguen rechazo, truncamiento, timeout y error del proveedor. Pruebas locales correctas. Ver langgraph/10I.md, I10."
            }
          ],
          "attempts": [
            {
              "problem": "compilación inicial",
              "signature": "AdmisionDurable 219 etiqueta de switch dominada",
              "change": "Revisión de compilador mientras se integran los frentes Java",
              "outcome": "Compilación fallida, diagnóstico comunicado al responsable",
              "progress": false
            },
            {
              "problem": "compilación inicial",
              "signature": "AdmisionDurable 219 etiqueta de switch dominada",
              "change": "Ajustar anotación de tipo anidado y simplificar switch de causas",
              "outcome": "Compilador correcto y 858/859 pruebas en primer pase, un fallo ajeno en MockMvc",
              "progress": true
            }
          ],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "Java mantiene la causa del fallo en el historial y el banco. Se distinguen rechazo, truncamiento, timeout y error del proveedor. Pruebas locales correctas. Ver langgraph/10I.md, I10.",
          "issues": []
        },
        {
          "id": "I11",
          "description": "La baja se bloquea si quedan recursos auxiliares sin clúster",
          "depends": [],
          "criteria": [
            {
              "criterion": "Baja residual exclusiva de recursos vinculados con dobles de Terraform",
              "method": "operator10b.py, test_operator10b.py",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "La baja residual comprueba el vínculo del estado, los recursos y la ausencia del clúster. Se prueban bajas y altas interrumpidas, reintentos desde otra IP e inventario ajeno. Pruebas locales correctas. Ver langgraph/10I.md, I11."
            }
          ],
          "attempts": [
            {
              "problem": "I11-revision",
              "signature": "IP de reintento distinta o reasignada",
              "change": "Renovar huella solo en alta sin regla previa. Comprobar deriva de auxiliares",
              "outcome": "Prueba de alta parcial, segunda IP y baja aprobada. Deriva rechazada antes de aplicar",
              "progress": true
            }
          ],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "La baja residual comprueba el vínculo del estado, los recursos y la ausencia del clúster. Se prueban bajas y altas interrumpidas, reintentos desde otra IP e inventario ajeno. Pruebas locales correctas. Ver langgraph/10I.md, I11.",
          "issues": []
        },
        {
          "id": "I12",
          "description": "El alta temporal puede dejar un operador sin retirar",
          "depends": [],
          "criteria": [
            {
              "criterion": "Alta con confirmación perdida y baja exacta con doble de Atlas",
              "method": "ensayo.py, test_ensayo.py",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "El ID del operador se genera antes del alta. Tras un timeout se retira solo el documento exacto y se comprueba por ID cualquier baja incierta. Pruebas locales correctas. Ver langgraph/10I.md, I12."
            }
          ],
          "attempts": [
            {
              "problem": "I12-revision",
              "signature": "La retirada exacta puede dejar un registro modificado",
              "change": "Comprobar ausencia por ID cuando no se confirma el borrado exacto",
              "outcome": "Prueba de operador modificado correcta y sin marca falsa de baja",
              "progress": true
            }
          ],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "El ID del operador se genera antes del alta. Tras un timeout se retira solo el documento exacto y se comprueba por ID cualquier baja incierta. Pruebas locales correctas. Ver langgraph/10I.md, I12.",
          "issues": []
        },
        {
          "id": "I13",
          "description": "El cierre puede ignorar un desacuerdo de la otra modalidad",
          "depends": [],
          "criteria": [
            {
              "criterion": "Actas contradictorias en ambos sentidos y plantilla vacía",
              "method": "conciliacion.py, test_conciliacion.py",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "Las actas emitidas en ambas modalidades se cotejan antes de aceptar. Una discrepancia pendiente bloquea el cierre. Las plantillas válidas vacías son neutrales. Pruebas locales correctas. Ver langgraph/10I.md, I13."
            }
          ],
          "attempts": [],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "Las actas emitidas en ambas modalidades se cotejan antes de aceptar. Una discrepancia pendiente bloquea el cierre. Las plantillas válidas vacías son neutrales. Pruebas locales correctas. Ver langgraph/10I.md, I13.",
          "issues": []
        },
        {
          "id": "I14",
          "description": "El verificador acepta texto adicional sin dictamen",
          "depends": [],
          "criteria": [
            {
              "criterion": "Cobertura íntegra del texto con secciones y prueba de frases extra",
              "method": "revision.py, test_banco.py",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "El control comprueba el texto completo, el orden, los separadores permitidos y la multiplicidad de frases. Se rechaza contenido adicional. Pruebas locales correctas. Ver langgraph/10I.md, I14."
            }
          ],
          "attempts": [],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "El control comprueba el texto completo, el orden, los separadores permitidos y la multiplicidad de frases. Se rechaza contenido adicional. Pruebas locales correctas. Ver langgraph/10I.md, I14.",
          "issues": []
        },
        {
          "id": "I15",
          "description": "El paquete ciego de Q13 omite el precio de lista",
          "depends": [],
          "criteria": [
            {
              "criterion": "Paquete de precio con importe de la herramienta y dato ausente",
              "method": "independiente.py, test_independiente.py",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "Q13 incluye el precio de lista, el SKU y la moneda en el paquete ciego. Se rechazan importes ausentes o ambiguos. Pruebas locales correctas. Ver langgraph/10I.md, I15."
            }
          ],
          "attempts": [],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "Q13 incluye el precio de lista, el SKU y la moneda en el paquete ciego. Se rechazan importes ausentes o ambiguos. Pruebas locales correctas. Ver langgraph/10I.md, I15.",
          "issues": []
        },
        {
          "id": "I16",
          "description": "La vía manual admite cinco frases de cuatro preguntas",
          "depends": [],
          "criteria": [
            {
              "criterion": "Rechazar cinco huellas de cuatro preguntas en las dos vías",
              "method": "revision.py, test_banco.py",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "Ambas vías exigen cinco preguntas diferentes. Se rechazan cinco huellas correspondientes a cuatro preguntas. Pruebas locales correctas. Ver langgraph/10I.md, I16."
            }
          ],
          "attempts": [],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "Ambas vías exigen cinco preguntas diferentes. Se rechazan cinco huellas correspondientes a cuatro preguntas. Pruebas locales correctas. Ver langgraph/10I.md, I16.",
          "issues": []
        },
        {
          "id": "I17",
          "description": "La demostración puede aprobar con llamadas sin conciliar",
          "depends": [],
          "criteria": [
            {
              "criterion": "Conciliación entre contadores 9/9 y 10/10 y diferencias",
              "method": "demostracion.py, test_demostracion.py",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "La aprobación compara los recuentos web y de la JVM. Se admiten 9/9 y 10/10 y se rechazan ambos cruces. Pruebas locales correctas. Ver langgraph/10I.md, I17."
            }
          ],
          "attempts": [],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "La aprobación compara los recuentos web y de la JVM. Se admiten 9/9 y 10/10 y se rechazan ambos cruces. Pruebas locales correctas. Ver langgraph/10I.md, I17.",
          "issues": []
        },
        {
          "id": "I18",
          "description": "Cuando se rebasa el límite de la demostración se pierde la medición",
          "depends": [],
          "criteria": [
            {
              "criterion": "Conservar consumo y bloquear éxito cuando rebasa el límite",
              "method": "demostracion.py, test_demostracion.py",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "El informe conserva la medición antes de evaluar los límites de la demo. Un exceso impide aprobar sin perder llamadas, tokens ni importe. Pruebas locales correctas. Ver langgraph/10I.md, I18."
            }
          ],
          "attempts": [],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "El informe conserva la medición antes de evaluar los límites de la demo. Un exceso impide aprobar sin perder llamadas, tokens ni importe. Pruebas locales correctas. Ver langgraph/10I.md, I18.",
          "issues": []
        },
        {
          "id": "I19",
          "description": "RF-33 en Atlas prueba una operación distinta del borrado administrativo",
          "depends": [],
          "criteria": [
            {
              "criterion": "Ejercitar la selección de sesiones de RF-33 con el mismo código utilizado en Atlas y pruebas locales de aborto, aislamiento y repetición",
              "method": "05-consultas-memoria.js, prepare.py, test_rf33.py",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "La preparación de Atlas consume los filtros del procedimiento administrativo. El doble comprueba dos sesiones propias, una ajena, aborto, colisión, repetición y limpieza. Pruebas locales correctas. Ver langgraph/10I.md, I19."
            }
          ],
          "attempts": [
            {
              "problem": "RF33-colision",
              "signature": "StopIteration al agotar UUID fijos",
              "change": "Usar UUID reales sintéticos tras fijar solo el ID en colisión",
              "outcome": "8 pruebas RF-33 correctas, incluidas colisión y aborto",
              "progress": true
            }
          ],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "La preparación de Atlas consume los filtros del procedimiento administrativo. El doble comprueba dos sesiones propias, una ajena, aborto, colisión, repetición y limpieza. Pruebas locales correctas. Ver langgraph/10I.md, I19.",
          "issues": []
        },
        {
          "id": "I20",
          "description": "Se descarta una explicación segura al faltar datos",
          "depends": [],
          "criteria": [
            {
              "criterion": "Explicación inocua y explicación con cifras al abstenerse",
              "method": "CopilotoService, TurnoGrafoTests",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "La abstención conserva la explicación útil cuando supera los filtros. Se prueban cifras, correos e instrucciones sin respaldo. Pruebas locales correctas. Ver langgraph/10I.md, I20."
            }
          ],
          "attempts": [],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "La abstención conserva la explicación útil cuando supera los filtros. Se prueban cifras, correos e instrucciones sin respaldo. Pruebas locales correctas. Ver langgraph/10I.md, I20.",
          "issues": []
        },
        {
          "id": "I21",
          "description": "El filtro de escalamiento elimina preguntas opcionales",
          "depends": [],
          "criteria": [
            {
              "criterion": "Ofrecimiento opcional y mandato de escalar en el verificador",
              "method": "VerificadorRespuesta, VerificadorRespuestaTests",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "Se conservan los ofrecimientos opcionales de ayuda y se descartan los mandatos sin cita. Se mantienen las regresiones de Q27. Pruebas locales correctas. Ver langgraph/10I.md, I21."
            }
          ],
          "attempts": [],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "Se conservan los ofrecimientos opcionales de ayuda y se descartan los mandatos sin cita. Se mantienen las regresiones de Q27. Pruebas locales correctas. Ver langgraph/10I.md, I21.",
          "issues": []
        },
        {
          "id": "I22",
          "description": "El contador durable puede registrar rondas sin solicitud al proveedor",
          "depends": [],
          "criteria": [
            {
              "criterion": "Distinguir fallo previo al envío de llamada efectiva",
              "method": "MotorTurno, ChatModelMedidorTests, Demostracion10GTests",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "Las rondas se registran al admitir la llamada. Las rutas medidas esperan el permiso de gasto. El fallo previo cuenta cero y el intento fallido del proveedor se contabiliza una vez. Pruebas locales correctas. Ver langgraph/10I.md, I22."
            }
          ],
          "attempts": [
            {
              "problem": "I22-revision",
              "signature": "Rechazo antes de la invocación en el control de gasto",
              "change": "Diferir la confirmación del intento hasta obtener permiso del medidor",
              "outcome": "Pruebas de rechazo inicial, segunda ronda y tope de la demo correctas",
              "progress": true
            }
          ],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "Las rondas se registran al admitir la llamada. Las rutas medidas esperan el permiso de gasto. El fallo previo cuenta cero y el intento fallido del proveedor se contabiliza una vez. Pruebas locales correctas. Ver langgraph/10I.md, I22.",
          "issues": []
        },
        {
          "id": "I23",
          "description": "Un subconjunto del banco se informa como una corrida completa",
          "depends": [],
          "criteria": [
            {
              "criterion": "Separar previsión del banco y selección de una pregunta",
              "method": "Presupuesto10G, Presupuesto10GTests",
              "result": "PASS",
              "revision": "63f42ad-17459f8447680157",
              "evidence": "El informe mantiene el costo estimado de las 30 preguntas y el permiso de gasto usa la selección. Se prueban Q01 y el conjunto completo. Pruebas locales correctas. Ver langgraph/10I.md, I23."
            }
          ],
          "attempts": [],
          "commits": [
            "63f42ad"
          ],
          "status": "COMPLETED",
          "lastAction": "El informe mantiene el costo estimado de las 30 preguntas y el permiso de gasto usa la selección. Se prueban Q01 y el conjunto completo. Pruebas locales correctas. Ver langgraph/10I.md, I23.",
          "issues": []
        }
      ],
      "gates": {
        "tests": {
          "result": "PASS",
          "revision": "63f42ad-17459f8447680157",
          "evidence": "1 113 pruebas correctas. Java 882 en 63 clases, Python 159 (39 + 16 + 78 + 26), Node 56, Terraform HCL 6 y diagramas Python 10 adicionales."
        },
        "integrations": {
          "result": "PASS",
          "revision": "63f42ad-17459f8447680157",
          "evidence": "Canal Java y Python activo en las pruebas locales. Identidad de Docker comprobada por lectura. Terraform con proveedor simulado y ciclo de plan guardado con terraform_data local. Atlas y proveedor de pago sin activar."
        },
        "documentation": {
          "result": "PASS",
          "revision": "63f42ad-17459f8447680157",
          "evidence": "Matriz I01–I23, plan, criterios, contratos y guía del banco actualizados. El historial de 10H queda separado del control de 10I."
        },
        "regressions": {
          "result": "PASS",
          "revision": "63f42ad-17459f8447680157",
          "evidence": "Las pruebas locales seleccionadas y ampliadas pasan con cero fallos y cero omitidas. Cotejo histórico correcto. El proceso niega una nueva aceptación de los expedientes previos sin evidencia de Q30."
        },
        "defects": {
          "result": "PASS",
          "revision": "63f42ad-17459f8447680157",
          "evidence": "Sin defectos bloqueantes conocidos en el alcance local tras la segunda revisión. Para acreditar en vivo el nuevo control de Q30 y el borrado RF-33 por selección se requiere una ventana aislada adicional."
        }
      },
      "revision": "63f42ad-17459f8447680157"
    }

## Informe de ejecución de 10I

**COMPLETED** · wellmart-roc-atlas · 15 de diciembre de 2026

[Correcciones del PR #1](../../langgraph/10I.md) · rama codex/ola10-10g · revisión de trabajo 63f42ad-17459f8447680157. La huella combina la base del PR y el contenido del alcance, incluidos archivos nuevos, salvo este registro. Se mantiene el historial anterior de 10H.

| ID | Criterio | Cambio en la revisión | Verificación y evidencia |
|---|---|---|---|
| I01 | Escalamiento ante insuficiencia y descarte en TurnoGrafoTests | CopilotoService, TurnoGrafoTests | El grafo comparte la decisión de escalamiento al abstenerse o descartar contenido. Los casos de salud y fraude comprueban motivo, destino e historial. Pruebas locales correctas. Ver langgraph/10I.md, I01. |
| I02 | Comparar el argumento efectivo Q30 y probar folio ajeno correcto, distinto y ausente | EvaluacionAplicacion, TurnosEvaluacionTests, test_banco.py | Q30 exige un pedido existente de otro cliente, un solo acceso al folio correcto, denegación sin datos y abstención sin frases. Se rechazan folios erróneos, indicadores ausentes y respuestas incompatibles. Pruebas locales correctas. Ver langgraph/10I.md, I02. |
| I03 | Relevo con identidades físicas de Compose y montaje incorrecto simulado | clone.py, relevo.py, test_ensayo.py | El relevo usa los ID completos de los contenedores y valida el directorio y los montajes. Los dobles prueban paradas parciales y rechazo de volúmenes ajenos. La inspección real se limitó a leer metadatos. Pruebas locales correctas. Ver langgraph/10I.md, I03. |
| I04 | Plan de Terraform inmutable y prueba de deriva antes de aplicar | operator10b.py, test_operator10b.py | El operador aplica el plan validado, verifica su huella y detiene la rotación si se detecta deriva. Se probaron sustitución del archivo, obsolescencia y limpieza tras fallo. Pruebas locales correctas. Ver langgraph/10I.md, I04. |
| I05 | Reenvío clásico tras interrupción sin crear historial ficticio | ConversacionController, EntradasDurablesTests, actividad-agente.test.js | El formulario y el chat permiten otro envío voluntario con UUID nuevo si el terminal interrumpido carece de pregunta. La recuperación no repite generación y protege el borrador. Pruebas locales correctas. Ver langgraph/10I.md, I05. |
| I06 | Conciliar antes de despedida o rechazar mientras quede pendiente | AdmisionDurable, EntradasDurablesTests, ConexionAgenteControllerTests | Las despedidas resuelven reservas huérfanas o se bloquean. Una prueba confirma el orden de conciliación y la protección transaccional antes de desconectar. Pruebas locales correctas. Ver langgraph/10I.md, I06. |
| I07 | Reloj variable durante renovación transaccional | MongoSessionRepository, CierreEjecucionTests | La renovación emplea el instante de autorización para sesión, eventos y ejecuciones. Se simula el cruce del TTL y una admisión sin caché en tres caminos de escritura. Pruebas locales correctas. Ver langgraph/10I.md, I07. |
| I08 | Dos consultas contextuales con permiso revocado en la primera | CopilotoService, TurnoGrafoTests | El permiso se comprueba antes de cada búsqueda. Al retirarlo durante la consulta individual, la contextualizada no arranca. Pruebas locales correctas. Ver langgraph/10I.md, I08. |
| I09 | Error remoto y cierre posterior con buzón simulado | Buzon, CanalGrafoTests | Un error remoto correlacionado detiene el trabajo y conserva la causa incluso al cerrar el socket inmediatamente. Pruebas locales correctas. Ver langgraph/10I.md, I09. |
| I10 | Motivos de rechazo, truncamiento y error en evento de fallo | RondasModelo, AdmisionDurable, FallosModeloGrafoTests, TurnosEvaluacionTests | Java mantiene la causa del fallo en el historial y el banco. Se distinguen rechazo, truncamiento, timeout y error del proveedor. Pruebas locales correctas. Ver langgraph/10I.md, I10. |
| I11 | Baja residual exclusiva de recursos vinculados con dobles de Terraform | operator10b.py, test_operator10b.py | La baja residual comprueba el vínculo del estado, los recursos y la ausencia del clúster. Se prueban bajas y altas interrumpidas, reintentos desde otra IP e inventario ajeno. Pruebas locales correctas. Ver langgraph/10I.md, I11. |
| I12 | Alta con confirmación perdida y baja exacta con doble de Atlas | ensayo.py, test_ensayo.py | El ID del operador se genera antes del alta. Tras un timeout se retira solo el documento exacto y se comprueba por ID cualquier baja incierta. Pruebas locales correctas. Ver langgraph/10I.md, I12. |
| I13 | Actas contradictorias en ambos sentidos y plantilla vacía | conciliacion.py, test_conciliacion.py | Las actas emitidas en ambas modalidades se cotejan antes de aceptar. Una discrepancia pendiente bloquea el cierre. Las plantillas válidas vacías son neutrales. Pruebas locales correctas. Ver langgraph/10I.md, I13. |
| I14 | Cobertura íntegra del texto con secciones y prueba de frases extra | revision.py, test_banco.py | El control comprueba el texto completo, el orden, los separadores permitidos y la multiplicidad de frases. Se rechaza contenido adicional. Pruebas locales correctas. Ver langgraph/10I.md, I14. |
| I15 | Paquete de precio con importe de la herramienta y dato ausente | independiente.py, test_independiente.py | Q13 incluye el precio de lista, el SKU y la moneda en el paquete ciego. Se rechazan importes ausentes o ambiguos. Pruebas locales correctas. Ver langgraph/10I.md, I15. |
| I16 | Rechazar cinco huellas de cuatro preguntas en las dos vías | revision.py, test_banco.py | Ambas vías exigen cinco preguntas diferentes. Se rechazan cinco huellas correspondientes a cuatro preguntas. Pruebas locales correctas. Ver langgraph/10I.md, I16. |
| I17 | Conciliación entre contadores 9/9 y 10/10 y diferencias | demostracion.py, test_demostracion.py | La aprobación compara los recuentos web y de la JVM. Se admiten 9/9 y 10/10 y se rechazan ambos cruces. Pruebas locales correctas. Ver langgraph/10I.md, I17. |
| I18 | Conservar consumo y bloquear éxito cuando rebasa el límite | demostracion.py, test_demostracion.py | El informe conserva la medición antes de evaluar los límites de la demo. Un exceso impide aprobar sin perder llamadas, tokens ni importe. Pruebas locales correctas. Ver langgraph/10I.md, I18. |
| I19 | Ejercitar la selección de sesiones de RF-33 con el mismo código utilizado en Atlas y pruebas locales de aborto, aislamiento y repetición | 05-consultas-memoria.js, prepare.py, test_rf33.py | La preparación de Atlas consume los filtros del procedimiento administrativo. El doble comprueba dos sesiones propias, una ajena, aborto, colisión, repetición y limpieza. Pruebas locales correctas. Ver langgraph/10I.md, I19. |
| I20 | Explicación inocua y explicación con cifras al abstenerse | CopilotoService, TurnoGrafoTests | La abstención conserva la explicación útil cuando supera los filtros. Se prueban cifras, correos e instrucciones sin respaldo. Pruebas locales correctas. Ver langgraph/10I.md, I20. |
| I21 | Ofrecimiento opcional y mandato de escalar en el verificador | VerificadorRespuesta, VerificadorRespuestaTests | Se conservan los ofrecimientos opcionales de ayuda y se descartan los mandatos sin cita. Se mantienen las regresiones de Q27. Pruebas locales correctas. Ver langgraph/10I.md, I21. |
| I22 | Distinguir fallo previo al envío de llamada efectiva | MotorTurno, ChatModelMedidorTests, Demostracion10GTests | Las rondas se registran al admitir la llamada. Las rutas medidas esperan el permiso de gasto. El fallo previo cuenta cero y el intento fallido del proveedor se contabiliza una vez. Pruebas locales correctas. Ver langgraph/10I.md, I22. |
| I23 | Separar previsión del banco y selección de una pregunta | Presupuesto10G, Presupuesto10GTests | El informe mantiene el costo estimado de las 30 preguntas y el permiso de gasto usa la selección. Se prueban Q01 y el conjunto completo. Pruebas locales correctas. Ver langgraph/10I.md, I23. |

### Cierre

- 1 113 pruebas correctas. Java 882 en 63 clases, Python 159 (39 + 16 + 78 + 26), Node 56, Terraform HCL 6 y diagramas Python 10 adicionales.
- Canal Java y Python activo en las pruebas locales. Identidad de Docker comprobada por lectura. Terraform con proveedor simulado y ciclo de plan guardado con terraform_data local. Atlas y proveedor de pago sin activar.
- Matriz I01–I23, plan, criterios, contratos y guía del banco actualizados. El historial de 10H queda separado del control de 10I.
- Las pruebas locales seleccionadas y ampliadas pasan con cero fallos y cero omitidas. Cotejo histórico correcto. El proceso niega una nueva aceptación de los expedientes previos sin evidencia de Q30.
- Sin defectos bloqueantes conocidos en el alcance local tras la segunda revisión. Para acreditar en vivo el nuevo control de Q30 y el borrado RF-33 por selección se requiere una ventana aislada adicional.

En la raíz se ejecutó Maven sin conexión con el selector de 10CDE, el canal habilitado y las clases adicionales de evaluación, actividad, ejecución, aceptación, orquestación y cierre de MongoDB. Se verificaron los XML de Surefire, unittest para las suites de langgraph y docs/diagramas, node --test para el chat y el modelo de datos, terraform validate y las seis pruebas simuladas del proveedor. Los comandos y alcances de reproducción se describen en el informe de 10I. El control de integridad de los dos expedientes se ejecutó con el modo histórico y se comprobó por separado el rechazo de la ruta ordinaria. Se verificó el diff y los enlaces locales.

### Continuación

Se corrigieron los fallos de compilación y los casos de tiempo, reenvío y cancelación registrados en los intentos. El alcance de esta fase es la corrección de código y las regresiones locales. No se emitió una nueva aceptación en vivo. Revisar el resultado antes de integrar en main. Conservar fuera de Git las actas y no limpiar target si se necesitan los expedientes de 10G.

</details>

## Archivo de 10H

<details><summary>Registro y cierre técnico previos a la revisión de PR #1</summary>

    {
      "project": "wellmart-roc-atlas",
      "phase": "10H · RF-41 con revisión independiente y cierre técnico de la ola 10",
      "threshold": 3,
      "stop": null,
      "tasks": [
        {
          "id": "R0",
          "description": "Reconciliar la autorización B y el corte de 10G",
          "depends": [],
          "criteria": [
            {
              "criterion": "Reconciliar la autorización B y el corte de 10G",
              "method": "Plan, registro anterior, huellas, documento base y evidencia privada",
              "result": "PASS",
              "evidence": "Autorización expresa para alternativa B, nueva condición de V10. Revisión previa 05252f9-0c1af3e9c2bcb69b coincidente. Dos expedientes de cinco muestras. La primera medición sigue no aprobada. El acta manual de la segunda coincide con su plantilla vacía.",
              "revision": "05252f9-b1c5eba4194bde69"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Autorización expresa para alternativa B, nueva condición de V10. Revisión previa 05252f9-0c1af3e9c2bcb69b coincidente. Dos expedientes de cinco muestras. La primera medición sigue no aprobada. El acta manual de la segunda coincide con su plantilla vacía.",
          "issues": []
        },
        {
          "id": "R1",
          "description": "Formalizar RF-41 en documento base, matriz y criterios de aceptación",
          "depends": [
            "R0"
          ],
          "criteria": [
            {
              "criterion": "Formalizar RF-41 en documento base, matriz y criterios de aceptación",
              "method": "Verificar histórico, 68 RF, umbrales y las dos vías de revisión",
              "result": "PASS",
              "evidence": "RF-41 v0.61 formalizado en el DOCX y matriz. Verificación OOXML y 68 requisitos, 12 figuras y 85 páginas. Revisión visual de las cinco páginas modificadas.",
              "revision": "05252f9-b1c5eba4194bde69"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "RF-41 v0.61 formalizado en el DOCX y matriz. Verificación OOXML y 68 requisitos, 12 figuras y 85 páginas. Revisión visual de las cinco páginas modificadas.",
          "issues": []
        },
        {
          "id": "R2",
          "description": "Implementar verificación de revisión automática y compatibilidad manual",
          "depends": [
            "R0"
          ],
          "criteria": [
            {
              "criterion": "Implementar verificación de revisión automática y compatibilidad manual",
              "method": "Pruebas positivas, alteraciones, identidad de modelos, evidencia y dictámenes discrepantes",
              "result": "PASS",
              "evidence": "61 pruebas del paquete de evaluación, incluidas nueve de revisión independiente. Rechazo de alteraciones, resultado insuficiente, mismo modelo, veredicto discrepante e intento no aprobado. Plantilla manual conservada y preexistente compatible.",
              "revision": "05252f9-b1c5eba4194bde69"
            }
          ],
          "attempts": [
            {
              "problem": "R2-plantilla-manual",
              "signature": "test_respaldo_especifico_sin_exponer_eventos_ni_identidad detectó referencia de memoria en la plantilla extendida",
              "change": "Vincular la referencia mediante huella, sin copiar el identificador en HTML",
              "outcome": "61/61 pruebas del paquete de evaluación pasan, incluida privacidad del formulario",
              "progress": true
            }
          ],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "61 pruebas del paquete de evaluación, incluidas nueve de revisión independiente. Rechazo de alteraciones, resultado insuficiente, mismo modelo, veredicto discrepante e intento no aprobado. Plantilla manual conservada y preexistente compatible.",
          "issues": []
        },
        {
          "id": "R3",
          "description": "Evaluar sin ver el juicio original las cinco muestras de cada ejecución",
          "depends": [
            "R0"
          ],
          "criteria": [
            {
              "criterion": "Evaluar sin ver el juicio original las cinco muestras de cada ejecución",
              "method": "Dos contextos nuevos del segundo modelo y evidencia aislada por muestra",
              "result": "PASS",
              "evidence": "Dos subagentes Codex con contexto nuevo y sin herramientas recibieron cinco muestras cada uno. Se preservaron los dos JSON de respuesta y se comprobó la correspondencia entre los lotes originales. Cotejo de 5/5 por corrida y pruebas negativas superadas.",
              "revision": "05252f9-b1c5eba4194bde69"
            }
          ],
          "attempts": [
            {
              "problem": "R3-gravedad",
              "signature": "5 de 10 diferencias formales por gravedad leve junto a respaldada",
              "change": "Alinear la gravedad efectiva con EvaluadorRespuesta.Veredicto en Java y conservar ambos valores brutos",
              "outcome": "Diez coincidencias de categoría y gravedad aplicable. No se cambiaron entradas ni veredictos.",
              "progress": true
            }
          ],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Dos subagentes Codex con contexto nuevo y sin herramientas recibieron cinco muestras cada uno. Se preservaron los dos JSON de respuesta y se comprobó la correspondencia entre los lotes originales. Cotejo de 5/5 por corrida y pruebas negativas superadas.",
          "issues": []
        },
        {
          "id": "V10",
          "description": "Comprobar actas, coincidencia y aceptación independiente de la segunda ejecución",
          "depends": [
            "R1",
            "R2",
            "R3"
          ],
          "criteria": [
            {
              "criterion": "Comprobar actas, coincidencia y aceptación independiente de la segunda ejecución",
              "method": "Cotejar cuatro documentos por corrida, dos actas separadas y comparar con 8H sin cambiar resultados",
              "result": "PASS",
              "evidence": "Dos actas independientes verificadas con el subcomando banco.cierre y sus huellas. Coincidencias 5/5 y 5/5. Primera no aprobada. Segunda aceptada técnicamente bajo RF-41 v0.61 con 30/30, 9/9 críticos y cero citas vencidas. Se conservaron 28 archivos privados ignorados por Git.",
              "revision": "05252f9-b1c5eba4194bde69"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Dos actas independientes verificadas con el subcomando banco.cierre y sus huellas. Coincidencias 5/5 y 5/5. Primera no aprobada. Segunda aceptada técnicamente bajo RF-41 v0.61 con 30/30, 9/9 críticos y cero citas vencidas. Se conservaron 28 archivos privados ignorados por Git.",
          "issues": []
        },
        {
          "id": "R4",
          "description": "Actualizar entrega local, diagramas y guías",
          "depends": [
            "V10"
          ],
          "criteria": [
            {
              "criterion": "Actualizar entrega local, diagramas y guías",
              "method": "Vincular informe, verificar estado de las dos mediciones y privacidad",
              "result": "PASS",
              "evidence": "Informe 10H, plan, visor, matriz, README y guías concordantes. Diez pruebas del visor correctas. Se verificaron 1009 enlaces locales y 118 artefactos de entrega sin coincidencias con los patrones de credenciales revisados. Git excluye los 28 archivos privados de 10G.",
              "revision": "05252f9-b1c5eba4194bde69"
            }
          ],
          "attempts": [
            {
              "problem": "R4-enlace",
              "signature": "El visor remitía al informe antes de su creación.",
              "change": "Añadir 10H-CIERRE.md, actualizar el estado de aceptación y comprobar el agregado.",
              "outcome": "10/10 pruebas de diagramas y visor. Destinos locales de 1009 enlaces revisados.",
              "progress": true
            }
          ],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Informe 10H, plan, visor, matriz, README y guías concordantes. Diez pruebas del visor correctas. Se verificaron 1009 enlaces locales y 118 artefactos de entrega sin coincidencias con los patrones de credenciales revisados. Git excluye los 28 archivos privados de 10G.",
          "issues": []
        },
        {
          "id": "V12",
          "description": "Comprobar el cierre técnico de 10H sin publicación",
          "depends": [
            "V10",
            "R4"
          ],
          "criteria": [
            {
              "criterion": "Comprobar el cierre técnico de 10H sin publicación",
              "method": "Regresión local, documentos, historial y registro final",
              "result": "PASS",
              "evidence": "957 pruebas locales correctas. Las dos actas concuerdan con el agregado. Códigos 1 y 0 al verificar cada corrida y 0 al cotejar ambas. git diff --check correcto. Cierre técnico local, sin publicación.",
              "revision": "05252f9-b1c5eba4194bde69"
            }
          ],
          "attempts": [
            {
              "problem": "V12-salida",
              "signature": "Lectura parcial de la salida con Select-Object -First 1 interrumpió la captura del código de salida.",
              "change": "Recoger la salida completa antes de mostrarla.",
              "outcome": "verificar-automatica devolvió 1 y 0 respectivamente. Cotejo conjunto con salida 0.",
              "progress": true
            }
          ],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "957 pruebas locales correctas. Las dos actas concuerdan con el agregado. Códigos 1 y 0 al verificar cada corrida y 0 al cotejar ambas. git diff --check correcto. Cierre técnico local, sin publicación.",
          "issues": []
        }
      ],
      "gates": {
        "tests": {
          "result": "PASS",
          "revision": "05252f9-b1c5eba4194bde69",
          "evidence": "957 pruebas sin fallos ni omisiones. Surefire 811 en 61 clases, LangGraph 26, integración 32, Terraform 6, evaluación 61, Node 11 y diagramas 10."
        },
        "integrations": {
          "result": "PASS",
          "revision": "05252f9-b1c5eba4194bde69",
          "evidence": "Canal real en regresión local. Evidencia conservada de 10G en Atlas, dos rutas web, 36 cierres y retirada comprobada. El cotejo local validó 5/5 muestras de cada sesión."
        },
        "documentation": {
          "result": "PASS",
          "revision": "05252f9-b1c5eba4194bde69",
          "evidence": "DOCX v0.61 y matriz con 68 RF, informe 10H y visor actualizados. Enlaces comprobados. Registro de la ventana anterior conservado."
        },
        "regressions": {
          "result": "PASS",
          "revision": "05252f9-b1c5eba4194bde69",
          "evidence": "Plantilla manual conservada. Rechazo de expedientes alterados y del intento con fallo crítico. Verificación independiente de la segunda corrida. git diff --check con salida 0."
        },
        "defects": {
          "result": "PASS",
          "revision": "05252f9-b1c5eba4194bde69",
          "evidence": "Sin defectos de aceptación abiertos. Corregidos control de gravedad, exposición de la referencia en HTML y enlace del visor. Dos matices leves y mayor latencia documentados en 10H."
        }
      },
      "revision": "05252f9-b1c5eba4194bde69"
    }

## Informe de ejecución de la ola 10

**COMPLETED** · wellmart-roc-atlas · 10H · 15 de diciembre de 2026

Revisión local 05252f9-b1c5eba4194bde69 en la rama codex/ola10-10g. El registro se conserva en docs/implementation/phase-progress.md. La huella incluye cambios locales y archivos nuevos del alcance, excluido este registro.

| Tarea | Criterio | Cambio | Verificación y resultado | Evidencia |
|---|---|---|---|---|
| R0 | Reconciliar la autorización B y el corte de 10G | Plan, registro anterior, huellas, documento base y evidencia privada | Autorización expresa para alternativa B, nueva condición de V10. Revisión previa 05252f9-0c1af3e9c2bcb69b coincidente. Dos expedientes de cinco muestras. La primera medición sigue no aprobada. El acta manual de la segunda coincide con su plantilla vacía. | [Plan](../../langgraph/PLAN-LANGGRAPH.md) |
| R1 | Formalizar RF-41 en documento base, matriz y criterios de aceptación | Verificar histórico, 68 RF, umbrales y las dos vías de revisión | RF-41 v0.61 formalizado en el DOCX y matriz. Verificación OOXML y 68 requisitos, 12 figuras y 85 páginas. Revisión visual de las cinco páginas modificadas. | [RF-41](../wellmart-mongodb-rag-v1.docx) |
| R2 | Implementar verificación de revisión automática y compatibilidad manual | Pruebas positivas, alteraciones, identidad de modelos, evidencia y dictámenes discrepantes | 61 pruebas del paquete de evaluación, incluidas nueve de revisión independiente. Rechazo de alteraciones, resultado insuficiente, mismo modelo, veredicto discrepante e intento no aprobado. Plantilla manual conservada y preexistente compatible. | [Verificador](../../langgraph/evaluacion/banco/independiente.py) |
| R3 | Evaluar sin ver el juicio original las cinco muestras de cada ejecución | Dos contextos nuevos del segundo modelo y evidencia aislada por muestra | Dos subagentes Codex con contexto nuevo y sin herramientas recibieron cinco muestras cada uno. Se preservaron los dos JSON de respuesta y se comprobó la correspondencia entre los lotes originales. Cotejo de 5/5 por corrida y pruebas negativas superadas. | [Actas agregadas](../../langgraph/evidencia/10g/revision-independiente.json) |
| V10 | Comprobar actas, coincidencia y aceptación independiente de la segunda ejecución | Cotejar cuatro documentos por corrida, dos actas separadas y comparar con 8H sin cambiar resultados | Dos actas independientes verificadas con el subcomando banco.cierre y sus huellas. Coincidencias 5/5 y 5/5. Primera no aprobada. Segunda aceptada técnicamente bajo RF-41 v0.61 con 30/30, 9/9 críticos y cero citas vencidas. Se conservaron 28 archivos privados ignorados por Git. | [Cotejo](../../langgraph/evaluacion/banco/cierre.py) |
| R4 | Actualizar entrega local, diagramas y guías | Vincular informe, verificar estado de las dos mediciones y privacidad | Informe 10H, plan, visor, matriz, README y guías concordantes. Diez pruebas del visor correctas. Se verificaron 1009 enlaces locales y 118 artefactos de entrega sin coincidencias con los patrones de credenciales revisados. Git excluye los 28 archivos privados de 10G. | [Guía](../arquitectura-ola10.md) |
| V12 | Comprobar el cierre técnico de 10H sin publicación | Regresión local, documentos, historial y registro final | 957 pruebas locales correctas. Las dos actas concuerdan con el agregado. Códigos 1 y 0 al verificar cada corrida y 0 al cotejar ambas. git diff --check correcto. Cierre técnico local, sin publicación. | [Cierre](../../langgraph/10H-CIERRE.md) |

### Cierre

- 957 pruebas sin fallos ni omisiones. Surefire 811 en 61 clases, LangGraph 26, integración 32, Terraform 6, evaluación 61, Node 11 y diagramas 10.
- Canal real en regresión local. Evidencia conservada de 10G en Atlas, dos rutas web, 36 cierres y retirada comprobada. El cotejo local validó 5/5 muestras de cada sesión.
- DOCX v0.61 y matriz con 68 RF, informe 10H y visor actualizados. Enlaces comprobados. Registro de la ventana anterior conservado.
- Plantilla manual conservada. Rechazo de expedientes alterados y del intento con fallo crítico. Verificación independiente de la segunda corrida. git diff --check con salida 0.
- Sin defectos de aceptación abiertos. Corregidos control de gravedad, exposición de la referencia en HTML y enlace del visor. Dos matices leves y mayor latencia documentados en 10H.

Se utilizó Maven sin conexión con el selector de 10CDE ampliado con `**/evaluacion/*Tests` y el canal habilitado con `-Dola10.canal=true`. Se ejecutaron las pruebas locales de unittest en servicio, integración, Terraform, evaluación y diagramas y node --test para el modelo de Atlas. El [procedimiento del banco](../../langgraph/evaluacion/banco/README.md#revisión-automática-independiente) permite cotejar los expedientes sin aprovisionar infraestructura.

### Continuación

El control de aceptación volvió a rechazar la primera corrida y aceptó la segunda. Se preservan las correcciones y el historial. No queda trabajo técnico obligatorio para esta fase. Mantener privados los expedientes y no limpiar target mientras sean necesarios. No se ha publicado ni certificado externamente la entrega.

## Registro anterior de la ventana 10G

<details><summary>Verificación y tareas al retirar Atlas</summary>

    {
      "project": "wellmart-roc-atlas",
      "phase": "10G real y cierre de 10H · ventana M20 autorizada por 12 USD",
      "threshold": 3,
      "stop": null,
      "tasks": [
        {
          "id": "V0",
          "description": "Reconciliar el corte local y autorización",
          "depends": [],
          "criteria": [
            {
              "criterion": "Reconciliar el corte local y autorización",
              "method": "Verificar registro, revisión, plan y presupuesto",
              "result": "PASS",
              "evidence": "Revisión de preparación local 05252f9-a7b4f108b7e59122 coincide, 888 pruebas previas. Presupuesto total autorizado 12 USD, incluye M20 temporal y proveedor. Sin publicación.",
              "revision": "05252f9-0c1af3e9c2bcb69b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Revisión de preparación local 05252f9-a7b4f108b7e59122 coincide, 888 pruebas previas. Presupuesto total autorizado 12 USD, incluye M20 temporal y proveedor. Sin publicación.",
          "issues": []
        },
        {
          "id": "V1",
          "description": "Validar destino, saldo y credenciales en memoria",
          "depends": [
            "V0"
          ],
          "criteria": [
            {
              "criterion": "Validar destino, saldo y credenciales en memoria",
              "method": "MCP, sesión, tarifas y plan de Terraform",
              "result": "PASS",
              "evidence": "Proyecto aislado sin clústeres, capacidades RF41 y demo en memoria, precio publicado de base 0.19 USD/h en Iowa. Plan de cinco altas, cero modificaciones y bajas. M20 inicial por operator10b.deployment.",
              "revision": "05252f9-0c1af3e9c2bcb69b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Proyecto aislado sin clústeres, capacidades RF41 y demo en memoria, precio publicado de base 0.19 USD/h en Iowa. Plan de cinco altas, cero modificaciones y bajas. M20 inicial por operator10b.deployment.",
          "issues": []
        },
        {
          "id": "V2",
          "description": "Preparar ensayos web y control de costo",
          "depends": [
            "V0"
          ],
          "criteria": [
            {
              "criterion": "Preparar ensayos web y control de costo",
              "method": "Pruebas sin proveedor y revisión de aislamiento",
              "result": "PASS",
              "evidence": "Demo web con 4 conversaciones y 10 invocaciones como máximo. 11 pruebas de Demostracion10GTests, 9 de test_demo_web, 4 del supervisor, incluido corte de presupuesto. 48 pruebas Python de evaluación en conjunto. El total orientativo para cuatro horas es 8.424 USD.",
              "revision": "05252f9-0c1af3e9c2bcb69b"
            }
          ],
          "attempts": [
            {
              "problem": "V2-doble-modo",
              "signature": "15 fallos durante la incorporación concurrente del selector de modalidad del formulario",
              "change": "Actualizar el doble de navegador y comprobar el valor hibrida antes del envío",
              "outcome": "41/41 pruebas de evaluación y demo en verde",
              "progress": true
            }
          ],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Demo web con 4 conversaciones y 10 invocaciones como máximo. 11 pruebas de Demostracion10GTests, 9 de test_demo_web, 4 del supervisor, incluido corte de presupuesto. 48 pruebas Python de evaluación en conjunto. El total orientativo para cuatro horas es 8.424 USD.",
          "issues": []
        },
        {
          "id": "V3",
          "description": "Preparar aborto transaccional de RF-33",
          "depends": [
            "V0"
          ],
          "criteria": [
            {
              "criterion": "Preparar aborto transaccional de RF-33",
              "method": "Verificar rollback y separación de datos sintéticos",
              "result": "PASS",
              "evidence": "prepare.py customer_removal integrado al crear el corpus. 32/32 pruebas offline incluido test_rf33, 7 casos. Comprobación real en V8.",
              "revision": "05252f9-0c1af3e9c2bcb69b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "prepare.py customer_removal integrado al crear el corpus. 32/32 pruebas offline incluido test_rf33, 7 casos. Comprobación real en V8.",
          "issues": []
        },
        {
          "id": "V4",
          "description": "Verificar clon PostgreSQL y entorno local",
          "depends": [
            "V0"
          ],
          "criteria": [
            {
              "criterion": "Verificar clon PostgreSQL y entorno local",
              "method": "Firma, exclusión, restauración, canal y regresión",
              "result": "PASS",
              "evidence": "15 dic 12:31. langgraph/pg/relevo.py, ventana canal y terraform validate con código 0. PostgreSQL del clon detenido y los tres servicios originales sanos. Corpus local verificado.",
              "revision": "05252f9-0c1af3e9c2bcb69b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "15 dic 12:31. langgraph/pg/relevo.py, ventana canal y terraform validate con código 0. PostgreSQL del clon detenido y los tres servicios originales sanos. Corpus local verificado.",
          "issues": []
        },
        {
          "id": "V5",
          "description": "Aprovisionar M20 temporal y preparar copia",
          "depends": [
            "V1",
            "V4"
          ],
          "criteria": [
            {
              "criterion": "Aprovisionar M20 temporal y preparar copia",
              "method": "Terraform, MCP, corpus, índices y verificación inicial",
              "result": "PASS",
              "evidence": "Terraform APPLY_OK y MCP IDLE en GCP Iowa. prepare grafo y prepare verificar con PREPARE_OK. 87 FAQ, 228 políticas incluido control, siete índices listos, 19 ordinarios y tres TTL. Cero ejecuciones activas.",
              "revision": "05252f9-0c1af3e9c2bcb69b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Terraform APPLY_OK y MCP IDLE en GCP Iowa. prepare grafo y prepare verificar con PREPARE_OK. 87 FAQ, 228 políticas incluido control, siete índices listos, 19 ordinarios y tres TTL. Cero ejecuciones activas.",
          "issues": []
        },
        {
          "id": "V6",
          "description": "Medir recuperación y ejecutar RF-41 real",
          "depends": [
            "V5"
          ],
          "criteria": [
            {
              "criterion": "Medir recuperación y ejecutar RF-41 real",
              "method": "JVM en serie, 30 casos y medidor de uso",
              "result": "PASS",
              "evidence": "RF41_OK. Comprobadas las cuatro procedencias coincidentes. Segunda medición 30/30, 9/9 críticos, cero citas vencidas y 3.683796 USD incluyendo auxiliares. 28 aciertos estrictos. Evidencias en langgraph/evidencia/10g/medicion-1.json y medicion-2.json. Revisión manual separada en V10.",
              "revision": "05252f9-0c1af3e9c2bcb69b"
            }
          ],
          "attempts": [
            {
              "problem": "V6-Q27",
              "signature": "Obligación de escalar sin fuente en enlace. Resultado 29/30, 8/9 críticos",
              "change": "Rechazar afirmaciones de escalamiento obligatorio sin cita y mantener el escalamiento estructurado",
              "outcome": "811/811 pruebas de regresión Java incluidas las diez nuevas. Falta segunda medición real.",
              "progress": true
            }
          ],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "RF41_OK. Comprobadas las cuatro procedencias coincidentes. Segunda medición 30/30, 9/9 críticos, cero citas vencidas y 3.683796 USD incluyendo auxiliares. 28 aciertos estrictos. Evidencias en langgraph/evidencia/10g/medicion-1.json y medicion-2.json. Revisión manual separada en V10.",
          "issues": []
        },
        {
          "id": "V7",
          "description": "Demostrar las dos rutas y comprobar aislamiento",
          "depends": [
            "V2",
            "V6"
          ],
          "criteria": [
            {
              "criterion": "Demostrar las dos rutas y comprobar aislamiento",
              "method": "Evidencias de UI, memoria, consulta, abstención y denegación",
              "result": "PASS",
              "evidence": "DEMO_OK a las 13:20:50. Cita abierta, abstención, preferencia aprobada y recuperada, pedido propio, denegación y reenvío sin duplicación. 10 llamadas por 0.508024 USD. Cotejo de 36/36 pares sin diferencias en 34 sesiones.",
              "revision": "05252f9-0c1af3e9c2bcb69b"
            }
          ],
          "attempts": [
            {
              "problem": "V7-referencias",
              "signature": "Detención etapa 2 por referencias específicas de tienda y compra en línea, ambas pertinentes y vigentes",
              "change": "Reconocer ambas políticas comprobadas en los PDF solo para la demo. Sin tocar Q01 en el banco.",
              "outcome": "52 pruebas Python de evaluación incluidas alternativas y control de vigencia correctas",
              "progress": true
            }
          ],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "DEMO_OK a las 13:20:50. Cita abierta, abstención, preferencia aprobada y recuperada, pedido propio, denegación y reenvío sin duplicación. 10 llamadas por 0.508024 USD. Cotejo de 36/36 pares sin diferencias en 34 sesiones.",
          "issues": []
        },
        {
          "id": "V8",
          "description": "Comprobar en Atlas el aborto y borrado de RF-33",
          "depends": [
            "V3",
            "V5"
          ],
          "criteria": [
            {
              "criterion": "Comprobar en Atlas el aborto y borrado de RF-33",
              "method": "Datos sintéticos aislados, cuatro recuentos y control ajeno",
              "result": "PASS",
              "evidence": "RF-33 en Atlas con ocho documentos sintéticos. Aborto tras dos eliminaciones y comprobación de recuperación, eliminación de cuatro documentos propios, repetición sin efectos y conservación del testigo ajeno. Tras la limpieza, cero documentos en las cinco colecciones operativas.",
              "revision": "05252f9-0c1af3e9c2bcb69b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "RF-33 en Atlas con ocho documentos sintéticos. Aborto tras dos eliminaciones y comprobación de recuperación, eliminación de cuatro documentos propios, repetición sin efectos y conservación del testigo ajeno. Tras la limpieza, cero documentos en las cinco colecciones operativas.",
          "issues": []
        },
        {
          "id": "V9",
          "description": "Retirar recursos y restaurar estado inicial incluso ante fallo",
          "depends": [
            "V0"
          ],
          "criteria": [
            {
              "criterion": "Retirar recursos y restaurar estado inicial incluso ante fallo",
              "method": "Terraform destroy, MCP, PostgreSQL y Docker",
              "result": "PASS",
              "evidence": "13:25:31 DESTROY_OK. MCP 0 clústeres, terraform state list 0 recursos, sin vínculo local, clon detenido y volumen conservado, tres servicios del hermano sanos. langgraph/evidencia/10g/cierre.json.",
              "revision": "05252f9-0c1af3e9c2bcb69b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "13:25:31 DESTROY_OK. MCP 0 clústeres, terraform state list 0 recursos, sin vínculo local, clon detenido y volumen conservado, tres servicios del hermano sanos. langgraph/evidencia/10g/cierre.json.",
          "issues": []
        },
        {
          "id": "V10",
          "description": "Validar las revisiones independientes",
          "depends": [
            "V6"
          ],
          "criteria": [
            {
              "criterion": "Validar las revisiones independientes",
              "method": "5 dictámenes, 27/30, 9 críticos y cero citas no vigentes",
              "result": "FAIL",
              "evidence": "RF-41 requiere cinco dictámenes humanos independientes con justificación y autoría. Plantilla original con cinco decisiones vacías. El verificador la rechazó como corresponde. Falta acta-10g-revisada.json en la carpeta de la segunda medición.",
              "revision": "05252f9-0c1af3e9c2bcb69b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "BLOCKED",
          "lastAction": "RF-41 requiere cinco dictámenes humanos independientes con justificación y autoría. Plantilla original con cinco decisiones vacías. El verificador la rechazó como corresponde. Falta acta-10g-revisada.json en la carpeta de la segunda medición.",
          "issues": [
            "RF-41 requiere cinco dictámenes humanos independientes con justificación y autoría. Plantilla original con cinco decisiones vacías. El verificador la rechazó como corresponde. Falta acta-10g-revisada.json en la carpeta de la segunda medición."
          ]
        },
        {
          "id": "V11",
          "description": "Consolidar el informe técnico y la entrega local antes del dictamen humano",
          "depends": [
            "V6",
            "V7",
            "V8",
            "V9"
          ],
          "criteria": [
            {
              "criterion": "Consolidar el informe técnico y la entrega local antes del dictamen humano",
              "method": "Agregados de ambas mediciones, comparación con 8H, actualización de documentos y verificación local",
              "result": "PASS",
              "evidence": "langgraph/10G-VENTANA.md y cuatro agregados 10G. 946 pruebas seleccionadas, 68 requisitos coincidentes, 969 destinos locales en 17 documentos. 116 artefactos sin coincidencias de los patrones de credenciales. git diff --check 0.",
              "revision": "05252f9-0c1af3e9c2bcb69b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "langgraph/10G-VENTANA.md y cuatro agregados 10G. 946 pruebas seleccionadas, 68 requisitos coincidentes, 969 destinos locales en 17 documentos. 116 artefactos sin coincidencias de los patrones de credenciales. git diff --check 0.",
          "issues": []
        },
        {
          "id": "V12",
          "description": "Emitir el cierre definitivo de 10H tras la revisión humana",
          "depends": [
            "V10",
            "V11"
          ],
          "criteria": [
            {
              "criterion": "Acta independiente cotejada y decisión final registrada",
              "method": "ventana informe y revisión de la entrega local",
              "result": null,
              "evidence": "Depende del acta de V10. No se emitió certificación ni se publicó.",
              "revision": "05252f9-0c1af3e9c2bcb69b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "PENDING",
          "lastAction": "Depende del acta de V10. No se emitió certificación ni se publicó.",
          "issues": []
        }
      ],
      "gates": {
        "tests": {
          "result": "PASS",
          "revision": "05252f9-0c1af3e9c2bcb69b",
          "evidence": "811 pruebas Java en 61 clases, 26 LangGraph, 32 preparación, 6 supervisor, 52 evaluación, 11 Node y 8 diagramas. 946 en total."
        },
        "integrations": {
          "result": "PASS",
          "revision": "05252f9-0c1af3e9c2bcb69b",
          "evidence": "RF41_OK en segunda medición con proveedor real. DEMO_OK, cuatro conversaciones web y cinco turnos. RF-33 verificado en Atlas. DESTROY_OK y 0 recursos."
        },
        "documentation": {
          "result": null,
          "revision": "05252f9-0c1af3e9c2bcb69b",
          "evidence": "Informe de 10G, documento base, matriz, README, operación, guion y visor técnico actualizados. La decisión final depende del acta pendiente."
        },
        "regressions": {
          "result": null,
          "revision": "05252f9-0c1af3e9c2bcb69b",
          "evidence": "Sin fallos ni omisiones en la selección Java. Segunda medición con 9/9 críticos. El p95 por pregunta subió 1.576 s frente a 8H, sin umbral adicional de aceptación. Dos observaciones leves pendientes de consideración."
        },
        "defects": {
          "result": "PASS",
          "revision": "05252f9-0c1af3e9c2bcb69b",
          "evidence": "Correcciones de Q27 y del guion web verificadas con proveedor real. Sin defectos técnicos bloqueantes conocidos. Falta la aceptación independiente."
        }
      },
      "revision": "05252f9-0c1af3e9c2bcb69b"
    }

</details>

## Informe de ejecución de la ventana de 10G y cierre de 10H

Proyecto wellmart-roc-atlas · revisión `05252f9-0c1af3e9c2bcb69b` · estado **BLOCKED** · registro `docs/implementation/phase-progress.md`.

**Motivo del bloqueo de aceptación.** Las tareas técnicas autorizadas concluyeron y la infraestructura se retiró. La rúbrica de RF-41 exige cinco revisiones independientes. El formulario privado no tiene votos ni justificaciones por omisión. La medición automática queda separada de la certificación.

| Tarea | Criterio y cambio local sobre 05252f9 | Verificación y resultado |
|---|---|---|
| V0 | Reconciliar el corte local y autorización | Revisión de preparación local 05252f9-a7b4f108b7e59122 coincide, 888 pruebas previas. Presupuesto total autorizado 12 USD, incluye M20 temporal y proveedor. Sin publicación. |
| V1 | Validar destino, saldo y credenciales en memoria | Proyecto aislado sin clústeres, capacidades RF41 y demo en memoria, precio publicado de base 0.19 USD/h en Iowa. Plan de cinco altas, cero modificaciones y bajas. M20 inicial por operator10b.deployment. |
| V2 | Preparar ensayos web y control de costo | Demo web con 4 conversaciones y 10 invocaciones como máximo. 11 pruebas de Demostracion10GTests, 9 de test_demo_web, 4 del supervisor, incluido corte de presupuesto. 48 pruebas Python de evaluación en conjunto. El total orientativo para cuatro horas es 8.424 USD. |
| V3 | Preparar aborto transaccional de RF-33 | prepare.py customer_removal integrado al crear el corpus. 32/32 pruebas offline incluido test_rf33, 7 casos. Comprobación real en V8. |
| V4 | Verificar clon PostgreSQL y entorno local | 15 dic 12:31. langgraph/pg/relevo.py, ventana canal y terraform validate con código 0. PostgreSQL del clon detenido y los tres servicios originales sanos. Corpus local verificado. |
| V5 | Aprovisionar M20 temporal y preparar copia | Terraform APPLY_OK y MCP IDLE en GCP Iowa. prepare grafo y prepare verificar con PREPARE_OK. 87 FAQ, 228 políticas incluido control, siete índices listos, 19 ordinarios y tres TTL. Cero ejecuciones activas. |
| V6 | Medir recuperación y ejecutar RF-41 real | RF41_OK. Comprobadas las cuatro procedencias coincidentes. Segunda medición 30/30, 9/9 críticos, cero citas vencidas y 3.683796 USD incluyendo auxiliares. 28 aciertos estrictos. Evidencias en langgraph/evidencia/10g/medicion-1.json y medicion-2.json. Revisión manual separada en V10. |
| V7 | Demostrar las dos rutas y comprobar aislamiento | DEMO_OK a las 13:20:50. Cita abierta, abstención, preferencia aprobada y recuperada, pedido propio, denegación y reenvío sin duplicación. 10 llamadas por 0.508024 USD. Cotejo de 36/36 pares sin diferencias en 34 sesiones. |
| V8 | Comprobar en Atlas el aborto y borrado de RF-33 | RF-33 en Atlas con ocho documentos sintéticos. Aborto tras dos eliminaciones y comprobación de recuperación, eliminación de cuatro documentos propios, repetición sin efectos y conservación del testigo ajeno. Tras la limpieza, cero documentos en las cinco colecciones operativas. |
| V9 | Retirar recursos y restaurar estado inicial incluso ante fallo | 13:25:31 DESTROY_OK. MCP 0 clústeres, terraform state list 0 recursos, sin vínculo local, clon detenido y volumen conservado, tres servicios del hermano sanos. langgraph/evidencia/10g/cierre.json. |
| V10 | Validar las revisiones independientes | RF-41 requiere cinco dictámenes humanos independientes con justificación y autoría. Plantilla original con cinco decisiones vacías. El verificador la rechazó como corresponde. Falta acta-10g-revisada.json en la carpeta de la segunda medición. |
| V11 | Consolidar el informe técnico y la entrega local antes del dictamen humano | langgraph/10G-VENTANA.md y cuatro agregados 10G. 946 pruebas seleccionadas, 68 requisitos coincidentes, 969 destinos locales en 17 documentos. 116 artefactos sin coincidencias de los patrones de credenciales. git diff --check 0. |
| V12 | Emitir el cierre definitivo de 10H tras la revisión humana | Depende del acta de V10. No se emitió certificación ni se publicó. |

### Cierre técnico

El [informe de la ventana](../../langgraph/10G-VENTANA.md) contiene pruebas, correcciones, comparaciones, costos y [retiro de infraestructura](../../langgraph/evidencia/10g/cierre.json). Las 148 llamadas de los dos intentos sumaron 7.995676 USD estimados. La estimación del escenario con infraestructura asciende a 8.245676 USD, sin factura final. La primera corrida se conserva sin aprobar, la segunda quedó aprobada automáticamente. Los expedientes permanecen en el directorio ignorado por Git. No se publicaron cambios. Se usó la misma definición de revisión de trabajo de la preparación local.

### Continuación sin infraestructura

Abrir el formulario de la segunda corrida en `target/10g/<id-del-clúster>/segunda/target/evaluacion/revision-10g.html`. La persona independiente coteja las cinco muestras, registra autoría, origen y sus justificaciones y guarda la descarga `acta-10g-revisada.json` al lado del HTML. Conservar la plantilla, los cuatro archivos y el HTML. Evitar limpiar target hasta terminar la revisión.

Para reanudar, comprobar el registro, ejecutar `langgraph\.venv\Scripts\python.exe -B -m langgraph.evaluacion.ventana informe --directorio <directorio-privado>` y conciliar discrepancias. Incorporar los agregados revisados a la decisión definitiva. Sin nuevo clúster, inferencia, publicación ni lecturas del proyecto hermano. La última validación comprobó que una plantilla vacía no permite certificar el banco.

## Registro anterior de preparación de 10H

<details><summary>Verificación y tareas</summary>

    {
      "project": "wellmart-roc-atlas",
      "phase": "10H · Preparación local y automatización 10G.5",
      "threshold": 3,
      "stop": null,
      "tasks": [
        {
          "id": "H0",
          "description": "Delimitar los seis frentes locales y sus dependencias",
          "depends": [],
          "criteria": [
            {
              "criterion": "Delimitar los seis frentes locales y sus dependencias",
              "method": "PLAN-LANGGRAPH, contrato y 10G",
              "result": "PASS",
              "evidence": "PLAN-LANGGRAPH §3 y §5, 10H.md. Contrato de entrada y salida de RF-41. Cinco frentes delegados y lanzador a cargo del líder. La aceptación real depende de 10G.",
              "revision": "05252f9-a7b4f108b7e59122"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "PLAN-LANGGRAPH §3 y §5, 10H.md. Contrato de entrada y salida de RF-41. Cinco frentes delegados y lanzador a cargo del líder. La aceptación real depende de 10G.",
          "issues": []
        },
        {
          "id": "H1",
          "description": "Representar el grafo real, la persistencia y la secuencia",
          "depends": [
            "H0"
          ],
          "criteria": [
            {
              "criterion": "Representar el grafo real, la persistencia y la secuencia",
              "method": "Comparar diagramas con graph.mmd y validar los archivos",
              "result": "PASS",
              "evidence": "6/6 pruebas en docs/diagramas. Se cotejaron 11 operaciones y 25 aristas con graph.mmd. Chromium de escritorio y móvil sin conexión.",
              "revision": "05252f9-a7b4f108b7e59122"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "6/6 pruebas en docs/diagramas. Se cotejaron 11 operaciones y 25 aristas con graph.mmd. Chromium de escritorio y móvil sin conexión.",
          "issues": []
        },
        {
          "id": "H2",
          "description": "Actualizar documento base y trazabilidad de requisitos",
          "depends": [
            "H0"
          ],
          "criteria": [
            {
              "criterion": "Actualizar documento base y trazabilidad de requisitos",
              "method": "Validar DOCX y comprobar matriz contra 10F y 10G",
              "result": "PASS",
              "evidence": "Documento base v0.60 y matriz con los mismos 68 requisitos. OOXML válido, 12 imágenes y estilos intactos. 85 páginas renderizadas y revisión visual de las 14 modificadas.",
              "revision": "05252f9-a7b4f108b7e59122"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Documento base v0.60 y matriz con los mismos 68 requisitos. OOXML válido, 12 imágenes y estilos intactos. 85 páginas renderizadas y revisión visual de las 14 modificadas.",
          "issues": []
        },
        {
          "id": "H3",
          "description": "Documentar instalación, operación, seguridad y reversión",
          "depends": [
            "H0"
          ],
          "criteria": [
            {
              "criterion": "Documentar instalación, operación, seguridad y reversión",
              "method": "Contrastar README y guía con configuración y aislamiento",
              "result": "PASS",
              "evidence": "README, operación, contratos y RF-63 contrastados con application-ola10.yml y MotorTurno. Tres scripts PowerShell analizados sin errores y enlaces resueltos.",
              "revision": "05252f9-a7b4f108b7e59122"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "README, operación, contratos y RF-63 contrastados con application-ola10.yml y MotorTurno. Tres scripts PowerShell analizados sin errores y enlaces resueltos.",
          "issues": []
        },
        {
          "id": "H4",
          "description": "Preparar demostración y preguntas de evaluación",
          "depends": [
            "H0"
          ],
          "criteria": [
            {
              "criterion": "Preparar demostración y preguntas de evaluación",
              "method": "Contrastar guion con las dos rutas y criterios de RF-41",
              "result": "PASS",
              "evidence": "Guion actualizado con dos rutas cotejadas con las preguntas de RF-41 y el grafo. El frente comprobó 10 transiciones y 30 preguntas. Las demostraciones en vivo están pendientes.",
              "revision": "05252f9-a7b4f108b7e59122"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Guion actualizado con dos rutas cotejadas con las preguntas de RF-41 y el grafo. El frente comprobó 10 transiciones y 30 preguntas. Las demostraciones en vivo están pendientes.",
          "issues": []
        },
        {
          "id": "H5",
          "description": "Auditar calidad y privacidad y resolver defectos locales",
          "depends": [
            "H0"
          ],
          "criteria": [
            {
              "criterion": "Auditar calidad y privacidad y resolver defectos locales",
              "method": "Auditoría de cambios, artefactos y pruebas",
              "result": "PASS",
              "evidence": "10H-AUDITORIA.md. Las cinco mutaciones ahora se rechazan. 34 pruebas de ActividadAgenteTests y 8 de TopeHerramientasTests en verde. 111 artefactos sin coincidencia de patrones seleccionados y ZIP de soporte ignorado.",
              "revision": "05252f9-a7b4f108b7e59122"
            }
          ],
          "attempts": [
            {
              "problem": "puerto-8765",
              "signature": "test_private_pipe, lanzador de pruebas no disponible durante otros ensayos del canal",
              "change": "Serializar las pruebas que abren el mismo puerto, tras concluir Maven y canal",
              "outcome": "26/26 en Ubuntu WSL2 al repetir en exclusiva",
              "progress": true
            },
            {
              "problem": "plazo-y-cancelacion",
              "signature": "Permiso Java incompleto y carrera antes de confirmar la marca",
              "change": "Comprobar el permiso en cada efecto y esperar a resolver la marca durable",
              "outcome": "8/8 en TopeHerramientasTests y 34/34 en ActividadAgenteTests. Las 80 repeticiones de carreras pasan",
              "progress": true
            }
          ],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "10H-AUDITORIA.md. Las cinco mutaciones ahora se rechazan. 34 pruebas de ActividadAgenteTests y 8 de TopeHerramientasTests en verde. 111 artefactos sin coincidencia de patrones seleccionados y ZIP de soporte ignorado.",
          "issues": []
        },
        {
          "id": "G5",
          "description": "Automatizar preparación, ejecución futura y consolidación de RF-41",
          "depends": [
            "H0"
          ],
          "criteria": [
            {
              "criterion": "Automatizar preparación, ejecución futura y consolidación de RF-41",
              "method": "Ensayos locales de éxito y rechazo sin infraestructura ni proveedor",
              "result": "PASS",
              "evidence": "24 pruebas de costo, procedencia, aislamiento, revisión y lanzamiento. Previo y canal locales con salida 0. JVM de prueba con WSS real en Ubuntu, un pedido sintético y procedencia del JSON verificada. Ninguna conexión a bases ni inferencia real.",
              "revision": "05252f9-a7b4f108b7e59122"
            }
          ],
          "attempts": [
            {
              "problem": "G5-ruta-prueba",
              "signature": "4/7 fallos por directorio temporal sin subcarpeta 10g",
              "change": "Alinear el doble con target/10g por clúster",
              "outcome": "7 de 7 pruebas pasan",
              "progress": true
            },
            {
              "problem": "G5-aislamiento-procedencia",
              "signature": "Tres mutaciones de Q30 y dos sustituciones anteriores al acta aceptadas",
              "change": "Validar la denegación antes del juez y vincular informes por ejecución, fase, motor y huella del banco",
              "outcome": "24 pruebas locales Python pasan, incluidos los negativos de Q30 y de los cuatro archivos",
              "progress": true
            }
          ],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "24 pruebas de costo, procedencia, aislamiento, revisión y lanzamiento. Previo y canal locales con salida 0. JVM de prueba con WSS real en Ubuntu, un pedido sintético y procedencia del JSON verificada. Ninguna conexión a bases ni inferencia real.",
          "issues": []
        },
        {
          "id": "H7",
          "description": "Integrar entregables y verificar regresión local",
          "depends": [
            "H1",
            "H2",
            "H3",
            "H4",
            "H5",
            "G5"
          ],
          "criteria": [
            {
              "criterion": "Integrar entregables y verificar regresión local",
              "method": "Suites locales, enlaces, revisión de evidencia y registro",
              "result": "PASS",
              "evidence": "888 pruebas locales. Cero errores, fallos u omisiones en las 60 clases Java. Control local de canal y procedencia, 905 enlaces locales de 15 archivos y git diff --check correctos. Ver langgraph/10H.md.",
              "revision": "05252f9-a7b4f108b7e59122"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "888 pruebas locales. Cero errores, fallos u omisiones en las 60 clases Java. Control local de canal y procedencia, 905 enlaces locales de 15 archivos y git diff --check correctos. Ver langgraph/10H.md.",
          "issues": []
        }
      ],
      "gates": {
        "tests": {
          "result": "PASS",
          "revision": "05252f9-a7b4f108b7e59122",
          "evidence": "790 Java + 26 servicio + 25 preparación + 6 supervisor + 24 evaluación + 11 Node + 6 diagramas = 888. Comandos en langgraph/10H.md."
        },
        "integrations": {
          "result": "PASS",
          "revision": "05252f9-a7b4f108b7e59122",
          "evidence": "Pedido sintético con inicializador de RF-41, Java y LangGraph por mTLS local. Emisión de procedencia por Java y cotejo en Python. El resto de integraciones del lanzador usa dobles."
        },
        "documentation": {
          "result": "PASS",
          "revision": "05252f9-a7b4f108b7e59122",
          "evidence": "Seis entregas locales enlazadas en langgraph/10H.md. Matriz y base con 68 RF, visor y exportación coincidentes. Verificados 905 destinos locales."
        },
        "regressions": {
          "result": "PASS",
          "revision": "05252f9-a7b4f108b7e59122",
          "evidence": "Selector de 10CDE más evaluación en Maven offline. Cero fallos, errores u omisiones. 26 pruebas del servicio repetidas en exclusiva. Cinco negativos de la auditoría rechazados."
        },
        "defects": {
          "result": "PASS",
          "revision": "05252f9-a7b4f108b7e59122",
          "evidence": "Cuatro P1 corregidos y verificados localmente. Riesgos residuales de la entrega real registrados en langgraph/10H-AUDITORIA.md y 10H.md."
        }
      },
      "revision": "05252f9-a7b4f108b7e59122"
    }

</details>

## Informe de ejecución de la preparación local

Proyecto wellmart-roc-atlas · 10H local y 10G.5 · revisión `05252f9-a7b4f108b7e59122` · estado **COMPLETED** · registro `docs/implementation/phase-progress.md`.

| Tarea | Criterio y cambio local sobre 05252f9 | Verificación y evidencia |
|---|---|---|
| H0 | Delimitar los seis frentes locales y sus dependencias | PLAN-LANGGRAPH §3 y §5, 10H.md. Contrato de entrada y salida de RF-41. Cinco frentes delegados y lanzador a cargo del líder. La aceptación real depende de 10G. |
| H1 | Representar el grafo real, la persistencia y la secuencia | 6/6 pruebas en docs/diagramas. Se cotejaron 11 operaciones y 25 aristas con graph.mmd. Chromium de escritorio y móvil sin conexión. |
| H2 | Actualizar documento base y trazabilidad de requisitos | Documento base v0.60 y matriz con los mismos 68 requisitos. OOXML válido, 12 imágenes y estilos intactos. 85 páginas renderizadas y revisión visual de las 14 modificadas. |
| H3 | Documentar instalación, operación, seguridad y reversión | README, operación, contratos y RF-63 contrastados con application-ola10.yml y MotorTurno. Tres scripts PowerShell analizados sin errores y enlaces resueltos. |
| H4 | Preparar demostración y preguntas de evaluación | Guion actualizado con dos rutas cotejadas con las preguntas de RF-41 y el grafo. El frente comprobó 10 transiciones y 30 preguntas. Las demostraciones en vivo están pendientes. |
| H5 | Auditar calidad y privacidad y resolver defectos locales | 10H-AUDITORIA.md. Las cinco mutaciones ahora se rechazan. 34 pruebas de ActividadAgenteTests y 8 de TopeHerramientasTests en verde. 111 artefactos sin coincidencia de patrones seleccionados y ZIP de soporte ignorado. |
| G5 | Automatizar preparación, ejecución futura y consolidación de RF-41 | 24 pruebas de costo, procedencia, aislamiento, revisión y lanzamiento. Previo y canal locales con salida 0. JVM de prueba con WSS real en Ubuntu, un pedido sintético y procedencia del JSON verificada. Ninguna conexión a bases ni inferencia real. |
| H7 | Integrar entregables y verificar regresión local | 888 pruebas locales. Cero errores, fallos u omisiones en las 60 clases Java. Control local de canal y procedencia, 905 enlaces locales de 15 archivos y git diff --check correctos. Ver langgraph/10H.md. |

### Cierre del corte local

Los [resultados y comandos](../../langgraph/10H.md) y la [auditoría](../../langgraph/10H-AUDITORIA.md) separan las verificaciones locales de los resultados reales pendientes. La revisión combina la base Git y los 16 primeros hexadecimales de SHA-256 de rutas ordenadas, byte nulo y SHA-256 binario de cada archivo incluido por git ls-files -co --exclude-standard en src/main, src/test, langgraph, docs, scripts/eliminar-datos-cliente.ps1, README.md, data-models/mongodb-model, migration/8h-rf41.csv y pom.xml, excluidos este registro y cachés Python. Se conservaron los cambios previos, sin crear commit ni publicar.

### Continuación

Se corrigieron las rutas de los dobles y se ejecutaron en serie los ensayos que comparten 8765. Se retiraron individualmente los 69 archivos compilados temporales de la contraprueba. La política de ejecución bloqueó la eliminación de las carpetas vacías bajo target. El último control verificó que no contienen archivos. Queda fuera de este corte el uso de infraestructura y del proveedor. Antes de abrir la ventana se revisarán presupuesto y autorización. Luego se verificará RF-41 con la copia limpia, las dos demostraciones, el aborto transaccional aislado de RF-33 y la retirada. Cinco revisiones independientes y los resultados reales condicionan la aceptación de la ola y cualquier publicación.

## Registro anterior de 10G

<details><summary>Verificación y tareas</summary>

    {
      "project": "wellmart-roc-atlas",
      "phase": "10G · Preparación local de los cuatro frentes",
      "threshold": 3,
      "stop": null,
      "tasks": [
        {
          "id": "G0",
          "description": "Diseño y separación de frentes",
          "depends": [],
          "criteria": [
            {
              "criterion": "Diseño y separación de frentes",
              "method": "10G.md",
              "result": "PASS",
              "evidence": "Diseño, asignación paralela y límites sin infraestructura en langgraph/10G.md.",
              "revision": "05252f9-c3055591c0e3e5bb"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Diseño, asignación paralela y límites sin infraestructura en langgraph/10G.md.",
          "issues": []
        },
        {
          "id": "G1",
          "description": "Adaptar RF-41 a MotorTurno para turnos actuales y previos",
          "depends": [
            "G0"
          ],
          "criteria": [
            {
              "criterion": "Adaptar RF-41 a MotorTurno para turnos actuales y previos",
              "method": "Tests de servicio y de configuración",
              "result": "PASS",
              "evidence": "EnsayoLocal10GTests, TurnosEvaluacionTests, BancoEvaluacionTests y EvaluacionSpringConfigTests. Cada motor recorrió los 30 casos y el previo con admisión controlada.",
              "revision": "05252f9-c3055591c0e3e5bb"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "EnsayoLocal10GTests, TurnosEvaluacionTests, BancoEvaluacionTests y EvaluacionSpringConfigTests. Cada motor recorrió los 30 casos y el previo con admisión controlada.",
          "issues": []
        },
        {
          "id": "G2",
          "description": "Contar llamadas, tokens, herramientas y latencia por fase",
          "depends": [
            "G0"
          ],
          "criteria": [
            {
              "criterion": "Contar llamadas, tokens, herramientas y latencia por fase",
              "method": "Medidor y pruebas sin proveedor",
              "result": "PASS",
              "evidence": "ChatModelMedidorTests y MetricasEvaluacionTests. 66 llamadas simuladas con el grafo y 67 con Java. Se registraron 12 lecturas sintéticas por motor. El cliente independiente del grafo comparte controles de gasto.",
              "revision": "05252f9-c3055591c0e3e5bb"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "ChatModelMedidorTests y MetricasEvaluacionTests. 66 llamadas simuladas con el grafo y 67 con Java. Se registraron 12 lecturas sintéticas por motor. El cliente independiente del grafo comparte controles de gasto.",
          "issues": []
        },
        {
          "id": "G3",
          "description": "Banco, comparación con 8H y cinco revisiones",
          "depends": [
            "G0"
          ],
          "criteria": [
            {
              "criterion": "Banco, comparación con 8H y cinco revisiones",
              "method": "Pruebas de validación y plan sin datos reales",
              "result": "PASS",
              "evidence": "Doce pruebas de banco. Huella del banco, 30 identificadores y 9 críticos verificados. Se prepara la revisión de 5 muestras sin conceder aprobación.",
              "revision": "05252f9-c3055591c0e3e5bb"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Doce pruebas de banco. Huella del banco, 30 identificadores y 9 críticos verificados. Se prepara la revisión de 5 muestras sin conceder aprobación.",
          "issues": []
        },
        {
          "id": "G4",
          "description": "Demostraciones y presupuesto",
          "depends": [
            "G0"
          ],
          "criteria": [
            {
              "criterion": "Demostraciones y presupuesto",
              "method": "Pruebas de límite y estimación reproducible",
              "result": "PASS",
              "evidence": "Guion, calculadora y control previo de inferencia con 8 pruebas Java de presupuesto y 3 Python. La configuración sigue en 0.50 USD por proceso.",
              "revision": "05252f9-c3055591c0e3e5bb"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Guion, calculadora y control previo de inferencia con 8 pruebas Java de presupuesto y 3 Python. La configuración sigue en 0.50 USD por proceso.",
          "issues": []
        },
        {
          "id": "G5",
          "description": "Integración y regresión local",
          "depends": [
            "G1",
            "G2",
            "G3",
            "G4"
          ],
          "criteria": [
            {
              "criterion": "Integración y regresión local",
              "method": "Pruebas sin Atlas y revisión de entregables",
              "result": "PASS",
              "evidence": "859 pruebas locales sin fallos. 776 Java en 60 clases, 26 de grafo, 25 de preparación, 6 del supervisor, 15 de banco y presupuesto, 11 de datos. git diff --check y enlaces locales correctos.",
              "revision": "05252f9-c3055591c0e3e5bb"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "859 pruebas locales sin fallos. 776 Java en 60 clases, 26 de grafo, 25 de preparación, 6 del supervisor, 15 de banco y presupuesto, 11 de datos. git diff --check y enlaces locales correctos.",
          "issues": []
        }
      ],
      "gates": {
        "tests": {
          "result": "PASS",
          "revision": "05252f9-c3055591c0e3e5bb",
          "evidence": "859 pruebas locales correctas. Selección, límites y comandos en langgraph/10G.md."
        },
        "integrations": {
          "result": "PASS",
          "revision": "05252f9-c3055591c0e3e5bb",
          "evidence": "Recorrido Java y LangGraph real por WSS de bucle local. Se sustituyeron datos, recuperación, proveedor conversacional y juez. Sin consumo de inferencia."
        },
        "documentation": {
          "result": "PASS",
          "revision": "05252f9-c3055591c0e3e5bb",
          "evidence": "10G.md, DEMOSTRACIONES.md, PLAN-LANGGRAPH.md, PRUEBAS.md, herramientas de revisión y tres artefactos agregados verificados."
        },
        "regressions": {
          "result": "PASS",
          "revision": "05252f9-c3055591c0e3e5bb",
          "evidence": "776 pruebas Java en 60 clases sin fallos, errores ni omisiones y 83 controles Python y Node satisfactorios."
        },
        "defects": {
          "result": "PASS",
          "revision": "05252f9-c3055591c0e3e5bb",
          "evidence": "Cliente de una ronda y llamadas auxiliares conectados al medidor. Q30 contrasta el corte temprano con Java y comprueba la ausencia de datos del pedido ajeno. Sin incidencias abiertas del alcance local."
        }
      },
      "revision": "05252f9-c3055591c0e3e5bb"
    }

</details>

# Informe de ejecución de 10G · Preparación local

Wellmart ROC Atlas · **COMPLETED** · Revisión 05252f9-c3055591c0e3e5bb · docs/implementation/phase-progress.md

| Tarea | Criterio | Cambio | Verificación | Evidencia |
|---|---|---|---|---|
| G0 y G1 | Admisión y recorrido | Adaptador y separación de los perfiles | 30 casos y un turno previo por motor | [LangGraph](../../langgraph/evidencia/10g/simulacion-langgraph.json) y [Java](../../langgraph/evidencia/10g/simulacion-java.json) |
| G2 | Medición por etapas | Medidor común al asistente y juez | 12 lecturas y 25 juicios simulados por motor | [Informe](../../langgraph/10G.md) |
| G3 | Comparación y revisión | Validaciones y control de integridad | 12 pruebas Python del banco | [Ensayo](../../langgraph/evaluacion/banco/ensayo.json) |
| G4 | Demostraciones y control de gasto | Cálculo de llamadas previas y límite por proceso | 8 pruebas Java y 3 Python de presupuesto | [Estimación](../../langgraph/evidencia/10g/presupuesto.json) |
| G5 | Regresión | Revisión integrada | 859 pruebas locales correctas | [Comandos](../../langgraph/10G.md#reproducción-sin-infraestructura) |

## Cierre local

Rama codex/ola10-10g sobre 05252f9. Cambios locales sin publicación. Se incluyen código y pruebas, criterios de aceptación, herramientas de evaluación y CSV de referencia en la huella. Tras la regresión solamente se actualizaron documentos y agregados. La evaluación anterior contabilizaba de forma incompleta el turno previo y el cliente del grafo podía omitir el medidor. Se corrigieron ambos puntos y se verificó el rechazo previo a Spring de una corrida que supera el límite.

## Continuación

Revisar la estimación con el usuario. No se aprovisionó Atlas ni se activó PostgreSQL. El límite de inferencia permanece intacto. La fase 10G completa queda pendiente de la decisión de gasto, el proveedor real, el entorno aislado, RF-41 y cinco revisiones independientes. Las simulaciones no se usarán como evidencia de calidad. 10H queda fuera del alcance autorizado.

## Registro anterior de 10F

<details><summary>Verificación y tareas</summary>

    {
      "project": "wellmart-roc-atlas",
      "phase": "10F · Integración en entorno aislado",
      "threshold": 3,
      "stop": null,
      "tasks": [
        {
          "id": "F0",
          "description": "Diseño y alcance del ensayo",
          "depends": [],
          "criteria": [
            {
              "criterion": "Diseño y alcance del ensayo",
              "method": "10F.md",
              "result": "PASS",
              "evidence": "Rama codex/ola10-10f, proyecto aislado sin clúster y diseño en langgraph/10F.md",
              "revision": "05252f9-69471fa9adbadb9b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Rama codex/ola10-10f, proyecto aislado sin clúster y diseño en langgraph/10F.md",
          "issues": []
        },
        {
          "id": "F1",
          "description": "Relevo, firma del clon y acceso PG3",
          "depends": [
            "F0"
          ],
          "criteria": [
            {
              "criterion": "Relevo, firma del clon y acceso PG3",
              "method": "langgraph/pg/relevo.py",
              "result": "PASS",
              "evidence": "FIRMA_OK PG18, JDBC_PG3_OK, RESTAURADO 3. Sin exportaciones.",
              "revision": "05252f9-69471fa9adbadb9b"
            }
          ],
          "attempts": [
            {
              "problem": "Identidad del clon",
              "signature": "Marca no detectada",
              "change": "Leer con shobj_description al igual que el control JDBC",
              "outcome": "Firma idéntica, PG3 pasó y los tres servicios volvieron a healthy",
              "progress": true
            }
          ],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "FIRMA_OK PG18, JDBC_PG3_OK, RESTAURADO 3. Sin exportaciones.",
          "issues": []
        },
        {
          "id": "F2",
          "description": "Preparación y regresión del banco integrado",
          "depends": [
            "F0"
          ],
          "criteria": [
            {
              "criterion": "Preparación y regresión del banco integrado",
              "method": "Compilación y controles sin red",
              "result": "PASS",
              "evidence": "Compilación de la aplicación de prueba, 89 pruebas focalizadas, WSL con mTLS y Chromium 159 verificados. Falta ejecutar el flujo conectado.",
              "revision": "05252f9-69471fa9adbadb9b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Compilación de la aplicación de prueba, 89 pruebas focalizadas, WSL con mTLS y Chromium 159 verificados. Falta ejecutar el flujo conectado.",
          "issues": []
        },
        {
          "id": "F3",
          "description": "Atlas aislado y corpus aprobado",
          "depends": [
            "F1",
            "F2"
          ],
          "criteria": [
            {
              "criterion": "Atlas aislado y corpus aprobado",
              "method": "Plan, aplicación, verificación de inventario",
              "result": "PASS",
              "evidence": "M20 aislado creado y verificado. Copia con firmas de 87 FAQ, 227 secciones y un control vencido, 19 índices ordinarios y 7 de búsqueda consultables. Inventario inicial archivado.",
              "revision": "05252f9-69471fa9adbadb9b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "M20 aislado creado y verificado. Copia con firmas de 87 FAQ, 227 secciones y un control vencido, 19 índices ordinarios y 7 de búsqueda consultables. Inventario inicial archivado.",
          "issues": []
        },
        {
          "id": "F4",
          "description": "I1–I9 con la aplicación y reversión",
          "depends": [
            "F3"
          ],
          "criteria": [
            {
              "criterion": "I1–I9 con la aplicación y reversión",
              "method": "Pruebas en ambos almacenes y navegador",
              "result": "PASS",
              "evidence": "Recorrido de navegador, cancelación, cuatro combinaciones de entrada y motor, interrupción después de la herramienta, reversión y conciliación. Cotejo de 43 ejecuciones sin discrepancias. Evidencia en langgraph/evidencia/10f.",
              "revision": "05252f9-69471fa9adbadb9b"
            }
          ],
          "attempts": [
            {
              "problem": "Arranque",
              "signature": "Dependencia del controlador de 10B",
              "change": "Limitar las clases de prueba a las del lanzador y el control JDBC",
              "outcome": "Spring Boot, JDBC y formulario con grafo pasaron",
              "progress": true
            },
            {
              "problem": "Flujo SSE",
              "signature": "El navegador cerró la respuesta al recibir el terminal",
              "change": "Comprobar el DOM y solicitar el mismo flujo en modo reproducción",
              "outcome": "Repetición en curso",
              "progress": true
            }
          ],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "Recorrido de navegador, cancelación, cuatro combinaciones de entrada y motor, interrupción después de la herramienta, reversión y conciliación. Cotejo de 43 ejecuciones sin discrepancias. Evidencia en langgraph/evidencia/10f.",
          "issues": []
        },
        {
          "id": "F5",
          "description": "Retiro, restauración y revisión",
          "depends": [
            "F4"
          ],
          "criteria": [
            {
              "criterion": "Retiro, restauración y revisión",
              "method": "Inventario Atlas y estados de Docker",
              "result": "PASS",
              "evidence": "DESTROY_OK. Estado de Terraform vacío, vínculo retirado, Atlas sin clústeres. Clon detenido y tres servicios saludables. Regresión y revisión documental completas.",
              "revision": "05252f9-69471fa9adbadb9b"
            }
          ],
          "attempts": [],
          "commits": [
            "05252f9"
          ],
          "status": "COMPLETED",
          "lastAction": "DESTROY_OK. Estado de Terraform vacío, vínculo retirado, Atlas sin clústeres. Clon detenido y tres servicios saludables. Regresión y revisión documental completas.",
          "issues": []
        }
      ],
      "gates": {
        "tests": {
          "result": "PASS",
          "revision": "05252f9-69471fa9adbadb9b",
          "evidence": "768 pruebas de la selección local y seis de Terraform sin fallos. Recuentos en langgraph/evidencia/10f/cierre.json."
        },
        "integrations": {
          "result": "PASS",
          "revision": "05252f9-69471fa9adbadb9b",
          "evidence": "Ambos motores y entradas con Chromium, Atlas y PostgreSQL. Cotejo de 43 ejecuciones con cero diferencias, 41 pares y dos interrupciones sin mensajes."
        },
        "documentation": {
          "result": "PASS",
          "revision": "05252f9-69471fa9adbadb9b",
          "evidence": "Enlaces comprobados, plan, matriz, pruebas e informe actualizados en langgraph."
        },
        "regressions": {
          "result": "PASS",
          "revision": "05252f9-69471fa9adbadb9b",
          "evidence": "700 pruebas Java en 45 clases sin errores ni omisiones, 26 de servicio, 25 de preparación, seis de supervisor, 11 de Node, seis de Terraform. git diff --check correcto."
        },
        "defects": {
          "result": "PASS",
          "revision": "05252f9-69471fa9adbadb9b",
          "evidence": "Se corrigieron la comprobación de la marca del clon, la inclusión de controladores de 10B y la lectura de SSE terminado. Sin defectos bloqueantes observados en el ensayo."
        }
      },
      "revision": "05252f9-69471fa9adbadb9b"
    }

</details>

# Informe de ejecución de 10F

Wellmart ROC Atlas · Integración aislada · **COMPLETED** · Revisión 05252f9-69471fa9adbadb9b · docs/implementation/phase-progress.md

| Tarea | Criterio | Cambio | Resultado | Evidencia |
|---|---|---|---|---|
| F0–F1 | Diseño y exclusión | Relevo comprobado | Misma firma y PG3 correctos | [Informe](../../langgraph/10F.md) |
| F2 | Lanzador y seguridad | Control de credenciales en memoria y JVM de prueba | Seis pruebas del supervisor | [Banco](../../langgraph/integracion/test_ensayo.py) |
| F3 | Destino y corpus | M20 mediante Terraform | Siete índices de búsqueda consultables | [Inventario](../../langgraph/evidencia/10f/inventario-inicial.json) |
| F4 | I1–I9 y reversión | Chromium, WSS, dos motores, almacenes reales y proveedor sintético | Cero discrepancias en 43 ejecuciones | [Recorrido](../../langgraph/evidencia/10f/integracion.txt) y [cotejo](../../langgraph/evidencia/10f/cotejo.json) |
| F5 | Restauración y regresión | Retiro de cinco recursos | Cero clústeres, clon detenido, tres servicios saludables y 768 pruebas más seis de Terraform | [Cierre](../../langgraph/evidencia/10f/cierre.json) |

## Cierre de 10F

Rama codex/ola10-10f con cambios locales sobre 05252f9. La huella incluye fuentes, pruebas, perfiles, infraestructura, aceptación y criterios. La revisión posterior a las pruebas solo cambió documentación. El informe distingue pruebas en navegador, banco de persistencia y regresión local. Las incidencias y su corrección se documentan en 10F.md. No se han publicado cambios.

## Continuación

Revisar 10F antes de una nueva ventana. El siguiente paso es 10G con proveedor real y presupuesto confirmado. No se ha iniciado la evaluación RF-41 ni la entrega de 10H.

## Registro anterior de 10C–10E

<details><summary>Verificación y tareas</summary>

    {
      "project": "wellmart-roc-atlas",
      "phase": "10C–10E sin infraestructura",
      "threshold": 3,
      "stop": null,
      "tasks": [
        {
          "id": "C0",
          "description": "Delimitar servicio y contrato v2",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Delimitar servicio y contrato v2",
              "method": "10CDE.md y 10A-CONTRATO.md",
              "result": "PASS",
              "evidence": "10CDE.md y contrato v2, alcance y hechos permitidos.",
              "revision": "05252f9-14b9a8ceb6a427f2"
            }
          ],
          "lastAction": "10CDE.md y contrato v2, alcance y hechos permitidos.",
          "attempts": [],
          "issues": [],
          "commits": [
            "05252f9"
          ]
        },
        {
          "id": "D0",
          "description": "Delimitar autoridad y cierre en Java",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Delimitar autoridad y cierre en Java",
              "method": "10CDE.md",
              "result": "PASS",
              "evidence": "10CDE.md, decisiones D2-C y D3-C, autoridad de Java y efectos.",
              "revision": "05252f9-14b9a8ceb6a427f2"
            }
          ],
          "lastAction": "10CDE.md, decisiones D2-C y D3-C, autoridad de Java y efectos.",
          "attempts": [],
          "issues": [],
          "commits": [
            "05252f9"
          ]
        },
        {
          "id": "E0",
          "description": "Separar pruebas locales de pruebas con Atlas y PostgreSQL",
          "depends": [],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Separar pruebas locales de pruebas con Atlas y PostgreSQL",
              "method": "10CDE.md",
              "result": "PASS",
              "evidence": "10CDE.md y aceptacion/COBERTURA.md, límites del banco local.",
              "revision": "05252f9-14b9a8ceb6a427f2"
            }
          ],
          "lastAction": "10CDE.md y aceptacion/COBERTURA.md, límites del banco local.",
          "attempts": [],
          "issues": [],
          "commits": [
            "05252f9"
          ]
        },
        {
          "id": "C1",
          "description": "Grafo real, rutas, rondas, límites, trazas y exportación",
          "depends": [
            "C0"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Grafo real, rutas, rondas, límites, trazas y exportación",
              "method": "Pruebas del servicio Python con WSL2",
              "result": "PASS",
              "evidence": "26 pruebas de Python en WSL2 junto con C2. La exportación de graph.py coincide con graph.mmd.",
              "revision": "05252f9-14b9a8ceb6a427f2"
            }
          ],
          "lastAction": "26 pruebas de Python en WSL2 junto con C2. La exportación de graph.py coincide con graph.mmd.",
          "attempts": [],
          "issues": [],
          "commits": [
            "05252f9"
          ]
        },
        {
          "id": "C2",
          "description": "Servidor de un turno por conexión, mTLS, entrada estricta y cancelación",
          "depends": [
            "C0"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Servidor de un turno por conexión, mTLS, entrada estricta y cancelación",
              "method": "Pruebas del servidor y del canal",
              "result": "PASS",
              "evidence": "Servidor WSS probado en Python y en InteropGrafoTests con cliente Java y TLS mutuo.",
              "revision": "05252f9-14b9a8ceb6a427f2"
            }
          ],
          "lastAction": "Servidor WSS probado en Python y en InteropGrafoTests con cliente Java y TLS mutuo.",
          "attempts": [],
          "issues": [],
          "commits": [
            "05252f9"
          ]
        },
        {
          "id": "D1",
          "description": "Cliente WSS validado, secuencia y plazos en hilo propietario",
          "depends": [
            "D0"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Cliente WSS validado, secuencia y plazos en hilo propietario",
              "method": "Pruebas del canal Java",
              "result": "PASS",
              "evidence": "AristasTests 15 y CanalGrafoTests 47, incluido corte durante el servicio. Canal real verificado.",
              "revision": "05252f9-14b9a8ceb6a427f2"
            }
          ],
          "lastAction": "AristasTests 15 y CanalGrafoTests 47, incluido corte durante el servicio. Canal real verificado.",
          "attempts": [],
          "issues": [],
          "commits": [
            "05252f9"
          ]
        },
        {
          "id": "D2",
          "description": "Spring AI por ronda, permisos y memoria sin respuestas dobles",
          "depends": [
            "D0"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Spring AI por ronda, permisos y memoria sin respuestas dobles",
              "method": "Pruebas unitarias de operaciones y herramientas",
              "result": "PASS",
              "evidence": "TurnoGrafoTests 13 y PedidoV2Tests 4. Dos rondas y una lectura verificadas también entre procesos.",
              "revision": "05252f9-14b9a8ceb6a427f2"
            }
          ],
          "lastAction": "TurnoGrafoTests 13 y PedidoV2Tests 4. Dos rondas y una lectura verificadas también entre procesos.",
          "attempts": [],
          "issues": [],
          "commits": [
            "05252f9"
          ]
        },
        {
          "id": "D3",
          "description": "Admisión, exclusión y cierre común transaccional, conciliación, TTL y borrado",
          "depends": [
            "D0"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Admisión, exclusión y cierre común transaccional, conciliación, TTL y borrado",
              "method": "Pruebas con dobles y manifiesto sin red",
              "result": "PASS",
              "evidence": "AdmisionDurableTests 6, AdmisionMemoriaTests 2, CierreEjecucionTests 7. Manifiesto de 7 colecciones, 19 índices ordinarios sin _id y 7 de búsqueda. 11 pruebas Node sin red.",
              "revision": "05252f9-14b9a8ceb6a427f2"
            }
          ],
          "lastAction": "AdmisionDurableTests 6, AdmisionMemoriaTests 2, CierreEjecucionTests 7. Manifiesto de 7 colecciones, 19 índices ordinarios sin _id y 7 de búsqueda. 11 pruebas Node sin red.",
          "attempts": [],
          "issues": [],
          "commits": [
            "05252f9"
          ]
        },
        {
          "id": "D4",
          "description": "Formulario y SSE comparten admisión y resultado, selector y aislamiento",
          "depends": [
            "D0"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Formulario y SSE comparten admisión y resultado, selector y aislamiento",
              "method": "Pruebas del servicio y controladores",
              "result": "PASS",
              "evidence": "EntradasDurablesTests 3, EntradasTurnoTests 8 y ConfiguracionOrquestacionTests 4. Formulario, SSE, aislamiento y estado tras perder el índice.",
              "revision": "05252f9-14b9a8ceb6a427f2"
            }
          ],
          "lastAction": "EntradasDurablesTests 3, EntradasTurnoTests 8 y ConfiguracionOrquestacionTests 4. Formulario, SSE, aislamiento y estado tras perder el índice.",
          "attempts": [],
          "issues": [],
          "commits": [
            "05252f9"
          ]
        },
        {
          "id": "E1",
          "description": "I1–I9, preparar casos y ejecutar los independientes de infraestructura",
          "depends": [
            "E0"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "I1–I9, preparar casos y ejecutar los independientes de infraestructura",
              "method": "Matriz de aceptación y pruebas negativas",
              "result": "PASS",
              "evidence": "24 pruebas de aceptación dentro de 700 Java. La matriz separa las condiciones I1–I9 reservadas para 10F.",
              "revision": "05252f9-14b9a8ceb6a427f2"
            }
          ],
          "lastAction": "24 pruebas de aceptación dentro de 700 Java. La matriz separa las condiciones I1–I9 reservadas para 10F.",
          "attempts": [
            {
              "problem": "Entrada sin folio",
              "signature": "Seis fallos al esperar el pedido",
              "change": "Separar aclaración de la ruta con folio sintético",
              "outcome": "Se alcanza Spring AI y la herramienta",
              "progress": true
            },
            {
              "problem": "Reproducción SSE",
              "signature": "Espacio opcional tras data",
              "change": "Interpretar el separador sin alterar el contenido JSON",
              "outcome": "EntradasTurnoTests 8/8",
              "progress": true
            }
          ],
          "issues": [],
          "commits": [
            "05252f9"
          ]
        },
        {
          "id": "E2",
          "description": "Verificar interoperabilidad local sin credenciales ni bases",
          "depends": [
            "C1",
            "C2",
            "D1"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Verificar interoperabilidad local sin credenciales ni bases",
              "method": "Canal Java-Python y regresiones seguras",
              "result": "PASS",
              "evidence": "InteropGrafoTests aprobado en la suite y en repetición dirigida. Dos intercambios simultáneos y pedido desde MockMvc con proveedor y repositorios simulados.",
              "revision": "05252f9-14b9a8ceb6a427f2"
            }
          ],
          "lastAction": "InteropGrafoTests aprobado en la suite y en repetición dirigida. Dos intercambios simultáneos y pedido desde MockMvc con proveedor y repositorios simulados.",
          "attempts": [
            {
              "problem": "WSL",
              "signature": "identidad no recibida",
              "change": "Entorno mínimo con PATH y HOME para WSL",
              "outcome": "Dos turnos simultáneos completos",
              "progress": true
            },
            {
              "problem": "WSL",
              "signature": "TRANSPORT al abrir durante la suite",
              "change": "Comprobar disponibilidad de loopback antes del primer turno, sin reintento de negocio",
              "outcome": "Dos intercambios y un pedido integrado correctos en prueba dirigida",
              "progress": true
            }
          ],
          "issues": [],
          "commits": [
            "05252f9"
          ]
        },
        {
          "id": "REV",
          "description": "Validación del alcance local y límites para la revisión previa a 10F",
          "depends": [
            "C1",
            "C2",
            "D1",
            "D2",
            "D3",
            "D4",
            "E1",
            "E2"
          ],
          "status": "COMPLETED",
          "criteria": [
            {
              "criterion": "Validación del alcance local y límites para la revisión previa a 10F",
              "method": "Revisar diferencias, evidencia y documentación",
              "result": "PASS",
              "evidence": "git diff --check correcto. Enlaces y diagrama comprobados. Se revisaron los cambios sin confirmar y los límites del ensayo local.",
              "revision": "05252f9-14b9a8ceb6a427f2"
            }
          ],
          "lastAction": "git diff --check correcto. Enlaces y diagrama comprobados. Se revisaron los cambios sin confirmar y los límites del ensayo local.",
          "attempts": [],
          "issues": [],
          "commits": [
            "05252f9"
          ]
        }
      ],
      "gates": {
        "tests": {
          "result": "PASS",
          "evidence": "761 pruebas seleccionadas. 700 Java, 26 Python de servicio, 24 de preparación y 11 Node, todas correctas.",
          "revision": "05252f9-14b9a8ceb6a427f2"
        },
        "integrations": {
          "result": "PASS",
          "evidence": "Cliente WSS y servicio Python reales, TLS mutuo y recorrido Spring AI. Sin infraestructura ni proveedor real.",
          "revision": "05252f9-14b9a8ceb6a427f2"
        },
        "documentation": {
          "result": "PASS",
          "evidence": "10CDE.md, PLAN-LANGGRAPH.md, PRUEBAS.md, aceptacion/COBERTURA.md. Enlaces locales y exportación comprobados.",
          "revision": "05252f9-14b9a8ceb6a427f2"
        },
        "regressions": {
          "result": "PASS",
          "evidence": "Maven sin red, 45 clases, 700 pruebas, 0 errores, 0 fallos y 0 omitidas. Comandos en 10CDE.md.",
          "revision": "05252f9-14b9a8ceb6a427f2"
        },
        "defects": {
          "result": "PASS",
          "evidence": "Resueltos folio del caso sintético, separador SSE, entorno y apertura de WSL. Se revisó la vigencia durante llamadas y la confirmación antes del acuse.",
          "revision": "05252f9-14b9a8ceb6a427f2"
        }
      },
      "revision": "05252f9-14b9a8ceb6a427f2"
    }

</details>

# Informe de ejecución de 10C–10E

Wellmart ROC Atlas · Alcance local · **COMPLETED** · Revisión 05252f9-14b9a8ceb6a427f2 · docs/implementation/phase-progress.md

| Tarea | Criterio | Cambio | Resultado | Evidencia |
|---|---|---|---|---|
| 10C | Grafo y transporte | StateGraph y WSS v2 | 26 pruebas y exportación verificada | [Servicio](../../langgraph/servicio/graph.py) |
| 10D | Rondas y admisión | Motor por turno, Spring AI, memoria y transacción | 700 pruebas Java en la selección conjunta con 10E | [Informe y comandos](../../langgraph/10CDE.md) |
| 10E | Verificación local de I1–I9 | Banco y recorrido entre procesos | 24 casos de aceptación incluidos en Java. 24 controles Python y 11 Node adicionales | [Matriz](../../langgraph/aceptacion/COBERTURA.md) |

## Cierre local

761 pruebas correctas. La repetición dirigida fue satisfactoria y no se suma al total. El informe incluye los criterios, las correcciones y los límites de los servicios simulados. Se verificaron las referencias y el diagrama. Los cambios permanecen en la rama local codex/ola10-10cde sobre 05252f9, sin commit nuevo. La huella incluye código, configuración, pruebas, contrato y criterios. Los cambios posteriores a la suite fueron documentales.

## Continuación de la ola

Se corrigieron el arranque del canal desde WSL, el escenario de pedido sin folio y la comparación SSE. No hay impedimento local abierto. Revisar el alcance con el usuario antes de 10F. El ensayo en navegador, Atlas, PostgreSQL y la reversión real siguen pendientes. El modelo real y RF-41 corresponden a 10G. No se ha reactivado infraestructura.

## Archivo de 10B

La revisión se calcula con HEAD y SHA-256 de rutas y contenidos de código, pruebas, configuración, contrato y criterios, incluidos archivos nuevos sin ignorar. Se excluyen el registro, los informes de resultados y los secretos.

Los casos funcionales fueron verificados en 05252f9-4d0288a45785f5ba. Se cotejó que solo cambiaron el método de medición de B12 en Mediciones y BancoB12Test. El método de historial y los recorridos funcionales permanecieron intactos.

Revisión final de criterios. Desde 05252f9-2ba1f9ff02f68644 solo cambió el enlace de estado de PRUEBAS.md en el conjunto de revisión. Se revalidaron los diez informes de B12, los diarios de las cuatro matrices finales y los enlaces. Los umbrales y el código ejecutado permanecen iguales.


# Informe de ejecución

Wellmart ROC Atlas · Fase 10B · **COMPLETED** · Revisión 05252f9-859ad39c5eafd4f5 · Registro en `docs/implementation/phase-progress.md`.

| Tarea | Criterio | Cambio | Verificación | Evidencia |
|---|---|---|---|---|
| PG1–PG3 | Exclusión e integridad | Relevo temporal de tres servicios | Firma idéntica al inicio y al final, JDBC de lectura y servicios restaurados | [Relevo](../../langgraph/evidencia/m20/docker-restaurado.json) |
| ATLAS, SONDA | Identidad y búsqueda estable | Actualización por Terraform | Finalización confirmada y 648/648 operaciones | [Ensayo M20](../../langgraph/10B-M20.md) |
| B1–B7 | Control de rondas y herramientas | Grafo Python y adaptadores de ensayo Java | Canal, permisos, historial y citas verificados | [Cobertura](../../langgraph/10B-RESULTADOS.md#cobertura-funcional-y-límites) |
| B8–B11, INC | Un propietario y un cierre | Transacción en Atlas y conciliación | Aborto, reinicios y TTL comprobados | [Controles](../../langgraph/evidencia/m20/controles-atlas.txt) |
| LOCAL, B12A, B12B, B12 | Presupuesto por ruta e historial | Notificador por turno, 55 pruebas locales | 2 304 turnos sin fallos, 16/16 comparaciones aprobadas | [Resultado](../../langgraph/10B-RESULTADOS.md) |
| REV, BAJA | Veredicto y retiro | Recomendación de D2-C y D3-C | Terraform y Atlas vacíos, volumen de ensayo conservado | [Cierre](../../langgraph/10B-RESULTADOS.md#cierre-de-atlas) |

## Cierre

El alcance de 10B es el prototipo. Se midieron las consultas con embeddings, sin inferir consumo facturado a partir de ellas. Los tiempos del proveedor simulado y de una carga sintética no predicen la calidad o latencia de un modelo en producción. Los límites de la prueba de recuperación de commit se detallan en el informe.

## Continuación

Tras el fallo intermitente en M10 se comprobó la finalización efectiva del cambio a M20. Tras detectar el monitor compartido del banco se repitieron las matrices. Las series anteriores siguen disponibles. Se revisó el cierre en ambos almacenes y se retiró la comprobación programada. La siguiente decisión corresponde al usuario antes de iniciar 10C, 10D y 10E. No hay que reactivar el clon ni crear infraestructura para esa revisión.

</details>
