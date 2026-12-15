# 10B · Mediciones de B12

R0 usa el ciclo automático de Spring AI, R1 el ciclo explícito de LangGraph, R2 añade la colección de ejecuciones a R0 y R3 la añade a R1. Admisión incluye la comprobación de titularidad y la reserva. El canal mide la apertura WSS y Grafo acumula la espera de decisiones. Cierre incluye la transacción final. El resto del tiempo incluye el asesor, el proveedor simulado, las herramientas y, en la serie directa, la búsqueda de Atlas.

Cada par indica mediana y p95 en milisegundos. Se usa el rango más cercano para p95. Los tiempos cubren turnos correctos. La preparación del historial y las comprobaciones posteriores quedan fuera de la medición. El arranque es el primer turno de cada combinación. Se muestran por separado los fallos en los cinco calentamientos y los treinta intentos medidos.

| Consulta | Previos | Ruta | Inicio | Fallos cal. | Fallos med. | Total | WSS | Grafo | Admisión | Cierre | Δ p95 vs R0 |
|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | R0 | 952 | 0 | 0 | 756.4 / 795.4 | — | — | — | 283.9 / 305.2 | +0.0 |
| FAQ | 0 | R1 | 850 | 0 | 0 | 815.4 / 841.5 | 48.3 / 52.7 | 7.2 / 9.3 | — | 284.7 / 297.5 | +46.0 |
| FAQ | 0 | R2 | 958 | 0 | 0 | 947.3 / 986.9 | — | — | 96.8 / 103.5 | 379.0 / 395.1 | +191.4 |
| FAQ | 0 | R3 | 1055 | 0 | 0 | 1001.5 / 1049.4 | 48.8 / 53.0 | 7.3 / 9.6 | 97.2 / 101.6 | 378.0 / 396.6 | +254.0 |
| FAQ | 100 | R0 | 971 | 0 | 0 | 841.4 / 925.1 | — | — | — | 298.1 / 304.5 | +0.0 |
| FAQ | 100 | R1 | 1152 | 0 | 0 | 901.5 / 1004.3 | 48.2 / 53.1 | 7.3 / 9.1 | — | 295.6 / 309.7 | +79.2 |
| FAQ | 100 | R2 | 1052 | 0 | 0 | 1039.3 / 1148.8 | — | — | 97.3 / 103.9 | 396.6 / 417.0 | +223.8 |
| FAQ | 100 | R3 | 1150 | 0 | 0 | 1102.8 / 1178.6 | 48.4 / 53.3 | 7.2 / 8.4 | 97.0 / 102.1 | 401.1 / 428.4 | +253.5 |
| Pedido | 0 | R0 | 975 | 0 | 0 | 953.5 / 1010.0 | — | — | — | 282.9 / 297.9 | +0.0 |
| Pedido | 0 | R1 | 873 | 0 | 0 | 830.3 / 866.0 | 48.8 / 53.4 | 10.9 / 13.8 | — | 285.2 / 296.5 | -143.9 |
| Pedido | 0 | R2 | 1255 | 0 | 0 | 1151.7 / 1194.6 | — | — | 96.6 / 100.8 | 380.9 / 393.4 | +184.6 |
| Pedido | 0 | R3 | 1047 | 0 | 0 | 1020.7 / 1062.2 | 48.5 / 53.2 | 11.2 / 13.2 | 97.1 / 101.2 | 378.4 / 391.5 | +52.2 |
| Pedido | 100 | R0 | 1131 | 0 | 0 | 1109.0 / 1172.4 | — | — | — | 295.2 / 311.4 | +0.0 |
| Pedido | 100 | R1 | 968 | 0 | 0 | 928.7 / 1006.9 | 48.2 / 52.5 | 11.2 / 13.5 | — | 299.5 / 320.4 | -165.6 |
| Pedido | 100 | R2 | 1438 | 0 | 0 | 1309.6 / 1386.4 | — | — | 97.6 / 102.2 | 397.6 / 422.1 | +214.0 |
| Pedido | 100 | R3 | 1326 | 0 | 0 | 1111.1 / 1194.3 | 48.9 / 52.3 | 11.4 / 14.5 | 97.6 / 102.3 | 395.5 / 413.5 | +21.8 |

Se completaron correctamente 480 de 480 turnos medidos.

- Máximo observado de `total` en turnos correctos de la serie medida = 1408.1 ms.
- Máximo observado de `tls` en turnos correctos de la serie medida = 56.4 ms.
- Máximo observado de `maxima` en turnos correctos de la serie medida = 3.5 ms.

## Diferencias de p95 en milisegundos

| Consulta | Previos | R1 − R0 | R2 − R0 | R3 − R1 | R3 − R2 | R3 − R0 |
|---|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | +46.0 | +191.4 | +207.9 | +62.5 | +254.0 |
| FAQ | 100 | +79.2 | +223.8 | +174.3 | +29.7 | +253.5 |
| Pedido | 0 | -143.9 | +184.6 | +196.1 | -132.4 | +52.2 |
| Pedido | 100 | -165.6 | +214.0 | +187.4 | -192.1 | +21.8 |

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
| preparar | 480 | 125.83 | 260.87 |
| modelo | 480 | 537.67 | 811.47 |
| herramienta | 120 | 13.26 | 15.61 |
| jdbc | 240 | 12.97 | 15.51 |
| pregunta | 480 | 290.53 | 309.16 |
| ttl_pregunta | 480 | 51.42 | 60.84 |
| commit_pregunta | 480 | 52.01 | 59.97 |
| leer_sesion | 480 | 46.29 | 49.01 |
| terminal | 240 | 46.48 | 48.72 |
| contar | 480 | 46.85 | 49.30 |
| insertar | 480 | 46.23 | 48.41 |
| sesion | 480 | 46.44 | 48.67 |
| ttl_eventos | 480 | 51.69 | 61.05 |
| ttl_ejecuciones | 240 | 48.77 | 55.00 |
| commit | 480 | 52.32 | 60.30 |
| pool | 480 | 0.03 | 0.08 |
| ack | 240 | 0.12 | 0.22 |
| verificar | 480 | 162.93 | 194.93 |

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
