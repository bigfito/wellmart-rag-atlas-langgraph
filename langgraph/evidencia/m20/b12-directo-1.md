# 10B · Mediciones de B12

R0 usa el ciclo automático de Spring AI, R1 el ciclo explícito de LangGraph, R2 añade la colección de ejecuciones a R0 y R3 la añade a R1. Admisión incluye la comprobación de titularidad y la reserva. El canal mide la apertura WSS y Grafo acumula la espera de decisiones. Cierre incluye la transacción final. El resto del tiempo incluye el asesor, el proveedor simulado, las herramientas y, en la serie directa, la búsqueda de Atlas.

Cada par indica mediana y p95 en milisegundos. Se usa el rango más cercano para p95. Los tiempos cubren turnos correctos. La preparación del historial y las comprobaciones posteriores quedan fuera de la medición. El arranque es el primer turno de cada combinación. Se muestran por separado los fallos en los cinco calentamientos y los treinta intentos medidos.

| Consulta | Previos | Ruta | Inicio | Fallos cal. | Fallos med. | Total | WSS | Grafo | Admisión | Cierre | Δ p95 vs R0 |
|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | R0 | 1219 | 0 | 0 | 1013.0 / 1096.3 | — | — | — | 299.8 / 306.6 | +0.0 |
| FAQ | 0 | R1 | 1077 | 0 | 0 | 1064.3 / 1206.6 | 49.5 / 52.8 | 8.3 / 11.2 | — | 300.7 / 341.0 | +110.3 |
| FAQ | 0 | R2 | 1226 | 0 | 0 | 1209.1 / 1241.1 | — | — | 102.4 / 104.5 | 400.4 / 404.8 | +144.8 |
| FAQ | 0 | R3 | 1283 | 0 | 0 | 1269.7 / 1286.4 | 49.6 / 52.8 | 8.0 / 10.8 | 102.1 / 104.2 | 400.1 / 405.5 | +190.1 |
| FAQ | 100 | R0 | 1109 | 0 | 0 | 1097.5 / 1133.3 | — | — | — | 312.8 / 334.9 | +0.0 |
| FAQ | 100 | R1 | 1372 | 0 | 0 | 1153.0 / 1234.6 | 48.8 / 53.0 | 8.7 / 12.0 | — | 314.3 / 324.9 | +101.3 |
| FAQ | 100 | R2 | 1382 | 0 | 0 | 1303.9 / 1336.2 | — | — | 102.4 / 105.2 | 416.2 / 437.2 | +202.9 |
| FAQ | 100 | R3 | 1411 | 0 | 0 | 1366.9 / 1386.4 | 49.7 / 53.9 | 8.6 / 12.0 | 102.5 / 112.6 | 420.0 / 437.9 | +253.1 |
| Pedido | 0 | R0 | 1252 | 0 | 0 | 1220.1 / 1259.7 | — | — | — | 301.2 / 304.3 | +0.0 |
| Pedido | 0 | R1 | 1108 | 0 | 0 | 1082.2 / 1105.3 | 48.8 / 53.8 | 12.6 / 14.8 | — | 300.1 / 305.7 | -154.4 |
| Pedido | 0 | R2 | 1505 | 0 | 0 | 1426.9 / 1592.2 | — | — | 102.4 / 105.9 | 400.2 / 409.5 | +332.4 |
| Pedido | 0 | R3 | 1334 | 0 | 0 | 1284.4 / 1434.9 | 48.7 / 53.9 | 12.8 / 15.3 | 102.4 / 105.3 | 399.3 / 416.3 | +175.1 |
| Pedido | 100 | R0 | 1422 | 0 | 0 | 1369.3 / 1690.9 | — | — | — | 315.4 / 330.2 | +0.0 |
| Pedido | 100 | R1 | 1202 | 0 | 0 | 1174.2 / 1293.1 | 49.6 / 53.5 | 12.5 / 15.5 | — | 312.8 / 321.3 | -397.9 |
| Pedido | 100 | R2 | 1610 | 0 | 0 | 1572.3 / 1594.8 | — | — | 102.6 / 104.8 | 417.0 / 431.8 | -96.1 |
| Pedido | 100 | R3 | 1434 | 0 | 0 | 1371.2 / 1506.4 | 48.6 / 53.0 | 12.6 / 14.3 | 102.6 / 105.9 | 417.5 / 442.4 | -184.6 |

Se completaron correctamente 480 de 480 turnos medidos.

- Máximo observado de `total` en turnos correctos de la serie medida = 1732.0 ms.
- Máximo observado de `tls` en turnos correctos de la serie medida = 70.6 ms.
- Máximo observado de `maxima` en turnos correctos de la serie medida = 4.1 ms.

## Diferencias de p95 en milisegundos

| Consulta | Previos | R1 − R0 | R2 − R0 | R3 − R1 | R3 − R2 | R3 − R0 |
|---|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | +110.3 | +144.8 | +79.8 | +45.3 | +190.1 |
| FAQ | 100 | +101.3 | +202.9 | +151.8 | +50.2 | +253.1 |
| Pedido | 0 | -154.4 | +332.4 | +329.6 | -157.3 | +175.1 |
| Pedido | 100 | -397.9 | -96.1 | +213.3 | -88.4 | -184.6 |

## Presupuesto de la serie

Las cuatro comparaciones R3 frente a R0 cumplen el presupuesto de +500 ms.

## Cobertura del banco

Filas finales de las 576 previstas, incluidos arranque y calentamientos: 576.
 Intentos con marcas y sin fila final: 0.
 Combinaciones sin registro: 0.


## Tiempos adicionales en milisegundos

Se incluyen solo turnos correctos con tiempo positivo en la etapa. Las etapas anidadas se solapan y no deben sumarse. El acuse y la verificación quedan fuera del total. El cierre incluye los reintentos.

| Tramo | n | Mediana | p95 |
|---|---:|---:|---:|
| preparar | 480 | 139.00 | 265.49 |
| busqueda | 480 | 207.65 | 231.94 |
| faq | 480 | 103.64 | 120.30 |
| policy | 480 | 102.41 | 121.63 |
| modelo | 480 | 570.47 | 846.01 |
| herramienta | 120 | 13.55 | 17.42 |
| jdbc | 240 | 13.27 | 16.79 |
| pregunta | 480 | 308.09 | 321.24 |
| ttl_pregunta | 480 | 54.14 | 60.64 |
| commit_pregunta | 480 | 56.92 | 63.77 |
| leer_sesion | 480 | 49.06 | 51.31 |
| terminal | 240 | 49.23 | 50.75 |
| contar | 480 | 49.63 | 51.09 |
| insertar | 480 | 48.87 | 50.32 |
| sesion | 480 | 49.14 | 50.57 |
| ttl_eventos | 480 | 54.06 | 60.26 |
| ttl_ejecuciones | 240 | 51.67 | 53.54 |
| commit | 480 | 55.65 | 65.10 |
| pool | 480 | 0.02 | 0.04 |
| ack | 240 | 0.15 | 0.26 |
| verificar | 480 | 168.77 | 203.47 |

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
