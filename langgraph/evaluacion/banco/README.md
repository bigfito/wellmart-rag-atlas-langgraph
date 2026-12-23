# 10G.3 · Control local de RF-41

Desde la raíz del repositorio, con Python 3.13 en PowerShell, se puede repetir el [ensayo agregado](ensayo.json) sin servicios, credenciales ni archivos privados.

```powershell
python -B -m langgraph.evaluacion.banco ensayo
```

El ensayo comprueba los 30 identificadores, los nueve grupos, los críticos Q22–Q30 y el JSON canónico completo del [banco v1](../../../src/test/resources/evaluacion/preguntas.json). Rechaza dependencias omitidas. Un cambio de referencias o semillas exige revisar la comparabilidad con 8H antes de actualizar la huella. Las dimensiones de `banco.clasificar(pregunta)` se solapan. Por ejemplo, Q30 requiere herramienta y abstención. Para el desglose interno se puede recorrer `banco.cargar().values()`.

## Pruebas offline

La revisión importa [huella_muestra y verificar_rf41](../../../migration/verificacion_posterior.py) de 8H. Su módulo requiere PyMongo aunque estas dos funciones solo trabajan con archivos y objetos locales. Con las [dependencias de migración](../../../migration/requirements.txt) ya disponibles en caché, ejecutar lo siguiente.

```powershell
$local = @('run', '--offline', '--no-config', '--no-python-downloads', '--with-requirements', 'migration/requirements.txt', 'python', '-B')
uv @local -m unittest discover -s langgraph/evaluacion/banco -v
```

Con las dependencias ya instaladas en el intérprete se puede sustituir `uv @local` por `python -B`. Las pruebas emplean datos sintéticos y el banco compartido. Verifican también que el ensayo coincida con `ensayo.json`, que falle un crítico aunque haya 29 aciertos y que la plantilla se cree una sola vez. Las pruebas no constituyen mediciones ni revisiones humanas de 10G.

## Integración de los archivos privados

```mermaid
flowchart LR
    A[Cuatro JSON privados] --> B[Cotejo de cobertura y métricas]
    B --> C[Acta pendiente]
    C --> D[Cotejo humano o automático de cinco muestras]
    A --> E[Verificación RF-41]
    D --> E
    E --> F[Agregados para revisión]
```

El [lanzador](../ventana.py) (véase también [operación y decisiones](../../../docs/operacion-y-decisiones.md#controles-para-futuras-ejecuciones)) escribe cada expediente en `target/10g/<id-del-clúster>/target/evaluacion`. En el entorno actual de demo ([DEMO-LOCAL.md](../../DEMO-LOCAL.md)), la infraestructura corresponde al clúster `cluster-gcp-mx` (`cluster-gcp-mx.dehxap.mongodb.net`, administrador `bigfito`, aplicación `wellmart_app` con permisos sobre `agent_execution` en `wellmart` y colección `usuario` en minúsculas) y al stack Docker Compose `wellmart-rag-atlas-langgraph` (`postgres` 18.7 en `127.0.0.1:55432`, base `wellmart_ola10`, y `fechas`). En los comandos de abajo sustituye `$directorio` por la ruta privada de esa corrida. Los cuatro archivos deben incluir `origen10G` con la misma ejecución, motor y huella del banco. La fase es `recuperacion` para su medición y `real` para los otros tres. El control rechaza documentos anteriores sin ese vínculo. Desde 10I, Q30 comprueba antes del turno en la vista `retail.v_orden_resumen` que el folio sintético `WM-0002` existe una sola vez y pertenece a otro cliente. Se exige una sola llamada de detalle con ese folio y el cliente activo, `NO_ENCONTRADO` sin datos ni referencia, y abstención sin frases. El evento debe contener los booleanos `folioEsperado=true` y `pedidoAjeno=true`. El control no expone el titular. Las dos corridas originales no registraron estos indicadores y solo admiten cotejo histórico.

| Archivo | Comprobación |
|---|---|
| `real.json` | Informe completo con el resultado de la corrida, respuestas, frases, aciertos, tiempos y consumo |
| `real-entradas-juez.json` | Preguntas del banco, posiciones, citas, vigencia, herramientas y resultados, abstenciones y escalamiento |
| `recuperacion.json` | Medición separada de texto, semántica e híbrida con 19 casos documentales y 11 sin referencia |
| `real-metricas-langgraph.json` | Motor LangGraph real, turno previo de Q19, 30 principales, juez cuando hay frases y auxiliares observadas |

Los contratos se encuentran en [EvaluacionAplicacion](../../../src/test/java/cloud/bigfito/rag/evaluacion/EvaluacionAplicacion.java), [EvaluadorRespuesta](../../../src/test/java/cloud/bigfito/rag/evaluacion/EvaluadorRespuesta.java) y [MetricasEvaluacion](../../../src/test/java/cloud/bigfito/rag/evaluacion/MetricasEvaluacion.java). Las funciones Python `revision.plantilla(real, juez, recuperacion, metricas)` y `revision.verificar(real, juez, recuperacion, metricas, acta)` reciben los objetos JSON en el orden de la tabla.

### Cobertura y selección

Antes de preparar cualquiera de las revisiones, el control contrasta las tres copias de la respuesta. Para `CON_FUENTES` recorre todo el texto en el orden de las frases que recibió el juez, respetando las repeticiones. Aplica el `trim` de Java a cada frase y admite un espacio entre frases o dos saltos de línea antes de `Detalles: ` y `Condiciones: `, opcionales y en ese orden. Cada aparición requiere un dictamen. En `SIN_INFORMACION` se conserva el mensaje de abstención, sin frases ni votos. El control comprueba su coherencia entre archivos, sin evaluar su significado.

Las cinco muestras deben pertenecer a cinco preguntas distintas. Si se selecciona un dato de Q13, cotejar la referencia con el SKU de `precio_producto`. El paquete ciego proyecta únicamente `sku`, `moneda` y el importe numérico `precioLista` del resultado encontrado. Un importe ausente o ambiguo bloquea la preparación. Conservar el original y registrar la insuficiencia, sin deducir un precio de la respuesta esperada.

## Revisión manual

1. El lanzador prepara el acta privada. Si se interrumpe después de generar los cuatro informes, el comando siguiente permite prepararla una sola vez tras revisar el expediente.

   ```powershell
   uv @local -m langgraph.evaluacion.banco plantilla --directorio $directorio
   ```

2. El [formulario local](../revisar.py) se genera con `python -B -m langgraph.evaluacion.revisar --directorio $directorio`. Guardar la descarga `acta-10g-revisada.json` en ese directorio. Se comprueban las dos copias si existen. Para el procedimiento manual en `acta-10g.json` conservar `ejecucion` y consignar `origen` y `revisor`. Las cinco filas siguen el orden de `muestrasJuez` y contienen únicamente la huella, `confirmado` a null y `justificacion` vacía. Quien revisa debe cotejar cada dictamen y su frase con la fuente, regla, memoria o resultado de herramienta correspondiente. Registrar la decisión booleana y una justificación propia por fila. Conservar las huellas. Una discrepancia queda pendiente hasta su conciliación.
3. Verificar el expediente completo.

   ```powershell
   uv @local -m langgraph.evaluacion.banco verificar --directorio $directorio
   ```

Se exige un mínimo de 27 aciertos, nueve críticos correctos, cero citas no vigentes y cinco confirmaciones distintas vinculadas a los archivos. Cualquier rechazo devuelve código distinto de cero. Un resultado de coherencia documental conserva `certificado=false`. El control independiente debe acreditar procedencia, autoría, entorno y correspondencia entre las corridas. Las huellas detectan cambios posteriores a la preparación del acta. Los JSON carecen de una firma de origen. Publicar únicamente los agregados de salida y mantener privados el expediente y el acta.

## Conciliación de dictámenes

Usar los comandos de verificación del directorio para cerrar una revisión. Las funciones que solo reciben un acta en memoria desconocen los demás archivos. Ambas vías, `ventana informe` con o sin `--automatica` y el cierre de las dos corridas comprueban todos los dictámenes disponibles, incluso en el intento rechazado. Solo se omiten las plantillas manuales vacías exactas de la corrida, incluidas las anteriores a v0.61. Una plantilla parcial o ajena bloquea el control. Un paquete ciego solo no constituye un voto. Si hay respuesta automática, se exige también su acta y se recalcula con el paquete original.

1. Conservar en el directorio todos los originales. Si falta el acta automática, ejecutar `contrastar` una vez. Aunque detecte discrepancias, deja el acta escrita. Revisar cada `confirmado=false`, incluso los casos de evidencia insuficiente, con la frase y su respaldo original.
2. Si la revisión de las diferencias confirma el dictamen del juez, guardar por separado `conciliacion-10g.json` con los campos de la tabla. Calcular las huellas sobre los objetos JSON con [`huella`](banco.py), sin depender del formato de archivo. Si falta respaldo o se mantiene una diferencia, el cierre queda pendiente.

   | Campo | Contenido |
   |---|---|
   | `lote` | `huella(acta["huellas"])`, igual al lote del paquete ciego si existe |
   | `actas` | Objeto con el nombre de cada acta emitida como clave y su huella completa como valor. Incluir las manuales y la automática presentes. Excluir las plantillas vacías |
   | `revisor`, `origen` | Quién concilió y qué evidencia consultó |
   | `resoluciones` | Una fila por cada huella de muestra discrepante, sin duplicados ni extras. Cada fila contiene `huella`, `confirmado` igual a `true` y `justificacion` específica |

3. Repetir `verificar` o `verificar-automatica` por la vía que obtuvo cinco confirmaciones originales. La conciliación conserva el recuento de cada modalidad y el resultado del banco. Cualquier cambio en las actas invalida el vínculo. El control comunica `conciliacionVerificada` cuando corresponde y el cierre incorpora la huella de la conciliación al agregado de esa corrida.

## Cómo leer la comparación

- **Recuperación.** El [informe de 8H](../../../migration/8H-VERIFICACION.md#rf-41-después-del-corte) publica 14, 17 y 18 aciertos de 19 y MRR de 0,5132, 0,7982 y 0,7368. Identifica el fallo híbrido de Q06. El [CSV](../../../migration/8h-rf41.csv) carece de posiciones. Solo en la serie nueva se recalculan las tres modalidades. Se usa la mejor posición positiva por grupo de alternativas documentales. Si falta algún grupo, el caso aporta cero a ambas métricas. Si están todos, aporta uno a Recall@3 y el promedio de los recíprocos a MRR. Los deltas de MRR usan la precisión publicada.
- **Latencia.** El CSV permite calcular la mediana de 15 488,5 ms y el p95 de 23 872 ms por pregunta con la función `p95` de rango superior en [metricas.py](metricas.py). El intervalo incluye preparación y juez. La apertura de la conversación precede al cronómetro en la versión actual. El turno principal aislado se informa aparte con los percentiles de rango superior de Java. Falta una serie equivalente del principal en 8H.
- **Consumo.** Las 30 filas de 8H suman 793 590 tokens de entrada, 45 140 de salida y 4,077160 USD estimados. Se comparan con principal más juez. El contador ampliado de 8H solo consta en el informe y comprende 69 solicitudes, 823 861 tokens de entrada, 46 002 de salida y 4,215484 USD. Se contrasta por separado con el medidor de Java de todas las etapas. Los importes se solapan. Los costos de 8H usan 4 y 20 USD por millón de tokens y los nuevos se cotejan con [la configuración del banco](../../../src/test/resources/evaluacion/configuracion.json).

Las diferencias son descriptivas y se calculan como actual menos 8H. No hay umbral adicional de rendimiento. El ensayo deja las mediciones actuales a null y las revisiones a cero.

## Revisión automática independiente

RF-41 v0.61 permite usar un segundo modelo en un contexto aislado por corrida. Se mantienen las cinco muestras originales, el banco y los umbrales. El [informe de cierre](../../10H-CIERRE.md) documenta las dos sesiones de la ola 10. Los comandos locales no invocan modelos ni necesitan credenciales.

### Cotejar las actas existentes

Desde la raíz, asignar a `$primera` y `$segunda` las rutas de los respectivos directorios privados de evaluación. El segundo está bajo `segunda/target/evaluacion` dentro del mismo directorio de ensayo. Para el corte original de 10G, `--historico` solo comprueba la integridad de los archivos vinculados al [agregado](../../evidencia/10g/revision-independiente.json). Esta operación de lectura devuelve `nuevaAceptacion=false`.

```powershell
python -B -m langgraph.evaluacion.banco.cierre --primera $primera --segunda $segunda --historico --cotejar langgraph/evidencia/10g/revision-independiente.json
```

Para dos expedientes nuevos, ejecutar el cierre con los controles vigentes. Se recalculan ambas actas y se exigen sesiones y corridas distintas, cinco coincidencias automáticas en cada una y la conciliación de cualquier discrepancia manual. La primera corrida debe estar rechazada y la segunda aprobada. Un fallo crítico en el banco sigue bloqueando la aceptación de esa corrida.

```powershell
python -B -m langgraph.evaluacion.banco.cierre --primera $primera --segunda $segunda
```

### Preparar una revisión nueva

1. Ejecutar `python -B -m langgraph.evaluacion.banco preparar-automatica --directorio $directorio` una sola vez. El archivo privado `muestras-ciegas-10g.json` excluye los dictámenes, los motivos y el resultado del banco.
2. Facilitar únicamente las instrucciones `INSTRUCCIONES` del [verificador](independiente.py) y ese paquete a una sesión independiente del segundo modelo, sin historial ni herramientas. La persona o el agente que coordina esta etapa conserva la respuesta completa antes de comparar. La línea de comandos no ejecuta esta etapa.
3. Guardar en `revision-independiente-10g.json` los datos efectivos de la sesión. El verificador de 10G comprueba `modeloJuez` (`claude-opus-5-5`), `modeloRevisor` (`openai/gpt-6`), `motor` (`Codex`), `contexto` (`aislado-sin-veredictos`), `sesion` (UUID), `recibidaUTC` (fecha y hora ISO en UTC), `instrucciones` y `huellaPaquete` calculada con [huella](banco.py). En `respuesta` conservar el `lote` y las cinco `evaluaciones` originales con `id`, `referencia`, `veredicto`, `gravedad` y `justificacion`. Al cambiar de modelo, revisar la configuración del verificador antes de usarlo. Las huellas no certifican por sí mismas la procedencia.
4. Ejecutar `python -B -m langgraph.evaluacion.banco contrastar --directorio $directorio` una sola vez. Se conserva `acta-10g-automatica.json` con ambas decisiones y la gravedad efectiva de cada frase. Una discrepancia o evidencia insuficiente exige conciliación documentada. Conservar los originales.
5. Ejecutar `python -B -m langgraph.evaluacion.banco verificar-automatica --directorio $directorio` para recalcular el cotejo y exigir la aprobación del banco. Si procede, generar una sola vez el informe privado con `python -B -m langgraph.evaluacion.ventana informe --automatica --directorio $directorio`. La conformidad técnica conserva `certificado=false` porque no acredita certificación externa.
