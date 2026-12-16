# Auditoría documental de Wellmart ROC · Ola 10

[Auditoría documental](DOCUMENTATION_AUDIT_REPORT.md) · [Hallazgos](DOCUMENTATION_FINDINGS.md) · [Brechas](DOCUMENTATION_GAP_ANALYSIS.md) · [Plan de remediación](DOCUMENTATION_REMEDIATION_PLAN.md) · [Trazabilidad](DOCUMENTATION_TRACEABILITY.md) · [Registro de cambios](DOCUMENTATION_CHANGELOG.md)

## 1. Resumen ejecutivo

**15 de diciembre de 2026 · `main` en `7287043`.** La auditoría evalúa si otra persona puede comprender, arrancar, demostrar y mantener Wellmart ROC tal como quedó después de la ola 10. Esa versión incluye LangGraph integrado con el PR #1, la validación 10J, `autoEmbed` en los cuatro índices y la demo persistente sobre el M20.

**Lo que está bien.** La documentación técnica de la ola 10 es extensa y el contrato v2 entre Java y Python coincide con el código. Las cifras de 10F y 10G cuadran con sus JSON de evidencia. Los 2 479 enlaces relativos resuelven.

**Lo que bloquea.** La documentación de entrada se quedó atrás respecto a los tres últimos commits:
- El README y el documento base presentan como pendiente o retirado lo que ya está integrado o en uso.
- La guía de arranque no permite reproducir la demo: faltan variables obligatorias y prerrequisitos.
- Los modelos de datos y los diagramas siguen describiendo vectores locales para títulos y memorias.
- La matriz de trazabilidad no recoge 10J.

**Resultado.** Se identificaron **27 causas**: 9 HIGH, 14 MEDIUM, 3 LOW y 1 INFO, sin CRITICAL. La puntuación es **58,6 sobre 100** (banda *Significant Remediation Required*) y el veredicto es **NOT READY**. La confianza es alta para el alcance revisado. La auditoría fue de solo lectura.

**Después de la auditoría.** El usuario autorizó las acciones A-02, A-03, A-04, A-05 (parte documental) y A-07. Tras aplicarlas y verificarlas:
- Siete hallazgos quedan FIXED: H-002, H-003, H-004, H-005, H-007, H-014 y H-022. H-017 queda corregido en parte.
- Quedan 20 abiertos, 4 de ellos HIGH (H-001, H-006, H-008 y H-009).
- La puntuación sube a **70,6** (*Acceptable with Improvements*).
- El veredicto sigue en **NOT READY** porque el estado vigente sigue contradictorio (H-001) y la evidencia de 10J sin versionar (H-008). Ambos dependen de decisiones del responsable.

## 2. Alcance

- **Audiencia:** operadores de la demo, desarrolladores, administradores de bases de datos y evaluadores del proyecto académico.
- **Áreas revisadas:**
  - Calidad editorial.
  - Arquitectura y decisiones.
  - Código, contratos y datos.
  - Diagramas.
  - Requisitos y trazabilidad.
  - Seguridad y operación.
- **Criterios de aceptación:** reproducir la demo vigente con la guía, describir correctamente arquitectura y datos, mantener la trazabilidad de RF-01 a RF-68 con evidencia verificable y declarar la vigencia de cada documento.
- **Exclusiones:**
  - Archivos sin seguimiento o ignorados: `.env`, `target/`, `.idea/`, `data/`, el `MONGODB-ATLAS.md` de la raíz y `wellmart-rag.iml`.
  - El contenido de los 60 PDF del corpus. Solo se comprobaron sus referencias.
  - Capturas y recursos de maquetas.
  - Infraestructura en vivo: Atlas, Docker y Terraform.
- **Cobertura real:**
  - Los 111 Markdown, el Word v0.61, las cinco fuentes de diagramas, `graph.mmd`, el visor HTML y las imágenes de modelos.
  - Lectura dirigida del código Java y Python, de los scripts de datos, de Terraform y de la configuración.
  - Los resultados históricos de las olas 7 y 8 se tomaron como registro de su fecha y no se reevaluaron.

## 3. Línea base del repositorio

- **Rama y commit:** `main` en `72870435ceb07904d6a5aa909ed81edf08100042`, igual que `origin/main` (`+0 -0`). No hay etiquetas.
- **Estado local:** sin cambios preparados ni sin preparar. Solo `wellmart-rag.iml` sin seguimiento.
- **Tamaño:** 1 204 archivos versionados.
- **Cambios revisados:** nueve commits desde la base importada `e66ac14` (*Base de Wellmart ROC Atlas desde bigfito/wellmart-roc@365f5de*). Cambian unos 341 archivos y 50 documentos, con 8 340 líneas documentales añadidas.
- **Configuración relevante:**
  - El perfil predeterminado es `atlas`. La demo usa `atlas,ola10` con motor `langgraph` sobre `bigcluster-langgraph`.
  - PostgreSQL 18.7 escucha en `127.0.0.1:55432` y el canal mTLS en `8765`.
  - Hay filtros globales de Git LFS, pero `.gitattributes` no declara rutas LFS, así que ningún filtro externo se activó.
- **Estado final:** al cerrar, el estado de Git era el mismo más la carpeta de esta entrega.

## 4. Metodología

**Fuentes.** Documentos, código, configuración, scripts, Terraform, pruebas (solo leídas) y evidencia JSON versionada.

**Triangulación.** Cada afirmación relevante se contrastó con al menos una fuente independiente, citando ruta y línea. Los resultados se clasificaron como implementado, parcial, obsoleto o no verificable.

**Herramientas.**
- Git en modo de solo lectura (`--no-optional-locks --no-lazy-fetch`).
- `grep`.
- Un comprobador propio de enlaces y anclas que solo lee archivos.
- Extracción del XML del Word.
- Inspección visual de `arquitectura.png`, `modelo-memoria.png`, `modelo-mongodb.png` y `modelo-postgresql.png`.
- Validación de los JSON de diagramas.
- El [evaluador local](#6-evaluación-global) para la aritmética.

No se ejecutaron pruebas, servicios ni scripts del proyecto.

**Criterios de evidencia.** Confianza alta con evidencia directa corroborada, media con observación parcial y baja con hipótesis. Se distinguió la existencia de una prueba de la evidencia de su ejecución, y lo simulado de lo real.

### Audit Execution Governance

- **Modalidad:** auditoría con subagentes, autorizada por el usuario.
- **Máximo autorizado:** cuatro.
- **Participantes distintos utilizados:** cuatro (R1 a R4), sin delegaciones adicionales. Todos trabajaron en solo lectura y en frentes sin archivos compartidos. No hubo cambios de autorización.
- **Lo que hizo personalmente el coordinador:**
  - Preauditoría e inventario.
  - Línea base.
  - Revisión del Word y comprobación de enlaces de todo el repositorio.
  - Inspección visual de los ERD documental y relacional.
  - Verificación de todos los hallazgos HIGH contra el código. Corrigió las líneas citadas en H-016 y comprobó H-001 a H-009.
  - Fusión de 54 hallazgos de los revisores en 27 causas.
  - Puntuación, veredicto y redacción de los informes.

| Momento | Decisión o cambio de autorización | Máximo vigente | Asignación, responsable y alcance | Estado o cancelación | Evidencia recibida |
|---|---|---:|---|---|---|
| Preauditoría | Lectura personal y propuesta de cuatro revisores | 0 | Coordinador: inventario y línea base | Cerrada | Inventario, conteos y `git status` |
| Autorización | El usuario autorizó 4 subagentes. Sin permiso de edición | 4 | — | Registrada | Mensaje del usuario «Autorizo 4» |
| Revisión paralela | Mismo alcance | 4 | R1: instalación, arranque, operación y seguridad operativa | Completada | 15 hallazgos y 26 criterios |
| Revisión paralela | Mismo alcance | 4 | R2: arquitectura, contrato v2, MVC y SSE, decisiones y diagramas | Completada | 12 hallazgos, 29 criterios y tablas de diagramas y decisiones |
| Revisión paralela | Mismo alcance | 4 | R3: modelos de datos, búsqueda, permisos y migración | Completada | 14 hallazgos y 26 criterios |
| Revisión paralela | Mismo alcance | 4 | R4: requisitos, matriz, evidencia y material de demo | Completada | 13 hallazgos, 25 criterios y muestra de trazabilidad |
| Integración | Sin ampliaciones | 4 | Coordinador: Word, enlaces, ERD, verificación, fusión, puntuación e informes | Cerrada | Cuatro participantes distintos en total |
| Corrección | El usuario autorizó editar A-02, A-03, A-04, A-05 (documental) y A-07. Sin agentes nuevos | 4 | Se reanudaron R1 (`.env.example`, DEMO-LOCAL), R3 (modelos, `rf-64`, migración, cabecera de `04`) y R4 (matriz, PLAN). Cada archivo con un solo editor. Coordinador: Word, revisión de diffs y ajustes | Cerrada | C-01 a C-12. Siguen siendo cuatro participantes distintos en total |

## 5. Inventario documental

| ID y documento | Ruta y versión | Propósito | Estado | Relaciones | Problemas o límites |
|---|---|---|---|---|---|
| D01 Entrada | [README](../../../README.md) (`7287043`) | Visión general, stack, arranque, resultados y estado | Parcialmente desactualizado | D02 a D08 | H-001, H-010, H-011, H-013, H-023, H-025 |
| D02 Documento base | [Word v0.61](../../wellmart-mongodb-rag-v1.docx) (`63f42ad`) | Requisitos RF-01 a RF-68, stack y modelos | Anterior a 10I, 10J y `autoEmbed` en memoria | D01, D05 | H-001, H-004, H-025 |
| D03 Operación de la demo | [DEMO-LOCAL](../../../langgraph/DEMO-LOCAL.md), [operación y decisiones](../../operacion-y-decisiones.md), [`.env.example`](../../../.env.example), [Compose](../../../docker-compose.yml) | Arranque, respaldo, cierre y diagnóstico | Vigente e incompleto | Código de `langgraph/`, `scripts/` | H-002, H-003, H-016, H-017, H-018 |
| D04 Arquitectura y contratos | [arquitectura-ola10](../../arquitectura-ola10.md), [10A-CONTRATO](../../../langgraph/10A-CONTRATO.md), [10A-DISENO](../../../langgraph/10A-DISENO.md), [contratos MVC y SSE](../../contratos-aplicacion.md) | Responsabilidades, protocolo v2 y rutas | El contrato coincide con el código y el estado declarado está obsoleto | `servicio/`, `orquestacion/` | H-009, H-013, H-020, H-021, H-024 |
| D05 Datos | [MODELO-DATOS](../../../data-models/mongodb-model/MODELO-DATOS-MONGODB.md), [MODELO-MEMORIA](../../../data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md), [MODELO-OPERADORES](../../../data-models/mongodb-model/MODELO-OPERADORES-MONGODB.md), [MODELO-POSTGRESQL](../../../data-models/postgresql-model/MODELO-DATOS-POSTGRESQL.md) | Colecciones, índices, validadores, roles y SQL | Parcialmente desactualizado | Scripts de `data-models/`, Terraform | H-004, H-005, H-011, H-014, H-015, H-026 |
| D06 Diagramas | [fuentes](../../diagramas/), [visor](../../wellmart-roc-architecture.html), `docs/img/*.png`, [graph.mmd](../../../langgraph/servicio/graph.mmd) | Arquitectura, ERD y grafo | Fuentes y derivados de `e66ac14`, salvo el visor | D04, D05 | H-006, H-019, H-026 |
| D07 Requisitos y evidencia | [Matriz](../../matriz-trazabilidad.md), [PLAN](../../../langgraph/PLAN-LANGGRAPH.md), 10B a 10J, [registro de fase](../../implementation/phase-progress.md), [evidencia](../../../langgraph/evidencia/) | Trazabilidad, aceptación y resultados | Sin 10J. La evidencia de 10F y 10G es coherente | D01, D02 | H-007, H-008, H-022 |
| D08 Migración e históricos | [`migration/`](../../../migration/), [RF-64](../../rf-64-mongodb-atlas.md), [base de conocimiento](../../../knowledge-base/README.md) | Ola 8 y laboratorio | Históricos sin aviso de vigencia | D05 | H-005, H-012, H-013 |
| D09 Material de demo | [guion-demo](../../guion-demo.md), [guion-presentacion](../../guion-presentacion.md), [tarjetas](../../tarjetas-demo.html), [guía rápida](../../Wellmart-Guia-rapida.pdf) | Presentación | Coherente con los datos. Error de seis colecciones | D03, D07 | H-007, H-012 |

**Recuento.** 111 Markdown (unas 19 600 líneas), un DOCX, cinco fuentes de diagramas, un Mermaid exportado, dos HTML de arquitectura y tarjetas, 14 imágenes en `docs/img`, 106 archivos de evidencia y 207 pruebas existentes (170 Java, 35 Python y 2 JavaScript). No hay OpenAPI ni carpeta ADR. Las decisiones viven en la guía de operación, en 10A-DISENO y en 10B-RESULTADOS ([G-11](DOCUMENTATION_GAP_ANALYSIS.md)).

## 6. Evaluación global

Se fijaron 119 criterios binarios antes de evaluarlos, con su población por dimensión. Ninguno quedó pendiente y no se excluyó ninguno. Cálculo con el evaluador local de la skill y los pesos originales.

| Dimensión | Peso | Criterios y evidencia | Aprobados / evaluados | Pendientes o excluidos | Nota y justificación |
|---|---:|---|---|---|---|
| Exactitud técnica | 20 | Estado, puertos, respaldo, límites del canal, modelos, umbrales y cifras de evidencia | 28 / 40 | 0 | **70,0**. Las cifras y la configuración son correctas. Fallan el estado vigente, `autoEmbed`, 10J y el respaldo |
| Correspondencia con código | 20 | Variables del supervisor, protocolo, mTLS, rutas MVC, `query.text` y perfiles | 13 / 16 | 0 | **81,3**. El contrato v2 es fiel. Fallan la plantilla `.env` y el control de índices |
| Consistencia transversal | 15 | Estado entre documentos, stack, vigencia, colecciones, roles y material de demo | 10 / 19 | 0 | **52,6**. Contradicciones entre la entrada y los documentos de la ola 10 |
| Cobertura documental | 15 | Prerrequisitos, sesión de Terraform, diagnóstico, umbrales, matriz y contratos | 6 / 13 | 0 | **46,2**. Faltan la preparación y el diagnóstico de la demo |
| Diagramas | 10 | Sintaxis, derivados, fidelidad e inspección visual | 5 / 10 | 0 | **50,0**. Los ERD documental y relacional están bien. La arquitectura y el ERD de memoria están superados |
| Trazabilidad y decisiones | 10 | Códigos de error, decisiones, existencia de pruebas y filas inversas | 3 / 6 | 0 | **50,0**. Faltan decisiones registradas y requisitos para funciones nuevas |
| Calidad editorial | 5 | Rutas, tablas, bloques de código, anclas y terminología | 2 / 5 | 0 | **40,0**. Las rutas están intactas. Hay incoherencias menores |
| Mantenibilidad | 5 | Comentarios, plantilla, estado de 10A, regeneración, duplicación, avisos y fuentes | 3 / 10 | 0 | **30,0**. Sin regeneración fiable y con históricos sin marcar |

**Global = Σ(peso × nota) / 100 = 58,57.** Banda: *Significant Remediation Required*, asignada antes de redondear. La banda orienta la priorización y no determina el veredicto.

### Evaluación tras las correcciones

Mismos 119 criterios y mismo denominador. Catorce criterios pasan de FAIL a PASS tras las correcciones C-01 a C-12, verificadas.

| Dimensión | Peso | Antes | Después | Criterios que cambian |
|---|---:|---|---|---|
| Exactitud técnica | 20 | 28/40 · 70,0 | 33/40 · **82,5** | MODELO-MEMORIA, nano en documentos vigentes, RF-34, RF-33 y Word (embeddings) |
| Correspondencia con código | 20 | 13/16 · 81,3 | 15/16 · **93,8** | Plantilla `.env` y tabla de DEMO-LOCAL |
| Consistencia transversal | 15 | 10/19 · 52,6 | 11/19 · **57,9** | Nombre de la variable de modo |
| Cobertura documental | 15 | 6/13 · 46,2 | 11/13 · **84,6** | Prerrequisitos, sesión de Terraform, variable de `04`, 10J en la matriz y material de RF-42 |
| Diagramas | 10 | 5/10 · 50,0 | 5/10 · 50,0 | — |
| Trazabilidad y decisiones | 10 | 3/6 · 50,0 | 3/6 · 50,0 | — (las funciones sin requisito siguen sin requisito) |
| Calidad editorial | 5 | 2/5 · 40,0 | 2/5 · 40,0 | — |
| Mantenibilidad | 5 | 3/10 · 30,0 | 4/10 · **40,0** | Perfil de `05` declarado |

**Global tras las correcciones = 70,63.** Banda: *Acceptable with Improvements*.

## 7. Hallazgos por severidad

| Severidad | Iniciales | Pendientes tras las correcciones |
|---|---:|---:|
| CRITICAL | 0 | 0 |
| HIGH | 9 | 4 |
| MEDIUM | 14 | 12 |
| LOW | 3 | 3 |
| INFO | 1 | 1 |

Las fichas están en el [registro de hallazgos](DOCUMENTATION_FINDINGS.md). Tres hallazgos tienen estado NEEDS_DECISION (H-009, H-011 y H-015). Las acciones de H-005, H-008 y H-020 requieren además una decisión parcial del responsable.

## 8. Concordancia arquitectónica

- **Componentes reales y bien documentados:**
  - Servicio LangGraph con 11 nodos y 25 transiciones.
  - Canal WSS con mTLS, límites y códigos de error.
  - Admisión y cierre transaccional en Java con `agent_execution`.
  - Selector de motor que valida el destino.
  - PostgreSQL en `data/postgres` con el servicio `fechas`.
- **Componentes parcialmente documentados:**
  - `autoEmbed` en memoria e historial: solo DEMO-LOCAL, la guía de operación y el aviso de MODELO-MEMORIA lo reflejan.
  - El M20 persistente: sin registro de decisión ([H-009](DOCUMENTATION_FINDINGS.md#h-009--faltan-registros-de-decisión-para-el-m20-persistente-y-para-autoembed-en-memoria-e-historial)).
  - La vista `ola10` del visor, sin fuente editable.
- **Componentes obsoletos presentados como vigentes:** voyage-4-nano y llama.cpp para títulos y memorias en Atlas, Compose con `mongod`, `mongot` y `embeddings`, M10 como destino y lanzador `iniciar-atlas.ps1`.
- **Componentes no verificables:** la existencia actual del M10 de RF-64 y el estado vivo del M20. No se consultó infraestructura.
- **Contradicción relevante:** el diseño aprobado prevé un clúster de 48 horas que se elimina, y la operación real mantiene un clúster persistente protegido.
- **Matiz no documentado:** Python propone las transiciones, pero Java las valida de forma determinista con una copia de la máquina de estados ([H-020](DOCUMENTATION_FINDINGS.md#h-020--la-máquina-de-transiciones-está-implementada-tres-veces-y-no-se-documenta)).

## 9. Correspondencia con el código

- **Contratos.**
  - Entre `protocol.py` y `Protocolo.java` coinciden el sobre, los `facts` por operación, la lista de `ERROR`, los límites, la ruta y el subprotocolo.
  - Las 30 rutas MVC y los eventos SSE coinciden con los controladores.
  - Faltan los valores del campo `error` ([H-021](DOCUMENTATION_FINDINGS.md#h-021--los-códigos-error-del-cuerpo-json-no-están-documentados)), y el puerto del canal está fijado en el código ([H-024](DOCUMENTATION_FINDINGS.md#h-024--detalles-del-contrato-v2-que-no-coinciden-con-el-código)).
- **Configuración.**
  - `application-ola10.yml` coincide con Compose.
  - La plantilla `.env` no cubre `demo_env.leer` ([H-002](DOCUMENTATION_FINDINGS.md#h-002--la-plantilla-env-y-demo-local-omiten-variables-que-el-supervisor-exige)).
  - Los umbrales de historial y memoria se heredan del perfil local ([H-011](DOCUMENTATION_FINDINGS.md#h-011--los-umbrales-de-historial-y-memoria-se-midieron-con-voyage-4-nano-y-rigen-igual-en-atlas)).
- **Persistencia.**
  - Validadores, TTL, filtros y roles coinciden con los scripts.
  - El modelo de memoria contradice el script `04` y el repositorio ([H-004](DOCUMENTATION_FINDINGS.md#h-004--la-documentación-no-refleja-autoembed-en-títulos-y-memorias)).
  - Volver a ejecutar `04` sin la variable revierte la migración ([H-005](DOCUMENTATION_FINDINGS.md#h-005--ejecutar-el-script-04-sin-la-variable-de-modo-revierte-la-migración-en-atlas)).
- **Errores.** Los códigos del canal y los HTTP coinciden. Los motivos de traza no están enumerados.
- **Pruebas.** Existen todas las clases y los `test_*.py` citados (19 y 12). No se ejecutaron. Los recuentos de pruebas de 10G a 10J se toman de los documentos. Solo `10f/cierre.json` corrobora parte de ellos.

## 10. Evaluación de diagramas

| Fuente y propósito | Sintaxis | Renderizado | Inspección visual | Fidelidad al sistema | Evidencia y límites |
|---|---|---|---|---|---|
| `wellmart-roc.architecture.json`: turno y perfiles | JSON válido | PNG de `e66ac14`. HTML de `63f42ad`. Ambos anteriores a `7287043` | `arquitectura.png` revisado | FAIL: nano local, M10, seis colecciones, sin LangGraph ni 55432 | [H-006](DOCUMENTATION_FINDINGS.md#h-006--los-diagramas-derivados-no-se-regeneraron-desde-la-base) |
| Vista `main#ola10` del visor (sin fuente) | No aplica | Solo HTML | No renderizada en navegador | Parcial: motor, WSS y séptima colección correctos. «Retirada del M20» obsoleta | [H-019](DOCUMENTATION_FINDINGS.md#h-019--instrucciones-contradictorias-para-regenerar-el-visor-de-arquitectura), [H-001](DOCUMENTATION_FINDINGS.md#h-001--el-estado-vigente-de-la-ola-10-y-del-m20-se-contradice-entre-documentos) |
| `modelo-documental.erd.json`: `faq` y `policy` | Válido | HTML y PNG de `e66ac14` | `modelo-mongodb.png` revisado | PASS: `autoEmbed` en Atlas y vectores marcados como solo locales | — |
| `modelo-memoria.erd.json`: memoria | Válido | HTML y PNG de `e66ac14`, anteriores a `7287043` | `modelo-memoria.png` revisado | FAIL: `memory_embedding` obligatorio y sin `agent_execution` | [H-006](DOCUMENTATION_FINDINGS.md#h-006--los-diagramas-derivados-no-se-regeneraron-desde-la-base) |
| `modelo-relacional.erd.json`: `retail` | Válido | HTML y PNG de `e66ac14` | `modelo-postgresql.png` revisado, legible | PASS en 11 tablas de negocio. Omite `control_fechas` | [H-026](DOCUMENTATION_FINDINGS.md#h-026--modelo-postgresql-sin-destino-actual-y-erd-sin-control_fechas) |
| `graph.mmd`: grafo exportado | Mermaid generado por LangGraph | Lo reproduce el visor | No aplica | PASS: 24 + 1 aristas iguales a `graph.py` | `test_graph.py:189-190`, sin ejecutar |
| Mermaid incrustados en 10A y COBERTURA | Plausibles | No renderizados | No | Coherentes con el código | Renderizado pendiente, fuera de la puntuación |

## 11. Trazabilidad de requisitos

La matriz recoge los 68 requisitos. La [muestra trazada](DOCUMENTATION_TRACEABILITY.md) incluye 20 requisitos: 4 trazados, 9 parciales y 7 contradictorios. Ninguno carece de implementación o de prueba existente. Tras las correcciones quedan 6 trazados, 11 parciales y 3 contradictorios (RF-38, RF-48 y RF-64). Las carencias son de vigencia de la matriz y de evidencia de 10J ([H-007](DOCUMENTATION_FINDINGS.md#h-007--la-matriz-de-trazabilidad-no-recoge-10j-el-pr-1-ni-las-pruebas-nuevas), [H-008](DOCUMENTATION_FINDINGS.md#h-008--las-cifras-de-aceptación-de-10j-no-tienen-evidencia-agregada-versionada)). Hay seis [filas inversas](DOCUMENTATION_TRACEABILITY.md#filas-inversas) sin requisito.

Decisiones pendientes:
- El privilegio del alta en el M20, en RF-38.
- La recalibración de umbrales, en RF-04 y RF-30.

## 12. Evaluación de ADR

No hay carpeta ADR. Se evaluaron las decisiones registradas en otros documentos.

| Decisión y estado | Contexto y problema | Alternativas | Motivo acreditado | Consecuencias y riesgos | Evidencia o vacío |
|---|---|---|---|---|---|
| LangGraph como motor opcional · adoptada | Sí ([PLAN](../../../langgraph/PLAN-LANGGRAPH.md) §1) | Parcial: el motor Java queda como reversión | Sí: decisión visible en la demo | Sí (10A-DISENO) | Completa en lo esencial |
| D1 y D4, canal WSS con mTLS · aceptada | Sí | Callback HTTP descartado | Sí | Coste de TLS medido en 10B | Sin tabla de estado propia |
| Pedidos en PostgreSQL · vigente | Sí | MongoDB como capa operativa | Sí | Sí | README § Por qué los pedidos siguen en PostgreSQL |
| D2-C y D3-C · aceptadas | Sí | D2-B y D3-B | Sí, con métricas | Sí | [10B-RESULTADOS](../../../langgraph/10B-RESULTADOS.md). 10A sigue como «Borrador» ([H-013](DOCUMENTATION_FINDINGS.md#h-013--documentos-históricos-o-superados-sin-aviso-de-vigencia)) |
| D5, reversión del motor · vigente | Sí | No aplica | Sí | Sí: una JVM y sin reintentos | `operacion-y-decisiones.md` |
| `autoEmbed` en memoria e historial · implementada | Parcial | No documentadas | No | Parcial: umbrales y script `04` | **Vacío** ([H-009](DOCUMENTATION_FINDINGS.md#h-009--faltan-registros-de-decisión-para-el-m20-persistente-y-para-autoembed-en-memoria-e-historial)) |
| M20 persistente · en uso | Parcial | No | No | No: coste y protección sin registro | **Vacío**. Contradice el clúster de 48 horas de 10A-DISENO §5 |

## 13. Seguridad y operación

| Control o procedimiento | Documentado | Implementado | Comprobado | Riesgo residual |
|---|---|---|---|---|
| `.env` fuera de Git | Sí | `.gitignore:2-3` | Inspección | En el modo `--env`, `.env` guarda en claro la clave de Anthropic y la contraseña de `wellmart_app` |
| Contraseña de lectura de PostgreSQL generada en memoria | Sí | `pg/check.py`, `pg/clone.py` | `test_postgres_propio.py` existe | Deja obsoleta la del `.env` ([H-010](DOCUMENTATION_FINDINGS.md#h-010--el-readme-presenta-el-lanzador-de-rf-64-para-el-m10-como-entorno-operativo)) |
| Puertos solo en 127.0.0.1 | Sí | Compose, `channel.py`, aplicación | Inspección | Bajo |
| Rol PostgreSQL de solo lectura | Sí | `03-rol-solo-lectura.sql` | `SeguridadRf09IT` existe (laboratorio) | Sin prueba específica sobre el clon |
| La aplicación no escribe en el conocimiento de MongoDB | Sí | `usuarios.tf:22-25`, `07-usuarios-y-roles.js` | Histórico de 8D | Bajo |
| Alta de operadores con privilegio mínimo | Sí, con `wellmart_alta` | En el M20 se usa `ola10_setup` (`readWrite` y `dbAdmin`) | No | Medio ([H-015](DOCUMENTATION_FINDINGS.md#h-015--en-el-m20-el-alta-de-operadores-no-usa-wellmart_alta)) |
| Validador cerrado de `customer_memory` | Contradictorio | `04` con variable de modo | No en Atlas | Medio ([H-005](DOCUMENTATION_FINDINGS.md#h-005--ejecutar-el-script-04-sin-la-variable-de-modo-revierte-la-migración-en-atlas)) |
| Cookie HttpOnly, SameSite y sesión de 8 h | Sí | `application.yml` | `SesionSeguridadTests` existe | `Secure` desactivado por omisión en HTTP local |
| Límite de intentos | Sí | `ControlIntentosAccesoService` | `SeguridadBaseTests` existe | Se guarda en memoria y se reinicia con la JVM |
| Identidad mTLS de 7 días | Sí | `servicio/pipe.py:26-27` | Sin prueba del plazo | Síntoma al vencer sin documentar ([H-018](DOCUMENTATION_FINDINGS.md#h-018--sin-catálogo-de-diagnóstico-del-supervisor-de-la-demo)) |
| Acceso a Atlas por IP /32 | Solo en sección histórica | `main.tf:94-96` | `aislamiento.tftest.hcl` existe | Sin documentar para la demo ([H-003](DOCUMENTATION_FINDINGS.md#h-003--faltan-los-prerrequisitos-para-reproducir-el-arranque-de-la-demo)) |
| Respaldo y restauración del clon | Sí, con imprecisiones | `respaldo.py`, `propio.py` | Inspección | [H-016](DOCUMENTATION_FINDINGS.md#h-016--respaldo-y-restauración-del-clon-descritos-de-forma-inexacta) |

No se encontraron secretos versionados en los archivos revisados. `PruebaAutoEmbed.java` contiene un identificador de proyecto de Atlas, que es un dato de infraestructura y no una credencial ([H-027](DOCUMENTATION_FINDINGS.md#h-027--mejoras-de-precisión-sin-defecto-confirmado)).

## 14. Brechas documentales

El [análisis de brechas](DOCUMENTATION_GAP_ANALYSIS.md) recoge 11 brechas:
- **Obligatorias (6):**
  - G-01: preparación y variables de la demo.
  - G-02: decisiones del M20 y de `autoEmbed`.
  - G-03: evidencia de 10J.
  - G-04: 10J en la matriz y en PLAN.
  - G-05: avisos de vigencia.
  - G-07: vectores por perfil y variable del script `04`.
- **Recomendadas (3):** G-06 diagramas, G-08 umbrales y G-09 diagnóstico.
- **Opcional (1):** G-10, prueba de paridad.
- **No requerida (1):** G-11, OpenAPI y ADR separados.

## 15. Correcciones aplicadas

Durante la auditoría, ninguna: el usuario autorizó la auditoría y cuatro subagentes, no la edición. Al entregarla, autorizó las acciones A-02, A-03, A-04, A-05 (parte documental) y A-07.

Se aplicaron doce cambios (C-01 a C-12) en once archivos, detallados en la [bitácora](DOCUMENTATION_CHANGELOG.md):
- **R1:** `.env.example` y DEMO-LOCAL.
- **R3:** MODELO-MEMORIA, MODELO-DATOS, `rf-64`, MIGRATION-TO-ATLAS y la cabecera de `04`.
- **R4:** matriz y PLAN-LANGGRAPH.
- **Coordinador:** el Word, que pasa a la versión 0.62.

El coordinador revisó cada diff e hizo dos ajustes:
- Restauró el paso histórico 349 de MIGRATION-TO-ATLAS.
- Acotó lo que MODELO-MEMORIA dice sobre `05`, porque su plan de RF-33 se usó en el M20.

Siguen sin aplicar 18 acciones del [plan](DOCUMENTATION_REMEDIATION_PLAN.md), seis de ellas con decisión total o parcial del responsable.

## 16. Resultados de validación

| ID | Comando o procedimiento saneado | Entorno y revisión | Método | Resultado y evidencia | Límites |
|---|---|---|---|---|---|
| V1 | `git status --porcelain=v2` y `git log` en solo lectura | Local, `7287043` | Ejecución | Árbol limpio salvo `wellmart-rag.iml`, en línea con `origin/main` | — |
| V2 | Comprobador propio de enlaces relativos y anclas de los Markdown versionados | Local, `7287043` | Ejecución, solo lectura | 111 Markdown y 2 479 enlaces. 0 rutas rotas. 8 anclas `#L…` en `10H-AUDITORIA.md` | Anclas calculadas con una aproximación al algoritmo de GitHub |
| V3 | Extracción del texto del Word desde su XML | Local, Word v0.61 | Ejecución, solo lectura | Afirmaciones obsoletas sobre nano y el M20. Historial con 0.60 y 0.61 «Pendiente» | Sin revisar el maquetado |
| V4 | Contraste de las tablas del ERD relacional con los `CREATE TABLE` | Local | Ejecución, solo lectura | 11 de 12 tablas. Falta `control_fechas` | — |
| V5 | Validación de los cuatro JSON de diagramas | Local (R2) | Ejecución, solo lectura | Los cuatro son JSON válidos | Sin el esquema de Archify |
| V6 | Inspección visual de cuatro PNG | Local | Inspección | Arquitectura y memoria superados. Documental y relacional correctos | Vista `ola10` no renderizada |
| V7 | Cotejo de cifras con los JSON de evidencia de 10F y 10G | Local (R4) | Inspección | Todas coinciden | 10J sin JSON |
| V8 | Contraste de los HIGH con código y configuración | Local (coordinador) | Inspección | H-001 a H-009 confirmados | Sin ejecución de pruebas ni servicios |
| V9 | `node puntuar.mjs` sobre 119 criterios | Local | Ejecución | Global 58,57. Sin dimensiones pendientes | Solo comprueba la aritmética |
| V10 | `git status` al cierre de la auditoría | Local | Ejecución | Solo la carpeta `docs/auditoria-documental/ola10/` es nueva | — |
| V11 | Revisión de los diffs de C-01 a C-12 y contraste de cada afirmación nueva con su fuente | Árbol de trabajo sobre `7287043` | Inspección | Conformes. Dos ajustes del coordinador (C-05 y C-08). La revisión de 10I se corrigió a `63f42ad` con su fuente | Sin recorrido en un equipo limpio |
| V12 | Comprobador de enlaces de todo el repositorio tras las correcciones | Árbol de trabajo | Ejecución | 2 540 enlaces relativos y 0 rutas rotas. Solo persisten las 8 anclas `#L…` previas (H-025) | Igual que V2 |
| V13 | `validate.py --original` sobre el Word 0.62 y conversión a PDF con LibreOffice | Local | Ejecución | Todas las validaciones superadas, +4 párrafos. En el PDF: portada 0.62, fila de historial y textos nuevos | Sin rasterizador para revisar imágenes de página |
| V14 | `git grep` de nano en los documentos corregidos y de los procedimientos que ejecutan `04` | Árbol de trabajo | Ejecución | Nano solo asociado al perfil local, a la ola 8 o a la medición de umbrales. Ningún procedimiento ejecuta `04` en Atlas sin la variable | — |
| V15 | `node puntuar.mjs` con los criterios después de corregir | Local | Ejecución | Global 70,63 | Solo comprueba la aritmética |

## 17. Limitaciones conocidas

- No se ejecutaron pruebas Java, Python ni Node, ni la aplicación, ni Docker, ni Terraform, ni consultas a Atlas. Los recuentos de pruebas y los resultados de 10I y 10J son afirmaciones documentales.
- No se verificaron en vivo el estado del M20, la existencia del M10 ni los índices reales.
- Los fallos de arranque descritos en H-002, H-003 y H-010 se dedujeron del código. H-002 se confirmó por inspección directa, y H-010 tiene confianza media.
- La vista `ola10` del visor y los Mermaid incrustados no se renderizaron.
- `phase-progress.md` se revisó por sus secciones recientes y sus informes de cierre, no completo.
- No se revisó el contenido de los 60 PDF ni el maquetado del Word.

Estas limitaciones no cambian el veredicto. Los bloqueos son estáticos y están demostrados.

## 18. Riesgos restantes

- **Bloqueos iniciales:**
  - H-001: estado contradictorio.
  - H-002 y H-003: arranque no reproducible.
  - H-004 y H-005: modelo de datos incorrecto y riesgo de revertir la migración.
  - H-007 y H-008: trazabilidad y evidencia de 10J.
- **Bloqueos vigentes tras las correcciones:**
  - H-001: estado contradictorio en README, Word y guías.
  - H-008: evidencia de 10J sin versionar.
  - H-009: decisiones sin registro.
  - H-006: diagramas superados.
  - Riesgo residual de H-005: el script `04` sigue sin abortar en Atlas si falta la variable; está documentado y la decisión de código está pendiente.
- **Riesgos aceptados:** ninguno. No hay aceptación explícita registrada.
- **Decisiones pendientes:** A-05 (parte de código), A-08, A-09, A-11, A-15 y A-18 (parte de pruebas).

## 19. Acciones recomendadas

Orden sugerido según el [plan](DOCUMENTATION_REMEDIATION_PLAN.md). A-02, A-03, A-04, A-05 (documental) y A-07 ya están aplicadas.
1. Decidir y registrar A-09, que desbloquea A-01, A-06 y A-10.
2. Aplicar A-01 para el estado vigente y decidir A-08 para la evidencia de 10J.
3. Aplicar las acciones P2: diagramas, avisos de vigencia, umbrales, respaldo y diagnóstico.
4. Aplicar las acciones P3.

## 20. Veredicto de preparación documental

**NOT READY.** Se mantiene tras las correcciones autorizadas.

Criterios determinantes en la línea base:
- Un procedimiento indispensable es incorrecto e incompleto: el arranque de la demo vigente ([H-002](DOCUMENTATION_FINDINGS.md#h-002--la-plantilla-env-y-demo-local-omiten-variables-que-el-supervisor-exige), [H-003](DOCUMENTATION_FINDINGS.md#h-003--faltan-los-prerrequisitos-para-reproducir-el-arranque-de-la-demo)).
- Varios HIGH comprometen requisitos esenciales:
  - RF-48: matriz y estado ([H-001](DOCUMENTATION_FINDINGS.md#h-001--el-estado-vigente-de-la-ola-10-y-del-m20-se-contradice-entre-documentos), [H-007](DOCUMENTATION_FINDINGS.md#h-007--la-matriz-de-trazabilidad-no-recoge-10j-el-pr-1-ni-las-pruebas-nuevas)).
  - RF-41: evidencia de aceptación ([H-008](DOCUMENTATION_FINDINGS.md#h-008--las-cifras-de-aceptación-de-10j-no-tienen-evidencia-agregada-versionada)).
  - RF-34 y RF-64: modelo de datos ([H-004](DOCUMENTATION_FINDINGS.md#h-004--la-documentación-no-refleja-autoembed-en-títulos-y-memorias), [H-005](DOCUMENTATION_FINDINGS.md#h-005--ejecutar-el-script-04-sin-la-variable-de-modo-revierte-la-migración-en-atlas)).

La evidencia de esos bloqueos es directa: rutas y líneas contrastadas con el código de `7287043`.

**Tras las correcciones**, el arranque, el modelo de datos y la matriz quedan corregidos y verificados. El veredicto se mantiene por dos motivos:
- H-001 sigue comprometiendo RF-48: el README y el Word declaran pendiente o retirado lo que está integrado o en uso.
- H-008 sigue comprometiendo RF-41: la aceptación vigente no tiene evidencia versionada.

Los dos dependen de decisiones del responsable (A-09 y A-08). Una vez registradas, aplicar A-01, A-06 y A-08 debería permitir una nueva evaluación con condiciones acotadas.

**Estado de completitud.** La auditoría está **completa** para el alcance acordado:
- Se revisaron todas las áreas, con los 119 criterios evaluados y ninguno pendiente.
- Se verificaron personalmente todos los HIGH.
- Las limitaciones de ejecución están declaradas y no afectan a los bloqueos.

El veredicto corresponde a documentación inadecuada para la entrega, no a una auditoría incompleta. La base técnica es sólida, en particular el contrato v2 y la evidencia de 10F y 10G.
