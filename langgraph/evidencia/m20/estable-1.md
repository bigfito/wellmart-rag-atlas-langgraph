# 10B · Sonda secuencial de Atlas

Cada fila separa el primer intento y excluye cinco calentamientos. La mediana, el p95 y el máximo corresponden a los 30 intentos siguientes. El p95 es la segunda observación más lenta de cada fila. Tiempos en milisegundos.

| Colección | Operación | Inicio | Mediana | p95 | Máximo |
|---|---|---:|---:|---:|---:|
| BASE | PING | 307,36 | 47,04 | 48,60 | 53,14 |
| FAQ | ID | 61,15 | 47,43 | 48,75 | 49,44 |
| FAQ | TEXTO | 87,89 | 58,54 | 70,32 | 70,65 |
| FAQ | VECTOR | 116,31 | 95,93 | 120,01 | 241,57 |
| FAQ | HIBRIDA | 130,86 | 107,47 | 129,57 | 129,86 |
| POLICY | ID | 47,65 | 47,59 | 51,87 | 52,63 |
| POLICY | TEXTO | 69,68 | 58,31 | 64,12 | 67,91 |
| POLICY | VECTOR | 108,88 | 99,09 | 110,41 | 116,92 |
| POLICY | HIBRIDA | 126,88 | 110,96 | 123,88 | 132,51 |

La consulta es fija y las llamadas son secuenciales. El orden de las dos colecciones alterna en cada vuelta. El primer ping puede incluir la conexión inicial. Cada consulta vectorial o híbrida incluye el procesamiento de texto de Atlas. Estos tiempos no aíslan el costo del embedding ni representan un turno de conversación.
