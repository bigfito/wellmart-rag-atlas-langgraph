# 10B · Mediciones de B12

R0 usa el ciclo automático de Spring AI, R1 el ciclo explícito de LangGraph, R2 añade la colección de ejecuciones a R0 y R3 la añade a R1. Admisión incluye la comprobación de titularidad y la reserva. El canal mide la apertura WSS y Grafo acumula la espera de decisiones. Cierre incluye la transacción final. El resto del tiempo incluye el asesor, el proveedor simulado, las herramientas y, en la serie directa, la búsqueda de Atlas.

Cada par indica mediana y p95 en milisegundos. Se usa el rango más cercano para p95. Los tiempos cubren turnos correctos. La preparación del historial y las comprobaciones posteriores quedan fuera de la medición. El arranque es el primer turno de cada combinación. Se muestran por separado los fallos en los cinco calentamientos y los treinta intentos medidos.

| Consulta | Previos | Ruta | Inicio | Fallos cal. | Fallos med. | Total | WSS | Grafo | Admisión | Cierre | Δ p95 vs R0 |
|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | R0 | 1512 | 0 | 0 | 996.4 / 1289.5 | — | — | — | 295.4 / 337.1 | +0.0 |
| FAQ | 0 | R1 | 1549 | 0 | 0 | 1229.0 / 1593.5 | 48.8 / 54.1 | 9.0 / 10.4 | — | 293.1 / 328.1 | +304.0 |
| FAQ | 0 | R2 | 1208 | 0 | 0 | 1189.5 / 1766.2 | — | — | 101.0 / 110.7 | 393.1 / 409.8 | +476.7 |
| FAQ | 0 | R3 | 1300 | 0 | 0 | 1382.2 / 1808.9 | 49.0 / 54.5 | 8.7 / 10.3 | 100.6 / 111.4 | 392.1 / 405.9 | +519.4 |
| FAQ | 100 | R0 | 1111 | 0 | 0 | 1265.7 / 1657.0 | — | — | — | 304.6 / 342.0 | +0.0 |
| FAQ | 100 | R1 | 1822 | 0 | 0 | 1302.2 / 1877.6 | 49.1 / 55.7 | 8.5 / 12.1 | — | 304.1 / 322.0 | +220.6 |
| FAQ | 100 | R2 | 1268 | 0 | 0 | 1440.5 / 2046.9 | — | — | 100.7 / 109.3 | 415.9 / 453.1 | +389.9 |
| FAQ | 100 | R3 | 1529 | 0 | 0 | 1548.8 / 2100.5 | 48.8 / 52.5 | 8.0 / 10.8 | 100.3 / 111.2 | 407.4 / 445.5 | +443.5 |
| Pedido | 0 | R0 | 1341 | 0 | 0 | 1412.5 / 1624.5 | — | — | — | 292.8 / 302.8 | +0.0 |
| Pedido | 0 | R1 | 1346 | 0 | 0 | 1222.7 / 1416.3 | 48.6 / 52.7 | 11.7 / 13.6 | — | 293.2 / 329.3 | -208.2 |
| Pedido | 0 | R2 | 1571 | 0 | 0 | 1511.4 / 1663.1 | — | — | 100.0 / 105.3 | 385.6 / 401.5 | +38.6 |
| Pedido | 0 | R3 | 1271 | 0 | 0 | 1381.0 / 2008.1 | 49.9 / 54.6 | 12.0 / 13.7 | 100.0 / 123.8 | 386.4 / 406.2 | +383.6 |
| Pedido | 100 | R0 | 1675 | 0 | 0 | 1617.5 / 1917.2 | — | — | — | 301.8 / 335.8 | +0.0 |
| Pedido | 100 | R1 | 1172 | 0 | 0 | 1399.5 / 1881.6 | 48.7 / 53.3 | 12.1 / 14.3 | — | 301.6 / 323.7 | -35.6 |
| Pedido | 100 | R2 | 1761 | 0 | 0 | 1590.5 / 2440.3 | — | — | 99.8 / 122.1 | 407.9 / 452.9 | +523.1 |
| Pedido | 100 | R3 | 2285 | 0 | 0 | 1395.8 / 2147.6 | 48.7 / 52.9 | 12.0 / 16.0 | 99.3 / 103.5 | 404.5 / 446.8 | +230.4 |

Se completaron correctamente 480 de 480 turnos medidos.

- Máximo observado de `total` en turnos correctos de la serie medida = 2452.1 ms.
- Máximo observado de `tls` en turnos correctos de la serie medida = 57.4 ms.
- Máximo observado de `maxima` en turnos correctos de la serie medida = 3.6 ms.

## Diferencias de p95 en milisegundos

| Consulta | Previos | R1 − R0 | R2 − R0 | R3 − R1 | R3 − R2 | R3 − R0 |
|---|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | +304.0 | +476.7 | +215.4 | +42.7 | +519.4 |
| FAQ | 100 | +220.6 | +389.9 | +222.9 | +53.6 | +443.5 |
| Pedido | 0 | -208.2 | +38.6 | +591.8 | +345.1 | +383.6 |
| Pedido | 100 | -35.6 | +523.1 | +266.0 | -292.7 | +230.4 |

## Presupuesto de la serie

Revisar el exceso de +500 ms en R3 frente a R0 para FAQ con 0 previos.

## Cobertura del banco

Filas finales de las 576 previstas, incluidos arranque y calentamientos: 576.
 Intentos con marcas y sin fila final: 0.
 Combinaciones sin registro: 0.


## Tiempos adicionales en milisegundos

Se incluyen solo turnos correctos con tiempo positivo en la etapa. Las etapas anidadas se solapan y no deben sumarse. El acuse y la verificación quedan fuera del total. El cierre incluye los reintentos.

| Tramo | n | Mediana | p95 |
|---|---:|---:|---:|
| preparar | 480 | 131.94 | 276.25 |
| busqueda | 480 | 207.10 | 281.69 |
| faq | 480 | 102.14 | 129.66 |
| policy | 480 | 102.12 | 137.38 |
| modelo | 480 | 722.67 | 1266.33 |
| herramienta | 120 | 13.53 | 16.18 |
| jdbc | 240 | 13.32 | 15.94 |
| pregunta | 480 | 429.43 | 955.59 |
| ttl_pregunta | 480 | 51.68 | 64.60 |
| commit_pregunta | 480 | 53.75 | 64.33 |
| leer_sesion | 480 | 47.73 | 50.53 |
| terminal | 240 | 47.95 | 52.07 |
| contar | 480 | 48.32 | 51.27 |
| insertar | 480 | 47.56 | 50.88 |
| sesion | 480 | 47.85 | 50.13 |
| ttl_eventos | 480 | 52.37 | 67.98 |
| ttl_ejecuciones | 240 | 49.34 | 59.20 |
| commit | 480 | 53.52 | 63.61 |
| pool | 480 | 0.03 | 0.06 |
| ack | 240 | 0.14 | 0.23 |
| verificar | 480 | 160.66 | 202.71 |

## Renovación por turno verificado

Medianas de documentos modificados en cada actualización de caducidad. Los cambios de estado de la ejecución actual se contabilizan por separado.

| Ruta | Previos | Pregunta | Eventos al cerrar | Ejecuciones al cerrar |
|---|---:|---:|---:|---:|
| R0 | 0 | 0.0 | 1.0 | 0.0 |
| R0 | 100 | 200.0 | 201.0 | 0.0 |
| R1 | 0 | 0.0 | 1.0 | 0.0 |
| R1 | 100 | 200.0 | 201.0 | 0.0 |
| R2 | 0 | 0.0 | 1.0 | 0.0 |
| R2 | 100 | 200.0 | 201.0 | 100.0 |
| R3 | 0 | 0.0 | 1.0 | 0.0 |
| R3 | 100 | 200.0 | 201.0 | 100.0 |
