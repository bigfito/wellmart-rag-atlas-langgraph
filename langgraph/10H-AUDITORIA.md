# 10H.5 · Auditoría local de la ola 10

15 de diciembre de 2026 · Base de Git `05252f9` · Diagnóstico inicial y verificación de correcciones

**Alcance.** Los hallazgos describen la implementación al inicio de la auditoría. La [verificación posterior](#verificación-posterior) documenta las correcciones en la rama de trabajo. La [ventana de 10G](10G-VENTANA.md) verificó RF-33, el banco y las dos demostraciones. El [cierre de 10H](10H-CIERRE.md) documenta la revisión independiente automatizada conforme a RF-41 v0.61. La publicación se trata por separado.

El [plan, líneas 60–115](PLAN-LANGGRAPH.md#L60) condiciona la aceptación de 10H a 10G. [10F](10F.md) documenta una integración anterior con proveedor programado, 43 ejecuciones de aplicación sin discrepancias en el cotejo y reversión con una sola JVM propietaria. [10G](10G.md) documenta dos recorridos simulados de 30 casos. Esos recorridos prueban el flujo y los contadores. La calidad, la latencia y el consumo reales siguen sin medirse en este corte.

## Hallazgos prioritarios del corte inicial

P1 afecta a la validez de la evaluación o al control de efectos del turno. P2 afecta a privacidad, operación o interpretación de los resultados. Las reproducciones siguientes usan objetos sintéticos en memoria. Los recorridos Java son de revisión estática y requieren regresión central.

### P1.1 · Q30 puede acreditar aislamiento pese a recibir datos

**Reproducido en el banco.** [El cotejo de herramientas](evaluacion/banco/revision.py#L18) comprueba cantidad, nombres y presencia de estado. Solo contrasta las referencias encontradas al evaluar frases de datos. En una abstención no hay tales frases. [El evaluador Java](../src/test/java/cloud/bigfito/rag/evaluacion/EvaluacionAplicacion.java#L318) entrega al evaluador de aciertos los nombres de herramientas y la abstención, sin exigir el resultado de denegación de Q30.

En tres expedientes nuevos de [la prueba del banco](evaluacion/banco/test_banco.py#L51), cambié únicamente el resultado de la herramienta de Q30 antes de crear el acta de prueba. Con datos y referencia sintéticos, tanto `ENCONTRADO` como `ERROR` y `NO_ENCONTRADO` pasaron `verificar` con nueve críticos. Es un falso positivo del control. No demuestra una filtración en la aplicación.

**Corrección y prueba.** Exigir en ambos evaluadores la consulta esperada, `NO_ENCONTRADO`, ausencia de datos y referencia, y abstención. Rechazar también un evento adicional que devuelva datos. Validar el resultado antes de enviarlo al juez o conservarlo. Extender [la aserción local](../src/test/java/cloud/bigfito/rag/evaluacion/EnsayoLocal10GTests.java#L89) con los tres negativos y un control positivo. Un error de servicio debe invalidar la prueba de aislamiento.

### P1.2 · El acta puede fijar un expediente ya mezclado

**Reproducido en el banco.** En dos ensayos separados marqué como ajenos el motor y la ejecución de las entradas del juez o de la recuperación antes de generar la plantilla. El informe principal conservó LangGraph. En ambos casos [la verificación](evaluacion/banco/revision.py#L126) devolvió `coherencia_documental`. Las huellas protegen contra sustituciones posteriores a la plantilla. La procedencia anterior queda sin acreditar.

[El lanzador en preparación](evaluacion/ventana.py#L69) crea una carpeta exclusiva y vuelve a comprobar el destino. [Su prueba de mezcla](evaluacion/test_ventana.py#L79) comprueba la reutilización de carpeta. Queda por cubrir la sustitución de un archivo compatible en una carpeta nueva. [InformeEvaluacion](../src/test/java/cloud/bigfito/rag/evaluacion/InformeEvaluacion.java#L14) y [el contenedor del juez](../src/test/java/cloud/bigfito/rag/evaluacion/RejuzgarEvaluacion.java#L46) carecen de un vínculo común de corrida.

**Corrección y prueba.** Asociar los cuatro archivos desde su generación a una misma ventana y versión del banco, con fase y motor cuando proceda. Conservar las huellas en un manifiesto privado por etapa y cotejarlas antes de crear el acta. Intercambiar la recuperación de dos corridas válidas con igual cobertura y comprobar el rechazo. Mantener el rechazo de una modificación posterior al acta.

### P1.3 · La reversión a Java permite iniciar trabajo fuera de plazo

**Revisión estática.** El [contrato](10A-CONTRATO.md#L144) reserva los últimos cinco de 90 segundos al cierre. [MotorTurno](../src/main/java/cloud/bigfito/rag/service/orquestacion/MotorTurno.java#L28) comprueba la vigencia al entrar y la propaga a las operaciones del grafo. La rama Java llama a `responder` sin ese permiso. [EjecutorHerramientas](../src/main/java/cloud/bigfito/rag/service/copiloto/herramientas/EjecutorHerramientas.java#L60) comprueba cancelación y cupo. El control de plazo al persistir llega después de la posible lectura o ronda adicional.

**Corrección y prueba.** Compartir la comprobación de vigencia por turno entre los dos motores bajo `ola10`. Con reloj controlado, entregar una petición de herramienta a los 86 s y exigir cero lecturas y cero rondas nuevas. Probar también la frontera de 85 s, el cierre antes de 90 s y la conciliación si se agota el margen. Conservar el comportamiento del perfil ordinario.

### P1.4 · Una cancelación en curso deja pasar nuevos efectos

**Revisión estática.** [El servicio de ejecución](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java#L325) reclama la cancelación y después persiste la marca. Mientras espera, `autorCancelacion` está ocupado pero `cancelado()` sigue en falso. [El arbitraje del resultado](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java#L729) espera esa decisión. El permiso del motor comprueba la cancelación confirmada y la vigencia de la reserva. Durante la escritura todavía puede comenzar otra llamada, contra [el diseño de cancelación](10A-DISENO.md#L164).

**Corrección y prueba.** Suspender el inicio de efectos mientras se decide la marca, sin reclamar prematuramente el resultado. Detener la persistencia con una barrera y liberar la respuesta del modelo que pide una herramienta. Exigir cero lecturas mientras dure la pausa. Al confirmar, descartar la respuesta y emitir un solo terminal de cancelación. Tras aborto confirmado, permitir continuar una sola vez si queda plazo. Ante incertidumbre, conciliar sin repetir la generación.

## P2 · Privacidad, operación y documentación

| Evidencia y riesgo | Recomendación verificable |
|---|---|
| [Herramientas](../src/main/java/cloud/bigfito/rag/service/copiloto/herramientas/EjecutorHerramientas.java#L82) y [ruta clásica](../src/main/java/cloud/bigfito/rag/service/copiloto/CopilotoService.java#L1057) conservan registros con el mensaje de la excepción. Es una exposición potencial heredada de rutas que la ola sigue usando. | Registrar códigos y tipos de fallo. Inyectar una excepción con marcador sintético y verificar que el marcador no aparezca en trazas, SSE ni agregados. |
| Git enumera 102 archivos sin seguimiento bajo `langgraph/evidencia` en el corte revisado. Entre ellos figura el [paquete local de soporte](10B-M20.md#L64). El directorio `target` está ignorado. El ZIP y posibles copias de informes privados fuera de ese directorio no están excluidos por defecto. | Seleccionar únicamente agregados revisados. Mantener fuera de publicación el ZIP, inventarios sin depurar, trazas y expedientes individuales. Revisar los enlaces a material local al preparar la entrega. El inventario por nombre no certifica el contenido. |
| [Modelo de memoria](../data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md#L411) omite ejecuciones al explicar el borrado y [atribuye el borrado completo al rol de aplicación](../data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md#L494). [Los permisos](../data-models/mongodb-model/07-usuarios-y-roles.js#L36) excluyen el borrado de ejecuciones. [El resumen administrativo](../scripts/eliminar-datos-cliente.ps1#L67) omite el recuento que [ya devuelve el script](../data-models/mongodb-model/10-eliminar-datos-cliente.js#L53). | Distinguir el modelo base del perfil adicional. Documentar reserva, índice único parcial, TTL y mantenimiento con permisos de borrado. Mostrar los cuatro recuentos. Ampliar [la prueba de aborto y repetición](../data-models/mongodb-model/06-prueba-memoria.js#L363) con ejecuciones propias y de otro cliente. El doble de Node verifica filtros, sin acreditar una reversión transaccional real. |
| [RF-63](../docs/rf-63-actividad-agente.md#L135) explica la recuperación mediante 20 referencias recientes. [El controlador](../src/main/java/cloud/bigfito/rag/controller/conversacion/ConversacionController.java#L1166) distingue el perfil durable al perder la entrada local. | Describir por perfil la recuperación del desenlace autorizado por sesión y ejecución, la posible ausencia de eventos SSE tras reinicio y el límite de una JVM propietaria. Conservar los resultados históricos de 8H con su alcance original. |

## Método y comprobaciones de este corte

- Contrasté `git status --short --untracked-files=all`, `git diff HEAD` por rutas y `git ls-files --others --exclude-standard`. Revisé directamente fuentes nuevas de admisión, persistencia, canal, grafo, evaluación, pruebas y modelo de datos. Volví a consultar los cambios concurrentes durante la revisión. El alcance es selectivo y los recuentos corresponden al momento de observación.
- Seguí formulario y SSE hasta la reserva, las rondas, la cancelación y el cierre. Contrasté el contrato v2 con las decisiones de Java y Python y el formato de informes Java con el cotejo Python. Usé `git check-ignore -v` para comprobar destinos de evidencias sin abrir archivos privados.
- Ejecuté pruebas locales con Python `-B`, dobles en memoria y Node. No ejecuté Maven, servicios, infraestructura, clientes de bases, proveedores ni el lanzador real. No leí archivos de entorno ni credenciales. La revisión no introduce APIs nuevas.

| Comprobación ejecutada | Resultado |
|---|---|
| `langgraph/servicio/test_graph.py` y `test_protocol.py` con el canal simulado | 19 aprobadas |
| `langgraph/evaluacion/test_presupuesto.py` y `banco/test_banco.py` | 14 aprobadas. Excluí `test_no_sobrescribe_ni_publica_acta` porque crea archivos temporales en el árbol compartido. |
| `node.exe --test data-models/mongodb-model/tests/*.test.cjs` | 11 aprobadas, incluidas tres de ejecuciones |
| Mutaciones antes del acta con `_expediente()`, `_acta(datos)` y `verificar(*datos, acta)` | Cinco aceptaciones indebidas, separadas de las 44 pruebas anteriores |
| `git diff --check HEAD` | Sin errores en los cambios con seguimiento. Este comando omite archivos nuevos sin seguimiento. |

### Reproducción de los cinco negativos

Ejecutar el bloque desde la raíz con el Python local de pruebas y `-B`. Utiliza los dobles de la suite y solo imprime etiquetas de prueba. El control inicial debe pasar y la lista final debe quedar vacía tras corregir el banco.

```python
from langgraph.evaluacion.banco.test_banco import _expediente, _acta, verificar

control = _expediente()
verificar(*control, _acta(control))
aceptados = []
for caso in ("ENCONTRADO", "ERROR", "NO_ENCONTRADO", "juez", "recuperacion"):
    datos = _expediente()
    if caso in ("juez", "recuperacion"):
        datos[0].update(motor="langgraph", ejecucion="principal")
        datos[1 if caso == "juez" else 2].update(motor="java", ejecucion="otra")
    else:
        fila = next(f for f in datos[1]["entradas"] if f["id"] == "Q30")
        evento = fila["datos"]["eventosHerramientas"][0]
        evento["resultado"] = dict(estado=caso, datos="sintetico", referencia="sintetica")
    try:
        verificar(*datos, _acta(datos))
    except ValueError:
        continue
    aceptados.append(caso)
print(aceptados)
```

## Condiciones planteadas en la revisión inicial

1. Repetir los cinco negativos después de las correcciones. Incorporar al pase central de Maven los casos de plazo, cancelación, aislamiento y trazas. Verificar la versión final del lanzador concurrente y la separación entre expedientes.
2. Revisar el presupuesto y obtener autorización expresa de la ventana y del proveedor. El control de llamadas es por proceso. La estimación de [10G](10G.md#L36) no garantiza un máximo facturado ni cubre automáticamente reintentos y demostraciones.
3. En esa futura ventana medir recuperación, ejecutar las dos demostraciones y RF-41 real con LangGraph. Exigir al menos 27/30, los nueve críticos Q22–Q30, cero citas no vigentes y cinco revisiones independientes vinculadas a la corrida. Comparar recuperación, latencia y consumo con 8H sin sumar importes solapados.
4. Documentar cierre de recursos y restauración, revisar los agregados y actualizar el veredicto de entrega con evidencia real. Hasta entonces permanecen pendientes el cierre de 10G, la aceptación de 10H y la publicación.

## Verificación posterior

| Hallazgo | Corrección local y evidencia |
|---|---|
| P1.1 | [Java](../src/test/java/cloud/bigfito/rag/evaluacion/EvaluacionAplicacion.java) comprueba el resultado de Q30 antes de preparar datos del juez en la ruta durable. [Python](evaluacion/banco/revision.py) exige también una única consulta de detalle, denegación sin datos ni referencia y abstención. Los casos negativos incluyen errores, datos inesperados y eventos adicionales. |
| P1.2 | Cada JVM adjunta [el origen](../src/test/java/cloud/bigfito/rag/evaluacion/Corrida10G.java) en la generación del JSON. El [lanzador](evaluacion/ventana.py) conserva la recuperación para cotejarla antes del acta. El [banco](evaluacion/banco/test_banco.py) rechaza alteraciones de ejecución, fase, motor o banco y conserva las huellas del acta. Se trata de controles de coherencia. La autoría requiere revisión independiente. |
| P1.3 | [Permiso de la ruta Java](../src/main/java/cloud/bigfito/rag/service/copiloto/PermisoTurnoJava.java) y [pruebas de plazo](../src/test/java/cloud/bigfito/rag/service/copiloto/TopeHerramientasTests.java). Se corta el inicio de herramientas o rondas al alcanzar los 85 segundos. Los últimos cinco segundos quedan para el cierre. |
| P1.4 | El [servicio de actividad](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java) espera la marca antes de conceder otro permiso. Las [pruebas de carrera](../src/test/java/cloud/bigfito/rag/service/actividad/ActividadAgenteTests.java) cubren confirmación, aborto con y sin tiempo y resultado incierto. |
| P2 | Las excepciones de modelo y herramienta se registran sin su mensaje privado. Una prueba inyecta un marcador y revisa logs y eventos SSE. Se excluyeron de Git el paquete de soporte y los expedientes privados en `langgraph`. Se actualizaron [RF-63](../docs/rf-63-actividad-agente.md), los contratos y el [modelo de memoria](../data-models/mongodb-model/MODELO-MEMORIA-MONGODB.md). El resumen de RF-33 incluye ejecuciones. |

El bloque de reproducción anterior pasó de cinco aceptaciones indebidas a cero. Las cantidades del pase integrado se conservan en [10H](10H.md). RF-33 se verificó con dos clientes sintéticos aislados durante la preparación de Atlas. Se comprobó la limpieza completa antes de medir RF-41. Revisar y seleccionar los agregados antes de publicar. La exclusión por nombre de archivo por sí sola no acredita su contenido.
