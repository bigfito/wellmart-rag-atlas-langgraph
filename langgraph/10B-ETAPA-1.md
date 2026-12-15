# 10B · Preparación para repetir B12

**15 de diciembre de 2026 · Etapa 1 completada.** La sesión de PowerShell respondió y la cuenta de servicio permitió calcular el plan real. Terraform propuso **5 altas, 0 modificaciones y 0 eliminaciones**. Al cierre de esta etapa el proyecto de prueba tenía cero clústeres y el estado de Terraform estaba vacío. El aprovisionamiento posterior y el plazo de 48 horas constan en la [etapa 2](10B-ETAPA-2.md).

## Alcance validado

| Control | Resultado |
|---|---|
| Proyecto Atlas | El conector confirmó `02-PRJ-SA-LANGGRAPH`. El operador cotejó el nombre y el ID del proyecto con la API de Atlas. |
| Terraform | M10, GCP `CENTRAL_US`, tres nodos, cómputo fijo y crecimiento automático del almacenamiento. El plan incluye el clúster, el acceso para una sola IP, el rol de aplicación y dos usuarios restringidos a ese clúster. El proyecto y la cuenta de servicio quedan fuera del ciclo de baja. |
| PostgreSQL | Se inició el contenedor existente de PostgreSQL 18.7 en `127.0.0.1:55432/wellmart_ola10` sin arrancar el proyecto hermano. El control en una transacción de solo lectura coincidió con la firma del [corte inicial](10B.md). El ensayo JDBC pasó y se detuvo el clon conservando su volumen. |
| Corpus | [La extracción local](terraform/prepare.py) reprodujo 87 FAQ y 227 secciones a partir de los 60 PDF. Coincidieron las dos huellas BSON. La [política vencida de control](10B.md#copia-verificada-en-atlas) se añade solo al preparar el destino. |
| Esquema | El manifiesto generó siete colecciones, 19 índices ordinarios adicionales a `_id` y siete de Search y Vector Search. Su creación y disponibilidad se comprobarán en el nuevo destino. |

La firma de PostgreSQL fue `6f6124f7220cae3164104d052afbc6334ec834c11e07f307eacf5886e67e4db6`. Cubre 12 tablas, 6 vistas, 30 índices, 131 restricciones, 9 secuencias y totales por moneda. La prueba de Java confirmó el rol de lectura, el acceso limitado a las vistas y los casos de pedido propio, pedido ajeno y precio. El origen no participó en la validación. Docker registra la parada del clon a la 01:07:39 y el arranque posterior del PostgreSQL del proyecto hermano a la 01:10:17 del 15 de diciembre, hora de Ciudad de México. No hubo solapamiento. El proyecto hermano quedó activo y se debe confirmar su parada antes de reactivar el clon.

## Protección del nuevo destino

1. El [operador](terraform/operator10b.py) rechaza recursos preexistentes sin vínculo. La operación `plan` no importa clústeres ni crea el archivo de vinculación.
2. Al ejecutar una futura alta, el operador registra una etiqueta pública de despliegue antes de llamar a Terraform. [El recurso](terraform/main.tf) incluye la etiqueta `wellmart_ensayo`. Una vez obtenida la identidad de Atlas, el operador coteja proyecto, nombre, etiqueta e ID del clúster con el estado local.
3. El archivo local `langgraph/terraform/.ola10-destino.json` contiene exclusivamente esos cuatro campos y está excluido de Git. Debe conservarse junto con el estado durante todo el ensayo. Una creación interrumpida solo admite recuperación si la etiqueta remota coincide con el vínculo pendiente. No se adopta un clúster por nombre.
4. La preparación y los ensayos exigen la dirección SRV publicada para el destino. Se retiraron los servidores y el nombre de réplica del clúster anterior. Si la dirección falta, se espera la disponibilidad de Atlas. El bloque histórico `conciliar` corresponde exclusivamente a la ventana de la primera ejecución.
5. Antes de la baja se vuelve a consultar la identidad remota. El plan de destrucción debe limitarse a los recursos propios del estado. La marca local se retira después de comprobar que tanto el estado como el inventario están vacíos.

## Pruebas de preparación

| Grupo | Resultado |
|---|---:|
| [Terraform con proveedor simulado](terraform/aislamiento.tftest.hcl), además de formato y validación | 4/4 |
| [Operador con estado y API simulados](terraform/test_operator10b.py), incluidos ciclo completo, recuperación y rechazo de identidad ajena | 12/12 |
| [Extracción e integridad del corpus](terraform/test_corpus.py) | 3/3 |
| [Lanzador e informes](poc/test_banco.py) | 4/4 |
| [Pruebas unitarias del banco Java](../src/test/java/cloud/bigfito/rag/ola10/BancoB12Test.java) | 12/12 |

El plan real acredita la autenticación y el cálculo de cambios. Al terminar la etapa 1, la creación y la eliminación con la nueva etiqueta solo se habían probado mediante simulación.

## Punto de revisión

La [etapa 2](10B-ETAPA-2.md) documenta el despliegue del M10, el límite de 48 horas, la comprobación de cierre, la carga y las sondas sin PostgreSQL ni LangGraph. Continuar con [las variantes de B12](10B-OPTIMIZACIONES.md#punto-de-revisión) solo si el control es satisfactorio. El cambio a M20 y la fase 10C siguen pendientes.
