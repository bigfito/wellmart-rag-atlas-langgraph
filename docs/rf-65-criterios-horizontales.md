# RF-65 · Alinear en horizontal los criterios de búsqueda del cliente

**Cerrado · Aprobado el 13 de diciembre de 2026 · Ola 6 · Prioridad por definir**

Documento base (sección 7, histórico) · [Matriz de trazabilidad](matriz-trazabilidad.md) · [Plantilla implementada](../src/main/resources/templates/fragments/customer-profile.html)

## Observación de la prueba manual

En la versión de la ola 5 (`b285dc6`), el panel «Identifica al cliente» presenta los cinco
criterios en columna aunque hay espacio suficiente para una fila. Esto aleja el campo de
entrada del primer criterio y aumenta la altura del panel.

![Situación observada antes del cambio. Los cinco criterios de «Buscar por» aparecen en columna.](img/rf-65-antes.png)

## Comportamiento esperado

Bajo «Buscar por», mostrar en una sola fila, de izquierda a derecha, **Nombre**, **Correo**,
**Número de cliente**, **Teléfono** y **Folio de pedido**. Mantener el campo de entrada
debajo de las opciones. El cambio afecta solo a la disposición visual del grupo de RF-57.

## Criterios de aceptación

1. Con el ancho de la captura, los cinco botones de opción quedan a la misma altura,
   cada uno junto a su etiqueta. El grupo ocupa una sola fila siempre que quepa.
2. Si falta espacio, las opciones completas pasan a la línea siguiente en el mismo orden,
   sin recortes, solapamientos ni desplazamiento horizontal.
3. Se conserva la selección única de RF-57. Al abrir el panel queda seleccionado Nombre.
   El operador puede elegir cada criterio con el ratón o el teclado. El foco permanece visible.
4. Se conservan el dato escrito, las etiquetas, las ayudas, las validaciones y la búsqueda
   exclusiva por el campo elegido. La distribución horizontal funciona también sin JavaScript.

## Verificación en la rama de integración

En Chromium pasaron 18 combinaciones de ancho y JavaScript. Con y sin JavaScript los cinco
criterios compartieron fila a 768, 1024, 1279, 1280, 1281, 1422 y 1440 px. A 375 px ocuparon
tres filas y a 320 px, cuatro. Se comprobaron el ajuste de cada opción, el orden, la ausencia
de desbordamiento, la posición del campo, el foco, el cambio con flechas y el clic sobre cada
etiqueta. El valor escrito se conservó durante los cambios.

El cierre histórico de 7A complementa la verificación anterior; los casos de prueba B01, B02 y C06 incluyeron RF-65 en sus recorridos. La implementación vigente reside en [`customer-profile.html`](../src/main/resources/templates/fragments/customer-profile.html) e [`identificar-cliente.css`](../src/main/resources/static/css/identificar-cliente.css).
