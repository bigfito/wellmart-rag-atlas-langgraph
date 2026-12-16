# Cambios de la auditoría · Ola 10

[Auditoría documental](DOCUMENTATION_AUDIT_REPORT.md) · [Hallazgos](DOCUMENTATION_FINDINGS.md) · [Brechas](DOCUMENTATION_GAP_ANALYSIS.md) · [Plan de remediación](DOCUMENTATION_REMEDIATION_PLAN.md) · [Trazabilidad](DOCUMENTATION_TRACEABILITY.md) · [Registro de cambios](DOCUMENTATION_CHANGELOG.md)

## Autorización

La auditoría se hizo en solo lectura. Al entregarla, el usuario autorizó por chat aplicar las acciones A-02, A-03, A-04, A-05 (solo su parte documental) y A-07 del [plan](DOCUMENTATION_REMEDIATION_PLAN.md).

**Reparto:**
- R1: `.env.example` y DEMO-LOCAL.
- R3: modelos de MongoDB, `rf-64`, MIGRATION-TO-ATLAS y la cabecera de `04`.
- R4: matriz y PLAN-LANGGRAPH.
- Coordinador: Word, revisión de cada diff y dos ajustes sobre el trabajo de R3.

Ningún archivo tuvo dos editores. Las acciones que requieren decisión (A-01, A-08, A-09, A-11, A-15, la parte de código de A-05 y la de pruebas de A-18) no se tocaron. No se cambió código ejecutable, configuración operativa ni infraestructura. El único archivo de script modificado, `04-memoria-colecciones-e-indices.js`, solo recibe comentarios.

## Modificaciones documentales

Base `7287043`, 15 de diciembre de 2026. Cambios sin commit en el árbol de trabajo.

| ID | Archivo y ubicación | Situación inicial | Cambio y fundamento | Hallazgo | Autorización o alcance | Verificación y resultado |
|---|---|---|---|---|---|---|
| C-01 | `.env.example`, bloque de la aplicación | Sin `SPRING_PROFILES_ACTIVE` ni `WELLMART_ORQUESTACION_MOTOR` | Añadidas con los valores `atlas,ola10` y `langgraph`. Comentario sobre `WELLMART_ATLAS_HOST` y `MONGODB_ATLAS_USERNAME`. Fuente: `demo_env.py:10-13`, `:27-30` | [H-002](DOCUMENTATION_FINDINGS.md#h-002--la-plantilla-env-y-demo-local-omiten-variables-que-el-supervisor-exige) | A-02 · R1 | Diff revisado por el coordinador: las cuatro claves obligatorias están presentes |
| C-02 | `langgraph/DEMO-LOCAL.md`, tabla de variables y modalidad con sesión | La tabla tenía cuatro filas. «Solo necesita el destino y los perfiles» | Cuatro filas obligatorias nuevas. El texto cita también el motor. Fuente: `demo_env.py`, `demo_local.py:188-194` | H-002 | A-02 · R1 | Diff revisado. Enlaces y anclas del archivo correctos |
| C-03 | `langgraph/DEMO-LOCAL.md`, nueva sección «Requisitos y preparación única» | No existía | Tabla de nueve requisitos con su fuente, el comando de compilación de `10H.md:48` y el cambio de IP marcado como pendiente | [H-003](DOCUMENTATION_FINDINGS.md#h-003--faltan-los-prerrequisitos-para-reproducir-el-arranque-de-la-demo) | A-03 · R1 | El coordinador comprobó el comando (`10H.md:48`), las versiones de `10F.md:71`, la ruta de Chromium (`ensayo.py:46`), la versión de Terraform (`main.tf:2`) y que `.ola10-destino.json` y `*.tfstate` están ignorados (`langgraph/.gitignore:2-3`) |
| C-04 | `langgraph/DEMO-LOCAL.md`, subsección «Sesión de aprovisionamiento» | No existía | Apertura de `sesion.ps1` sin elevar, datos que pide (sin valores), Ctrl+C, rotación de contraseñas con `password_wo_version`. El restablecimiento queda declarado como pendiente | [H-017](DOCUMENTATION_FINDINGS.md#h-017--sin-procedimiento-para-la-sesión-de-terraform-ni-para-restablecer-contraseñas) | A-03 · R1 | Comprobado contra `sesion.ps1:5-14`, `:103-117` y `usuarios.tf`. Hallazgo corregido en parte |
| C-05 | `data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md` (`:21`, `:81`, `:97`, `:100-104`, `:108-110`, ejemplos JSON, `:362`, `:428-432`, `:495`, `:502`, `:519`, `:529-531`) | Atribuía voyage-4-nano a Atlas, `memory_embedding` obligatorio en ambos perfiles, «se decide al probar» y sin la variable de modo | Tabla por perfil (Atlas con `autoEmbed` y `query.text`, local con vectores y `queryVector`), umbral 0.69 con su fuente, ejemplos marcados como locales, índices por perfil y aviso de `WELLMART_VECTOR_MODE`. El coordinador acotó el alcance de `05`: solo las funciones vectoriales son locales, porque el plan de RF-33 se usó en el M20 (`10J.md:9`) | [H-004](DOCUMENTATION_FINDINGS.md#h-004--la-documentación-no-refleja-autoembed-en-títulos-y-memorias), [H-005](DOCUMENTATION_FINDINGS.md#h-005--ejecutar-el-script-04-sin-la-variable-de-modo-revierte-la-migración-en-atlas), [H-014](DOCUMENTATION_FINDINGS.md#h-014--05-consultas-memoriajs-solo-funciona-en-local-y-el-modelo-lo-presenta-como-general) | A-04 y A-05 · R3 y coordinador | Contrastado con `04:21-26`, `:145`, `MongoMemoriaClienteRepository:125-151`, `MongoHistorialRepository:245` y las funciones de `05`. La única mención restante de nano sin perfil es la medición de umbrales de `:563` (A-11) |
| C-06 | `data-models/mongodb-model/MODELO-DATOS-MONGODB.md` `:10`, `:53`, `:71`, `:73`, `:79`, `:82` | «Servicio local en ambos perfiles» | Regla por perfil, opción B fechada en la ola 8 y pasos de regeneración marcados como locales | H-004 | A-04 · R3 | Diff revisado. La mención de `:382` es un resultado histórico del laboratorio |
| C-07 | `docs/rf-64-mongodb-atlas.md` `:25`, nota nueva, `:37` | Presentaba la opción B como vigente | Texto en pasado, nota fechada el 15 dic 2026 sobre `7287043` y una frase en «Historial y memoria» | H-004 | A-04 · R3 | Diff revisado |
| C-08 | `migration/MIGRATION-TO-ATLAS.md` `:64`, `:164`, `:173`, `:349` | `memory_embedding` obligatorio, variable con nombre inexistente y `04` sin variable | Obligatoriedad acotada al perfil local, nombre corregido a `WELLMART_VECTOR_MODE` y advertencia en el paso 349. R3 había reescrito el paso histórico como si en la ola 8 se hubiera usado la variable; el coordinador lo restauró y añadió la advertencia vigente | H-005 | A-05 · R3 y coordinador | `git grep` de `04-memoria-colecciones-e-indices` confirma que ningún procedimiento ejecuta `04` contra Atlas sin la variable. `README.md:686` es del laboratorio |
| C-09 | `data-models/mongodb-model/04-memoria-colecciones-e-indices.js`, cabecera | Solo citaba `WELLMART_DB` | Cuatro líneas de comentario sobre `WELLMART_VECTOR_MODE` | H-005 | A-05 · R3 | Diff: cinco líneas de comentario y ninguna de código |
| C-10 | `docs/matriz-trazabilidad.md` | Sin 10J. RF-33 «solo recuento de 8H». RF-34 con nano en Atlas. Sin material de demo vigente | Corte en `7287043`, bloque 10J con nota de evidencia no versionada, filas RF-08, RF-09, RF-28, RF-30, RF-33, RF-34, RF-35, RF-41, RF-42, RF-45 y RF-64 actualizadas sin cambiar estados, sección de la ola 8 en pasado y «Funciones sin requisito asignado» | [H-007](DOCUMENTATION_FINDINGS.md#h-007--la-matriz-de-trazabilidad-no-recoge-10j-el-pr-1-ni-las-pruebas-nuevas), H-004 | A-07 y A-04 · R4 | Diff revisado. Los enlaces nuevos resuelven y `Presupuesto10G.java` existe |
| C-11 | `langgraph/PLAN-LANGGRAPH.md` `:5`, diagrama, tabla de fases y tabla de estado | Terminaba en 10I | 10J añadido. 10I registrado con la revisión `63f42ad` | [H-022](DOCUMENTATION_FINDINGS.md#h-022--plan-langgraph-está-incompleto-para-10i-y-10j) | A-07 · R4 | R4 corrigió con fuente (`10I.md:5`) la revisión `1e974b3` que el coordinador le había indicado por error; `1e974b3` es la base de 10J |
| C-12 | `docs/wellmart-mongodb-rag-v1.docx`: portada, historial, apartado «Stack tecnológico» (embeddings, llama.cpp), «Configuración y alcance de la ola 10» y RF-34 | v0.61 con nano para títulos y memorias en Atlas | Versión 0.62, fila nueva en el historial y cuatro párrafos corregidos. Fusión previa de runs sin cambio visual (`merge_runs.py`) | H-004 | A-04 · coordinador | `validate.py --original`: todas las validaciones superadas, con 4 párrafos más (la fila nueva). PDF generado con LibreOffice: portada «Versión: 0.62», fila 0.62 y textos corregidos. No se revisaron imágenes de página por falta de rasterizador |

## Informes generados

Archivos de la entrega. No constituyen evidencia de la documentación original.

| Fecha y revisión | Archivo | Contenido | Autorización o alcance | Verificación y resultado |
|---|---|---|---|---|
| 15 dic 2026 · base `7287043` | [DOCUMENTATION_AUDIT_REPORT.md](DOCUMENTATION_AUDIT_REPORT.md) | Informe y veredicto, con estado inicial y posterior | Entrega de la auditoría | Enlaces relativos comprobados |
| 15 dic 2026 · base `7287043` | [DOCUMENTATION_FINDINGS.md](DOCUMENTATION_FINDINGS.md) | 27 causas, 7 FIXED y 1 corregida en parte | Entrega de la auditoría | Cada ficha enlaza su acción y su cambio |
| 15 dic 2026 · base `7287043` | [DOCUMENTATION_GAP_ANALYSIS.md](DOCUMENTATION_GAP_ANALYSIS.md) | 11 brechas | Entrega de la auditoría | Cada brecha enlaza su hallazgo |
| 15 dic 2026 · base `7287043` | [DOCUMENTATION_REMEDIATION_PLAN.md](DOCUMENTATION_REMEDIATION_PLAN.md) | 24 acciones con su estado | Entrega de la auditoría | Cada hallazgo tiene acción |
| 15 dic 2026 · base `7287043` | [DOCUMENTATION_TRACEABILITY.md](DOCUMENTATION_TRACEABILITY.md) | 20 requisitos y 6 filas inversas | Entrega de la auditoría | Vínculos con hallazgos |
| 15 dic 2026 · base `7287043` | [DOCUMENTATION_CHANGELOG.md](DOCUMENTATION_CHANGELOG.md) | Este registro | Entrega de la auditoría | — |

## Cambios previos del usuario

Ninguno durante la auditoría. El árbol estaba limpio al empezar, salvo `wellmart-rag.iml`, que no tenía seguimiento. Las auditorías anteriores ([raíz](../DOCUMENTATION_AUDIT_REPORT.md) y [v1.1.0](../v1.1.0/DOCUMENTATION_AUDIT_REPORT.md)) se conservaron intactas.
