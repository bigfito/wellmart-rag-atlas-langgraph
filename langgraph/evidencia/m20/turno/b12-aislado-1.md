# 10B · Mediciones de B12

R0 usa el ciclo automático de Spring AI, R1 el ciclo explícito de LangGraph, R2 añade la colección de ejecuciones a R0 y R3 la añade a R1. Admisión incluye la comprobación de titularidad y la reserva. El canal mide la apertura WSS y Grafo acumula la espera de decisiones. Cierre incluye la transacción final. El resto del tiempo incluye el asesor, el proveedor simulado, las herramientas y, en la serie directa, la búsqueda de Atlas.

Cada par indica mediana y p95 en milisegundos. Se usa el rango más cercano para p95. Los tiempos cubren turnos correctos. La preparación del historial y las comprobaciones posteriores quedan fuera de la medición. El arranque es el primer turno de cada combinación. Se muestran por separado los fallos en los cinco calentamientos y los treinta intentos medidos.

| Consulta | Previos | Ruta | Inicio | Fallos cal. | Fallos med. | Total | WSS | Grafo | Admisión | Cierre | Δ p95 vs R0 |
|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | R0 | 982 | 0 | 0 | 795.5 / 810.3 | — | — | — | 299.3 / 305.6 | +0.0 |
| FAQ | 0 | R1 | 864 | 0 | 0 | 855.6 / 865.4 | 48.6 / 53.0 | 7.5 / 11.6 | — | 300.3 / 306.4 | +55.1 |
| FAQ | 0 | R2 | 1003 | 0 | 0 | 998.6 / 1120.4 | — | — | 102.2 / 107.6 | 398.3 / 521.2 | +310.1 |
| FAQ | 0 | R3 | 1074 | 0 | 0 | 1056.3 / 1068.1 | 49.7 / 53.0 | 7.7 / 10.1 | 102.2 / 110.9 | 400.0 / 409.7 | +257.8 |
| FAQ | 100 | R0 | 907 | 0 | 0 | 884.8 / 902.2 | — | — | — | 314.7 / 327.2 | +0.0 |
| FAQ | 100 | R1 | 1211 | 0 | 0 | 941.9 / 964.3 | 48.8 / 53.3 | 7.5 / 10.2 | — | 313.6 / 335.4 | +62.1 |
| FAQ | 100 | R2 | 1112 | 0 | 0 | 1090.5 / 1126.7 | — | — | 102.4 / 105.9 | 417.6 / 432.6 | +224.5 |
| FAQ | 100 | R3 | 1176 | 0 | 0 | 1153.3 / 1348.4 | 49.7 / 52.5 | 8.5 / 12.1 | 102.3 / 146.7 | 420.5 / 449.1 | +446.2 |
| Pedido | 0 | R0 | 1025 | 0 | 0 | 1006.0 / 1149.3 | — | — | — | 299.8 / 336.7 | +0.0 |
| Pedido | 0 | R1 | 898 | 0 | 0 | 873.9 / 884.5 | 48.7 / 55.3 | 11.4 / 14.1 | — | 299.7 / 301.3 | -264.8 |
| Pedido | 0 | R2 | 1267 | 0 | 0 | 1213.2 / 1250.8 | — | — | 102.3 / 109.4 | 399.8 / 408.4 | +101.5 |
| Pedido | 0 | R3 | 1093 | 0 | 0 | 1075.0 / 1155.4 | 49.5 / 53.6 | 11.7 / 13.2 | 102.1 / 107.2 | 397.3 / 428.5 | +6.1 |
| Pedido | 100 | R0 | 1163 | 0 | 0 | 1156.7 / 1192.4 | — | — | — | 313.0 / 323.2 | +0.0 |
| Pedido | 100 | R1 | 979 | 0 | 0 | 962.5 / 1072.8 | 49.0 / 53.1 | 11.6 / 14.1 | — | 316.3 / 326.8 | -119.7 |
| Pedido | 100 | R2 | 1396 | 0 | 0 | 1363.0 / 1392.4 | — | — | 102.1 / 105.3 | 417.6 / 439.4 | +200.0 |
| Pedido | 100 | R3 | 1203 | 0 | 0 | 1169.6 / 1182.8 | 49.2 / 52.6 | 11.9 / 14.0 | 102.4 / 103.3 | 418.8 / 429.0 | -9.7 |

Se completaron correctamente 480 de 480 turnos medidos.

- Máximo observado de `total` en turnos correctos de la serie medida = 1425.1 ms.
- Máximo observado de `tls` en turnos correctos de la serie medida = 56.0 ms.
- Máximo observado de `maxima` en turnos correctos de la serie medida = 3.6 ms.

## Diferencias de p95 en milisegundos

| Consulta | Previos | R1 − R0 | R2 − R0 | R3 − R1 | R3 − R2 | R3 − R0 |
|---|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | +55.1 | +310.1 | +202.7 | -52.3 | +257.8 |
| FAQ | 100 | +62.1 | +224.5 | +384.1 | +221.7 | +446.2 |
| Pedido | 0 | -264.8 | +101.5 | +270.9 | -95.4 | +6.1 |
| Pedido | 100 | -119.7 | +200.0 | +110.0 | -209.6 | -9.7 |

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
| preparar | 480 | 131.23 | 268.73 |
| modelo | 480 | 569.05 | 845.08 |
| herramienta | 120 | 13.62 | 15.11 |
| jdbc | 240 | 13.25 | 15.88 |
| pregunta | 480 | 307.52 | 323.64 |
| ttl_pregunta | 480 | 54.03 | 60.70 |
| commit_pregunta | 480 | 57.48 | 64.76 |
| leer_sesion | 480 | 48.88 | 51.09 |
| terminal | 240 | 49.14 | 51.80 |
| contar | 480 | 49.55 | 51.62 |
| insertar | 480 | 48.82 | 50.62 |
| sesion | 480 | 49.00 | 51.52 |
| ttl_eventos | 480 | 53.95 | 60.46 |
| ttl_ejecuciones | 240 | 51.55 | 57.28 |
| commit | 480 | 56.16 | 65.43 |
| pool | 480 | 0.02 | 0.04 |
| ack | 240 | 0.14 | 0.26 |
| verificar | 480 | 169.04 | 201.95 |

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
