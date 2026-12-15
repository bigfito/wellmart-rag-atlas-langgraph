# 10B · Sonda secuencial de Atlas

Cada fila separa el primer intento y excluye cinco calentamientos. La mediana, el p95 y el máximo corresponden a los 30 intentos siguientes. El p95 es la segunda observación más lenta de cada fila. Tiempos en milisegundos.

| Colección | Operación | Inicio | Mediana | p95 | Máximo |
|---|---|---:|---:|---:|---:|
| BASE | PING | 320,78 | 47,15 | 48,87 | 49,45 |
| FAQ | ID | 59,77 | 47,70 | 51,47 | 54,91 |
| FAQ | TEXTO | 81,39 | 54,43 | 63,08 | 64,59 |
| FAQ | VECTOR | 103,53 | 94,22 | 112,82 | 322,42 |
| FAQ | HIBRIDA | 134,79 | 102,81 | 122,85 | 470,15 |
| POLICY | ID | 49,22 | 47,80 | 49,24 | 52,11 |
| POLICY | TEXTO | 57,32 | 54,72 | 63,57 | 67,07 |
| POLICY | VECTOR | 97,36 | 96,41 | 113,72 | 113,95 |
| POLICY | HIBRIDA | 116,36 | 102,16 | 111,95 | 134,22 |

La consulta es fija y las llamadas son secuenciales. El orden de las dos colecciones alterna en cada vuelta. El primer ping puede incluir la conexión inicial. Cada consulta vectorial o híbrida incluye el procesamiento de texto de Atlas. Estos tiempos no aíslan el costo del embedding ni representan un turno de conversación.
