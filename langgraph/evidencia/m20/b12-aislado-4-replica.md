# 10B · Mediciones de B12

R0 usa el ciclo automático de Spring AI, R1 el ciclo explícito de LangGraph, R2 añade la colección de ejecuciones a R0 y R3 la añade a R1. Admisión incluye la comprobación de titularidad y la reserva. El canal mide la apertura WSS y Grafo acumula la espera de decisiones. Cierre incluye la transacción final. El resto del tiempo incluye el asesor, el proveedor simulado, las herramientas y, en la serie directa, la búsqueda de Atlas.

Cada par indica mediana y p95 en milisegundos. Se usa el rango más cercano para p95. Los tiempos cubren turnos correctos. La preparación del historial y las comprobaciones posteriores quedan fuera de la medición. El arranque es el primer turno de cada combinación. Se muestran por separado los fallos en los cinco calentamientos y los treinta intentos medidos.

| Consulta | Previos | Ruta | Inicio | Fallos cal. | Fallos med. | Total | WSS | Grafo | Admisión | Cierre | Δ p95 vs R0 |
|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | R0 | 955 | 0 | 0 | 881.4 / 1180.3 | — | — | — | 294.9 / 309.5 | +0.0 |
| FAQ | 0 | R1 | 1254 | 0 | 0 | 1121.8 / 1284.9 | 48.9 / 52.4 | 7.6 / 10.0 | — | 295.2 / 354.3 | +104.5 |
| FAQ | 0 | R2 | 985 | 0 | 0 | 1061.4 / 1302.4 | — | — | 99.9 / 105.7 | 391.8 / 403.0 | +122.1 |
| FAQ | 0 | R3 | 1179 | 0 | 0 | 1228.6 / 1477.9 | 48.9 / 52.7 | 7.4 / 10.0 | 100.2 / 115.8 | 390.1 / 394.8 | +297.5 |
| FAQ | 100 | R0 | 1260 | 0 | 0 | 1201.7 / 1453.6 | — | — | — | 305.7 / 343.3 | +0.0 |
| FAQ | 100 | R1 | 1584 | 0 | 0 | 1195.1 / 1443.7 | 49.0 / 53.2 | 7.2 / 8.9 | — | 304.1 / 342.0 | -9.9 |
| FAQ | 100 | R2 | 1211 | 0 | 0 | 1305.3 / 1857.0 | — | — | 100.4 / 104.7 | 409.7 / 432.3 | +403.3 |
| FAQ | 100 | R3 | 1225 | 0 | 0 | 1279.7 / 1918.9 | 48.7 / 53.2 | 7.7 / 11.0 | 100.0 / 109.5 | 407.2 / 426.8 | +465.2 |
| Pedido | 0 | R0 | 1391 | 0 | 0 | 1361.9 / 1524.3 | — | — | — | 292.1 / 300.2 | +0.0 |
| Pedido | 0 | R1 | 953 | 0 | 0 | 1178.6 / 1224.9 | 49.1 / 53.6 | 11.2 / 14.8 | — | 293.6 / 305.9 | -299.4 |
| Pedido | 0 | R2 | 1590 | 0 | 0 | 1383.4 / 1700.3 | — | — | 99.8 / 103.8 | 390.6 / 404.4 | +176.0 |
| Pedido | 0 | R3 | 1182 | 0 | 0 | 1235.2 / 1790.5 | 49.3 / 52.0 | 11.8 / 12.9 | 100.7 / 106.5 | 390.1 / 411.9 | +266.3 |
| Pedido | 100 | R0 | 1420 | 0 | 0 | 1417.1 / 1796.2 | — | — | — | 305.4 / 352.5 | +0.0 |
| Pedido | 100 | R1 | 1194 | 0 | 0 | 1235.6 / 1699.3 | 48.7 / 53.2 | 11.1 / 14.9 | — | 303.4 / 313.7 | -96.9 |
| Pedido | 100 | R2 | 1698 | 0 | 0 | 1474.0 / 2033.2 | — | — | 100.1 / 103.4 | 405.2 / 414.8 | +237.0 |
| Pedido | 100 | R3 | 2023 | 0 | 0 | 1302.4 / 1904.3 | 49.3 / 53.6 | 11.2 / 14.2 | 100.3 / 103.3 | 405.3 / 428.6 | +108.1 |

Se completaron correctamente 480 de 480 turnos medidos.

- Máximo observado de `total` en turnos correctos de la serie medida = 2213.8 ms.
- Máximo observado de `tls` en turnos correctos de la serie medida = 54.6 ms.
- Máximo observado de `maxima` en turnos correctos de la serie medida = 3.5 ms.

## Diferencias de p95 en milisegundos

| Consulta | Previos | R1 − R0 | R2 − R0 | R3 − R1 | R3 − R2 | R3 − R0 |
|---|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | +104.5 | +122.1 | +193.0 | +175.5 | +297.5 |
| FAQ | 100 | -9.9 | +403.3 | +475.2 | +61.9 | +465.2 |
| Pedido | 0 | -299.4 | +176.0 | +565.6 | +90.2 | +266.3 |
| Pedido | 100 | -96.9 | +237.0 | +205.0 | -128.9 | +108.1 |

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
| preparar | 480 | 121.51 | 263.16 |
| modelo | 480 | 819.97 | 1291.87 |
| herramienta | 120 | 13.40 | 15.89 |
| jdbc | 240 | 13.33 | 15.70 |
| pregunta | 480 | 520.73 | 937.33 |
| ttl_pregunta | 480 | 53.02 | 61.51 |
| commit_pregunta | 480 | 53.29 | 61.79 |
| leer_sesion | 480 | 47.77 | 49.31 |
| terminal | 240 | 47.99 | 50.04 |
| contar | 480 | 48.37 | 50.88 |
| insertar | 480 | 47.68 | 49.50 |
| sesion | 480 | 47.89 | 50.48 |
| ttl_eventos | 480 | 53.18 | 62.56 |
| ttl_ejecuciones | 240 | 50.39 | 54.88 |
| commit | 480 | 53.15 | 61.58 |
| pool | 480 | 0.02 | 0.04 |
| ack | 240 | 0.13 | 0.24 |
| verificar | 480 | 150.24 | 199.43 |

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
