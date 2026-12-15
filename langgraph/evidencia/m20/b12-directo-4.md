# 10B · Mediciones de B12

R0 usa el ciclo automático de Spring AI, R1 el ciclo explícito de LangGraph, R2 añade la colección de ejecuciones a R0 y R3 la añade a R1. Admisión incluye la comprobación de titularidad y la reserva. El canal mide la apertura WSS y Grafo acumula la espera de decisiones. Cierre incluye la transacción final. El resto del tiempo incluye el asesor, el proveedor simulado, las herramientas y, en la serie directa, la búsqueda de Atlas.

Cada par indica mediana y p95 en milisegundos. Se usa el rango más cercano para p95. Los tiempos cubren turnos correctos. La preparación del historial y las comprobaciones posteriores quedan fuera de la medición. El arranque es el primer turno de cada combinación. Se muestran por separado los fallos en los cinco calentamientos y los treinta intentos medidos.

| Consulta | Previos | Ruta | Inicio | Fallos cal. | Fallos med. | Total | WSS | Grafo | Admisión | Cierre | Δ p95 vs R0 |
|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | R0 | 1237 | 0 | 0 | 986.9 / 1257.5 | — | — | — | 289.5 / 304.9 | +0.0 |
| FAQ | 0 | R1 | 1456 | 0 | 0 | 1266.5 / 1494.2 | 48.7 / 51.2 | 8.4 / 12.1 | — | 290.0 / 299.1 | +236.7 |
| FAQ | 0 | R2 | 1183 | 0 | 0 | 1190.8 / 1765.3 | — | — | 98.8 / 106.6 | 385.4 / 406.6 | +507.8 |
| FAQ | 0 | R3 | 1335 | 0 | 0 | 1361.7 / 1854.1 | 47.7 / 50.3 | 8.2 / 9.5 | 98.9 / 109.8 | 384.8 / 396.9 | +596.6 |
| FAQ | 100 | R0 | 1246 | 0 | 0 | 1225.7 / 1389.5 | — | — | — | 303.8 / 317.1 | +0.0 |
| FAQ | 100 | R1 | 1855 | 0 | 0 | 1263.3 / 1654.9 | 49.0 / 54.1 | 8.1 / 10.5 | — | 299.3 / 332.0 | +265.5 |
| FAQ | 100 | R2 | 1289 | 0 | 0 | 1354.6 / 2011.6 | — | — | 99.0 / 106.8 | 405.1 / 428.8 | +622.1 |
| FAQ | 100 | R3 | 1389 | 0 | 0 | 1508.1 / 2104.3 | 48.9 / 52.4 | 7.7 / 9.8 | 100.7 / 108.4 | 402.2 / 421.0 | +714.8 |
| Pedido | 0 | R0 | 1558 | 0 | 0 | 1412.2 / 1630.1 | — | — | — | 287.2 / 302.4 | +0.0 |
| Pedido | 0 | R1 | 1094 | 0 | 0 | 1249.5 / 1342.5 | 48.7 / 51.5 | 11.9 / 13.9 | — | 290.0 / 298.8 | -287.6 |
| Pedido | 0 | R2 | 1852 | 0 | 0 | 1480.4 / 1910.7 | — | — | 98.6 / 108.9 | 381.1 / 398.5 | +280.6 |
| Pedido | 0 | R3 | 1339 | 0 | 0 | 1353.7 / 1728.7 | 49.0 / 53.4 | 12.4 / 14.3 | 99.0 / 103.8 | 386.8 / 404.7 | +98.6 |
| Pedido | 100 | R0 | 1619 | 0 | 0 | 1566.9 / 2021.1 | — | — | — | 301.4 / 314.1 | +0.0 |
| Pedido | 100 | R1 | 1218 | 0 | 0 | 1330.5 / 1863.3 | 49.1 / 53.5 | 11.7 / 14.1 | — | 306.9 / 313.0 | -157.8 |
| Pedido | 100 | R2 | 1909 | 0 | 0 | 1577.1 / 2298.8 | — | — | 98.5 / 104.2 | 402.7 / 417.1 | +277.7 |
| Pedido | 100 | R3 | 2304 | 0 | 0 | 1388.8 / 2106.8 | 49.0 / 51.4 | 12.0 / 15.3 | 100.2 / 108.7 | 402.9 / 418.4 | +85.7 |

Se completaron correctamente 480 de 480 turnos medidos.

- Máximo observado de `total` en turnos correctos de la serie medida = 2521.0 ms.
- Máximo observado de `tls` en turnos correctos de la serie medida = 56.0 ms.
- Máximo observado de `maxima` en turnos correctos de la serie medida = 3.4 ms.

## Diferencias de p95 en milisegundos

| Consulta | Previos | R1 − R0 | R2 − R0 | R3 − R1 | R3 − R2 | R3 − R0 |
|---|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | +236.7 | +507.8 | +359.9 | +88.8 | +596.6 |
| FAQ | 100 | +265.5 | +622.1 | +449.3 | +92.7 | +714.8 |
| Pedido | 0 | -287.6 | +280.6 | +386.2 | -182.0 | +98.6 |
| Pedido | 100 | -157.8 | +277.7 | +243.5 | -192.0 | +85.7 |

## Presupuesto de la serie

Revisar el exceso de +500 ms en R3 frente a R0 para FAQ con 0 previos, FAQ con 100 previos.

## Cobertura del banco

Filas finales de las 576 previstas, incluidos arranque y calentamientos: 576.
 Intentos con marcas y sin fila final: 0.
 Combinaciones sin registro: 0.


## Tiempos adicionales en milisegundos

Se incluyen solo turnos correctos con tiempo positivo en la etapa. Las etapas anidadas se solapan y no deben sumarse. El acuse y la verificación quedan fuera del total. El cierre incluye los reintentos.

| Tramo | n | Mediana | p95 |
|---|---:|---:|---:|
| preparar | 480 | 118.62 | 269.24 |
| busqueda | 480 | 205.75 | 268.26 |
| faq | 480 | 102.11 | 124.46 |
| policy | 480 | 102.41 | 127.59 |
| modelo | 480 | 715.61 | 1259.61 |
| herramienta | 120 | 13.39 | 16.15 |
| jdbc | 240 | 13.10 | 15.96 |
| pregunta | 480 | 413.71 | 945.70 |
| ttl_pregunta | 480 | 51.79 | 61.90 |
| commit_pregunta | 480 | 53.17 | 62.02 |
| leer_sesion | 480 | 47.01 | 49.35 |
| terminal | 240 | 47.29 | 49.36 |
| contar | 480 | 47.73 | 49.92 |
| insertar | 480 | 46.99 | 49.25 |
| sesion | 480 | 47.15 | 49.74 |
| ttl_eventos | 480 | 51.99 | 62.18 |
| ttl_ejecuciones | 240 | 49.57 | 56.43 |
| commit | 480 | 53.27 | 62.40 |
| pool | 480 | 0.03 | 0.04 |
| ack | 240 | 0.14 | 0.24 |
| verificar | 480 | 146.10 | 197.25 |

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
