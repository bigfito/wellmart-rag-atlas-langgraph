# 10B · Sonda secuencial de Atlas

Cada fila separa el primer intento y excluye cinco calentamientos. La mediana, el p95 y el máximo corresponden a los 30 intentos siguientes. El p95 es la segunda observación más lenta de cada fila. Tiempos en milisegundos.

| Colección | Operación | Inicio | Mediana | p95 | Máximo |
|---|---|---:|---:|---:|---:|
| BASE | PING | 423,04 | 191,69 | 235,50 | 238,07 |
| FAQ | ID | 67,70 | 51,38 | 238,49 | 245,05 |
| FAQ | TEXTO | 88,11 | 193,25 | 271,67 | 304,45 |
| FAQ | VECTOR | 105,24 | 245,36 | 503,64 | 503,66 |
| FAQ | HIBRIDA | 235,31 | 263,80 | 727,32 | 749,30 |
| POLICY | ID | 181,49 | 51,00 | 232,13 | 233,01 |
| POLICY | TEXTO | 70,46 | 181,97 | 309,31 | 745,51 |
| POLICY | VECTOR | 235,04 | 253,70 | 498,97 | 545,52 |
| POLICY | HIBRIDA | 456,54 | 252,08 | 508,10 | 806,52 |

La consulta es fija y las llamadas son secuenciales. El orden de las dos colecciones alterna en cada vuelta. El primer ping puede incluir la conexión inicial. Cada consulta vectorial o híbrida incluye el procesamiento de texto de Atlas. Estos tiempos no aíslan el costo del embedding ni representan un turno de conversación.
