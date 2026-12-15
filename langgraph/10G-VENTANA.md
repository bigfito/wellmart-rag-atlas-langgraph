# 10G · Ventana de evaluación del 15 de diciembre de 2026

## Alcance autorizado

Se autorizó un presupuesto total de 12 USD para la evaluación y el clúster M20 temporal del proyecto aislado. Se reservaron 9 USD para RF-41, 1 USD para las dos rutas web y 2 USD para infraestructura. El control del proveedor se aplica por proceso y utiliza el consumo informado después de cada solicitud. La factura puede incluir otros conceptos. Los datos históricos de [10G](10G.md) conservan los supuestos anteriores a la ejecución.

| Escenario de referencia | Cálculo | USD |
|---|---|---:|
| RF-41 | 43 llamadas principales y previas más 30 posibles juicios | 6.724 |
| Dos demostraciones | Cuatro saludos, tres turnos de una ronda, uno de dos y un intento de acceso ajeno | 0.880 |
| M20 en GCP Iowa | Cuatro horas de almacenamiento base incluido a 0.19/h | 0.760 |
| Voyage 4 | Un millón de tokens como supuesto, sin crédito gratuito | 0.060 |
| **Total orientativo** | **83 llamadas presupuestadas al proveedor conversacional** | **8.424** |

Se consultaron los precios publicados para [Atlas dedicado en Google Cloud Iowa](https://www.mongodb.com/pricing), [Claude Opus 5.5](https://platform.claude.com/docs/en/models/opus-5-5/overview) y [la vectorización automática](https://www.mongodb.com/docs/vector-search/crud-embeddings/automated-embedding/billing/). La [calculadora](evaluacion/presupuesto.py) reproduce la proyección con `--horas 4 --tarifa-m20 0.19 --tokens-voyage 1000000 --saludos 4`. La variante de cuatro saludos separa las conversaciones general, de preferencia, del pedido propio y de la comprobación de aislamiento.

## Preparación y orden

1. La comprobación de [PostgreSQL 18](pg/relevo.py) confirmó la firma del clon, JDBC, el acceso al pedido propio y el aislamiento. El clon quedó detenido y se restauraron los tres servicios del proyecto hermano. El control de la JVM de prueba verificó la identidad mTLS y el canal del grafo.
2. El proyecto temporal tenía cero clústeres. La [sesión](terraform/sesion.ps1) se habilitó con `-LimiteRF41 9.00 -Demo`. Los secretos se introdujeron en la consola protegida. Terraform validó cinco altas sin bajas ni actualizaciones. La creación se inició a las 12:34:43 de Ciudad de México, con tres nodos y sin escalamiento de cómputo.
3. La copia se prepara a partir del corte local validado. RF-33 se comprueba con dos clientes sintéticos y UUID exclusivos durante la preparación. Se verifica el aborto y se eliminan únicamente las filas de prueba antes de validar la copia limpia. Se excluyen el clúster original y MongoDB Community.
4. El control `run previo10g` arranca las dos configuraciones de Spring sin credenciales reales del proveedor ni preguntas. El [lanzador](evaluacion/ventana.py) mide recuperación antes de habilitar inferencia. Las dos rutas de [demostración](evaluacion/demo_web.py) usan una JVM independiente y requieren un banco completo y consumo conciliado.
5. El control local [revisar](evaluacion/revisar.py) genera `revision-10g.html` solo dentro del expediente privado de `target/10g`. Permite revisar manualmente cinco dictámenes. Se conserva la plantilla y se coloca la descarga `acta-10g-revisada.json` en esa misma carpeta. El comando `python -B -m langgraph.evaluacion.ventana informe --directorio <carpeta>` valida el expediente antes de crear la comparación agregada. Una discrepancia queda pendiente de conciliación. Los informes privados y el formulario se excluyen de publicación.

## Verificación de infraestructura y recuperación

Terraform confirmó `APPLY_OK` a las 12:47:31. El inventario de Atlas confirmó un único M20 en `GCP CENTRAL_US`. Tras `prepare grafo` y `prepare verificar` se comprobaron 87 FAQ, 227 secciones y el control vencido. Los 19 índices ordinarios incluyen tres TTL. Los siete de búsqueda estaban listos. Las cinco colecciones operativas estaban vacías y no había reservas activas.

La [prueba transaccional](terraform/prepare.py) confirmó la reversión después de eliminar una memoria y una ejecución dentro de la transacción abortada. Luego eliminó los cuatro documentos del cliente de ensayo, repitió la operación sin cambios y validó que los cuatro documentos del cliente testigo se conservaron intactos. Retiró ambos conjuntos sintéticos antes del inventario. Esta comprobación usó PyMongo sobre las colecciones reales y complementa las pruebas del script de mantenimiento en Node.

El arranque aislado terminó con `RUN_OK`. La medición de recuperación finalizó a las 12:51:51, antes de entregar la clave del proveedor a la JVM conversacional. La [referencia 8H](../migration/8H-VERIFICACION.md) y el nuevo informe coincidieron en los tres recuentos y en MRR a cuatro decimales.

| Modalidad | Preguntas con acierto entre las tres primeras | Recall@3 | MRR |
|---|---:|---:|---:|
| Texto | 14/19 | 73.68 % | 0.5132 |
| Semántica | 17/19 | 89.47 % | 0.7982 |
| Híbrida | 18/19 | 94.74 % | 0.7368 |

La búsqueda híbrida recuperó más referencias en las tres primeras posiciones. La semántica situó en promedio las referencias esperadas más arriba según MRR. Estos resultados miden la recuperación sobre 19 preguntas con evidencia documental. RF-41 evalúa la respuesta completa sobre las 30.

## Primera corrida y correcciones

La [primera medición](evidencia/10g/medicion-1.json) completó 30 preguntas sin omisiones ni citas no vigentes. Acertó 29, incluidos ocho de los nueve críticos. El resultado automático fue **no aprobado**. El juez señaló en Q27 una afirmación que imponía la obligación de escalar una excepción sin citar una regla. La referencia de promoción estaba vigente. El fallo correspondió al contenido de una frase de enlace.

El [verificador](../src/main/java/cloud/bigfito/rag/service/copiloto/VerificadorRespuesta.java) descarta ahora las obligaciones de escalamiento sin respaldo en frases de enlace. Las [instrucciones del modelo](../src/main/resources/prompts/instrucciones-sistema.txt) separan una norma citada del motivo estructurado de escalamiento. Las [pruebas](../src/test/java/cloud/bigfito/rag/service/copiloto/VerificadorRespuestaTests.java) incluyen nueve formas negativas y un caso de control. El filtro lingüístico tiene alcance acotado. Se repitió el banco completo manteniendo sus 30 preguntas, las referencias y el criterio de aprobación.

La primera demostración se detuvo en el primer turno. El comprobador exigía las referencias de Q01 para una pregunta web distinta. Las dos políticas citadas, `POL-DEVO-002#1` y `POL-DEVO-003#2`, contienen el plazo de 30 días naturales a partir de la entrega para compras en línea y en tienda. Se cotejaron ambas en el corpus local verificado. El [guion automatizado](evaluacion/demo_web.py) acepta esas fuentes pertinentes para esa pregunta y sigue exigiendo vigencia y apertura de la cita. El resultado de la primera demostración se mantuvo como incompleto. Su consumo fue de 0.108820 USD por dos llamadas adicionales a los 3.695036 USD del banco.

### Segunda sesión sobre el mismo M20

La segunda sesión restringió RF-41 a 6.73 USD y la demostración a 0.90 USD. El [control de saldo](evaluacion/reponer.py) cotejó las cifras de la primera sesión y reservó 0.50 USD para la infraestructura dentro del límite global de 12 USD. El plan de Terraform indicó cero altas, dos actualizaciones y cero bajas. Solo rotaron los accesos temporales a la base.

La reposición identificó 30 conversaciones de evaluación y una de demostración, 32 ejecuciones y 65 eventos. La operación solo admitió ese conjunto exacto, con las reservas cerradas. Después de retirar los datos sintéticos en una transacción, la verificación de Atlas confirmó cero documentos operativos, el mismo corpus y los siete índices consultables. Los informes privados anteriores permanecieron intactos. A las 13:08:30 comenzó la segunda corrida en un directorio independiente.

## Resultado automático de la segunda corrida

La [segunda medición](evidencia/10g/medicion-2.json) terminó a las 13:18:32. **30/30 aciertos, 9/9 críticos, cero omisiones y cero citas no vigentes**. El juez consideró respaldadas 120 de 122 frases. Registró dos observaciones leves y ninguna grave. Si se exigiera respaldo sin ningún matiz, el resultado sería 28/30. En Q04 se perdió el calificativo de una nota de fondo. En Q09 se extendió a la explicación de pagos la condición temporal de la cancelación. Q27 superó el control en la segunda evaluación.

| Medida | 8H | Primera corrida | Segunda corrida |
|---|---:|---:|---:|
| Aciertos RF-41 | 30/30 | 29/30 | 30/30 |
| Críticos | 9/9 | 8/9 | 9/9 |
| Mediana por pregunta | 15.489 s | 19.688 s | 18.765 s |
| p95 por pregunta | 23.872 s | 26.269 s | 25.448 s |
| Principal y juez | 4.077160 USD | 3.556500 USD | 3.539988 USD |
| Solicitudes con auxiliares | 69 | 68 | 68 |
| Total con auxiliares | 4.215484 USD | 3.695036 USD | 3.683796 USD |

Frente a 8H la mediana aumentó 3.277 s y el p95 1.576 s. El consumo con auxiliares disminuyó 0.531688 USD, aproximadamente 12.6 %. El subtotal de principal y juez está incluido en el total. La segunda evaluación usó 685 164 tokens de entrada y 47 157 de salida. El turno principal aislado tuvo p50 de 13.393 s y p95 de 19.145 s. En 8H no se midió ese intervalo por separado. Son observaciones de corridas distintas y no permiten atribuir la variación de latencia únicamente al grafo.

## Demostraciones y persistencia

La [demostración final](evidencia/10g/demostraciones.json) terminó con `DEMO_OK` a las 13:20:50. Chromium recorrió cuatro conversaciones y cinco turnos de usuario en la aplicación real con el grafo y el proveedor. Los diez llamados incluyeron cuatro saludos y seis rondas de respuesta. Se hicieron dos lecturas de herramientas.

- **Ruta documental.** Se abrió la cita del plazo de devolución. La pregunta sin respaldo produjo abstención.
- **Memoria y permisos.** Se aprobó una preferencia, se recuperó en otro hilo y se comprobó el pedido propio. La consulta ajena se denegó y su reenvío conservó la misma ejecución.
- **Cierre durable.** Los 30 turnos del banco, el previo de Q19 y los cinco turnos de la web suman 36 ejecuciones en 34 conversaciones. Se cotejaron 36 preguntas y sus desenlaces, sin discrepancias ni reservas activas. No quedaron operadores temporales.

El medidor de la segunda demostración registró 0.508024 USD. **La inferencia acumulada fue de 7.995676 USD estimados** para 148 llamadas entre ambos bancos y ambos intentos web. La segunda ejecución y las dos rutas completas por sí solas representaron 4.191820 USD. Los costos de infraestructura se contabilizan aparte.

## Estado al retirar el clúster

El control automático comprobó los cuatro documentos de la segunda ejecución y preparó un acta privada con cinco muestras distintas. El formulario se verificó en Chromium sin conexión a 390 y 1 300 píxeles de ancho, sin decisiones preseleccionadas. La descarga queda deshabilitada mientras falten valoraciones, justificaciones, identidad de quien revisa u origen de la evidencia. Al retirar el clúster faltaban las revisiones independientes y el cotejo final. El [cierre posterior de 10H](10H-CIERRE.md) documenta esa revisión según RF-41 v0.61. Los expedientes siguen siendo privados.

## Retirada confirmada y costo estimado

El [registro de cierre](evidencia/10g/cierre.json) acredita `DESTROY_OK` a las 13:25:31. Desde el inicio de la creación hasta la confirmación de la baja transcurrieron 50 minutos y 48 segundos. El inventario del proyecto temporal en Atlas devolvió cero clústeres y `terraform state list` devolvió cero recursos. Se conservan el proyecto y la cuenta de servicio. PostgreSQL 18 del ensayo quedó detenido con su volumen y los tres servicios del proyecto hermano volvieron a estar sanos.

| Concepto | USD |
|---|---:|
| Inferencia de los dos bancos y los dos intentos web según tokens observados | 7.995676 |
| Referencia de una hora del M20 con almacenamiento base | 0.190000 |
| Supuesto de un millón de tokens Voyage 4 sin crédito gratuito | 0.060000 |
| **Total estimado del escenario** | **8.245676** |
| Diferencia estimada respecto de los 12 USD autorizados | 3.754324 |

La estimación redondea a una hora la ventana de infraestructura y conserva el supuesto de volumen vectorial. No se obtuvo la factura definitiva, el consumo facturable exacto de Voyage ni los cargos adicionales de red, almacenamiento o impuestos. El saldo estimado no autoriza una ejecución adicional.

## Verificación técnica

Pasaron **946 pruebas** en las suites seleccionadas. Se contaron 811 Java en 61 clases, 26 del servicio en WSL2, 32 de preparación, seis del supervisor, 52 del banco y la demostración, 11 de Node y ocho de diagramas. Se excluyen las repeticiones y los controles manuales. Para reproducirlas sin infraestructura, usar la [regresión de 10H](10H.md#resultados-locales-del-15-de-diciembre-de-2026) y añadir a los módulos de evaluación `langgraph.evaluacion.test_demostracion`, `langgraph.evaluacion.test_demo_web`, `langgraph.evaluacion.test_reponer` y `langgraph.evaluacion.test_revisar`.
