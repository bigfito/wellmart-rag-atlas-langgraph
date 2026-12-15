# 10B · Revisión de rendimiento de D2-C y D3-C

**15 de diciembre de 2026 · Recomiendo ajustar el ensayo y mantener pendiente la aprobación de ambas alternativas.** El primer paso es comprobar que Atlas resuelve la consulta híbrida sin el resto de la aplicación. El segundo es separar el costo de guardar la pregunta, renovar el historial y confirmar la transacción. La evidencia actual no justifica sustituir LangGraph, descartar la colección de ejecuciones ni aumentar el nivel del clúster.

La revisión usa los tres CSV, el inventario, las métricas y el código de la prueba. El M10 temporal ya se eliminó. No se volvió a conectar al origen ni se ejecutó una nueva prueba de carga. Los [cálculos reproducibles](evidencia/B12-diagnostico.md) complementan el [registro de 10B](10B.md).

## 1. Dos problemas que requieren pruebas distintas

**Disponibilidad de la búsqueda.** La primera [serie directa](evidencia/B12-interrumpido.csv) completó 64 intentos medidos. Los ocho siguientes seguían en recuperación híbrida al superar el plazo global de 90 s y se interrumpieron. Esos ocho cortes constan en la bitácora y carecen de fila de tiempos. La [repetición con cuatro trabajadores](evidencia/B12-arranque-directo.csv) falló en los 16 arranques. Los cuatro arranques de R0 fallaron aun sin grafo ni reserva. La búsqueda puede fallar en ausencia de ambas decisiones.

En [Atlas10B](../src/test/java/cloud/bigfito/rag/ola10/Atlas10B.java#L108), FAQ y pedido utilizan la misma consulta de devoluciones. El [servicio de búsqueda](../src/main/java/cloud/bigfito/rag/service/busqueda/BusquedaConocimientoService.java#L83) consulta primero FAQ y después políticas. La modalidad [híbrida](../src/main/java/cloud/bigfito/rag/repository/busqueda/MongoConocimientoBusquedaRepository.java#L195) incluye fusión de resultados. Una excepción en la llamada exterior no identifica la colección, la rama fallida ni el tiempo dedicado a generar embeddings. El nombre de cada caso describe la ruta de herramientas. La prueba no mide la diversidad de consultas de los usuarios.

**Latencia sin búsqueda en vivo.** La [serie aislada](evidencia/B12-aislado.csv) completó y verificó 479 de 480 intentos medidos. Un turno terminó su cierre y agotó la espera al comprobar la caducidad. Se conserva como fallo. Incluso en esta serie, 24 turnos alcanzaron o superaron el p95 global de 4.039,4 ms. En ocho dominó el cierre y en 16 el tiempo sin desglosar. De los 24, 22 se concentraron en cinco vueltas (19–21 y 28–29). La concentración sugiere variación entre periodos de carga. No hay marcas de tiempo por fase para correlacionarla con Atlas.

Las [métricas del primario](evidencia/primario-0025.json) muestran un máximo de 87,706 % de espera normalizada por E/S. Se conservan solo mínimo, máximo y último valor de una ventana de 30 minutos que abarca varias pruebas. La [revalidación final](10B.md#rendimiento-cortes-y-recuperación) registró el código 407 al listar índices. Son motivos para medir almacenamiento y tiempos de obtención de conexiones. No demuestran saturación de un componente concreto, un problema de cuota de Voyage ni que la espera se originara en el grupo de conexiones de Java.

## 2. ¿Cuánto pesa el canal?

En los 239 turnos correctos con grafo de la serie aislada, la suma de apertura y espera de decisiones por turno tuvo mediana de **69,7 ms**, p95 de **79,1 ms** y máximo de **83,1 ms**. En los 32 turnos correctos con grafo de la primera serie directa su máximo fue de 83,3 ms. Las medidas excluyen los turnos interrumpidos. Tampoco capturan todos los costos del ciclo explícito, como los envíos de Java, la preparación de mensajes o las rondas que ejecuta el asesor.

La tabla compara R3 (grafo con reserva) con R0 (Java automático sin reserva). Para comprobar si un valor aislado cambia el veredicto, se recalculó la diferencia de p95 retirando una misma vuelta de ambas rutas, una vez por cada vuelta. El rango describe sensibilidad a la muestra. Las 30 variantes comparten datos y no constituyen 30 ensayos independientes.

| Caso | Previos | Δ p95 en ms | Rango al retirar una vuelta, ms | Veces por encima de 500 ms |
|---|---:|---:|---:|---:|
| FAQ | 0 | −2.969,5 | −3.214,1 a +21,8 | 0 de 30 |
| FAQ | 100 | +579,9 | −98,9 a +1.360,8 | 28 de 30 |
| Pedido | 0 | +1.627,1 | +1.272,8 a +1.796,5 | 30 de 30 |
| Pedido | 100 | −1.072,1 | −1.627,7 a −422,6 | 0 de 30 |

**El pedido sin historial merece prioridad.** El exceso se mantiene al retirar cualquiera de las vueltas y ocurre en una conversación sin 100 turnos que renovar. La renovación masiva por sí sola no explica ese resultado. En FAQ con historial, la evaluación frente al umbral sí cambia al quitar dos vueltas concretas, una por vez.

### Qué ocurrió en las filas que determinan el p95

Con 29 o 30 tiempos válidos el p95 por rango más cercano toma la segunda observación más lenta. Cada línea de esta tabla corresponde a una observación real. Sumar percentiles de componentes separados daría un resultado distinto.

| Caso | Ruta y vuelta | Total, ms | Canal, ms | Admisión, ms | Cierre, ms | Sin desglosar, ms |
|---|---|---:|---:|---:|---:|---:|
| Pedido sin historial | R0 · 21 | 2.766,7 | — | — | 1.570,7 | 1.196,0 |
| Pedido sin historial | R3 · 19 | 4.393,8 | 74,4 | 98,5 | 3.679,0 | 541,8 |
| FAQ con 100 turnos | R0 · 21 | 3.045,5 | — | — | 359,3 | 2.686,2 |
| FAQ con 100 turnos | R3 · 28 | 3.625,4 | 65,7 | 100,0 | 756,6 | 2.703,0 |

En el pedido de R3, el cierre representa aproximadamente el 84 % de ese turno. La comparación enfrenta instantes distintos. No permite atribuir los 2.108,3 ms de diferencia entre cierres exclusivamente a `agent_execution`. En FAQ con historial, el tramo sin desglosar supera los 2,6 s en las dos rutas.

## 3. Qué revisar en el banco

Esta tabla describe el código del primer ensayo. Los [cambios y pruebas posteriores](10B-OPTIMIZACIONES.md) se validaron sin bases de datos. Falta repetir la medición integrada.

| Hallazgo verificable | Efecto sobre la interpretación | Cambio propuesto para la repetición |
|---|---|---|
| [Mediciones.historial](../src/test/java/cloud/bigfito/rag/ola10/Mediciones.java#L27) inserta 200 eventos por sesión larga y, con D3, 100 ejecuciones. Los trabajadores preparan, miden y verifican de forma independiente. | Aunque la preparación quede fuera del reloj de su turno, puede coincidir con la medición de otro. Solo en la serie aislada hubo 288 preparaciones largas, equivalentes a 57.600 eventos y 14.400 ejecuciones previas. | Preparar todas las sesiones de una vuelta antes de medir. Esperar a que termine el grupo completo antes de comprobar los resultados. Registrar la carga en cada fase. |
| [El asesor](../src/main/java/cloud/bigfito/rag/repository/memoria/MongoSessionRepository.java#L340) puede renovar los eventos al guardar la pregunta. [El cierre](../src/test/java/cloud/bigfito/rag/ola10/Atlas10B.java#L246) calcula otra caducidad y vuelve a actualizar el historial. | Con 100 turnos, hasta 200 eventos previos pueden participar en ambas renovaciones. `renovados` cuenta ejecuciones con la fecha final, no documentos efectivamente modificados ni escrituras físicas. | Registrar coincidencias y modificaciones de cada actualización, tiempos y reintentos. Ensayar una caducidad compartida solo si conserva los 30 días desde el último mensaje y la recuperación tras una caída. |
| El cierre cuenta dos veces las preguntas incluso cuando el asesor ya guardó exactamente una. También lee la sesión y escribe los eventos y la sesión dentro de una transacción. | Hay trabajo adicional incluso cuando el historial está vacío. La medición agrupa las operaciones y la confirmación. | Medir primero cada llamada y el commit. Probar un solo conteo en el camino con una pregunta existente. Mantener detección de duplicados, versión y atomicidad. |
| [El cronómetro](../src/test/java/cloud/bigfito/rag/ola10/EnsayoGrafo.java#L23) mezcla apertura del ámbito de memoria con WSS. El ciclo Java y el del grafo no tienen exactamente el mismo final de medición. | En R3 el total incluye el acuse y la impresión de traza. En R0 termina al volver del cierre. La rama de pedido del grafo también verifica la repetición del paso durante la medición. | Terminar ambas medidas funcionales al confirmar el cierre. Medir el acuse aparte y mover trazas y comprobaciones de repetición fuera de la sección cronometrada. |
| [El banco](../src/test/java/cloud/bigfito/rag/ola10/Mediciones.java#L67) asigna los tiempos al regresar del turno. Los errores previos al retorno dejan ceros. La primera interrupción perdió las filas en curso. | No se conoce la latencia de los cortes ni la etapa por colección. Las series cambiaron concurrencia, reintentos y límite de lectura. | Registrar inicio, última fase, tiempo transcurrido y desenlace incluso en excepción, con un identificador sintético. Conservar los mismos límites, concurrencia y versión al comparar. |

## 4. Orden de la siguiente validación

1. **Aislar la búsqueda en Atlas.** En un destino de prueba autorizado y con el mismo corte, empezar con un trabajador, sin historial ni escrituras. Medir ping, lectura por ID, texto, vector con `query.text` e híbrida por separado para FAQ y políticas. Registrar estado de los índices y errores por fase. Si falla el control sin grafo ni reserva, conservar el error y detener el aumento de carga.
2. **Aislar el cierre.** Con búsqueda fijada, comparar R0 con R2 y R1 con R3. Mantener separados guardado de pregunta, actualizaciones de caducidad de eventos y ejecuciones, confirmación de la transacción y verificación posterior. Registrar el tiempo de espera de conexión, número de intentos, documentos modificados y marcas UTC. Incluir un corte de confirmación incierta y comprobar la deduplicación después del reinicio.
3. **Repetir la matriz completa.** Separar preparación, medición y verificación. Usar primero un trabajador y luego cuatro si el control es estable. En cada nivel alternar las rutas con el mismo proveedor simulado, separar el arranque y cinco calentamientos y completar al menos 30 intentos medidos por combinación. Conservar las series de métricas por minuto y los conteos de embeddings disponibles sin almacenar contenido ni credenciales.
4. **Resolver las decisiones por separado.** Mantener los [criterios originales](PRUEBAS.md#b12--costo-y-veredicto-independiente) de cero fallos inesperados, 3 s de conexión, 2 s por decisión, 90 s por turno y el objetivo de hasta +500 ms de p95 de R3 frente a R0 en cada escenario. Si solo el ciclo explícito falla tras controlar la búsqueda, revisar D2-B. Si las modificaciones de ejecuciones dominan el cierre, contrastar D3-B con las mismas garantías de consistencia.

**Veredicto.** D2-C queda pendiente de evidencia de rendimiento, con resultados funcionales favorables. D3-C requiere ajustar la medición del cierre y validar la confirmación incierta. La combinación incumplió el criterio de fallos y excedió el presupuesto en dos escenarios. La revisión termina en 10B.

### Reproducción local

Desde la raíz del repositorio, `python.exe -B langgraph/poc/diagnostico_b12.py` reconstruye las [tablas de diagnóstico](evidencia/B12-diagnostico.md) a partir de los CSV archivados. El cálculo comprueba la cobertura de cada combinación, las secuencias y los conteos finales de ejecuciones. No utiliza credenciales ni abre conexiones.
