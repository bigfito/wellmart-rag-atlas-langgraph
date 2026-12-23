# RF-67 · Barra compacta de cliente identificado

**Cerrado · Aprobado el 13 de diciembre de 2026 · Ola 7 · Propuesta B**

Documento base (secciones 6.2 y 7, histórico) · [Matriz de trazabilidad](matriz-trazabilidad.md) · [Plantilla implementada](../src/main/resources/templates/fragments/customer-profile.html)

## Objetivo

Una vez identificado el cliente en `/home`, el operador ve su identidad y puede abrir sus pedidos sin perder espacio de conversación. La selección aprobada es la barra verde de la propuesta B. La ficha A quedó como referencia histórica del comparador previo (retirado del repositorio tras el cierre de la ola 7).

## Criterios de aceptación

1. La barra muestra «Cliente identificado», número y nombre completo. Los nombres de hasta 100 caracteres, incluso sin espacios, se ajustan en varias líneas sin recortes, puntos suspensivos, solapamientos ni desplazamiento horizontal.
2. «Ver pedidos» abre los pedidos del cliente seleccionado y muestra su cantidad. «Contacto» despliega y oculta correo y teléfono, inicialmente ocultos.
3. «Más acciones del cliente» agrupa «Cambiar cliente» y «Quitar cliente». Las acciones conservan las rutas POST, los controles de sesión y la protección CSRF.
4. Los controles funcionan con teclado, con y sin JavaScript. En pantallas estrechas, los botones se acomodan debajo del nombre. Sin cliente seleccionado se conservan la identificación de RF-57 y los criterios horizontales de RF-65.

## Referencia visual

Capturas de la implementación con un nombre de 100 caracteres: [Escritorio](img/rf-67-escritorio.png) · [Móvil](img/rf-67-movil.png) (plantilla [`customer-profile.html`](../src/main/resources/templates/fragments/customer-profile.html)). Las capturas de la maqueta previa fueron retiradas tras el cierre de la ola 7.

## Verificación

Se probaron en Chromium las vistas generadas por el controlador y Thymeleaf con nombres cortos, de 100 caracteres con espacios y de 100 caracteres sin espacios. Las 72 combinaciones cubrieron 12 anchos de 320 a 1440 px, con y sin JavaScript. Se verificaron el nombre completo, la ausencia de desbordamiento, el acceso a pedidos con cantidad, el despliegue del contacto mediante teclado y los dos formularios del menú.

El cierre histórico de 7A complementa la verificación anterior; los casos de prueba B03, B10, C06 y C07 incluyeron RF-67 en sus recorridos.
