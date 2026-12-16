# Registro de hallazgos · Ola 10

[Auditoría documental](DOCUMENTATION_AUDIT_REPORT.md) · [Hallazgos](DOCUMENTATION_FINDINGS.md) · [Brechas](DOCUMENTATION_GAP_ANALYSIS.md) · [Plan de remediación](DOCUMENTATION_REMEDIATION_PLAN.md) · [Trazabilidad](DOCUMENTATION_TRACEABILITY.md) · [Registro de cambios](DOCUMENTATION_CHANGELOG.md)

Base `main` en `7287043`, 15 de diciembre de 2026. Las rutas son relativas a la raíz del repositorio. Una ficha por causa, ordenadas por severidad e impacto. Los identificadores `R1-NN` a `R4-NN` remiten a los informes de los revisores, consolidados aquí. La auditoría fue de solo lectura. Después, el usuario autorizó las acciones A-02, A-03, A-04, A-05 (parte documental) y A-07. Siete hallazgos pasaron a FIXED tras su verificación y uno quedó corregido en parte. Los cambios están en la [bitácora](DOCUMENTATION_CHANGELOG.md).

| Severidad | Iniciales | Pendientes tras las correcciones |
|---|---:|---:|
| CRITICAL | 0 | 0 |
| HIGH | 9 | 4 (H-001, H-006, H-008, H-009) |
| MEDIUM | 14 | 12 |
| LOW | 3 | 3 |
| INFO | 1 | 1 |
| **Total** | **27** | **20** |

## H-001 · El estado vigente de la ola 10 y del M20 se contradice entre documentos

| Campo | Detalle |
|---|---|
| Categoría y severidad | Consistencia y exactitud · HIGH |
| Documento, ubicación y versión | `README.md:37`, `:41`, `:155`, `:1501`, `:1528`. `docs/arquitectura-ola10.md:44`. `docs/operacion-y-decisiones.md:9`, `:18`. `docs/wellmart-mongodb-rag-v1.docx` v0.61, apartado «Stack tecnológico» («En 10F se probó un M20 aislado y luego se eliminó»). Todos en `7287043` |
| Afirmación y discrepancia observada | El README declara «Correcciones de 10I en revisión», «se retiró el M20», «M20 temporal en 10F y 10G» y la ola 10 en 🟡. La guía de operación limita `atlas,ola10` a una «ventana autorizada». La demo vigente usa un M20 persistente, `bigcluster-langgraph`, y el PR #1 ya está integrado |
| Evidencia reproducible y fuentes en conflicto | `langgraph/PLAN-LANGGRAPH.md:14` y `langgraph/10J.md:99` registran el PR #1 integrado (`23d4573`). `langgraph/10J.md:5` habla del «M20 persistente». `langgraph/DEMO-LOCAL.md:3-5` dice que el clúster permanece encendido. `src/main/java/cloud/bigfito/rag/config/ConfiguracionOrquestacion.java:35` solo admite el host `bigcluster-langgraph`. El propio `README.md:20` anuncia una «demo actual con LangGraph y M20» |
| Impacto y carácter bloqueante | El lector no puede saber qué entorno está vigente. Bloquea la entrega: el punto de entrada contradice el estado real |
| Recomendación y criterio de cierre | Distinguir por su identificador el M20 temporal de 10G (retirado) del M20 persistente de la demo. Marcar la ola 10 como integrada y añadir a la guía de operación una fila «Demo persistente». Actualizar el Word. Se cierra cuando ningún documento vigente afirme que el M20 de la demo se retiró o que 10I sigue en revisión |
| Estado y confianza justificada | OPEN · alta: líneas exactas contrastadas con el código y con 10J (R1-01, R4-02, R3-09, R1-07) |
| Requisito, brecha, acción y cambio asociados | RF-48, RF-64 · [G-05](DOCUMENTATION_GAP_ANALYSIS.md) · [A-01](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-002 · La plantilla `.env` y DEMO-LOCAL omiten variables que el supervisor exige

| Campo | Detalle |
|---|---|
| Categoría y severidad | Exactitud de procedimiento · HIGH |
| Documento, ubicación y versión | `.env.example` (no contiene las variables) y `langgraph/DEMO-LOCAL.md:17-22` (tabla de variables), `:84` |
| Afirmación y discrepancia observada | La tabla cita cuatro variables. La modalidad con sesión dice que `.env` «solo necesita el destino y los perfiles». El supervisor exige además `SPRING_PROFILES_ACTIVE=atlas,ola10` y `WELLMART_ORQUESTACION_MOTOR=langgraph` |
| Evidencia reproducible y fuentes en conflicto | `langgraph/demo_env.py:10-13` y `:27-30` las exigen. `langgraph/demo_local.py:188-194` lee `WELLMART_ORQUESTACION_MOTOR`; si falta, falla con `KeyError`. Una búsqueda de ambos nombres en `.env.example` y en DEMO-LOCAL no devuelve resultados |
| Impacto y carácter bloqueante | Quien copie la plantilla recibe «Falta completar en .env» y no puede arrancar la demo. Es un procedimiento indispensable incorrecto, así que bloquea la entrega |
| Recomendación y criterio de cierre | Añadir las dos variables a `.env.example`, a la tabla y al texto de la modalidad con sesión. Se cierra cuando la plantilla contenga todas las claves que exige `demo_env.leer` |
| Estado y confianza justificada | FIXED · alta. Plantilla y tabla completadas. Verificado: las cuatro claves que exige `demo_env.leer` figuran en `.env.example` y en DEMO-LOCAL, y la modalidad con sesión cita el motor |
| Requisito, brecha, acción y cambio asociados | RF-27 · [G-01](DOCUMENTATION_GAP_ANALYSIS.md) · [A-02](DOCUMENTATION_REMEDIATION_PLAN.md) · C-01, C-02 |

## H-003 · Faltan los prerrequisitos para reproducir el arranque de la demo

| Campo | Detalle |
|---|---|
| Categoría y severidad | Cobertura · HIGH |
| Documento, ubicación y versión | `langgraph/DEMO-LOCAL.md:11-14` («en este equipo», «clases compiladas»), `README.md` § Puesta en marcha |
| Afirmación y discrepancia observada | La guía da por preparado el equipo y no enumera lo que el código exige |
| Evidencia reproducible y fuentes en conflicto | El código exige: <br>• el entorno `langgraph\.venv` de Windows con tkinter, pymongo, bcrypt y Playwright (`demo_local.py:13-22`, `integracion/ensayo.py:19-23`), sin archivo de requisitos para ese entorno; <br>• Chromium de Playwright (`ensayo.py:43-48`); <br>• `terraform.exe` y el estado local (`ensayo.py:51-58`, `demo_env.py:51-57`); <br>• `target/test-classes` y `target/ola10-classpath.txt`, con `target/classes/*.yml` idénticos a los fuentes (`demo_local.py:59-67`); el comando para generarlos solo figura en `langgraph/10H.md` y `10B.md`; <br>• `java` en el PATH (`pg/check.py:34`); <br>• una sola IP /32 autorizada en Atlas (`terraform/main.tf:94-96`) |
| Impacto y carácter bloqueante | Una persona nueva no puede reproducir la demo con README y DEMO-LOCAL. Bloquea la entrega |
| Recomendación y criterio de cierre | Añadir a DEMO-LOCAL la sección «Requisitos y preparación única», con versiones, archivo de requisitos del venv, compilación del classpath y la IP autorizada. Se cierra cuando un recorrido en limpio pueda seguirse sin consultar los informes 10B, 10F o 10H |
| Estado y confianza justificada | FIXED · media-alta. Nueva sección «Requisitos y preparación única» con fuente por requisito y el comando de compilación de `10H.md:48`. Verificado por inspección contra el código. Sin recorrido en un equipo limpio. El procedimiento ante un cambio de IP queda declarado como pendiente porque no existe en el repositorio |
| Requisito, brecha, acción y cambio asociados | RF-27, RF-42 · [G-01](DOCUMENTATION_GAP_ANALYSIS.md) · [A-03](DOCUMENTATION_REMEDIATION_PLAN.md) · C-03 |

## H-004 · La documentación no refleja `autoEmbed` en títulos y memorias

| Campo | Detalle |
|---|---|
| Categoría y severidad | Exactitud técnica · HIGH |
| Documento, ubicación y versión | `data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md:21`, `:90`, `:97`, `:347`, `:411-412`, `:477`, `:484`. `MODELO-DATOS-MONGODB.md:10`, `:53`, `:74`, `:80-82`. `docs/rf-64-mongodb-atlas.md:25`, `:34`. `docs/matriz-trazabilidad.md:211` (RF-34) y `:297`. Word v0.61 («Para títulos y memorias se usa voyage-4-nano en local»; RF-34; «Docker Compose inicia postgres, fechas y embeddings») |
| Afirmación y discrepancia observada | Estos documentos dicen que Atlas sigue usando voyage-4-nano para títulos y memorias y que `memory_embedding` es obligatorio. El aviso de cabecera de MODELO-MEMORIA (`:3-10`) dice lo contrario |
| Evidencia reproducible y fuentes en conflicto | El commit `7287043` añade `@Profile("!atlas")` a `EmbeddingsClientConfig` y a `VoyageLocalEmbeddingsService`. `04-memoria-colecciones-e-indices.js:21-26` define `autoEmbed` voyage-4 y quita `memory_embedding` de `required`. `MongoMemoriaClienteRepository.java:131-134` y `MongoHistorialRepository.java:245` envían `query.text`. `application-atlas.yml:17-20` lo confirma, y `docker-compose.yml` solo define `postgres` y `fechas` |
| Impacto y carácter bloqueante | Los documentos canónicos del modelo de datos y el documento base describen mal el cálculo de vectores. Error técnico importante |
| Recomendación y criterio de cierre | Reescribir las líneas citadas con una columna por perfil: en Atlas, `autoEmbed` sobre `metadata.title` y `content` con `query.text`; en local, vector de 1024 con `queryVector`. Fechar la opción B como estado del M10 en la ola 8. Actualizar RF-34 en la matriz y el Word. Se cierra cuando una búsqueda de «nano» en documentos vigentes solo devuelva menciones al perfil local |
| Estado y confianza justificada | FIXED · alta. Corregidos MODELO-MEMORIA, MODELO-DATOS, `rf-64`, la matriz (RF-34 y la sección de la ola 8) y el Word, que pasa a la versión 0.62. Verificado: «voyage-4-nano» solo aparece en documentos vigentes asociado al perfil local, a la ola 8 o a la medición de umbrales (A-11, pendiente) |
| Requisito, brecha, acción y cambio asociados | RF-04, RF-30, RF-34, RF-64 · [G-07](DOCUMENTATION_GAP_ANALYSIS.md) · [A-04](DOCUMENTATION_REMEDIATION_PLAN.md) · C-05, C-06, C-07, C-10, C-12 |

## H-005 · Ejecutar el script `04` sin la variable de modo revierte la migración en Atlas

| Campo | Detalle |
|---|---|
| Categoría y severidad | Exactitud de procedimiento y riesgo operativo · HIGH |
| Documento, ubicación y versión | `migration/MIGRATION-TO-ATLAS.md:349` (aplica `WELLMART_VECTOR_MODE` solo a `01`), `:173` (nombra una variable inexistente, `WELLMART_MEMORY_VECTOR_MODE`), `:64` y `:164`. Cabecera de `data-models/mongodb-model/04-memoria-colecciones-e-indices.js:6`. `MODELO-MEMORIA-MONGODB.md:523-526` |
| Afirmación y discrepancia observada | El procedimiento manual ejecuta `04` sin `WELLMART_VECTOR_MODE=atlas_autoembed`. Ni la cabecera del script ni el modelo documentan esa variable |
| Evidencia reproducible y fuentes en conflicto | `04-…js:22` lee `WELLMART_VECTOR_MODE`, `:182` aplica `collMod` y `:268` aplica `updateSearchIndex` sobre colecciones existentes. En Atlas la aplicación no escribe `memory_embedding` (`MongoMemoriaClienteRepository.java:79-80`). El camino de Terraform sí fija la variable (`langgraph/terraform/modelo.cjs:35`) |
| Impacto y carácter bloqueante | Si se sigue el texto, cada alta de memoria fallaría por el validador y las búsquedas semánticas de historial y memoria quedarían vacías |
| Recomendación y criterio de cierre | Documentar la variable en la cabecera de `04`, en MODELO-MEMORIA y en el paso 349, y corregir el nombre en `:173`. Que `04` aborte en Atlas sin la variable es un cambio de código y lo decide el responsable. Se cierra cuando todo procedimiento que ejecute `04` contra Atlas indique la variable correcta |
| Estado y confianza justificada | FIXED (documental) · alta. La variable consta en la cabecera de `04`, en MODELO-MEMORIA y en MIGRATION-TO-ATLAS `:64`, `:164`, `:173` y `:349`, con el nombre correcto y el efecto de omitirla. El paso histórico 349 conserva lo que se hizo en la ola 8. Sigue pendiente la decisión de código de A-05 |
| Requisito, brecha, acción y cambio asociados | RF-04, RF-30, RF-64 · [G-07](DOCUMENTATION_GAP_ANALYSIS.md) · [A-05](DOCUMENTATION_REMEDIATION_PLAN.md) · C-05, C-08, C-09 |

## H-006 · Los diagramas derivados no se regeneraron desde la base

| Campo | Detalle |
|---|---|
| Categoría y severidad | Diagramas · HIGH |
| Documento, ubicación y versión | `docs/img/arquitectura.png` (enlazado en `README.md:68`), `docs/diagramas/wellmart-roc.architecture.json:262`, `:538`, `:580`, `:787`, `:797`, la vista base de `docs/wellmart-roc-architecture.html`, `docs/diagramas/modelo-memoria.erd.json:64-66`, `:168-169`, `docs/img/modelo-memoria.png` y `data-models/mongodb-model/modelo-memoria.html`. Último commit de todos: `e66ac14` |
| Afirmación y discrepancia observada | El diagrama de arquitectura muestra «voyage-4-nano · local» para títulos y memorias, «Atlas M10 por defecto» y «seis colecciones», sin LangGraph, sin WSS, sin `agent_execution` y sin el clon en 55432. El ERD de memoria muestra `memory_embedding` obligatorio y no incluye `agent_execution` |
| Evidencia reproducible y fuentes en conflicto | Las mismas fuentes que [H-004](#h-004--la-documentación-no-refleja-autoembed-en-títulos-y-memorias), más `11-ejecuciones-atlas.json` y `MODELO-MEMORIA-MONGODB.md:12-13`. La imagen se inspeccionó visualmente |
| Impacto y carácter bloqueante | La figura principal del README transmite una arquitectura superada |
| Recomendación y criterio de cierre | Actualizar los JSON (`autoEmbed`, M20, variante `ola10`, `agent_execution`) y regenerar PNG y HTML. Se cierra cuando cada derivado sea posterior al último cambio que le afecta y la inspección visual coincida con el código |
| Estado y confianza justificada | OPEN · alta: inspección visual y fechas de `git log` (R2-01, R2-02) |
| Requisito, brecha, acción y cambio asociados | RF-64 · [G-06](DOCUMENTATION_GAP_ANALYSIS.md) · [A-06](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-007 · La matriz de trazabilidad no recoge 10J, el PR #1 ni las pruebas nuevas

| Campo | Detalle |
|---|---|
| Categoría y severidad | Trazabilidad · HIGH |
| Documento, ubicación y versión | `docs/matriz-trazabilidad.md:12-66`, `:185`, `:186`, `:205`, `:207`, `:210`, `:212`, `:218`, `:219`, `:241` |
| Afirmación y discrepancia observada | «10J» no aparece ninguna vez. La fila RF-33 dice que en Atlas «solo se hizo el recuento de 8H». RF-41 y RF-64 no citan la corrida de 10J, `AutoEmbedAtlasTests` ni `test_historial_atlas.py`. RF-42 no cita `guion-presentacion.md`, `tarjetas-demo.html` ni `Wellmart-Guia-rapida.pdf`. Las filas RF-08, RF-09, RF-28, RF-30 y RF-35 no recogen sus cambios de la ola 10 |
| Evidencia reproducible y fuentes en conflicto | `langgraph/10J.md:9-21` (RF-33 en el M20), `langgraph/10G-VENTANA.md:29`, `phase-progress.md:836`, el commit `993d356` (material de la demo) y `graph.py` (`EXECUTE_PRODUCT`). La búsqueda de «10J» en la matriz devuelve 0, comprobado por el coordinador |
| Impacto y carácter bloqueante | La matriz (RF-48) no representa el estado entregado. Seis funciones de la ola 10 no tienen requisito identificable |
| Recomendación y criterio de cierre | Añadir un bloque 10J, corregir las filas citadas, enlazar las pruebas y el material nuevos, fechar el corte en `7287043` y asignar requisito o nota a las [filas inversas](DOCUMENTATION_TRACEABILITY.md#filas-inversas). Se cierra con la matriz contrastada con 10J y el diff `e66ac14..7287043` |
| Estado y confianza justificada | FIXED · alta. Bloque 10J, corte en `7287043`, filas RF-08, RF-09, RF-28, RF-30, RF-33, RF-34, RF-35, RF-41, RF-42, RF-45 y RF-64 actualizadas y seis funciones registradas «sin requisito asignado; decisión pendiente». La asignación de requisitos queda para el responsable |
| Requisito, brecha, acción y cambio asociados | RF-08, RF-09, RF-28, RF-30, RF-33, RF-35, RF-41, RF-42, RF-48, RF-64 · [G-04](DOCUMENTATION_GAP_ANALYSIS.md) · [A-07](DOCUMENTATION_REMEDIATION_PLAN.md) · C-10 |

## H-008 · Las cifras de aceptación de 10J no tienen evidencia agregada versionada

| Campo | Detalle |
|---|---|
| Categoría y severidad | Exactitud y trazabilidad · HIGH |
| Documento, ubicación y versión | `langgraph/10J.md:25-50`, `docs/implementation/phase-progress.md:856`, `:1066` |
| Afirmación y discrepancia observada | Varias cifras solo constan en la prosa y en expedientes de `target/`, que está fuera de Git: las 129 frases con 125 respaldadas, el 26/30 hipotético, las latencias, el consumo, los 31 turnos con 62 mensajes, la revisión ciega 5/5 y el Q30 reforzado |
| Evidencia reproducible y fuentes en conflicto | `git ls-files langgraph/evidencia` contiene `10f/`, `10g/`, `m20/` y `etapa-2/`, pero no `10j/`. En 10G sí se versionaron `medicion-*.json` y `revision-independiente.json`, siguiendo `langgraph/10G.md:96` |
| Impacto y carácter bloqueante | La única aceptación de RF-41 v0.61 con el control reforzado de Q30 no se puede verificar desde el repositorio |
| Recomendación y criterio de cierre | Versionar en `langgraph/evidencia/10j/` los agregados saneados (`medicion.json`, `revision-independiente.json`, `rf33.json`) con sus huellas. Se cierra cuando cada cifra de 10J remita a un campo de un JSON versionado |
| Estado y confianza justificada | OPEN · alta: comprobado por el coordinador (R4-03) |
| Requisito, brecha, acción y cambio asociados | RF-09, RF-28, RF-33, RF-41 · [G-03](DOCUMENTATION_GAP_ANALYSIS.md) · [A-08](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-009 · Faltan registros de decisión para el M20 persistente y para `autoEmbed` en memoria e historial

| Campo | Detalle |
|---|---|
| Categoría y severidad | Decisiones · HIGH |
| Documento, ubicación y versión | `langgraph/PLAN-LANGGRAPH.md:39`, `:122`. `langgraph/10A-DISENO.md:179-190`, `:201`. `docs/operacion-y-decisiones.md:29`, `:156` |
| Afirmación y discrepancia observada | El plan y el diseño exigen un clúster con una «ventana máxima de 48 horas» que luego se elimina. La demo conserva un M20 protegido contra eliminación. El paso de vectores locales a `autoEmbed` en memoria e historial solo consta en el commit `7287043` y en una frase de la guía de operación |
| Evidencia reproducible y fuentes en conflicto | `langgraph/DEMO-LOCAL.md:3-5`, `:126-129` (`proteger_cluster`). Búsquedas de «persistente», «48 h» y «autoEmbed» en `docs/` y `langgraph/*.md`: no aparecen el contexto, las alternativas, el motivo, el coste ni la autorización |
| Impacto y carácter bloqueante | Dos decisiones con efectos en coste, datos y umbrales contradicen el plan aprobado sin dejar registro |
| Recomendación y criterio de cierre | Registrar ambas decisiones en `operacion-y-decisiones.md` o en PLAN §2: contexto, alternativas, elección, motivo, consecuencias (coste, umbrales, script `04`), estado y fecha. Se cierra cuando el responsable confirme el motivo y quede enlazado desde la matriz |
| Estado y confianza justificada | NEEDS_DECISION · media-alta: el motivo histórico debe confirmarlo el responsable (R4-04, tabla de decisiones de R2) |
| Requisito, brecha, acción y cambio asociados | RF-41, RF-64 · [G-02](DOCUMENTATION_GAP_ANALYSIS.md) · [A-09](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-010 · El README presenta el lanzador de RF-64 para el M10 como «entorno operativo»

| Campo | Detalle |
|---|---|
| Categoría y severidad | Exactitud de procedimiento · MEDIUM |
| Documento, ubicación y versión | `README.md:1062-1097`, `docs/operacion-y-decisiones.md:23` |
| Afirmación y discrepancia observada | `scripts/iniciar-atlas.ps1` aparece como arranque del entorno operativo |
| Evidencia reproducible y fuentes en conflicto | `scripts/iniciar-atlas.ps1:17`, `:58` exige `POSTGRES_COPILOT_PASSWORD` del `.env` y arranca solo `atlas`. El supervisor rota esa contraseña en cada arranque (`langgraph/pg/check.py:18-21`, `pg/clone.py:126-131`), y `.env.example:46` lo reconoce |
| Impacto y carácter bloqueante | Tras usar la demo, el lanzador fallaría al autenticarse en PostgreSQL. El repositorio no indica si el M10 sigue existiendo |
| Recomendación y criterio de cierre | Titularlo «MongoDB Atlas M10 · RF-64 (histórico)», advertir de la rotación y declarar el estado del M10. Se cierra cuando la sección no se presente como vigente |
| Estado y confianza justificada | OPEN · media: inferido del código, sin ejecutar (R1-04) |
| Requisito, brecha, acción y cambio asociados | RF-64 · [G-05](DOCUMENTATION_GAP_ANALYSIS.md) · [A-10](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-011 · Los umbrales de historial y memoria se midieron con voyage-4-nano y rigen igual en Atlas

| Campo | Detalle |
|---|---|
| Categoría y severidad | Exactitud y cobertura · MEDIUM |
| Documento, ubicación y versión | `src/main/resources/application.yml:59-73`, `:117-122`, `README.md:911`, `:1265`, `MODELO-MEMORIA-MONGODB.md:538` |
| Afirmación y discrepancia observada | Los valores 0.69 (historial) y 0.66 (memoria) se midieron con nano. Ni el README ni el modelo advierten que se aplican sin recalibrar a puntajes de voyage-4 |
| Evidencia reproducible y fuentes en conflicto | `application-atlas.yml:21-26` solo sobrescribe `umbral-relevancia`. Los aplican `HistorialService.java:174-193` y `MemoriaClienteService.java:85`. Las pruebas de calibración usan el perfil `local` (`src/test/resources/config/application.properties:2`). Solo `langgraph/DEMO-LOCAL.md:159-162` lo reconoce |
| Impacto y carácter bloqueante | La calidad de recuperación de historial y memoria en Atlas no está demostrada |
| Recomendación y criterio de cierre | Indicar «medido con nano; pendiente de recalibrar en Atlas» en README, MODELO-MEMORIA y los comentarios del yml, y decidir si se mide. Se cierra con la advertencia publicada o con una medición nueva documentada |
| Estado y confianza justificada | NEEDS_DECISION · alta (R3-04) |
| Requisito, brecha, acción y cambio asociados | RF-04, RF-30 · [G-08](DOCUMENTATION_GAP_ANALYSIS.md) · [A-11](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-012 · Seis y siete colecciones mezclados, y el control de índices omite `agent_execution`

| Campo | Detalle |
|---|---|
| Categoría y severidad | Consistencia · MEDIUM |
| Documento, ubicación y versión | `docs/guion-demo.md:192` (seis colecciones en la demo actual). Cifras de seis sin fecha en `docs/rf-64-mongodb-atlas.md:9`, `:19`, `migration/MIGRATION-TO-ATLAS.md:5`, `:56`, `:139`, `:386-387` y `migration/8H-VERIFICACION.md:47`, `:59`. `langgraph/DEMO-LOCAL.md:159` («tres TTL») |
| Afirmación y discrepancia observada | El M20 con `atlas,ola10` tiene siete colecciones. La verificación de índices declara seis |
| Evidencia reproducible y fuentes en conflicto | `migration/verificacion_posterior.py:16-26`, `:78-93` y `inventario._COLECCIONES` excluyen `agent_execution`. `ejecucion_ttl` está en `11-ejecuciones-atlas.json:208` |
| Impacto y carácter bloqueante | El guion de la demo es incorrecto y la verificación de TTL no cubre la ejecución del agente |
| Recomendación y criterio de cierre | Corregir `guion-demo.md:192`, fechar las cifras de seis y documentar que `ejecucion_ttl` solo se comprueba por recuento. Se cierra con las cifras por destino coherentes |
| Estado y confianza justificada | OPEN · alta (R3-05) |
| Requisito, brecha, acción y cambio asociados | RF-42, RF-64 · — · [A-12](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-013 · Documentos históricos o superados sin aviso de vigencia

| Campo | Detalle |
|---|---|
| Categoría y severidad | Mantenibilidad y consistencia · MEDIUM |
| Documento, ubicación y versión | `migration/*.md` y `docs/rf-64-mongodb-atlas.md:15`: ninguno menciona el M20 ni la ola 10. `migration/8G-CONFIGURACION.md:3`, `8G-OPERACION.md:3`. `knowledge-base/README.md:71`, `:129`, `:132`. `README.md:337-393` (RF-47 y RF-33 con scripts de laboratorio). `langgraph/10A-CONTRATO.md:3`, `:5` y `10A-DISENO.md:3`, `:9` («Borrador», «Pendiente de revisión»). `langgraph/10B-OPTIMIZACIONES.md:3`, `10B-RENDIMIENTO.md:3`, `10H-CIERRE.md:5`, `10I.md:29`. `langgraph/DEMO-LOCAL.md:263` |
| Afirmación y discrepancia observada | Varios textos hablan en presente de estados superados: la opción B, el M10 como destino, `mongod`, `mongot` y `embeddings` en Compose, el contrato en diseño, «no se han publicado cambios», «validación previa al merge» |
| Evidencia reproducible y fuentes en conflicto | `docker-compose.yml:5-83` solo tiene `postgres` y `fechas`. `scripts/verificar-entorno.ps1:87` y `eliminar-datos-cliente.ps1:51-60` esperan `mongod`. Protocolo implementado en `langgraph/servicio/protocol.py` y `Protocolo.java`. D2-C y D3-C aceptadas (`10B-RESULTADOS.md:3`, `10CDE.md:3`) |
| Impacto y carácter bloqueante | Riesgo de seguir un procedimiento retirado o de actuar sobre otro proyecto Compose |
| Recomendación y criterio de cierre | Añadir una línea de estado uniforme («Histórico (ola 8, M10). Vigente: …» o «Vigente, implementado en 10C–10E»). Se cierra cuando cada documento de las olas 8 y 10 declare su vigencia |
| Estado y confianza justificada | OPEN · alta (R3-06, R3-10, R1-06, R2-04, R4-06) |
| Requisito, brecha, acción y cambio asociados | RF-33, RF-47, RF-64 · [G-05](DOCUMENTATION_GAP_ANALYSIS.md) · [A-13](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-014 · `05-consultas-memoria.js` solo funciona en local y el modelo lo presenta como general

| Campo | Detalle |
|---|---|
| Categoría y severidad | Exactitud · MEDIUM |
| Documento, ubicación y versión | `MODELO-MEMORIA-MONGODB.md:88-91`, `:529` |
| Afirmación y discrepancia observada | El modelo cita las funciones de búsqueda y escritura sin aclarar para qué perfil sirven |
| Evidencia reproducible y fuentes en conflicto | `05-consultas-memoria.js:237-243`, `:283-288`, `:388`, `:394`, `:431-439` solo usa `queryVector` y escribe vectores. `02-consultas-busqueda.js:132` sí distingue el modo |
| Impacto y carácter bloqueante | Las consultas de ejemplo no funcionan en el destino vigente |
| Recomendación y criterio de cierre | Marcar `05` como de laboratorio o documentar su variante con `query.text` |
| Estado y confianza justificada | FIXED · alta. MODELO-MEMORIA distingue las funciones de `05` que usan vectores (laboratorio local) de las demás, incluido el plan de RF-33 usado en el M20 |
| Requisito, brecha, acción y cambio asociados | RF-04, RF-30 · — · [A-14](DOCUMENTATION_REMEDIATION_PLAN.md) · C-05 |

## H-015 · En el M20 el alta de operadores no usa `wellmart_alta`

| Campo | Detalle |
|---|---|
| Categoría y severidad | Seguridad y consistencia · MEDIUM |
| Documento, ubicación y versión | `data-models/mongodb-model/MODELO-OPERADORES-MONGODB.md:64` |
| Afirmación y discrepancia observada | El documento dice que en Atlas el alta se hace con `atlas,seed` y el usuario `wellmart_alta` |
| Evidencia reproducible y fuentes en conflicto | `langgraph/terraform/usuarios.tf` solo declara `wellmart_app` y `ola10_setup` (`dbAdmin` y `readWrite`). Las demos crean operadores con `ola10_setup` (`langgraph/demo_local.py:208`, `demo_e2e.py:121`) |
| Impacto y carácter bloqueante | El privilegio mínimo documentado no se cumple en el destino vigente |
| Recomendación y criterio de cierre | Documentar que en el M20 se usa `ola10_setup` y su alcance, o crear `wellmart_alta` en Terraform. Lo decide el responsable |
| Estado y confianza justificada | NEEDS_DECISION · alta (R3-08) |
| Requisito, brecha, acción y cambio asociados | RF-38 · — · [A-15](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-016 · Respaldo y restauración del clon descritos de forma inexacta

| Campo | Detalle |
|---|---|
| Categoría y severidad | Exactitud de procedimiento · MEDIUM |
| Documento, ubicación y versión | `langgraph/DEMO-LOCAL.md:180-181` («incluidos los cambios locales»), `:203` |
| Afirmación y discrepancia observada | La exportación local rechaza cualquier cambio en `retail` que no sea de fechas. Una restauración fallida impide reintentar mientras exista `data/postgres/18` parcial |
| Evidencia reproducible y fuentes en conflicto | `langgraph/pg/respaldo.py:27` llama a `propio.validar()`, que aborta con «Copia local modificada» (`propio.py:59`). Fechas toleradas en `pg/clone.py:138-147`. Creación previa del destino y control de existencia en `respaldo.py:60-70` |
| Impacto y carácter bloqueante | El operador puede no lograr un respaldo o quedar bloqueado tras un fallo |
| Recomendación y criterio de cierre | Precisar que solo se admiten los cambios del servicio `fechas` y cómo retirar el destino parcial tras revisarlo |
| Estado y confianza justificada | OPEN · alta: comprobado por el coordinador (R1-08, R1-09) |
| Requisito, brecha, acción y cambio asociados | RF-27 · — · [A-16](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-017 · Sin procedimiento para la sesión de Terraform ni para restablecer contraseñas

| Campo | Detalle |
|---|---|
| Categoría y severidad | Cobertura · MEDIUM |
| Documento, ubicación y versión | `langgraph/DEMO-LOCAL.md:29-31`, `:52-65` |
| Afirmación y discrepancia observada | La guía da por abierta la «sesión de Atlas» y pide «restablecer en Atlas» las contraseñas perdidas, sin explicar cómo |
| Evidencia reproducible y fuentes en conflicto | `langgraph/terraform/sesion.ps1:8-14`, `:104-116` (cuenta de servicio y contraseñas nuevas por sesión), `usuarios.tf:44-45`, `:60-61` (`password_wo_version`) |
| Impacto y carácter bloqueante | La modalidad con sesión no se puede reproducir ni recuperar |
| Recomendación y criterio de cierre | Documentar la apertura de `sesion.ps1`, los datos que pide (sin valores) y el restablecimiento |
| Estado y confianza justificada | OPEN (corregido en parte) · media. DEMO-LOCAL documenta la apertura de `sesion.ps1`, los datos que pide (sin valores) y la rotación de contraseñas. El restablecimiento en Atlas queda declarado como pendiente porque el repositorio no lo describe |
| Requisito, brecha, acción y cambio asociados | — · [G-01](DOCUMENTATION_GAP_ANALYSIS.md) · [A-03](DOCUMENTATION_REMEDIATION_PLAN.md) · C-04 |

## H-018 · Sin catálogo de diagnóstico del supervisor de la demo

| Campo | Detalle |
|---|---|
| Categoría y severidad | Cobertura · MEDIUM |
| Documento, ubicación y versión | `docs/incidencias.md` (sin entradas de la ola 10), `docs/operacion-y-decisiones.md:144-152` (tabla del M10 y de Community) |
| Afirmación y discrepancia observada | No se explican los estados `ERROR_OCUPADA`, `ERROR_<etapa>_<tipo>`, `ERROR_ATLAS_AUTENTICACION` ni `LISTA_SIN_VALIDAR_API`, ni el síntoma al vencer la identidad mTLS de 7 días |
| Evidencia reproducible y fuentes en conflicto | `langgraph/demo_local.py:281`, `:291`, `:310-315`, `langgraph/servicio/pipe.py:26-27` |
| Impacto y carácter bloqueante | Ante un fallo, el operador no tiene guía de diagnóstico |
| Recomendación y criterio de cierre | Añadir una tabla de estados con causa y acción |
| Estado y confianza justificada | OPEN · alta (R1-11, R1-15) |
| Requisito, brecha, acción y cambio asociados | RF-49 · [G-09](DOCUMENTATION_GAP_ANALYSIS.md) · [A-17](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-019 · Instrucciones contradictorias para regenerar el visor de arquitectura

| Campo | Detalle |
|---|---|
| Categoría y severidad | Mantenibilidad · MEDIUM |
| Documento, ubicación y versión | `docs/operacion-y-decisiones.md:174`, `docs/arquitectura-ola10.md:5`, `docs/wellmart-roc-architecture.html:6209` |
| Afirmación y discrepancia observada | Una guía dice «edita el JSON y regenera la vista». La otra advierte que regenerar borraría la vista `ola10`, que se editó a mano y no tiene fuente. La procedencia embebida apunta a `bigfito/wellmart-roc@16b89d3` |
| Evidencia reproducible y fuentes en conflicto | Las citadas, más 46 referencias de procedencia en el HTML |
| Impacto y carácter bloqueante | Seguir la primera instrucción pierde contenido (recuperable con Git) |
| Recomendación y criterio de cierre | Crear una fuente Archify para la vista `ola10` o documentar la excepción en la tabla de fuentes |
| Estado y confianza justificada | OPEN · alta (R2-03, R2-11) |
| Requisito, brecha, acción y cambio asociados | — · [G-06](DOCUMENTATION_GAP_ANALYSIS.md) · [A-06](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-020 · La máquina de transiciones está implementada tres veces y no se documenta

| Campo | Detalle |
|---|---|
| Categoría y severidad | Arquitectura · MEDIUM |
| Documento, ubicación y versión | `docs/operacion-y-decisiones.md:48` y el README («Python decide las transiciones»), `docs/arquitectura-ola10.md:14` |
| Afirmación y discrepancia observada | La misma máquina de estados existe en `langgraph/servicio/graph.py` (`advance`), en `Aristas.java:134-249` y en `CopilotoService` (`TurnoGrafo.siguiente`). Java rechaza cualquier desviación con `PROTOCOL` |
| Evidencia reproducible y fuentes en conflicto | Las rutas citadas. `test_graph.py` solo cubre Python y no hay prueba de paridad entre lenguajes |
| Impacto y carácter bloqueante | Cambiar una arista obliga a tocar tres archivos sin una prueba que lo detecte |
| Recomendación y criterio de cierre | Documentar la invariante y plantear una prueba de paridad (cambio de pruebas que decide el responsable) |
| Estado y confianza justificada | OPEN · alta (R2-05) |
| Requisito, brecha, acción y cambio asociados | RF-46 · — · [A-18](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-021 · Los códigos `error` del cuerpo JSON no están documentados

| Campo | Detalle |
|---|---|
| Categoría y severidad | Contratos · MEDIUM |
| Documento, ubicación y versión | `docs/contratos-aplicacion.md`, `docs/rf-63-actividad-agente.md:82-86` |
| Afirmación y discrepancia observada | Los códigos HTTP están documentados. Los valores del campo `error` no |
| Evidencia reproducible y fuentes en conflicto | `ConversacionController.java:1020-1307` devuelve `consulta_vacia`, `contexto_desactualizado`, `ajeno`, `turno_en_curso`, `arranque`, `desconectado`, `conocimiento`, `no_encontrada`, `pendiente`, `cancelacion_no_confirmada` y `ya_terminada` |
| Impacto y carácter bloqueante | El contrato de errores está incompleto para el cliente web |
| Recomendación y criterio de cierre | Añadir una tabla con el código HTTP y el valor de `error` |
| Estado y confianza justificada | OPEN · alta (R2-07) |
| Requisito, brecha, acción y cambio asociados | RF-63 · — · [A-19](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-022 · PLAN-LANGGRAPH está incompleto para 10I y 10J

| Campo | Detalle |
|---|---|
| Categoría y severidad | Trazabilidad · MEDIUM |
| Documento, ubicación y versión | `langgraph/PLAN-LANGGRAPH.md:5`, `:47-64`, `:66-76`, `:105-114` |
| Afirmación y discrepancia observada | El diagrama termina en 10I, la tabla de fases no incluye 10J, la tabla de estado no incluye 10I ni 10J y el resumen se detiene en 10H. La cabecera (`:3`, `:14`) sí los cita |
| Evidencia reproducible y fuentes en conflicto | `langgraph/10I.md`, `langgraph/10J.md` |
| Impacto y carácter bloqueante | El plan no refleja el cierre real |
| Recomendación y criterio de cierre | Añadir filas de 10I y 10J con su revisión y su evidencia |
| Estado y confianza justificada | FIXED · alta. PLAN-LANGGRAPH incluye 10J en el resumen, el diagrama, la tabla de fases y la tabla de estado, y 10I en la tabla de estado con su revisión `63f42ad` (`10I.md:5`) |
| Requisito, brecha, acción y cambio asociados | RF-48 · [G-04](DOCUMENTATION_GAP_ANALYSIS.md) · [A-07](DOCUMENTATION_REMEDIATION_PLAN.md) · C-11 |

## H-023 · Stack, insignias, plantilla y comentarios desactualizados

| Campo | Detalle |
|---|---|
| Categoría y severidad | Consistencia y mantenibilidad · MEDIUM |
| Documento, ubicación y versión | `README.md:9-10`, `:66`, `:155-161`, `:505-509`, `:1117`. `application.yml:130` («8080 lo ocupa Compass Web»). `.env.example:15-17`, `:56-66`. `BusquedaProperties.java:19`. `ValidacionAtlas.java:57` («M10») |
| Afirmación y discrepancia observada | Las insignias son M10 y Community. El stack no incluye Terraform, Python 3.13, uv ni Playwright. Las variables de PostgreSQL y de puertos ya no las usa Compose |
| Evidencia reproducible y fuentes en conflicto | `docker-compose.yml:8-10`, `langgraph/terraform/main.tf:2` |
| Impacto y carácter bloqueante | Confusión al preparar el entorno |
| Recomendación y criterio de cierre | Separar las tablas «Vigente» e «Histórico (laboratorio)», depurar la plantilla y actualizar los comentarios |
| Estado y confianza justificada | OPEN · alta (R1-05, R1-12, R3-12) |
| Requisito, brecha, acción y cambio asociados | — · — · [A-20](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-024 · Detalles del contrato v2 que no coinciden con el código

| Campo | Detalle |
|---|---|
| Categoría y severidad | Contratos · LOW |
| Documento, ubicación y versión | `langgraph/10A-CONTRATO.md:11`, `:63`, `:163`. `langgraph/10A-DISENO.md:219` |
| Afirmación y discrepancia observada | El contrato dice que el puerto es propuesto y que Compose lo publicaría, pero está fijado en el código. El diseño dice que el motor se fija por turno, pero se fija al arrancar. Los motivos de traza no están enumerados y difieren entre lenguajes. La tolerancia de secuencia de `ERROR` es distinta |
| Evidencia reproducible y fuentes en conflicto | `ConfiguracionOrquestacion.java:44-53` (URI fija y bean al arranque), `Protocolo.java:32`, `graph.py:189`, `:198`, `:224`, `:229` frente a `Aristas.java:147`, `:200`, `:233`, `:246` |
| Impacto y carácter bloqueante | Menor: la clasificación de algunos fallos puede diferir |
| Recomendación y criterio de cierre | Corregir el texto y enumerar los motivos |
| Estado y confianza justificada | OPEN · alta (R2-08, R2-09, R2-10, R2-12) |
| Requisito, brecha, acción y cambio asociados | RF-46 · — · [A-21](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-025 · Problemas editoriales menores

| Campo | Detalle |
|---|---|
| Categoría y severidad | Editorial · LOW |
| Documento, ubicación y versión | `README.md:1103-1110` y `:1488-1491` (el texto no coincide con el bloque de código), `:45-62` (el índice no enlaza DEMO-LOCAL). `docs/matriz-trazabilidad.md:3`, `:53`, `:222`. Decimales con coma o punto según el documento (`10G-VENTANA.md:63` frente a la matriz `:46`). «Coste» y «costo». `langgraph/10H-AUDITORIA.md` (8 anclas `#L…` sobre Markdown). Historial del Word con 0.60 y 0.61 «Pendiente» |
| Afirmación y discrepancia observada | Incoherencias de forma, redondeos distintos y anclas de línea que no funcionan en la vista renderizada |
| Evidencia reproducible y fuentes en conflicto | Comprobador propio del coordinador: 2 479 enlaces relativos y ninguna ruta rota, salvo esas 8 anclas `#L…` |
| Impacto y carácter bloqueante | Bajo |
| Recomendación y criterio de cierre | Unificar el separador decimal y la terminología, usar `?plain=1#L…` o anclas de encabezado, y registrar los commits de 0.60 y 0.61 |
| Estado y confianza justificada | OPEN · alta (R1-13, R4-10, R4-11, R4-12) |
| Requisito, brecha, acción y cambio asociados | — · — · [A-22](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-026 · Modelo PostgreSQL sin destino actual y ERD sin `control_fechas`

| Campo | Detalle |
|---|---|
| Categoría y severidad | Cobertura · LOW |
| Documento, ubicación y versión | `data-models/postgresql-model/MODELO-DATOS-POSTGRESQL.md`, `docs/diagramas/modelo-relacional.erd.json`, `docs/img/modelo-postgresql.png` |
| Afirmación y discrepancia observada | El modelo no cita `wellmart_ola10`, el puerto 55432 ni la restauración del clon. El ERD representa 11 de las 12 tablas de `retail`; falta la tabla de control `control_fechas` |
| Evidencia reproducible y fuentes en conflicto | `application-ola10.yml:4-6`, `langgraph/pg/clone.py:129`. Contraste del coordinador entre las tablas del ERD y los `CREATE TABLE` de `0*.sql`, con la imagen inspeccionada |
| Impacto y carácter bloqueante | Bajo |
| Recomendación y criterio de cierre | Añadir una línea que enlace a DEMO-LOCAL § Respaldo e incluir la tabla de control en el ERD o declararla fuera de él |
| Estado y confianza justificada | OPEN · alta (R3-11) |
| Requisito, brecha, acción y cambio asociados | RF-22 · — · [A-23](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |

## H-027 · Mejoras de precisión sin defecto confirmado

| Campo | Detalle |
|---|---|
| Categoría y severidad | INFO |
| Documento, ubicación y versión | `README.md:350` (227 políticas) frente a `langgraph/demo_local.py:201-202` (228, con `POL-TEST-999#1` de `prepare.py:149-151`). `MODELO-MEMORIA-MONGODB.md` no cita el índice `ejecuciones_hilo` (`11-ejecuciones-atlas.json:196-202`). `langgraph/10J.md` describe un ensayo de RF-33 y `phase-progress.md:836` habla de dos ejecuciones. `PruebaAutoEmbed.java:37` contiene un identificador de proyecto de Atlas fijo: es un dato de infraestructura, no un secreto |
| Afirmación y discrepancia observada | Las diferencias están explicadas en otros documentos o no afectan al comportamiento |
| Evidencia reproducible y fuentes en conflicto | Las citadas |
| Impacto y carácter bloqueante | Ninguno |
| Recomendación y criterio de cierre | Aclarar en DEMO-LOCAL y en MODELO-MEMORIA, y valorar externalizar el identificador |
| Estado y confianza justificada | OPEN · alta (R1-14, R3-13, R3-14, R4-13) |
| Requisito, brecha, acción y cambio asociados | — · — · [A-24](DOCUMENTATION_REMEDIATION_PLAN.md) · sin cambio |
