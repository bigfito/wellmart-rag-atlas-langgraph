# 10B · Mediciones de B12

R0 usa el ciclo automático de Spring AI, R1 el ciclo explícito de LangGraph, R2 añade la colección de ejecuciones a R0 y R3 la añade a R1. Admisión incluye la comprobación de titularidad y la reserva. El canal mide la apertura WSS y Grafo acumula la espera de decisiones. Cierre incluye la transacción final. El resto del tiempo incluye el asesor, el proveedor simulado, las herramientas y, en la serie directa, la búsqueda de Atlas.

Cada par indica mediana y p95 en milisegundos. Se usa el rango más cercano para p95. Los tiempos cubren turnos correctos. La preparación del historial y las comprobaciones posteriores quedan fuera de la medición. El arranque es el primer turno de cada combinación. Se muestran por separado los fallos en los cinco calentamientos y los treinta intentos medidos.

| Consulta | Previos | Ruta | Inicio | Fallos cal. | Fallos med. | Total | WSS | Grafo | Admisión | Cierre | Δ p95 vs R0 |
|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | R0 | 997 | 0 | 0 | 787.4 / 806.0 | — | — | — | 297.1 / 304.9 | +0.0 |
| FAQ | 0 | R1 | 860 | 0 | 0 | 847.1 / 859.5 | 48.9 / 53.9 | 7.4 / 10.0 | — | 296.9 / 300.5 | +53.5 |
| FAQ | 0 | R2 | 1013 | 0 | 0 | 988.1 / 998.3 | — | — | 100.7 / 102.6 | 394.7 / 403.2 | +192.2 |
| FAQ | 0 | R3 | 1063 | 0 | 0 | 1047.2 / 1080.5 | 49.7 / 54.4 | 7.2 / 10.5 | 101.0 / 111.4 | 394.9 / 400.7 | +274.5 |
| FAQ | 100 | R0 | 901 | 0 | 0 | 874.2 / 1028.0 | — | — | — | 310.9 / 347.9 | +0.0 |
| FAQ | 100 | R1 | 1195 | 0 | 0 | 934.4 / 956.2 | 48.6 / 52.5 | 7.3 / 8.9 | — | 311.4 / 332.0 | -71.9 |
| FAQ | 100 | R2 | 1086 | 0 | 0 | 1077.0 / 1100.0 | — | — | 101.3 / 102.8 | 411.7 / 425.4 | +71.9 |
| FAQ | 100 | R3 | 1164 | 0 | 0 | 1136.2 / 1151.1 | 48.5 / 53.4 | 7.0 / 10.9 | 101.1 / 104.9 | 414.6 / 427.0 | +123.1 |
| Pedido | 0 | R0 | 1012 | 0 | 0 | 998.0 / 1008.2 | — | — | — | 297.0 / 300.7 | +0.0 |
| Pedido | 0 | R1 | 891 | 0 | 0 | 865.7 / 977.5 | 49.6 / 53.2 | 11.2 / 14.1 | — | 297.0 / 343.7 | -30.8 |
| Pedido | 0 | R2 | 1252 | 0 | 0 | 1196.5 / 1223.9 | — | — | 101.1 / 103.4 | 394.2 / 406.6 | +215.7 |
| Pedido | 0 | R3 | 1111 | 0 | 0 | 1067.0 / 1082.3 | 49.5 / 54.9 | 11.9 / 14.5 | 101.2 / 104.2 | 394.4 / 400.8 | +74.0 |
| Pedido | 100 | R0 | 1184 | 0 | 0 | 1140.6 / 1173.6 | — | — | — | 311.2 / 324.7 | +0.0 |
| Pedido | 100 | R1 | 974 | 0 | 0 | 952.9 / 965.0 | 49.3 / 52.5 | 11.1 / 12.4 | — | 312.1 / 319.6 | -208.6 |
| Pedido | 100 | R2 | 1374 | 0 | 0 | 1344.5 / 1498.1 | — | — | 101.2 / 103.3 | 412.5 / 459.5 | +324.4 |
| Pedido | 100 | R3 | 1210 | 0 | 0 | 1156.1 / 1395.4 | 48.6 / 55.4 | 11.4 / 13.4 | 101.6 / 108.8 | 414.3 / 490.7 | +221.8 |

Se completaron correctamente 480 de 480 turnos medidos.

- Máximo observado de `total` en turnos correctos de la serie medida = 1679.9 ms.
- Máximo observado de `tls` en turnos correctos de la serie medida = 55.7 ms.
- Máximo observado de `maxima` en turnos correctos de la serie medida = 3.8 ms.

## Diferencias de p95 en milisegundos

| Consulta | Previos | R1 − R0 | R2 − R0 | R3 − R1 | R3 − R2 | R3 − R0 |
|---|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | +53.5 | +192.2 | +221.0 | +82.3 | +274.5 |
| FAQ | 100 | -71.9 | +71.9 | +194.9 | +51.1 | +123.1 |
| Pedido | 0 | -30.8 | +215.7 | +104.8 | -141.6 | +74.0 |
| Pedido | 100 | -208.6 | +324.4 | +430.5 | -102.6 | +221.8 |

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
| preparar | 480 | 120.61 | 260.41 |
| modelo | 480 | 561.39 | 830.84 |
| herramienta | 120 | 13.52 | 16.26 |
| jdbc | 240 | 13.41 | 16.24 |
| pregunta | 480 | 304.88 | 318.00 |
| ttl_pregunta | 480 | 53.52 | 59.77 |
| commit_pregunta | 480 | 56.37 | 63.76 |
| leer_sesion | 480 | 48.40 | 50.20 |
| terminal | 240 | 48.61 | 50.63 |
| contar | 480 | 49.01 | 50.40 |
| insertar | 480 | 48.26 | 50.02 |
| sesion | 480 | 48.49 | 49.88 |
| ttl_eventos | 480 | 53.52 | 60.89 |
| ttl_ejecuciones | 240 | 50.68 | 56.06 |
| commit | 480 | 55.83 | 64.86 |
| pool | 480 | 0.02 | 0.04 |
| ack | 240 | 0.14 | 0.24 |
| verificar | 480 | 158.55 | 199.04 |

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
