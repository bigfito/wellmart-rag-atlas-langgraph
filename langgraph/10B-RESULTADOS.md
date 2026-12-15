# 10B · Resultado de la prueba de concepto

**15 de diciembre de 2026 · Recomiendo aceptar D2-C y D3-C para la integración de prueba.** El prototipo pasó las verificaciones funcionales de PG1–PG3 y B1–B11. Las cuatro matrices finales de B12 completaron 2 304 turnos sin errores. Las 16 diferencias de p95 entre R3 y R0 cumplieron el presupuesto de +500 ms. El mayor incremento fue **+461,1 ms**, con 38,9 ms de margen. El inicio de 10C–10E queda sujeto a la revisión del usuario.

La referencia de código es `05252f9` con cambios locales identificados en el [registro de ejecución](../docs/implementation/phase-progress.md). Los [criterios de aceptación](PRUEBAS.md) y el [contrato de turno](10A-CONTRATO.md) acotan la prueba. Se usaron MongoDB Atlas M20, el clon PostgreSQL 18.7, Java en Windows y LangGraph en Ubuntu WSL2. El proveedor conversacional fue simulado. La evaluación con un modelo en vivo sigue en 10G.

## Decisiones

| Decisión | Resultado observado | Condición para la siguiente fase |
|---|---|---|
| D2-C · Rondas explícitas en Java bajo control del grafo | Se controló cada llamada al modelo y la autorización de cada herramienta. Con búsqueda real, R1 frente a R0 varió entre −326,4 y +262,8 ms de p95. | Conservar el contexto por turno y el filtro de mensajes. Validar ambos accesos productivos, las citas y la cancelación en la integración. |
| D3-C · Reserva y cierre en `agent_execution` | Se comprobó el propietario único, el rechazo a competidores, el aborto y la recuperación. En las dos matrices directas el incremento de R2 frente a R0 fue de +68,6 a +365,9 ms. | Conservar la transacción y la conciliación por lectura. Revisar la doble renovación del historial antes de cargas mayores. |
| D2-C y D3-C juntas | R3 cumplió en las cuatro combinaciones por matriz. Los 2 304 turnos finales registraron un intento y una confirmación de cierre cada uno. | Revalidar el caso de menor margen con mayor diversidad de consultas y un proveedor real. El umbral corresponde al entorno de pruebas. |

Las diferencias son comparaciones entre percentiles muestrales. Un valor negativo indica que R3 o R1 tuvo menor p95 en esa muestra. Con 30 observaciones por celda, el p95 corresponde a la segunda más lenta. Los valores negativos no garantizan una aceleración permanente.

## B12 · Matrices finales

Cada matriz incluye 16 combinaciones de motor, reserva, consulta e historial. Se separaron el arranque, cinco vueltas de calentamiento y 30 medidas por combinación. En total fueron 1 920 turnos medidos más 384 de arranque y calentamiento. Se alternó el orden de las rutas y se usaron sesiones sintéticas independientes. Los CSV contienen nanosegundos y las tablas expresan milisegundos.

**Diferencia de p95 del turno completo, R3 menos R0**

| Recuperación | Trabajadores | FAQ sin historial | FAQ con 100 | Pedido sin historial | Pedido con 100 |
|---|---:|---:|---:|---:|---:|
| [Fija](evidencia/m20/turno/b12-aislado-1.md) | 1 | +257,8 | +446,2 | +6,1 | −9,7 |
| [Atlas](evidencia/m20/turno/b12-directo-1.md) | 1 | +461,1 | +211,5 | +194,4 | +18,3 |
| [Fija](evidencia/m20/turno/b12-aislado-4.md) | 4 | +254,0 | +253,5 | +52,2 | +21,8 |
| [Atlas](evidencia/m20/turno/b12-directo-4.md) | 4 | +268,9 | +382,9 | +121,4 | +54,8 |

En el caso más cercano al límite, la FAQ sin historial con búsqueda real y un trabajador, los p95 de R0, R1, R2 y R3 fueron 968,1, 1 230,9, 1 181,7 y 1 429,3 ms. Se compararon tiempos sin redondear. En las cuatro matrices, incluidos los arranques, los máximos observados fueron 121,66 ms de apertura WSS, 11,26 ms por decisión y 2 495,74 ms por turno. Los límites eran 3, 2 y 90 segundos, respectivamente.

Cada FAQ utilizó una ronda y ninguna herramienta. Cada pedido utilizó dos rondas y una lectura. En el grafo se registraron secuencias finales 6 y 10 respectivamente. En cada matriz medida se contabilizaron 9 420 comandos con recuperación fija y 10 380 con búsqueda real. La diferencia de 960 corresponde a dos consultas adicionales por turno en los 480 turnos medidos. Los tiempos de las fases anidadas se solapan.

### Efecto del notificador

El [servicio de ejecución](../src/main/java/cloud/bigfito/rag/service/actividad/ServicioEjecucionAgente.java) instala una actividad por turno. El banco anterior omitía esa instalación y todos los hilos obtenían el mismo [notificador predeterminado](../src/main/java/cloud/bigfito/rag/service/actividad/NotificadorActividad.java). El método `enExclusiva` sincroniza sobre el propio notificador al [guardar la pregunta](../src/main/java/cloud/bigfito/rag/service/memoria/TurnoMemoriaSessionService.java). Eso serializaba operaciones de conversaciones distintas en el banco.

En la [primera matriz fija con cuatro trabajadores](evidencia/m20/b12-aislado-4.md) la FAQ con historial excedió el presupuesto en 197,5 ms. La [repetición](evidencia/m20/b12-aislado-4-replica.md) dio +465,2 ms frente a R0. Con [búsqueda real](evidencia/m20/b12-directo-4.md) los incrementos de la FAQ fueron +596,6 y +714,8 ms, y al [repetir](evidencia/m20/b12-directo-4-replica.md) fueron +519,4 y +443,5 ms. Las [dos](evidencia/m20/b12-aislado-1.md) [matrices](evidencia/m20/b12-directo-1.md) con un trabajador ya cumplían antes del ajuste.

La [corrección en Mediciones](../src/test/java/cloud/bigfito/rag/ola10/Mediciones.java) instala un notificador independiente por turno en R0–R3. Dos pruebas verifican la entrada simultánea de cuatro turnos y la restauración del contexto ante un fallo. No se modificó el servicio productivo. Con cuatro trabajadores, el p95 de guardado de la pregunta pasó de 942,75 a 309,16 ms con recuperación fija y de 945,70 a 331,61 ms con búsqueda real. Los lotes se ejecutaron en ventanas distintas, por lo que también puede influir la variación de red o del servidor.

### Volumen, renovación y embeddings

El [inventario previo](evidencia/m20/inventario-previo-b12.json) tenía 52 sesiones, 502 eventos y 255 ejecuciones. Se conservaron las seis matrices de contraste, incluidas dos repeticiones, y las cuatro matrices de la revisión final. Al terminar, el [inventario](evidencia/m20/inventario-final.json) registró 5 812 sesiones, 588 022 eventos, 147 135 ejecuciones y **cero activas**. Los operadores y las memorias de clientes siguieron vacíos.

Con 100 turnos previos, la escritura de la pregunta renovó 200 eventos. El cierre renovó 201 y, con reserva, 100 ejecuciones previas. Las cuatro matrices finales acumularon 230 400 modificaciones de eventos durante la pregunta, 232 704 al cerrar y 57 600 renovaciones de ejecuciones. Son conteos por actualización. El mismo documento puede participar varias veces.

Las [muestras del primario](evidencia/m20/primario-b12.csv) durante las matrices finales registraron entre 0,98 % y 15,19 % de espera normalizada de E/S y cola global en cero. Las medianas de ping por matriz estuvieron entre 47,45 y 49,59 ms. Las dos matrices directas finales emitieron 2 304 consultas híbridas con texto para AutoEmbed, incluidos arranques y calentamientos. Se excluyen las sondas, las pruebas funcionales y los ensayos de contraste. La telemetría de proceso consultada no devolvió el número de tokens facturados. El [consumo de Automated Embedding](https://www.mongodb.com/docs/vector-search/crud-embeddings/automated-embedding/management/) es una medida independiente y no se infiere del número de consultas.

## Cobertura funcional y límites

- **PG1–PG3.** El [estado previo](evidencia/m20/docker-antes.json) y el [relevo](evidencia/m20/docker-clon.json) acreditan que los tres servicios de `mongodb-search` se detuvieron antes del arranque del clon. Java rechazó destinos y roles incorrectos, confirmó las seis vistas y verificó pedido propio y ajeno y precio. La firma agregada de datos y esquema fue `6f6124f7220cae3164104d052afbc6334ec834c11e07f307eacf5886e67e4db6` al inicio y al final. El clon se detuvo a las 04:54:18, hora de Ciudad de México. Los tres servicios [volvieron a estar sanos](evidencia/m20/docker-restaurado.json), sin solapamiento.
- **B1–B4.** Los [controles de Atlas y del canal](10B-M20.md) verificaron los dos lados del umbral, las respuestas sin respaldo, la búsqueda semántica e híbrida, la exclusión de la política vencida y la cita de FAQ. Se probó el rechazo de la versión anterior y de una identidad TLS inválida. La repetición de un paso se ensayó en el despachador Java.
- **B5–B7.** `run grafo` y `run historial` finalizaron con `RUN_OK`. El [ensayo](../src/test/java/cloud/bigfito/rag/ola10/EnsayoGrafo.java) comprobó el orden de validación, cupos, cancelación, consulta ajena y repetición sin segunda lectura. El pedido con 100 turnos previos conservó el contexto y dejó 202 eventos.
- **B8–B11.** `run persistencia` y los dos cortes de Python terminaron correctamente. Se verificaron colisiones de admisión, rechazo al propietario anterior, un desenlace por turno, abortos y reinicio tras reserva, pregunta, herramienta y commit. El control con confirmación ambigua simula la señal en la aplicación sobre transacciones de Atlas. Las entradas de formulario y SSE usan adaptadores de prueba. Quedan para 10E y 10F la integración productiva y la comprobación de la transmisión completa.

## Cierre de Atlas

El M10 se creó a la 01:17:26 de Ciudad de México del 15 de diciembre de 2026 y la actualización a M20 terminó a las 03:20:06. Terraform inició la baja a las 04:55:02 y devolvió `DESTROY_OK`. A las 04:59:24, `terraform state list` terminó con código 0 y cero recursos, el vínculo local ya se había retirado y el conector de Atlas confirmó cero clústeres en el proyecto de pruebas. El tiempo desde la creación hasta la comprobación fue de **3 h 41 min 58 s**.

Se retiraron el clúster, dos usuarios de base de datos, el rol de aplicación y la regla de red del ensayo. Permanecen el proyecto de Atlas y su cuenta de servicio. El PostgreSQL de ensayo conserva el volumen y está detenido. El origen de MongoDB quedó fuera de todas estas operaciones.

## Reproducción y revisión

Se ejecutaron 55 pruebas locales. Los [comandos](10B-M20.md#reproducción-local) cubren el operador, Terraform, corpus, banco Java, lanzador y grafo. Para regenerar cualquier tabla final desde la raíz, sustituir el archivo del ejemplo por el de la matriz elegida. Los archivos `.fases` y `.ping.txt` adyacentes conservan marcas de etapa e intentos de red sin datos de clientes.

```powershell
python.exe -B langgraph/poc/resultados.py langgraph/evidencia/m20/turno/b12-directo-4.csv
```

Las cuatro matrices finales se reconstruyeron a partir de los CSV. Se cotejaron 576 claves distintas y 576 cierres de diario por archivo, 30 pings, número de rondas y lecturas, intentos, confirmaciones y renovaciones. Las pruebas en vivo requieren otro despliegue autorizado si se retoman tras la baja.

## Trabajo posterior a la revisión

Estimo **11–17 jornadas-persona** de esfuerzo pendiente. El cálculo conserva 2 para el grafo de 10C, 4–6 para los servicios de 10D, 2–3 para las pruebas de 10E y 1–2 para integrar y ensayar la reversión en 10F. Añado 1–2 para evaluación en vivo y RF-41 en 10G y 1–2 para documentación y entrega en 10H. Las fases 10C, 10D y 10E admiten trabajo paralelo. El aprovisionamiento, autorizaciones y espera de proveedores quedan fuera del cálculo.

La revisión debe decidir si se mantienen D2-C y D3-C y si se habilitan 10C–10E. Los siguientes ensayos deberán conservar el notificador por turno, verificar la renovación del historial y medir las dos rutas completas con el proveedor real.
