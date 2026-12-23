# Ola 10 · Cierre técnico de LangGraph

**15 de diciembre de 2026 · RF-41 v0.61 · Alternativa B**

La segunda corrida de 10G cumple los criterios de RF-41 y las dos demostraciones funcionaron con el proveedor real. **Se cierra técnicamente la ola 10 en el repositorio local.** La primera corrida conserva el fallo crítico de Q27. La decisión de entrega se basa en la segunda. No hay una certificación externa ni se han publicado cambios.

**Actualización 10I.** La revisión del PR #1 (10I) amplió el control de Q30. El siguiente cuadro conserva el criterio y el resultado de 10H. Las mediciones originales no acreditan el argumento efectivo ni la titularidad del pedido y no pueden recibir una aceptación nueva bajo el control reforzado.

## Decisión de aceptación

| Comprobación | Primera corrida | Segunda corrida |
|---|---:|---:|
| Evaluadas sin omisiones | 30 | 30 |
| Aciertos, mínimo 27 | 29 | 30 |
| Críticos, exigidos 9 | 8 | 9 |
| Citas no vigentes, admitidas 0 | 0 | 0 |
| Aciertos bajo criterio estricto | 26 | 28 |
| Dictámenes independientes coincidentes | 5 de 5 | 5 de 5 |
| Resultado RF-41 | No aprobado | **Aceptado** |

Los [resultados iniciales](evidencia/10g/medicion-1.json) y la [segunda medición](evidencia/10g/medicion-2.json) son los informes del banco antes del cotejo. La [evidencia independiente](evidencia/10g/revision-independiente.json) conserva la decisión posterior y las huellas de ejecución para detectar sustituciones. Los campos históricos de certificación se conservaron. El acuerdo sobre cinco frases evalúa al juez por muestreo y no convierte en acierto una respuesta fallida.

## Cambio formal de RF-41

La versión 0.60 del documento base (`wellmart-mongodb-rag-v1.docx`) pedía revisión a mano. Por decisión del responsable del proyecto se aprobó la alternativa B en la versión 0.61. La [matriz de trazabilidad](../docs/matriz-trazabilidad.md) admite una persona revisora o un segundo modelo distinto del juez. La vía automática usa un contexto nuevo por ejecución, sin veredictos ni motivos del juez. Ambas vías exigen las cinco muestras distintas de esa ejecución, atribución, evidencia y justificación. Una discrepancia o evidencia insuficiente requiere conciliación documentada antes de aceptar.

La revisión se aplicó a las selecciones originales de ambas mediciones conservadas. Los umbrales de calidad, el banco, las respuestas y los veredictos se mantuvieron intactos. La revisión anterior de carácter exploratorio no se reutilizó como acta. El cambio formaliza el criterio interno del proyecto. No modifica requisitos de una institución externa.

## Cómo se verificó la independencia

1. El banco comprobó los cuatro documentos de cada corrida, la identidad del motor, la huella del banco, las fuentes, el uso de herramientas y las métricas. Conservó los expedientes separados bajo `target/10g`.
2. Claude Opus 5.5 generó y juzgó las respuestas en 10G. Dos subagentes de OpenAI Codex de la familia GPT-6, uno por corrida y sin historial compartido, recibieron solo los paquetes de cinco muestras. Cada paquete incluía pregunta, frase, contexto y el fragmento o dato pertinente. Se excluyeron la calificación, el motivo y el resultado del banco. Los agentes no consultaron herramientas ni accedieron a los expedientes.
3. Se guardaron las respuestas independientes antes de comparar. El [verificador](evaluacion/banco/independiente.py) cotejó identidad, categoría y gravedad aplicable. En cuatro muestras de la primera ejecución y una de la segunda, el juez incluyó `leve` junto a `respaldada`. [La regla Java](../src/test/java/cloud/bigfito/rag/evaluacion/EvaluadorRespuesta.java) solo asigna gravedad efectiva a una frase sin respaldo. Las actas conservan el valor bruto y el efectivo.
4. El [control de cierre](evaluacion/banco/cierre.py) comprobó dos sesiones y dos ejecuciones distintas. No hubo discrepancias ni conciliaciones. Se comprobó que la verificación de aceptación rechaza la primera corrida aunque coincidan sus cinco dictámenes. La plantilla humana original permanece sin decisiones.

Las huellas permiten detectar cambios frente al registro conservado. Por sí solas no autentican al proveedor ni prueban el aislamiento del modelo. La evidencia de ejecución proviene de las sesiones distintas de Codex. El identificador del revisor registra la familia del modelo disponible en la sesión, sin atribuir una compilación específica.

## Resultados y límites

- **Calidad.** En la segunda medición se evaluaron 122 frases. Hubo dos observaciones leves, en Q04 y Q09. Los cinco dictámenes de esa medición no cubren esas dos observaciones. El [informe de la ventana](10G-VENTANA.md) conserva sus matices y la corrección aplicada a Q27.
- **Recuperación y rendimiento.** La búsqueda híbrida mantuvo 18 de 19 aciertos entre las primeras tres referencias. Frente a 8H la mediana aumentó 3.277 s y el p95 1.576 s por pregunta. El costo estimado del banco con llamadas auxiliares bajó aproximadamente 12.6 %. Son mediciones de corridas distintas.
- **Integración.** Las [dos rutas web](evidencia/10g/demostraciones.json) comprobaron citas, abstención, memoria aprobada, lectura de pedido propio, denegación y reenvío. Se cotejaron 36 ejecuciones y sus 36 desenlaces sin diferencias. El [visor](../docs/wellmart-roc-architecture.html) corresponde al grafo de 11 operaciones y 25 transiciones.
- **Infraestructura.** El [cierre de Atlas](evidencia/10g/cierre.json) confirmó cero clústeres y cero recursos administrados. La estimación de la ventana fue de 8.25 USD frente a 12 USD autorizados, sin factura definitiva. Esta revisión se hizo sobre archivos locales, sin reactivar servicios ni repetir inferencia de la aplicación.
- **Alcance.** Se mantiene una JVM propietaria por entorno. La publicación, la entrega de la presentación local y una eventual aprobación institucional no forman parte de este cierre.

## Reproducción sin infraestructura

Seguir las [instrucciones de revisión](evaluacion/banco/README.md#revisión-automática-independiente) con los dos expedientes originales y el entorno Python ya preparado. La comparación validada de la segunda corrida queda en el directorio privado. Para conservar los informes, evitar limpiar `target` mientras se necesiten. Para el estado operativo vigente y las decisiones consolidadas, consultar [Operación y decisiones](../docs/operacion-y-decisiones.md) y [DEMO-LOCAL.md](DEMO-LOCAL.md).
