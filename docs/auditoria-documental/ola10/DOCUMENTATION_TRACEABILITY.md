# Matriz de trazabilidad · Ola 10

[Auditoría documental](DOCUMENTATION_AUDIT_REPORT.md) · [Hallazgos](DOCUMENTATION_FINDINGS.md) · [Brechas](DOCUMENTATION_GAP_ANALYSIS.md) · [Plan de remediación](DOCUMENTATION_REMEDIATION_PLAN.md) · [Trazabilidad](DOCUMENTATION_TRACEABILITY.md) · [Registro de cambios](DOCUMENTATION_CHANGELOG.md)

**Versión y alcance.** Base `main` en `7287043`. La [matriz del proyecto](../../matriz-trazabilidad.md) recoge 68 requisitos: 64 cerrados, 2 unidos y 2 opcionales aprobados. Esta auditoría comprobó que estén todos y trazó con detalle los requisitos que tocan la ola 10 (diff `e66ac14..7287043`) y los críticos para la entrega. El resto conserva el contraste de la [auditoría v1.1.0](../v1.1.0/DOCUMENTATION_TRACEABILITY.md) y no se reevaluó aquí.

**Cómo leer la tabla.**
- «Prueba existente» indica que el archivo de prueba está en el árbol. No significa que se haya ejecutado en esta auditoría.
- «Evidencia de ejecución» remite a un JSON o informe versionado con revisión. «Solo en documento» significa que el resultado consta únicamente en prosa.
- «Real» y «simulado» describen el proveedor y los datos de la ejecución.

## Requisitos de la muestra

| Requisito e ID | Diseño o ADR | Implementación y estado | Prueba y resultado | Documento y sección | Vínculos pendientes | Clasificación y hallazgo |
|---|---|---|---|---|---|---|
| RF-02 Orquestación del turno | D2-C ([10B-RESULTADOS](../../../langgraph/10B-RESULTADOS.md)) | `langgraph/servicio/graph.py`, `service/orquestacion/MotorTurno.java` · implementado | `test_graph.py`, `InteropGrafoTests` (existentes). Ejecución: [10f/cotejo.json](../../../langgraph/evidencia/10f/cotejo.json), real con proveedor programado | [10CDE](../../../langgraph/10CDE.md), [10F](../../../langgraph/10F.md) | Paridad de transiciones Java y Python sin prueba | Trazado · [H-020](DOCUMENTATION_FINDINGS.md#h-020--la-máquina-de-transiciones-está-implementada-tres-veces-y-no-se-documenta) |
| RF-03 Memoria de conversación y reserva del turno | D3-C | `service/ejecucion/AdmisionDurable.java`, `repository/ejecucion/` · implementado | `AdmisionDurableTests`, `EntradasDurablesTests`. Ejecución: cotejo de 10F | [COBERTURA](../../../langgraph/aceptacion/COBERTURA.md) | — | Trazado |
| RF-04 Memoria del cliente | Sin registro de decisión para `autoEmbed` | `MongoMemoriaClienteRepository.buscarPorTextoAtlas` · implementado en `7287043` | `AutoEmbedAtlasTests`, `PruebaAutoEmbed`. Ejecución: E2E descrita en `phase-progress.md` (A4), sin JSON versionado | [MODELO-MEMORIA](../../../data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md) | Modelo contradictorio y umbral sin recalibrar | Contradictorio · [H-004](DOCUMENTATION_FINDINGS.md#h-004--la-documentación-no-refleja-autoembed-en-títulos-y-memorias), [H-011](DOCUMENTATION_FINDINGS.md#h-011--los-umbrales-de-historial-y-memoria-se-midieron-con-voyage-4-nano-y-rigen-igual-en-atlas), [H-009](DOCUMENTATION_FINDINGS.md#h-009--faltan-registros-de-decisión-para-el-m20-persistente-y-para-autoembed-en-memoria-e-historial) |
| RF-08 Respuesta con fuente vigente | — | `service/copiloto/VerificadorRespuesta.java` (corrección de Q27, I21) · implementado | `VerificadorRespuestaTests`. Ejecución: [10g/medicion-2.json](../../../langgraph/evidencia/10g/medicion-2.json), real | [10G-VENTANA](../../../langgraph/10G-VENTANA.md) | La fila de la matriz no recoge la ola 10 | Parcial · [H-007](DOCUMENTATION_FINDINGS.md#h-007--la-matriz-de-trazabilidad-no-recoge-10j-el-pr-1-ni-las-pruebas-nuevas) |
| RF-09 Herramientas de solo lectura y titularidad | D4 | Roles de PostgreSQL y control de titularidad del pedido · implementado | `PedidoV2Tests`, `SeguridadRf09IT`. Ejecución: Q30 reforzado de 10J, solo en documento | [10J](../../../langgraph/10J.md) | Sin JSON de 10J | Parcial · [H-008](DOCUMENTATION_FINDINGS.md#h-008--las-cifras-de-aceptación-de-10j-no-tienen-evidencia-agregada-versionada) |
| RF-22 Zona horaria y fechas | — | `06-actualizar-fechas.sql`, servicio `fechas` · implementado | Healthcheck de Compose. Ejecución: A2 en `phase-progress.md` | [MODELO-DATOS-POSTGRESQL](../../../data-models/postgresql-model/MODELO-DATOS-POSTGRESQL.md) | El ERD omite `control_fechas` | Trazado · [H-026](DOCUMENTATION_FINDINGS.md#h-026--modelo-postgresql-sin-destino-actual-y-erd-sin-control_fechas) |
| RF-27 Instalación y arranque | — | `langgraph/demo_local.py`, `demo_env.py`, `docker-compose.yml` · implementado | `test_demo_env.py`, `test_demo_local.py`, `test_postgres_propio.py` (existentes) | [DEMO-LOCAL](../../../langgraph/DEMO-LOCAL.md) | Variables y prerrequisitos ausentes | Contradictorio · [H-002](DOCUMENTATION_FINDINGS.md#h-002--la-plantilla-env-y-demo-local-omiten-variables-que-el-supervisor-exige), [H-003](DOCUMENTATION_FINDINGS.md#h-003--faltan-los-prerrequisitos-para-reproducir-el-arranque-de-la-demo) |
| RF-28 Separación de datos personales | — | `FiltroPrivacidadMemoria`, herramientas sin contacto · implementado | `PrivacidadHerramientasTests`. Ejecución: Q30 de 10J, solo en documento | Matriz | La fila no recoge el Q30 reforzado | Parcial · [H-007](DOCUMENTATION_FINDINGS.md#h-007--la-matriz-de-trazabilidad-no-recoge-10j-el-pr-1-ni-las-pruebas-nuevas), [H-008](DOCUMENTATION_FINDINGS.md#h-008--las-cifras-de-aceptación-de-10j-no-tienen-evidencia-agregada-versionada) |
| RF-30 Historial por título | — | `MongoHistorialRepository.buscarSemanticaAtlas` · implementado en `7287043` | `MongoHistorialRepositoryTests`, `test_historial_atlas.py`. Ejecución: A5 en `phase-progress.md`, sin JSON | `README.md` § Historial | Umbral 0.69 medido con nano y la matriz sin `autoEmbed` | Parcial · [H-004](DOCUMENTATION_FINDINGS.md#h-004--la-documentación-no-refleja-autoembed-en-títulos-y-memorias), [H-011](DOCUMENTATION_FINDINGS.md#h-011--los-umbrales-de-historial-y-memoria-se-midieron-con-voyage-4-nano-y-rigen-igual-en-atlas) |
| RF-33 Eliminación selectiva | — | `05-consultas-memoria.js`, bloque `rf33` (`langgraph/terraform/prepare.py`) · implementado | `test_rf33.py`. Ejecución: 10G-VENTANA y 10J, solo en documento | [10J](../../../langgraph/10J.md) | La matriz dice «solo recuento de 8H» y el README remite a scripts de laboratorio | Contradictorio · [H-007](DOCUMENTATION_FINDINGS.md#h-007--la-matriz-de-trazabilidad-no-recoge-10j-el-pr-1-ni-las-pruebas-nuevas), [H-013](DOCUMENTATION_FINDINGS.md#h-013--documentos-históricos-o-superados-sin-aviso-de-vigencia) |
| RF-34 Componente de embeddings | Opción B, ola 8 | Atlas: `autoEmbed`. Servicio local con `@Profile("!atlas")` · el texto vigente es obsoleto | `AutoEmbedAtlasTests` (existente) | Matriz `:211`, Word v0.61 | Texto obsoleto | Contradictorio · [H-004](DOCUMENTATION_FINDINGS.md#h-004--la-documentación-no-refleja-autoembed-en-títulos-y-memorias) |
| RF-35 Límite de herramientas | D2 | `ProductoHerramientas`, nodo `EXECUTE_PRODUCT` · implementado | `ProductoHerramientasTests` (existente) | Matriz | La fila no incluye `EXECUTE_PRODUCT` | Parcial · [H-007](DOCUMENTATION_FINDINGS.md#h-007--la-matriz-de-trazabilidad-no-recoge-10j-el-pr-1-ni-las-pruebas-nuevas) |
| RF-38 Alta de operadores | — | Perfil `seed` con `wellmart_alta`. En el M20, `ola10_setup` · contradictorio | `ValidacionAtlas` (existente) | [MODELO-OPERADORES](../../../data-models/mongodb-model/MODELO-OPERADORES-MONGODB.md) | Decisión de privilegio | Contradictorio · [H-015](DOCUMENTATION_FINDINGS.md#h-015--en-el-m20-el-alta-de-operadores-no-usa-wellmart_alta) |
| RF-41 Evaluación | RF-41 v0.61, alternativa B | `EvaluacionAplicacion`, `langgraph/evaluacion/` · implementado | `TurnosEvaluacionTests`, `test_banco.py`. Ejecución: [medicion-1.json](../../../langgraph/evidencia/10g/medicion-1.json), [medicion-2.json](../../../langgraph/evidencia/10g/medicion-2.json) y `revision-independiente.json`, reales. 10J solo en documento | [10H-CIERRE](../../../langgraph/10H-CIERRE.md), [10J](../../../langgraph/10J.md) | Sin JSON de 10J | Parcial · [H-008](DOCUMENTATION_FINDINGS.md#h-008--las-cifras-de-aceptación-de-10j-no-tienen-evidencia-agregada-versionada) |
| RF-42 Guion de demostración | — | `docs/guion-presentacion.md`, `docs/tarjetas-demo.html`, `docs/Wellmart-Guia-rapida.pdf` · implementado | Sin prueba. P1–P4 en `phase-progress.md` | [guion-demo](../../guion-demo.md) | La matriz no cita el material vigente y el guion dice seis colecciones | Parcial · [H-007](DOCUMENTATION_FINDINGS.md#h-007--la-matriz-de-trazabilidad-no-recoge-10j-el-pr-1-ni-las-pruebas-nuevas), [H-012](DOCUMENTATION_FINDINGS.md#h-012--seis-y-siete-colecciones-mezclados-y-el-control-de-índices-omite-agent_execution) |
| RF-46 Canal privado | D1 y D4 | `langgraph/servicio/channel.py`, `service/orquestacion/canal/` · implementado | `CanalGrafoTests`, `InteropGrafoTests`, `test_channel.py`. Ejecución: 10F | [10A-CONTRATO](../../../langgraph/10A-CONTRATO.md) | Contrato marcado como «Borrador» y detalles menores | Trazado · [H-013](DOCUMENTATION_FINDINGS.md#h-013--documentos-históricos-o-superados-sin-aviso-de-vigencia), [H-024](DOCUMENTATION_FINDINGS.md#h-024--detalles-del-contrato-v2-que-no-coinciden-con-el-código) |
| RF-48 Matriz y estado | — | `docs/matriz-trazabilidad.md`, `README.md` § Estado | No aplica | Matriz | Sin 10J ni PR #1 | Contradictorio · [H-001](DOCUMENTATION_FINDINGS.md#h-001--el-estado-vigente-de-la-ola-10-y-del-m20-se-contradice-entre-documentos), [H-007](DOCUMENTATION_FINDINGS.md#h-007--la-matriz-de-trazabilidad-no-recoge-10j-el-pr-1-ni-las-pruebas-nuevas), [H-022](DOCUMENTATION_FINDINGS.md#h-022--plan-langgraph-está-incompleto-para-10i-y-10j) |
| RF-49 Fallos de servicios | — | `langgraph/integracion/cortes.py` · implementado | Ejecución: `10f/cortes.txt` | [10F](../../../langgraph/10F.md) | Sin catálogo de estados del supervisor | Parcial · [H-018](DOCUMENTATION_FINDINGS.md#h-018--sin-catálogo-de-diagnóstico-del-supervisor-de-la-demo) |
| RF-63 Actividad del agente | D3-C | `service/actividad/`, `ServicioEjecucionAgente` · implementado | `ActividadAgenteTests`, `EntradasDurablesTests`. Ejecución: 10F | [rf-63](../../rf-63-actividad-agente.md) | Valores de `error` sin documentar | Parcial · [H-021](DOCUMENTATION_FINDINGS.md#h-021--los-códigos-error-del-cuerpo-json-no-están-documentados) |
| RF-64 MongoDB Atlas | Opción B (ola 8), sin registro del M20 persistente | `agent_execution` (`11-ejecuciones-atlas.json`), `autoEmbed` en cuatro índices · implementado | `PerfilesMongoTests`, `AutoEmbedAtlasTests`. Ejecución: `10f/cierre.json` | [rf-64](../../rf-64-mongodb-atlas.md) | Ficha obsoleta y diagramas sin regenerar | Contradictorio · [H-004](DOCUMENTATION_FINDINGS.md#h-004--la-documentación-no-refleja-autoembed-en-títulos-y-memorias), [H-006](DOCUMENTATION_FINDINGS.md#h-006--los-diagramas-derivados-no-se-regeneraron-desde-la-base), [H-009](DOCUMENTATION_FINDINGS.md#h-009--faltan-registros-de-decisión-para-el-m20-persistente-y-para-autoembed-en-memoria-e-historial) |

## Filas inversas

Funciones de la ola 10 sin un requisito identificable en la matriz ([H-007](DOCUMENTATION_FINDINGS.md#h-007--la-matriz-de-trazabilidad-no-recoge-10j-el-pr-1-ni-las-pruebas-nuevas)):

| Función | Implementación | Situación en la matriz | Clasificación |
|---|---|---|---|
| Selector de motor y reversión a Java | `application-ola10.yml`, `ConfiguracionOrquestacion.java` | Solo un párrafo en `matriz-trazabilidad.md:60`, sin RF | Ausente |
| Aprovisionamiento del M20 con Terraform | `langgraph/terraform/*`, `operator10b.py` | Sin RF | Ausente |
| Clon, relevo y respaldo de PostgreSQL | `langgraph/pg/propio.py`, `respaldo.py`, `relevo.py` | Sin RF | Ausente |
| Supervisor de la demo y arranque desde `.env` | `langgraph/demo_local.py`, `demo_env.py` | Sin RF. Encajaría en RF-27 o RF-42 | Ambiguo |
| Control de gasto | `Presupuesto10G`, `langgraph/evaluacion/presupuesto.py` | Asociado a RF-41 como «control de gasto» | Ambiguo |
| Visor de arquitectura | `docs/wellmart-roc-architecture.html` | Sin RF | Ausente |

## Resumen de cobertura

- **Cobertura de la matriz:** los 68 requisitos están presentes, comprobado.
- **Muestra trazada:** 20 requisitos.
  - Trazados: 4.
  - Parciales: 9.
  - Contradictorios: 7.
  - Sin implementación o sin prueba existente: ninguno.
- **Evidencia de ejecución versionada:** disponible para 10F y 10G. Ausente para 10J y para las E2E con `autoEmbed`.

## Estado tras las correcciones

Las correcciones autorizadas ([bitácora](DOCUMENTATION_CHANGELOG.md)) cambian la clasificación de estos requisitos de la muestra. Las demás filas no varían.

| Requisito | Antes | Después | Motivo |
|---|---|---|---|
| RF-04 | Contradictorio | Parcial | El modelo describe `autoEmbed` por perfil (C-05). Siguen pendientes el umbral (H-011) y la decisión (H-009) |
| RF-27 | Contradictorio | Trazado | Variables y prerrequisitos documentados (C-01 a C-03) |
| RF-30 | Parcial | Parcial | Matriz y modelo actualizados (C-05, C-10). Sigue pendiente el umbral 0.69 (H-011) |
| RF-33 | Contradictorio | Parcial | La matriz recoge 10G y 10J (C-10). La evidencia de 10J sigue sin versionar (H-008) y el README remite a scripts de laboratorio (H-013) |
| RF-34 | Contradictorio | Trazado | Matriz y Word coinciden con el código (C-10, C-12) |
| RF-42 | Parcial | Parcial | La matriz cita el material vigente (C-10). El guion mantiene el error de seis colecciones (H-012) |
| RF-48 | Contradictorio | Contradictorio | La matriz ya recoge 10J (C-10), pero el README mantiene el estado contradictorio (H-001) |

Tras las correcciones, la muestra queda en 6 trazados, 11 parciales y 3 contradictorios: RF-38 (H-015), RF-48 (H-001) y RF-64 (H-006 y H-009).
