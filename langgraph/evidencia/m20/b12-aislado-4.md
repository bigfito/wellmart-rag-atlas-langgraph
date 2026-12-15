# 10B · Mediciones de B12

R0 usa el ciclo automático de Spring AI, R1 el ciclo explícito de LangGraph, R2 añade la colección de ejecuciones a R0 y R3 la añade a R1. Admisión incluye la comprobación de titularidad y la reserva. El canal mide la apertura WSS y Grafo acumula la espera de decisiones. Cierre incluye la transacción final. El resto del tiempo incluye el asesor, el proveedor simulado, las herramientas y, en la serie directa, la búsqueda de Atlas.

Cada par indica mediana y p95 en milisegundos. Se usa el rango más cercano para p95. Los tiempos cubren turnos correctos. La preparación del historial y las comprobaciones posteriores quedan fuera de la medición. El arranque es el primer turno de cada combinación. Se muestran por separado los fallos en los cinco calentamientos y los treinta intentos medidos.

| Consulta | Previos | Ruta | Inicio | Fallos cal. | Fallos med. | Total | WSS | Grafo | Admisión | Cierre | Δ p95 vs R0 |
|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | R0 | 982 | 0 | 0 | 873.4 / 1195.5 | — | — | — | 292.0 / 330.6 | +0.0 |
| FAQ | 0 | R1 | 1253 | 0 | 0 | 1140.6 / 1297.3 | 49.2 / 54.1 | 7.3 / 10.5 | — | 293.7 / 354.7 | +101.8 |
| FAQ | 0 | R2 | 984 | 0 | 0 | 1035.7 / 1316.2 | — | — | 99.0 / 107.6 | 387.6 / 419.7 | +120.7 |
| FAQ | 0 | R3 | 1166 | 0 | 0 | 1263.1 / 1492.7 | 48.6 / 54.0 | 7.4 / 9.4 | 99.7 / 135.4 | 386.2 / 417.9 | +297.1 |
| FAQ | 100 | R0 | 1240 | 0 | 0 | 1170.9 / 1236.2 | — | — | — | 302.6 / 319.8 | +0.0 |
| FAQ | 100 | R1 | 1623 | 0 | 0 | 1191.2 / 1670.1 | 49.2 / 54.1 | 7.5 / 9.8 | — | 300.9 / 325.5 | +434.0 |
| FAQ | 100 | R2 | 1253 | 0 | 0 | 1310.2 / 1869.7 | — | — | 100.0 / 137.7 | 408.7 / 454.0 | +633.6 |
| FAQ | 100 | R3 | 1233 | 0 | 0 | 1276.3 / 1933.7 | 49.2 / 52.0 | 7.2 / 9.9 | 99.8 / 103.8 | 403.5 / 437.5 | +697.5 |
| Pedido | 0 | R0 | 1413 | 0 | 0 | 1308.5 / 1487.5 | — | — | — | 292.0 / 305.3 | +0.0 |
| Pedido | 0 | R1 | 932 | 0 | 0 | 1176.3 / 1229.4 | 48.8 / 52.6 | 11.9 / 13.9 | — | 292.1 / 298.9 | -258.2 |
| Pedido | 0 | R2 | 1622 | 0 | 0 | 1372.1 / 1728.0 | — | — | 99.6 / 130.8 | 385.7 / 407.2 | +240.5 |
| Pedido | 0 | R3 | 1222 | 0 | 0 | 1221.8 / 1778.4 | 48.7 / 54.0 | 12.3 / 14.1 | 99.6 / 136.3 | 388.1 / 473.5 | +290.9 |
| Pedido | 100 | R0 | 1409 | 0 | 0 | 1409.2 / 1763.0 | — | — | — | 302.9 / 336.3 | +0.0 |
| Pedido | 100 | R1 | 1207 | 0 | 0 | 1232.4 / 1709.5 | 49.1 / 53.1 | 11.8 / 13.8 | — | 304.5 / 386.1 | -53.6 |
| Pedido | 100 | R2 | 1665 | 0 | 0 | 1516.1 / 2098.4 | — | — | 98.8 / 134.9 | 407.3 / 429.2 | +335.3 |
| Pedido | 100 | R3 | 2052 | 0 | 0 | 1303.4 / 1894.6 | 48.1 / 52.7 | 11.4 / 14.3 | 100.2 / 110.8 | 408.4 / 434.4 | +131.6 |

Se completaron correctamente 480 de 480 turnos medidos.

- Máximo observado de `total` en turnos correctos de la serie medida = 2254.1 ms.
- Máximo observado de `tls` en turnos correctos de la serie medida = 55.3 ms.
- Máximo observado de `maxima` en turnos correctos de la serie medida = 3.6 ms.

## Diferencias de p95 en milisegundos

| Consulta | Previos | R1 − R0 | R2 − R0 | R3 − R1 | R3 − R2 | R3 − R0 |
|---|---:|---:|---:|---:|---:|---:|
| FAQ | 0 | +101.8 | +120.7 | +195.3 | +176.4 | +297.1 |
| FAQ | 100 | +434.0 | +633.6 | +263.6 | +64.0 | +697.5 |
| Pedido | 0 | -258.2 | +240.5 | +549.1 | +50.4 | +290.9 |
| Pedido | 100 | -53.6 | +335.3 | +185.1 | -203.8 | +131.6 |

## Presupuesto de la serie

Revisar el exceso de +500 ms en R3 frente a R0 para FAQ con 100 previos.

## Cobertura del banco

Filas finales de las 576 previstas, incluidos arranque y calentamientos: 576.
 Intentos con marcas y sin fila final: 0.
 Combinaciones sin registro: 0.


## Tiempos adicionales en milisegundos

Se incluyen solo turnos correctos con tiempo positivo en la etapa. Las etapas anidadas se solapan y no deben sumarse. El acuse y la verificación quedan fuera del total. El cierre incluye los reintentos.

| Tramo | n | Mediana | p95 |
|---|---:|---:|---:|
| preparar | 480 | 133.96 | 273.81 |
| modelo | 480 | 824.56 | 1292.65 |
| herramienta | 120 | 13.40 | 15.57 |
| jdbc | 240 | 13.14 | 15.55 |
| pregunta | 480 | 511.94 | 942.75 |
| ttl_pregunta | 480 | 52.65 | 63.26 |
| commit_pregunta | 480 | 53.57 | 62.67 |
| leer_sesion | 480 | 47.47 | 51.47 |
| terminal | 240 | 47.64 | 50.29 |
| contar | 480 | 48.07 | 51.04 |
| insertar | 480 | 47.26 | 51.04 |
| sesion | 480 | 47.52 | 52.07 |
| ttl_eventos | 480 | 52.90 | 66.90 |
| ttl_ejecuciones | 240 | 49.83 | 56.65 |
| commit | 480 | 53.43 | 63.54 |
| pool | 480 | 0.02 | 0.05 |
| ack | 240 | 0.13 | 0.24 |
| verificar | 480 | 162.24 | 199.55 |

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
