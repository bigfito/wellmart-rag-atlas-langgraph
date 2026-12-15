# 10B · Mediciones de B12

R0 usa el ciclo automático de Spring AI, R1 el ciclo explícito de LangGraph, R2 añade la colección de ejecuciones a R0 y R3 la añade a R1. Admisión incluye la comprobación de titularidad y la reserva. El canal mide la apertura WSS y Grafo acumula la espera de decisiones. Cierre incluye la transacción final. El resto del tiempo incluye el asesor, el proveedor simulado, las herramientas y, en la serie directa, la búsqueda de Atlas.

Cada par indica mediana y p95 en milisegundos. Se usa el rango más cercano para p95. Los tiempos cubren turnos correctos. La preparación del historial y las comprobaciones posteriores quedan fuera de la medición. El arranque es el primer turno de cada combinación. Se muestran por separado los fallos en los cinco calentamientos y los treinta intentos medidos.

| Consulta | Previos | Ruta | Inicio | Fallos cal. | Fallos med. | Total | WSS | Grafo | Admisión | Cierre | Δ p95 vs R0 |
|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | R0 | 1154 | 0 | 0 | 951.0 / 968.1 | — | — | — | 284.4 / 288.6 | +0.0 |
| FAQ | 0 | R1 | 1054 | 0 | 0 | 1014.3 / 1230.9 | 49.8 / 51.6 | 8.3 / 11.7 | — | 285.3 / 297.0 | +262.8 |
| FAQ | 0 | R2 | 1165 | 0 | 0 | 1146.7 / 1181.7 | — | — | 97.2 / 100.1 | 379.6 / 389.2 | +213.5 |
| FAQ | 0 | R3 | 1229 | 0 | 0 | 1207.5 / 1429.3 | 48.9 / 52.4 | 9.1 / 10.6 | 97.7 / 102.4 | 379.2 / 402.1 | +461.1 |
| FAQ | 100 | R0 | 1059 | 0 | 0 | 1035.5 / 1090.3 | — | — | — | 298.4 / 321.2 | +0.0 |
| FAQ | 100 | R1 | 1311 | 0 | 0 | 1097.6 / 1127.4 | 49.4 / 55.0 | 8.3 / 11.0 | — | 298.8 / 307.1 | +37.1 |
| FAQ | 100 | R2 | 1267 | 0 | 0 | 1230.6 / 1302.9 | — | — | 97.2 / 99.9 | 397.1 / 425.1 | +212.6 |
| FAQ | 100 | R3 | 1334 | 0 | 0 | 1291.4 / 1301.8 | 48.9 / 54.3 | 8.2 / 10.8 | 97.2 / 99.7 | 396.5 / 411.6 | +211.5 |
| Pedido | 0 | R0 | 1187 | 0 | 0 | 1169.3 / 1244.2 | — | — | — | 286.0 / 296.5 | +0.0 |
| Pedido | 0 | R1 | 1064 | 0 | 0 | 1036.3 / 1105.0 | 49.5 / 55.2 | 12.8 / 14.9 | — | 285.7 / 291.3 | -139.2 |
| Pedido | 0 | R2 | 1442 | 0 | 0 | 1350.8 / 1473.7 | — | — | 97.5 / 102.2 | 379.3 / 386.3 | +229.6 |
| Pedido | 0 | R3 | 1241 | 0 | 0 | 1223.0 / 1438.6 | 49.3 / 52.6 | 12.6 / 15.1 | 97.6 / 100.1 | 378.6 / 385.8 | +194.4 |
| Pedido | 100 | R0 | 1320 | 0 | 0 | 1302.6 / 1448.8 | — | — | — | 300.6 / 311.2 | +0.0 |
| Pedido | 100 | R1 | 1139 | 0 | 0 | 1120.6 / 1156.5 | 48.7 / 52.1 | 12.6 / 15.0 | — | 298.0 / 316.1 | -292.4 |
| Pedido | 100 | R2 | 1530 | 0 | 0 | 1496.4 / 1517.4 | — | — | 97.7 / 100.7 | 398.8 / 409.6 | +68.6 |
| Pedido | 100 | R3 | 1386 | 0 | 0 | 1311.2 / 1467.2 | 49.3 / 53.8 | 12.2 / 15.4 | 97.2 / 100.6 | 397.2 / 413.3 | +18.3 |

Se completaron correctamente 480 de 480 turnos medidos.

- Máximo observado de `total` en turnos correctos de la serie medida = 2495.7 ms.
- Máximo observado de `tls` en turnos correctos de la serie medida = 56.1 ms.
- Máximo observado de `maxima` en turnos correctos de la serie medida = 3.6 ms.

## Diferencias de p95 en milisegundos

| Consulta | Previos | R1 − R0 | R2 − R0 | R3 − R1 | R3 − R2 | R3 − R0 |
|---|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | +262.8 | +213.5 | +198.4 | +247.6 | +461.1 |
| FAQ | 100 | +37.1 | +212.6 | +174.4 | -1.1 | +211.5 |
| Pedido | 0 | -139.2 | +229.6 | +333.6 | -35.1 | +194.4 |
| Pedido | 100 | -292.4 | +68.6 | +310.7 | -50.3 | +18.3 |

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
| preparar | 480 | 118.27 | 258.62 |
| busqueda | 480 | 195.38 | 228.44 |
| faq | 480 | 97.29 | 114.65 |
| policy | 480 | 96.75 | 115.94 |
| modelo | 480 | 540.71 | 801.88 |
| herramienta | 120 | 13.66 | 15.92 |
| jdbc | 240 | 13.33 | 15.65 |
| pregunta | 480 | 292.93 | 308.98 |
| ttl_pregunta | 480 | 51.64 | 60.24 |
| commit_pregunta | 480 | 54.26 | 61.95 |
| leer_sesion | 480 | 46.50 | 48.32 |
| terminal | 240 | 46.71 | 48.58 |
| contar | 480 | 47.11 | 48.58 |
| insertar | 480 | 46.38 | 48.63 |
| sesion | 480 | 46.59 | 48.42 |
| ttl_eventos | 480 | 51.56 | 58.80 |
| ttl_ejecuciones | 240 | 49.10 | 51.59 |
| commit | 480 | 52.96 | 61.45 |
| pool | 480 | 0.02 | 0.04 |
| ack | 240 | 0.15 | 0.26 |
| verificar | 480 | 160.41 | 192.98 |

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
