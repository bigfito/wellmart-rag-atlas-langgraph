# 10B · Mediciones de B12

R0 usa el ciclo automático de Spring AI, R1 el ciclo explícito de LangGraph, R2 añade la colección de ejecuciones a R0 y R3 la añade a R1. Admisión incluye la comprobación de titularidad y la reserva. El canal mide la apertura WSS y Grafo acumula la espera de decisiones. Cierre incluye la transacción final. El resto del tiempo incluye el asesor, el proveedor simulado, las herramientas y, en la serie directa, la búsqueda de Atlas.

Cada par indica mediana y p95 en milisegundos. Se usa el rango más cercano para p95. Los tiempos cubren turnos correctos. La preparación del historial y las comprobaciones posteriores quedan fuera de la medición. El arranque es el primer turno de cada combinación. Se muestran por separado los fallos en los cinco calentamientos y los treinta intentos medidos.

| Consulta | Previos | Ruta | Inicio | Fallos cal. | Fallos med. | Total | WSS | Grafo | Admisión | Cierre | Δ p95 vs R0 |
|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | R0 | 7216 | 0 | 0 | 1250.8 / 5982.7 | — | — | — | 409.0 / 2479.0 | +0.0 |
| FAQ | 0 | R1 | 1880 | 0 | 0 | 1322.9 / 3276.7 | 48.8 / 52.9 | 17.0 / 21.0 | — | 394.0 / 795.4 | -2706.0 |
| FAQ | 0 | R2 | 1411 | 0 | 0 | 1377.5 / 3813.0 | — | — | 103.6 / 260.4 | 502.2 / 1305.2 | -2169.7 |
| FAQ | 0 | R3 | 1098 | 0 | 0 | 1600.6 / 3013.1 | 48.9 / 54.0 | 17.4 / 23.5 | 102.4 / 258.9 | 483.3 / 997.8 | -2969.5 |
| FAQ | 100 | R0 | 1336 | 0 | 0 | 1411.2 / 3045.5 | — | — | — | 358.9 / 661.4 | +0.0 |
| FAQ | 100 | R1 | 2276 | 0 | 0 | 1588.3 / 7602.3 | 49.3 / 54.6 | 16.9 / 23.5 | — | 513.8 / 2319.4 | +4556.8 |
| FAQ | 100 | R2 | 1541 | 0 | 0 | 1742.5 / 5351.5 | — | — | 102.9 / 250.7 | 532.0 / 3998.3 | +2306.0 |
| FAQ | 100 | R3 | 3230 | 0 | 1 | 1777.8 / 3625.4 | 49.2 / 53.0 | 16.9 / 21.0 | 106.0 / 275.1 | 541.6 / 1568.7 | +579.9 |
| Pedido | 0 | R0 | 1273 | 0 | 0 | 1564.4 / 2766.7 | — | — | — | 399.4 / 1132.7 | +0.0 |
| Pedido | 0 | R1 | 1319 | 0 | 0 | 1426.6 / 3056.1 | 49.1 / 54.1 | 23.1 / 30.5 | — | 423.2 / 733.4 | +289.4 |
| Pedido | 0 | R2 | 4991 | 0 | 0 | 1919.9 / 4685.3 | — | — | 117.0 / 1594.4 | 456.3 / 3067.7 | +1918.6 |
| Pedido | 0 | R3 | 1195 | 0 | 0 | 1676.9 / 4393.8 | 48.7 / 53.1 | 23.3 / 31.7 | 105.2 / 904.9 | 479.8 / 1771.0 | +1627.1 |
| Pedido | 100 | R0 | 2063 | 0 | 0 | 1722.0 / 5253.7 | — | — | — | 384.5 / 1285.3 | +0.0 |
| Pedido | 100 | R1 | 1515 | 0 | 0 | 1584.1 / 3334.5 | 49.2 / 53.2 | 21.6 / 33.1 | — | 410.7 / 1215.8 | -1919.1 |
| Pedido | 100 | R2 | 2203 | 0 | 0 | 2220.1 / 7452.9 | — | — | 105.3 / 265.9 | 607.8 / 1831.7 | +2199.3 |
| Pedido | 100 | R3 | 2193 | 0 | 0 | 1671.5 / 4181.6 | 49.4 / 53.7 | 23.3 / 30.6 | 107.0 / 490.2 | 482.5 / 1750.1 | -1072.1 |

Se completaron correctamente 479 de 480 turnos medidos.

- Máximo observado de `total` en turnos correctos de la serie medida = 12854.9 ms.
- Máximo observado de `tls` en turnos correctos de la serie medida = 58.3 ms.
- Máximo observado de `maxima` en turnos correctos de la serie medida = 22.9 ms.

## Diferencias de p95 en milisegundos

| Consulta | Previos | R1 − R0 | R2 − R0 | R3 − R1 | R3 − R2 | R3 − R0 |
|---|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | -2706.0 | -2169.7 | -263.6 | -799.8 | -2969.5 |
| FAQ | 100 | +4556.8 | +2306.0 | -3977.0 | -1726.1 | +579.9 |
| Pedido | 0 | +289.4 | +1918.6 | +1337.7 | -291.5 | +1627.1 |
| Pedido | 100 | -1919.1 | +2199.3 | +847.0 | -3271.4 | -1072.1 |
