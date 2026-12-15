# 10B · Mediciones de B12

R0 usa el ciclo automático de Spring AI, R1 el ciclo explícito de LangGraph, R2 añade la colección de ejecuciones a R0 y R3 la añade a R1. Admisión incluye la comprobación de titularidad y la reserva. El canal mide la apertura WSS y Grafo acumula la espera de decisiones. Cierre incluye la transacción final. El resto del tiempo incluye el asesor, el proveedor simulado, las herramientas y, en la serie directa, la búsqueda de Atlas.

Cada par indica mediana y p95 en milisegundos. Se usa el rango más cercano para p95. Los tiempos cubren turnos correctos. La preparación del historial y las comprobaciones posteriores quedan fuera de la medición. El arranque es el primer turno de cada combinación. Se muestran por separado los fallos en los cinco calentamientos y los treinta intentos medidos.

| Consulta | Previos | Ruta | Inicio | Fallos cal. | Fallos med. | Total | WSS | Grafo | Admisión | Cierre | Δ p95 vs R0 |
|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | R0 | 1182 | 0 | 0 | 970.2 / 1133.9 | — | — | — | 289.2 / 372.0 | +0.0 |
| FAQ | 0 | R1 | 1022 | 0 | 0 | 1013.8 / 1206.9 | 49.4 / 53.0 | 8.2 / 10.7 | — | 285.9 / 365.2 | +73.0 |
| FAQ | 0 | R2 | 1178 | 0 | 0 | 1157.8 / 1213.2 | — | — | 99.9 / 103.5 | 385.4 / 430.4 | +79.3 |
| FAQ | 0 | R3 | 1233 | 0 | 0 | 1220.2 / 1402.8 | 49.2 / 51.9 | 8.1 / 9.5 | 98.9 / 123.0 | 385.4 / 395.6 | +268.9 |
| FAQ | 100 | R0 | 1084 | 0 | 0 | 1061.8 / 1178.6 | — | — | — | 304.0 / 351.2 | +0.0 |
| FAQ | 100 | R1 | 1352 | 0 | 0 | 1120.3 / 1297.2 | 48.5 / 52.7 | 8.4 / 10.2 | — | 303.0 / 363.7 | +118.6 |
| FAQ | 100 | R2 | 1263 | 0 | 0 | 1252.0 / 1483.1 | — | — | 99.4 / 108.3 | 403.0 / 492.3 | +304.5 |
| FAQ | 100 | R3 | 1346 | 0 | 0 | 1309.3 / 1561.5 | 49.1 / 51.3 | 8.4 / 12.0 | 98.5 / 103.6 | 401.6 / 498.5 | +382.9 |
| Pedido | 0 | R0 | 1173 | 0 | 0 | 1167.1 / 1299.2 | — | — | — | 286.0 / 304.5 | +0.0 |
| Pedido | 0 | R1 | 1089 | 0 | 0 | 1043.2 / 1228.1 | 48.6 / 51.8 | 12.5 / 14.3 | — | 290.2 / 376.4 | -71.1 |
| Pedido | 0 | R2 | 1494 | 0 | 0 | 1363.4 / 1665.1 | — | — | 99.1 / 108.6 | 386.3 / 428.7 | +365.9 |
| Pedido | 0 | R3 | 1264 | 0 | 0 | 1237.0 / 1420.6 | 49.7 / 53.9 | 11.8 / 14.6 | 98.8 / 106.2 | 385.8 / 439.6 | +121.4 |
| Pedido | 100 | R0 | 1314 | 0 | 0 | 1320.5 / 1538.9 | — | — | — | 302.8 / 314.0 | +0.0 |
| Pedido | 100 | R1 | 1163 | 0 | 0 | 1132.0 / 1212.5 | 49.0 / 53.8 | 12.9 / 14.3 | — | 301.8 / 361.3 | -326.4 |
| Pedido | 100 | R2 | 1577 | 0 | 0 | 1522.3 / 1691.9 | — | — | 98.8 / 104.4 | 406.6 / 437.4 | +153.0 |
| Pedido | 100 | R3 | 1523 | 0 | 0 | 1326.7 / 1593.6 | 48.7 / 53.1 | 12.3 / 14.0 | 97.5 / 103.2 | 400.2 / 464.5 | +54.8 |

Se completaron correctamente 480 de 480 turnos medidos.

- Máximo observado de `total` en turnos correctos de la serie medida = 1778.8 ms.
- Máximo observado de `tls` en turnos correctos de la serie medida = 59.4 ms.
- Máximo observado de `maxima` en turnos correctos de la serie medida = 3.5 ms.

## Diferencias de p95 en milisegundos

| Consulta | Previos | R1 − R0 | R2 − R0 | R3 − R1 | R3 − R2 | R3 − R0 |
|---|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | +73.0 | +79.3 | +195.9 | +189.6 | +268.9 |
| FAQ | 100 | +118.6 | +304.5 | +264.3 | +78.4 | +382.9 |
| Pedido | 0 | -71.1 | +365.9 | +192.5 | -244.5 | +121.4 |
| Pedido | 100 | -326.4 | +153.0 | +381.2 | -98.3 | +54.8 |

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
| preparar | 480 | 122.83 | 265.88 |
| busqueda | 480 | 196.24 | 238.58 |
| faq | 480 | 97.26 | 117.23 |
| policy | 480 | 96.98 | 124.14 |
| modelo | 480 | 547.59 | 816.71 |
| herramienta | 120 | 13.44 | 15.97 |
| jdbc | 240 | 13.27 | 15.67 |
| pregunta | 480 | 292.28 | 331.61 |
| ttl_pregunta | 480 | 51.70 | 65.40 |
| commit_pregunta | 480 | 52.44 | 62.73 |
| leer_sesion | 480 | 47.14 | 50.45 |
| terminal | 240 | 47.34 | 49.66 |
| contar | 480 | 47.71 | 51.65 |
| insertar | 480 | 47.10 | 50.99 |
| sesion | 480 | 47.22 | 49.32 |
| ttl_eventos | 480 | 52.25 | 65.90 |
| ttl_ejecuciones | 240 | 49.00 | 57.44 |
| commit | 480 | 52.80 | 63.43 |
| pool | 480 | 0.02 | 0.04 |
| ack | 240 | 0.13 | 0.24 |
| verificar | 480 | 168.72 | 196.14 |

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
