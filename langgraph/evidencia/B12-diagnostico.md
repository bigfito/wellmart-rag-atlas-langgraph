# B12 · Diagnóstico de las mediciones archivadas

Tiempos en milisegundos. Las filas con error se cuentan y se excluyen de las latencias. Los ocho turnos detenidos de la primera serie directa no tienen fila en el CSV. Se documentan en el [registro del ensayo](../10B.md).

| Serie | Fase | Filas | Correctas | Fallos registrados |
| --- | ---: | ---: | ---: | ---: |
| Aislada | Inicio | 16 | 16 | 0 |
| Aislada | Calentamiento | 80 | 80 | 0 |
| Aislada | Medición | 480 | 479 | 1 |
| Directa interrumpida | Inicio | 16 | 16 | 0 |
| Directa interrumpida | Calentamiento | 80 | 80 | 0 |
| Directa interrumpida | Medición | 64 | 64 | 0 |
| Segundo arranque directo | Inicio | 16 | 0 | 16 |

## Distribución por tramo

El canal suma apertura WSS y espera acumulada por turno. Admisión solo aplica a R2 y R3. Resto es el total menos los otros tres tramos. Para cada tramo se incluyen solo valores positivos. La serie interrumpida describe únicamente los turnos que completaron la medición.

| Serie | Tramo | n | Mediana | p95 | Máximo |
| --- | ---: | ---: | ---: | ---: | ---: |
| Aislada | total | 479 | 1601,3 | 4039,4 | 12854,9 |
| Aislada | canal | 239 | 69,7 | 79,1 | 83,1 |
| Aislada | admision | 239 | 104,9 | 320,0 | 2364,1 |
| Aislada | cierre | 479 | 467,4 | 1568,7 | 6568,3 |
| Aislada | resto | 479 | 948,8 | 2848,2 | 9309,6 |
| Directa interrumpida | total | 64 | 5878,5 | 13991,8 | 16296,5 |
| Directa interrumpida | canal | 32 | 70,6 | 78,8 | 83,3 |
| Directa interrumpida | admision | 32 | 251,2 | 12392,8 | 12393,0 |
| Directa interrumpida | cierre | 64 | 811,6 | 1468,6 | 1537,3 |
| Directa interrumpida | resto | 64 | 4496,1 | 12156,8 | 13198,5 |

## Sensibilidad de la serie aislada

Cada recálculo omite la misma vuelta en ambas rutas. Se muestran los extremos de los 30 recálculos. El presupuesto de 500 ms se aplica a R3 frente a R0. En R1 y R2 la última columna solo sirve de referencia.

| Caso | Previos | Contraste | Δ p95 | Mínimo | Máximo | Veces > 500 ms |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| FAQ | 0 | R1 − R0 | -2706,0 | -2734,9 | 285,3 | 0 |
| FAQ | 0 | R2 − R0 | -2169,7 | -2458,6 | 821,6 | 2 |
| FAQ | 0 | R3 − R0 | -2969,5 | -3214,1 | 21,8 | 0 |
| FAQ | 100 | R1 − R0 | 4556,8 | 1193,3 | 5337,8 | 30 |
| FAQ | 100 | R2 − R0 | 2306,0 | 1953,4 | 3087,0 | 30 |
| FAQ | 100 | R3 − R0 | 579,9 | -98,9 | 1360,8 | 28 |
| Pedido | 0 | R1 − R0 | 289,4 | 97,0 | 458,8 | 0 |
| Pedido | 0 | R2 − R0 | 1918,6 | 1272,7 | 2088,0 | 30 |
| Pedido | 0 | R3 − R0 | 1627,1 | 1272,8 | 1796,5 | 30 |
| Pedido | 100 | R1 − R0 | -1919,1 | -2442,4 | -1269,7 | 0 |
| Pedido | 100 | R2 − R0 | 2199,3 | -1546,0 | 2848,7 | 28 |
| Pedido | 100 | R3 − R0 | -1072,1 | -1627,7 | -422,6 | 0 |

## Turnos que fijan el p95 de la serie aislada

Se toma la fila situada en el rango ⌈0,95 × n⌉ al ordenar por total. Cada fila conserva sus propios tiempos. La vuelta identifica la iteración del CSV y comienza en cero.

| Caso | Previos | Ruta | n | Vuelta | Total | Canal | Admisión | Cierre | Resto |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| FAQ | 0 | R0 | 30 | 19 | 5982,7 | 0,0 | 0,0 | 2479,0 | 3503,6 |
| FAQ | 0 | R1 | 30 | 20 | 3276,7 | 66,8 | 0,0 | 1257,5 | 1952,5 |
| FAQ | 0 | R2 | 30 | 6 | 3813,0 | 0,0 | 100,1 | 440,4 | 3272,4 |
| FAQ | 0 | R3 | 30 | 19 | 3013,1 | 65,1 | 106,2 | 997,8 | 1844,2 |
| FAQ | 100 | R0 | 30 | 21 | 3045,5 | 0,0 | 0,0 | 359,3 | 2686,2 |
| FAQ | 100 | R1 | 30 | 29 | 7602,3 | 65,5 | 0,0 | 2319,4 | 5217,5 |
| FAQ | 100 | R2 | 30 | 20 | 5351,5 | 0,0 | 246,5 | 3998,3 | 1106,6 |
| FAQ | 100 | R3 | 29 | 28 | 3625,4 | 65,7 | 100,0 | 756,6 | 2703,0 |
| Pedido | 0 | R0 | 30 | 21 | 2766,7 | 0,0 | 0,0 | 1570,7 | 1196,0 |
| Pedido | 0 | R1 | 30 | 28 | 3056,1 | 67,0 | 0,0 | 839,9 | 2149,2 |
| Pedido | 0 | R2 | 30 | 29 | 4685,3 | 0,0 | 521,7 | 756,7 | 3406,8 |
| Pedido | 0 | R3 | 30 | 19 | 4393,8 | 74,4 | 98,5 | 3679,0 | 541,8 |
| Pedido | 100 | R0 | 30 | 9 | 5253,7 | 0,0 | 0,0 | 960,1 | 4293,5 |
| Pedido | 100 | R1 | 30 | 29 | 3334,5 | 83,1 | 0,0 | 356,5 | 2895,0 |
| Pedido | 100 | R2 | 30 | 19 | 7452,9 | 0,0 | 105,6 | 1078,9 | 6268,5 |
| Pedido | 100 | R3 | 30 | 29 | 4181,6 | 70,6 | 244,2 | 469,5 | 3397,3 |

## Concentración de demoras

El p95 conjunto de la serie aislada es 4039,4 ms. Hay 24 turnos en ese valor o por encima. El conjunto agrupa rutas y sirve para localizar episodios de demora.

| Mayor tramo en cada turno | Turnos |
| --- | ---: |
| cierre | 8 |
| resto | 16 |

| Vuelta | Turnos en el grupo lento |
| --- | ---: |
| 9 | 1 |
| 19 | 6 |
| 20 | 4 |
| 21 | 4 |
| 27 | 1 |
| 28 | 3 |
| 29 | 5 |
