# Solicitud de análisis de latencia en Atlas Search

**15 de diciembre de 2026, UTC.** Atlas en GCP CENTRAL_US, réplica de tres nodos, MongoDB 8.0.40. Cliente Java con una sola consulta simultánea, lectura de socket de 18 s y reintentos de lectura desactivados. La duración transcurrida puede incluir la selección de servidor y la apertura de conexiones. Prueba aislada sin grafo, sesiones de aplicación ni escrituras de historiales.

- 08:00:29 · Solicitud de actualización M10 a M20.
- 08:01:47 · Siete índices de búsqueda consultables, 87 FAQ y 228 secciones de políticas incluida una de control.
- 08:02:01 a 08:03:05 · Una serie de 324 operaciones completada.
- 08:03:22 a 08:04:22 · En una JVM nueva fallan texto y vectorial de FAQ. A las 08:04:12 la espera de E/S normalizada del primario fue del 88,75 %.
- 08:11 · La API de configuración indicó M20 solicitado y efectivo. El evento de inicio aún no estaba registrado.
- 08:11:45 a 08:14:34 · La sonda registra seis errores de socket en búsquedas. El ping y los accesos por identificador respondieron.
- 08:13:48 · Inicio del cambio registrado en el historial.

Atlas registró el fin de la actualización a las 09:20:06 UTC. Entre las 09:21:54 y las 09:22:57 UTC el control y las dos series independientes posteriores completaron 657 operaciones sin errores. En la muestra de las 09:22:17 UTC, la CPU del primario registró un 2,27 % de espera de E/S. Los archivos con nombre «estable» corresponden al periodo posterior al cambio.

Solicitamos revisar la salud de los procesos de búsqueda, la paginación, las esperas de E/S y los cambios de primario durante esas ventanas. Interesa aclarar también la diferencia entre el estado efectivo informado y los eventos de despliegue. La evidencia disponible no demuestra una causa única.

En los CSV de consultas, `utc` es el inicio y `ns` es la duración en nanosegundos. Las muestras de indicadores tienen sus propias horas y pueden presentar huecos. Se omitieron direcciones, nombres de servidores, credenciales, textos de consultas, resultados de negocio y datos de usuarios.
