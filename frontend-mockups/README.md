# Mockups de Wellmart ROC — Arquitectura visual v2

Frontend evolucionado de **Wellmart Retail Operations Copilot (ROC)** en HTML5 semántico, CSS3, JavaScript moderno y plantillas naturales compatibles con **Thymeleaf 3.1.7**, **Spring Boot 4.2.0**, **Spring MVC** y **Spring Security**, alineado con `branding/BRANDING.md` **versión 1.2**.

Las cinco páginas iniciales (PAGE-01 a PAGE-05) y los cuatro catálogos y detalles
posteriores (PAGE-06 a PAGE-09) son maquetas navegables. La carpeta también contiene
diez fragmentos Thymeleaf y el adaptador de demostración `js/servicios.js`. Los parámetros
de estado, datos y formularios de la maqueta sirven para explorar el diseño sin iniciar la
aplicación. Para la entrega local consulta la [matriz de trazabilidad](../docs/matriz-trazabilidad.md).

### Del prototipo a la aplicación

| Referencia de diseño | Comportamiento de la aplicación local |
|---|---|
| [Acceso](login.html) | La ruta es `/login`. El servidor valida al operador y dirige la sesión a `/home`. |
| [Inicio original](inicio.html) y [chat](chat.html) | [Conversación](../src/main/resources/templates/home.html) usa Conectar y Desconectar. La decisión de guardar el resumen se toma dentro del chat. El diálogo de la maqueta inicial es histórico. |
| [Comparador de cliente](cliente-identificado.html) | En `/home`, [RF-65](../docs/rf-65-criterios-horizontales.md) alinea los criterios y [RF-67](../docs/rf-67-cliente-identificado.md) adopta la barra B con contacto desplegable. |
| [Fuentes de la consulta](fuentes-consulta.html) y [explorador](resultados.html) | [RF-66](../docs/rf-66-fuentes-consulta.md) conserva en `/home` las fuentes de un turno. La búsqueda independiente abre `/fuentes`. |
| [Pedidos](pedidos.html) y [conversación histórica](conversacion.html) | `/pedidos` y `/pedidos/{folio}` usan el cliente seleccionado. `/historial` y `/historial/{conversacionId}` ofrecen la lista y el detalle. |
| [Preguntas frecuentes](faqs.html) y [políticas](politicas.html) | Los catálogos usan `/faqs` y `/politicas`. Cada ficha se abre añadiendo el identificador a la ruta del catálogo. |

---

## 1. Cómo abrir los mockups

### Sin servidor (recomendado)

1. Abre `index.html` con doble clic para explorar el catálogo de páginas, componentes y estados.
2. Para simular el inicio de sesión de un operador, abre `login.html` (`PAGE-01`).

> **Nota:** `index.html` es exclusivamente el catálogo de demostración de estados. Usa los datos de demostración de esta carpeta y evita introducir credenciales reales.

Todo funciona mediante `file://` y sin conexión a internet. Fuentes tipográficas, iconos SVG, hojas de estilo, adaptador de servicios y corpus de conocimiento son locales. No se utiliza `localStorage`, `sessionStorage`, cookies en JavaScript, `fetch` ni CDN.

### Vista previa local opcional

Desde la raíz del repositorio, con Node.js y npm, ejecuta los dos comandos en la misma terminal.

```sh
cd frontend-mockups
npm run dev -- --host 127.0.0.1 --port 7100
```

Abre `http://127.0.0.1:7100/`. No requiere paso de compilación.

---

## 2. Arquitectura de páginas, navegación y componentes

### 2.1. Cinco páginas principales

| ID | Página | Archivo | Ruta Spring MVC propuesta | Responsabilidad principal |
|---|---|---|---|---|
| `PAGE-01` | HOME / Login | `login.html` | `GET /`, `GET /login`, `POST /login` | Autenticación del operador, manejo de estados de acceso y protección CSRF. |
| `PAGE-02` | Workspace conversacional | `inicio.html` | `GET /home` | Centro operativo: identificación del cliente, chat multiturno con el copiloto, fuentes citadas, resumen de pedido contextual, historial lateral y memoria persistente. |
| `PAGE-03` | Resultados y fuentes RAG | `resultados.html` | `GET /fuentes` | Exploración detallada de evidencias vigentes en `faq` y `policy`, comparación de modalidades (`Texto`, `Semántica`, `Híbrida`), ordenación y paginación independiente. |
| `PAGE-04` | Pedidos del cliente | `pedidos.html` | `GET /pedidos` | Consulta transaccional estrictamente de solo lectura del listado y detalle completo de pedidos del cliente identificado. |
| `PAGE-05` | Historial de conversación | `conversacion.html` | `GET /historial` | Lectura histórica de transcripción cronológica y bitácora de eventos (`session` y `session_event`), sujeta a retención de 30 días. |

### 2.2. Navegación principal consistente

Presente de forma uniforme en las cuatro páginas autenticadas (`PAGE-02` a `PAGE-05`) mediante `<nav class="app-nav" aria-label="Navegación principal">`, con las cuatro secciones oficiales de `BRANDING.md`:

| Opción | Ícono Tabler | Destino | Regla de contexto |
|---|---|---|---|
| **Conversación** | `message-circle` | `PAGE-02` (`inicio.html`) | Conserva cliente identificado, turnos activos, borrador y modalidad. |
| **Pedidos** | `package` | `PAGE-04` (`pedidos.html`) | Exige cliente identificado; sin cliente solicita identificarlo en el workspace. |
| **Fuentes** | `book-2` | `PAGE-03` (`resultados.html`) | Transfiere la consulta activa y la modalidad seleccionada. |
| **Historial** | `clock` | `PAGE-05` (`conversacion.html`) | Restringido al cliente identificado; no expone sesiones de otros clientes. |

`PAGE-01` (`login.html`) no aparece en la navegación principal. En pantallas menores a `1280 px`, el workspace ofrece además el botón `Historial y memoria` en la barra superior para abrir bajo demanda el panel contextual lateral sin abandonar la conversación.

### 2.3. Seis componentes contextuales reutilizables

| ID | Componente | Ubicación | Fragmento Thymeleaf (`fragments/`) | Contrato de datos requerido |
|---|---|---|---|---|
| `CMP-01` | Perfil del cliente | `PAGE-02` (`#cliente`) | `fragments/customer-profile.html` (`perfil-cliente`) | `cliente_id`, nombre completo, correo, teléfono, país (dirección predeterminada), conteo de pedidos, conversaciones vigentes y memorias vigentes. |
| `CMP-02` | Detalle de fuente | `PAGE-02`, `PAGE-03`, `PAGE-05` (`#source-dialog`) | `fragments/source-detail.html` (`detalle-fuente`) | Título oficial, identificador, sección (en políticas), fragmento (`Respuesta`, `Condiciones`, `Excepciones`), versión, mercado, idioma, última verificación y estado de vigencia. |
| `CMP-03` | Memorias del cliente | `PAGE-02` (`#panel-memory`) | `fragments/customer-memory.html` (`memorias-cliente`) | Lista de `customer_memory` con `customer_id == clienteActivo` y `expires_at > ahora`: `kind` (`fact` / `summary`), `content`, `approved_by`, `approved_at`. |
| `CMP-04` | Propuesta de memoria | `PAGE-02` (`#memory-dialog`) | `fragments/customer-memory.html` (`propuesta-memoria`) | Diálogo modal de confirmación explícita: cliente titular, tipo (`fact`), frase candidata, recordatorio `RF-28` y operador aprobador. Nunca guarda automáticamente. |
| `CMP-05` | Resumen de pedido | `PAGE-02` (`#order-summary-dialog`) | `fragments/order-summary.html` (`resumen-pedido`) | Panel modal de solo lectura para inspeccionar folios del cliente, líneas, totales (`Impuestos incluidos`), pagos, guía de envío, devoluciones y dirección colapsada sin salir del chat. |
| `CMP-06` | Finalizar conversación | `PAGE-02` (`#end-dialog`) | `fragments/conversation-end.html` (`finalizar-conversacion`) | Diálogo modal con resumen propuesto (cuando hay cliente identificado) y acciones `Guardar resumen`, `Terminar sin guardar` y `Continuar conversando`. |

### 2.4. Separación de responsabilidades en el frontend

| Capa | Archivos | Responsabilidad |
|---|---|---|
| **1. Plantillas** | `login.html`, `inicio.html`, `resultados.html`, `pedidos.html`, `conversacion.html` | Plantillas naturales HTML5 + `xmlns:th="http://www.thymeleaf.org"`. |
| **2. Fragmentos Thymeleaf** | `fragments/header.html`, `footer.html`, `navigation.html`, `customer-profile.html`, `chat-message.html`, `copilot-response.html`, `source-detail.html`, `customer-memory.html`, `order-summary.html`, `conversation-end.html` | Fragmentos canónicos listos para `src/main/resources/templates/fragments/`. |
| **3. Estilos** | `css/wellmart.css`, `css/mockups.css` | `wellmart.css` define las 175 variables oficiales `:root`; `mockups.css` consume exclusivamente variables `--wm-*` (cero colores hexadecimales o `rgb()` literales). |
| **4. Interacción UI** | `js/mockups.js`, `js/iconos.js` | Estado visual, accesibilidad de diálogos/cajones, foco, teclado y renderizado DOM. |
| **5. Adaptador de servicios** | `js/servicios.js` (`window.WM_SERVICIOS`) | Interfaz desacoplada (`adapterMode: "demo"`) para sesión de operador, búsqueda de clientes, pedidos por cliente, recuperación RAG (`Texto`, `Semántica`, `Híbrida`), historial y aprobación de memorias. |
| **6. Datos de demostración** | `js/ejemplo.js`, `js/datos.js`, `js/fuentes-meta.js` | Clientes, pedidos y memorias sintéticas coherentes con PostgreSQL, más las 85 FAQs y 215 secciones de políticas vigentes reales del corpus. |

---

## 3. Recorrido de demostración y catálogo de estados

### Credenciales y datos de prueba

- **Operadores de ejemplo (`USUARIO`):** `maria.lopez`, `teresa.aguilar`, `raul.ceballos` o `ines.molinari` (normalizados con `trim().toLowerCase()`).
- **Estados de fallo en login:** usuario `incorrecto` o contraseña `incorrecta` activa credenciales incorrectas (limpiando la contraseña); usuario `bloqueado` muestra el bloqueo temporal de 15 minutos (`RF-39`).
- **Identificación de clientes (`CMP-01`):**

| Criterio de prueba | Resultado esperado |
|---|---|
| `ana.solis@correo.demo`, `1`, `5500010001` o `WM-0010` | **Ana Solís** (`N.º 1`, México), 6 pedidos, 128 conversaciones y 2 memorias vigentes (`fact` y `summary`). |
| `Camila` | Varias coincidencias: **Camila Restrepo** (`N.º 3`, Colombia) y **Camila Benítez** (`N.º 15`, Argentina). |
| `2` | **Bruno Keller** (`N.º 2`, México), sin pedidos ni conversaciones. |
| `5` | **Elena Vargas** (`N.º 5`, Chile), 1 conversación y 1 memoria vigente. |
| `WM-0008` o `9` | **Irene Campos** (`N.º 9`, México), pedido `WM-0008` con devolución reembolsada. |
| `error` | Estado de error recuperable conservando el criterio escrito. |

### `PAGE-01` · `login.html` (HOME / Login)

| Código | Estado | URL de mockup | Parámetro Spring Security |
|---|---|---|---|
| A | Normal | `login.html` | `GET /` o `GET /login` |
| B | Campos incompletos | `login.html?estado=vacio` | Validación inline por campo |
| C | Autenticando | `login.html?estado=cargando` | `POST /login` en curso |
| D | Credenciales incorrectas | `login.html?estado=incorrecto` | `login.html?error` |
| E | Cuenta temporalmente bloqueada | `login.html?estado=bloqueado` | `login.html?locked` |
| F | Sesión cerrada | `login.html?estado=cerrada` | `login.html?logout` |
| G | Sesión caducada | `login.html?estado=caducada` | `login.html?expired` |

### `PAGE-02` · `inicio.html` (Workspace conversacional)

| Estado / Componente | URL |
|---|---|
| Consulta general, sin cliente | `inicio.html` |
| `CMP-01` · Cliente identificado | `inicio.html?estado=una` |
| Varias coincidencias | `inicio.html?estado=varias` |
| Sin coincidencias | `inicio.html?estado=sin-cliente` |
| Identificando cliente (cargando) | `inicio.html?estado=cliente-cargando` |
| Error al identificar | `inicio.html?estado=error-cliente` |
| Cliente e historial cargado | `inicio.html?estado=identificado` |
| Cliente sin conversaciones | `inicio.html?estado=sin-conversaciones` |
| Historial cargando / con error / sin resultados | `inicio.html?estado=historial-cargando` · `?estado=historial-error` · `?estado=historial-sin-resultados` |
| Conversación activa con respuesta estructurada | `inicio.html?estado=conversacion` |
| `CMP-02` · Detalle de fuente abierto | `inicio.html?cliente=1&estado=conversacion&cita=FAQ-DEVO-009` |
| `CMP-03` · Memorias persistentes del cliente | `inicio.html?cliente=1&estado=memorias` |
| `CMP-04` · Propuesta de memoria en turno | `inicio.html?cliente=1&estado=recordar` |
| `CMP-04` · Diálogo de confirmación de memoria | `inicio.html?cliente=1&estado=propuesta-memoria` |
| `CMP-05` · Resumen de pedido en el workspace | `inicio.html?cliente=1&estado=resumen-pedido&pedido=WM-0010` |
| `CMP-06` · Finalizar y guardar resumen | `inicio.html?cliente=1&estado=terminar` |
| `CMP-06` · Finalizar consulta general | `inicio.html?general=1&estado=terminar` |
| Generando respuesta / Error al enviar o generar | `inicio.html?cliente=1&estado=generando` · `inicio.html?estado=error-envio` · `inicio.html?cliente=1&estado=error-copiloto` |
| Información insuficiente / Caso escalable | `inicio.html?cliente=1&estado=insuficiente` · `inicio.html?cliente=1&estado=escalamiento` |
| Pedido retrasado / Folio sin cliente / Folio ajeno | `inicio.html?cliente=1&estado=retrasado` · `inicio.html?estado=folio-general` · `inicio.html?cliente=1&estado=folio-ajeno&consulta=¿Dónde está el pedido WM-0008?` |

### `PAGE-02` · `chat.html` (Rediseño: chat con el agente de IA)

Rediseño aprobado el 13 de diciembre de 2026. Sustituye la región central de `inicio.html` por un chat entre el operador y el agente de IA, con **Conectar agente** y **Desconectar agente**. Lo definen `RF-51` a `RF-57` del documento base. La aplicación todavía muestra el diseño anterior; `inicio.html` se conserva como referencia.

Los botones, la caja de escritura y los reintentos funcionan con respuestas de ejemplo. Escribe, por ejemplo, `¿Cuántos días tiene para devolver algo?`, `¿Dónde está su pedido WM-0016?`, `¿Qué fue lo primero que te pregunté?` o `gracias`.

| Estado | URL | Requerimientos |
|---|---|---|
| Agente desconectado | `chat.html` | `RF-51`, `RF-52` |
| Desconectado, sin cliente: elegir campo de búsqueda | `chat.html?estado=general` | `RF-52`, `RF-57` |
| Cliente: varias coincidencias | `chat.html?estado=cliente-varios` | `RF-57` |
| Cliente: sin coincidencias | `chat.html?estado=cliente-ninguno` | `RF-57` |
| Cliente: el dato no corresponde al campo | `chat.html?estado=cliente-formato` | `RF-57` |
| Cliente: error al consultar | `chat.html?estado=cliente-error` | `RF-57` |
| Conectando | `chat.html?estado=conectando` | `RF-52` |
| Saludo del agente, con cliente | `chat.html?estado=conectado` | `RF-52`, `RF-54` |
| Saludo del agente, sin cliente | `chat.html?estado=general-conectado` | `RF-52`, `RF-54` |
| Conversación con citas, pedido y recuerdo | `chat.html?estado=conversacion` | `RF-51`, `RF-55`, `RF-56` |
| El agente está respondiendo | `chat.html?estado=respondiendo` | `RF-51` |
| Propuesta de memoria en el chat | `chat.html?estado=propuesta-memoria` | `RF-04`, `RF-51` |
| Caso que debe escalarse | `chat.html?estado=escalamiento` | `RF-21`, `RF-51` |
| Despedida y resumen por aprobar | `chat.html?estado=despedida` | `RF-53`, `RF-54` |
| Error al conectar | `chat.html?estado=error-conexion` | `RF-49`, `RF-52` |
| Error al responder | `chat.html?estado=error-respuesta` | `RF-49`, `RF-51` |

**[RF-63](../docs/rf-63-actividad-agente.md) · Aprobado como opcional para la ola 6**

Los cinco ejemplos ilustran la actividad del agente. No consumen servicios ni usan temporizadores para representar avances.

[Trabajando](chat.html?estado=trabajando) · [Vista expandida](chat.html?estado=expandido) · [Actividad fallida](chat.html?estado=actividad-fallida) · [Turno cancelado](chat.html?estado=cancelado) · [Reconectando](chat.html?estado=reconectando)

En un turno activo, cambia la vista con el botón de actividades o cancela el turno. En la vista de reconexión se conserva el último estado recibido.

**Qué cambia respecto de `inicio.html`:**

- `CMP-06` (ventana para terminar) pasa a ser una decisión dentro del chat, después de la despedida.
- Salen del chat el tipo de búsqueda y `Explorar fuentes`. Los tres tipos siguen en `PAGE-03` y en el historial.
- `CMP-01`: el operador elige con un botón de opción si busca por nombre, correo, número de cliente, teléfono o folio de pedido, y `Identificar cliente` queda a la derecha. La maqueta reconoce a Ana Solís (`1`), Camila Restrepo (`3`), Irene Campos (`9`) y Camila Benítez (`15`).
- El perfil del cliente, el historial y la memoria conservan sus funciones; la maqueta los muestra abreviados.

El chat usa `css/chat.css`, `js/chat.js` y `js/identificar-cliente.js`. La maqueta de RF-63 añade `css/actividad-agente.css`. No usa `js/servicios.js`.

### `PAGE-06` a `PAGE-09` · Catálogos de FAQs y políticas

Rediseño aprobado el 13 de diciembre de 2026. La opción `Fuentes` del menú se divide en `FAQs` y `Políticas`, cada una con su catálogo y su página de detalle. Sustituyen a `resultados.html`, que se conserva como referencia.

**Menú (`RF-58`):** `Conversación`, `Pedidos`, `FAQs`, `Políticas` e `Historial`. Desde `1024 px` es una barra horizontal con icono y texto; por debajo, un cajón. Está en `chat.html`, `pedidos.html`, `conversacion.html` y las cuatro páginas nuevas. El fragmento es `fragments/navigation.html` y sus estilos, `css/menu.css`.

| Página | Archivo | Requerimiento | Estado | URL |
|---|---|---|---|---|
| `PAGE-06` | `faqs.html` | `RF-59` | Lista completa | `faqs.html` |
| `PAGE-06` | `faqs.html` | `RF-59` | Cien por página, por tamaño descendente | `faqs.html?tamano=100&orden=tamano&direccion=desc` |
| `PAGE-06` | `faqs.html` | `RF-59` | Búsqueda de texto completo | `faqs.html?tipo=texto&consulta=BIENVENIDA` |
| `PAGE-06` | `faqs.html` | `RF-59` | Búsqueda semántica | `faqs.html?tipo=semantica&consulta=me%20arrepent%C3%AD` |
| `PAGE-06` | `faqs.html` | `RF-59` | Búsqueda híbrida | `faqs.html?tipo=hibrida&consulta=devolver%20un%20regalo` |
| `PAGE-06` | `faqs.html` | `RF-59` | Sin resultados | `faqs.html?consulta=xyzzy` |
| `PAGE-06` | `faqs.html` | `RF-59` | Sin búsqueda de vectores | `faqs.html?consulta=devolver&estado=sin-vectores` |
| `PAGE-06` | `faqs.html` | `RF-59` | Cargando | `faqs.html?estado=cargando` |
| `PAGE-06` | `faqs.html` | `RF-59` | Error | `faqs.html?estado=error` |
| `PAGE-07` | `faq-detalle.html` | `RF-60` | FAQ vigente | `faq-detalle.html?id=FAQ-DEVO-001` |
| `PAGE-07` | `faq-detalle.html` | `RF-60` | FAQ de un producto | `faq-detalle.html?id=FAQ-PROD-001` |
| `PAGE-07` | `faq-detalle.html` | `RF-60` | FAQ no vigente | `faq-detalle.html?id=FAQ-DESC-016` |
| `PAGE-07` | `faq-detalle.html` | `RF-60` | No existe | `faq-detalle.html?id=FAQ-DEVO-999` |
| `PAGE-07` | `faq-detalle.html` | `RF-60` | Error | `faq-detalle.html?id=FAQ-DEVO-001&estado=error` |
| `PAGE-08` | `politicas.html` | `RF-61` | Lista completa | `politicas.html` |
| `PAGE-08` | `politicas.html` | `RF-61` | Cien por página, por tamaño descendente | `politicas.html?tamano=100&orden=tamano&direccion=desc` |
| `PAGE-08` | `politicas.html` | `RF-61` | Búsqueda de texto completo | `politicas.html?tipo=texto&consulta=TRIO3X2` |
| `PAGE-08` | `politicas.html` | `RF-61` | Búsqueda semántica | `politicas.html?tipo=semantica&consulta=me%20arrepent%C3%AD` |
| `PAGE-08` | `politicas.html` | `RF-61` | Búsqueda híbrida | `politicas.html?tipo=hibrida&consulta=devolver%20un%20regalo` |
| `PAGE-08` | `politicas.html` | `RF-61` | Sin resultados | `politicas.html?consulta=xyzzy` |
| `PAGE-08` | `politicas.html` | `RF-61` | Sin búsqueda de vectores | `politicas.html?consulta=devolver&estado=sin-vectores` |
| `PAGE-08` | `politicas.html` | `RF-61` | Cargando | `politicas.html?estado=cargando` |
| `PAGE-08` | `politicas.html` | `RF-61` | Error | `politicas.html?estado=error` |
| `PAGE-09` | `politica-detalle.html` | `RF-62` | Política vigente | `politica-detalle.html?id=POL-DEVO-001` |
| `PAGE-09` | `politica-detalle.html` | `RF-62` | Abierta en una sección | `politica-detalle.html?id=POL-DEVO-001#seccion-4` |
| `PAGE-09` | `politica-detalle.html` | `RF-62` | Política no vigente | `politica-detalle.html?id=POL-PROM-006` |
| `PAGE-09` | `politica-detalle.html` | `RF-62` | No existe | `politica-detalle.html?id=POL-DEVO-999` |
| `PAGE-09` | `politica-detalle.html` | `RF-62` | Error | `politica-detalle.html?id=POL-DEVO-001&estado=error` |

- **Datos:** `js/catalogo-datos.js` es una copia del corpus cargado en MongoDB, sin vectores: 87 FAQs y 55 políticas con 227 secciones, incluidas las no vigentes.
- **Búsqueda:** se simula en el navegador. La semántica usa una lista corta de sinónimos; la aplicación usará `$search`, `$vectorSearch` y `$rankFusion`.
- **No vigentes:** aparecen en la lista con su estado y con un aviso en su detalle, pero nunca en una búsqueda (`RF-43`).
- **Archivos propios:** `css/catalogo.css`, `js/catalogo-comun.js`, `js/catalogo.js` y `js/catalogo-detalle.js`.

### `PAGE-03` · `resultados.html` (Explorador de resultados y fuentes RAG)

La conversación principal reside en `PAGE-02`; `PAGE-03` opera exclusivamente como explorador de evidencias recuperadas sin duplicar el chat.

| Estado | URL |
|---|---|
| Sin consulta | `resultados.html` |
| Híbrida (`$rankFusion`) con resultados | `resultados.html?cliente=1&modo=hibrida&consulta=¿Me reembolsan el costo de envío original cuando devuelvo un pedido?` |
| Modo Texto (`$search`) | `resultados.html?cliente=1&modo=texto&consulta=¿Me reembolsan el costo de envío original cuando devuelvo un pedido?` |
| Modo Semántica (`$vectorSearch`) | `resultados.html?cliente=1&modo=semantica&consulta=¿Me reembolsan el costo de envío original cuando devuelvo un pedido?` |
| Cargando / Error de búsqueda | `resultados.html?cliente=1&estado=cargando&consulta=...` · `resultados.html?cliente=1&estado=error&consulta=...` |
| Vacíos parciales y totales | `resultados.html?cliente=1&estado=sin-faqs&consulta=xyzzy qwerty` · `?estado=sin-politicas` · `?estado=sin-resultados` |

### `PAGE-04` · `pedidos.html` (Pedidos del cliente)

| Estado | URL |
|---|---|
| Listado de pedidos | `pedidos.html?cliente=1&origen=inicio` |
| Detalle completo de solo lectura | `pedidos.html?cliente=1&pedido=WM-0010&origen=inicio` |
| Pedido con devolución reembolsada | `pedidos.html?cliente=9&pedido=WM-0008&origen=inicio` |
| Cliente sin pedidos / Sin cliente | `pedidos.html?cliente=2&origen=inicio` · `pedidos.html` |
| Cargando / Error | `pedidos.html?cliente=1&estado=cargando` · `pedidos.html?cliente=1&estado=error` |

### `PAGE-05` · `conversacion.html` (Historial de conversación)

| Estado | URL |
|---|---|
| Transcripción cronológica y bitácora `session_event` | `conversacion.html?cliente=1&conversacion=1` |
| Sin cliente identificado (aislamiento) | `conversacion.html` |
| Conversación caducada (> 30 días) | `conversacion.html?cliente=1&conversacion=1&estado=caducada` |
| Cargando / Error | `conversacion.html?cliente=1&conversacion=1&estado=cargando` · `conversacion.html?cliente=1&conversacion=1&estado=error` |

---

## 4. Recursos locales incluidos

- **Tipografías (SIL OFL 1.1, WOFF2 locales en `assets/fonts/`):** `Source Sans 3` (400, 500, 600, 700), `Fraunces` (600) e `IBM Plex Mono` (400, 500).
- **Iconografía (MIT, 49 SVG locales en `assets/icons/` y `js/iconos.js`):** Tabler Icons `v3.35.0` variante `outline` (`trazo 2 px`, `currentColor`).
- **Corpus vigente (`js/datos.js` y `js/fuentes-meta.js`):** 85 FAQs activas y 215 secciones de políticas activas generadas desde `knowledge-base/fuentes/`, excluyendo los 14 documentos no vigentes (`RF-43`).

---

## 5. Capturas de pantalla

Todas las capturas anteriores (29 archivos PNG) se conservaron intactas en `capturas/` para comparación visual antes/después. Se añadieron las capturas de evolución del HOME y de la arquitectura visual v2:

- **HOME / Login (`PAGE-01`):** `home-escritorio.png` (`1280 × 800`), `home-tableta.png` (`768 × 1024`), `home-movil.png` (`375 × 812`), `home-credenciales-incorrectas.png` (`1280 × 800`), `home-cuenta-bloqueada.png` (`1280 × 800`).
- **Escritorio v2 (`1280 × 800`):** `v2-workspace-escritorio.png` (`PAGE-02` multiturno), `v2-resultados-rag-escritorio.png` (`PAGE-03`), `v2-pedidos-escritorio.png` (`PAGE-04`), `v2-historial-escritorio.png` (`PAGE-05`).
- **Tableta v2 (`768 × 1024`):** `v2-workspace-tableta.png` (`PAGE-02`), `v2-resultados-rag-tableta.png` (`PAGE-03`).
- **Móvil v2 (`375 × 812`):** `v2-workspace-movil.png` (`PAGE-02`), `v2-pedidos-movil.png` (`PAGE-04`).
- **Componentes contextuales (`1280 × 800`):** `v2-cmp03-memorias-cliente.png` (`CMP-03`), `v2-cmp04-propuesta-memoria.png` (`CMP-04`), `v2-cmp05-resumen-pedido-workspace.png` (`CMP-05`), `v2-cmp06-finalizar-conversacion.png` (`CMP-06`).

- **Chat con el agente, v3:** `v3-chat-desconectado.png`, `v3-chat-saludo.png`, `v3-chat-conversacion.png`, `v3-chat-respondiendo.png`, `v3-chat-despedida.png` (`1280 × 800`), `v3-chat-tableta.png` (`768 × 1024`) y `v3-chat-movil.png` (`375 × 812`).
- **Identificación del cliente, v3:** `v3-cliente-opciones.png`, `v3-cliente-varios.png`, `v3-cliente-formato.png` (`1280 × 800`) y `v3-cliente-tableta.png` (`1024 × 768`).
- **Catálogos, v4:** `v4-faqs-lista.png`, `v4-faqs-busqueda.png`, `v4-faq-detalle.png`, `v4-politicas-lista.png`, `v4-politicas-busqueda.png`, `v4-politica-detalle.png`, `v4-politica-no-vigente.png` (`1280 × 800`), `v4-faqs-movil.png` y `v4-menu-movil.png` (`375 × 812`).

---

## 6. Reporte de pruebas ejecutadas

Se ejecutaron dos suites automatizadas reales en **Google Chrome headless** mediante Chrome DevTools Protocol (sobre servidor HTTP local y protocolo `file://` sin red):

1. **Suite específica de autenticación (`PAGE-01`):** **144 / 144 aserciones aprobadas** (7 estados `A`–`G`, contraste mínimo medido `6.41:1`, secuencia `Tab` con anillo `--wm-sombra-foco`, `prefers-reduced-motion: reduce`, reflujo a `320 × 700` en los 7 estados, limpieza inmediata de contraseña).
2. **Suite integral de arquitectura visual v2 (`PAGE-01` a `PAGE-05` + `CMP-01` a `CMP-06`):** **355 / 355 aserciones aprobadas**:
   - **6 resoluciones probadas en las 5 páginas (`1440 × 900`, `1280 × 800`, `1024 × 768`, `768 × 1024`, `375 × 812` y `320 × 700`):** `scrollWidth − clientWidth = 0 px` en el 100 % de combinaciones.
   - **Accesibilidad WCAG 2.2 AA:** exactamente un `h1` por vista, jerarquía de encabezados sin saltos, cero atributos `id` duplicados, 100 % de controles interactivos visibles con dimensiones `≥ 44 × 44 px` (`--wm-toque-min`), contención de foco y cierre con `Escape` en los diálogos modales (`CMP-02`, `CMP-04`, `CMP-05`, `CMP-06` y ayuda).
   - **Métricas del Workspace a `1280 × 800`:** conversación central `486 × 333 px`, **3 filas completas** visibles en el historial lateral con paginador a la vista y `0 px` de desbordamiento horizontal.
   - **Funcionalidad verificada:** conversación multiturno, modalidades `Texto` / `Semántica` / `Híbrida` tanto en `PAGE-03` como en el historial lateral de `PAGE-02`, apertura de `CMP-05` sin perder turnos activos, exclusión de memorias caducadas en `CMP-03`, aprobación explícita en `CMP-04`, aislamiento de cliente en `PAGE-04` y `PAGE-05`, funcionamiento `file://` en las 5 páginas y `0` errores de consola JavaScript o recursos faltantes.

3. **Chat con el agente (`chat.html`, 13 dic 2026):** **734 / 734 comprobaciones aprobadas** sobre `file://`: los 16 estados en las 6 resoluciones anteriores, sin desbordamiento horizontal, controles de al menos `44 × 44 px`, contraste mínimo de `5.82:1`, y el recorrido de conectar, conversar, abrir una cita, desconectar, decidir el resumen y reintentar tras un error. Incluye la identificación por los cinco campos, con formatos equivocados y solo con el teclado.
4. **Menú y catálogos (13 dic 2026):** **911 / 911 comprobaciones aprobadas** sobre `file://`, en las 6 resoluciones: todas las páginas con 25, 50 y 100 documentos, cada orden en las dos direcciones, los tres tipos de búsqueda sin documentos no vigentes, los 142 detalles y sus enlaces, y el regreso a la lista con la misma búsqueda.

---

## 7. Matriz de requerimientos funcionales afectados

Se conservan intactos los identificadores oficiales de `docs/wellmart-mongodb-rag-v1.docx`:

| ID | Nombre del requerimiento | Páginas / Componentes que lo cubren en el frontend |
|---|---|---|
| `RF-01` | Interfaz de chat en lenguaje natural | `PAGE-02` (`#thread-list`, `#query-form`) |
| `RF-02` | Orquestación de peticiones | `PAGE-02` (respuestas con fuentes, con herramienta de pedido, información insuficiente y escalamiento) |
| `RF-03` | Memoria de corto plazo | `PAGE-02` (continuidad multiturno en conversación activa) y `PAGE-05` (`session` + `session_event`) |
| `RF-04` | Memoria de largo plazo | `CMP-03` (`#panel-memory`), `CMP-04` (`#memory-dialog`) y `CMP-06` (`#end-dialog`) |
| `RF-05` | Búsqueda semántica | `PAGE-02` y `PAGE-03` (modalidad `Semántica · $vectorSearch`) |
| `RF-07` | Consulta de estado de un pedido | `PAGE-02`, `CMP-05` y `PAGE-04` (solo lectura) |
| `RF-08` | Respuesta fundamentada | `PAGE-02` (orden estricto respuesta → detalles → condiciones → fuentes → acciones; aviso cuando no hay respaldo) |
| `RF-09` | Limitación de acciones del agente | `PAGE-02`, `CMP-05`, `PAGE-04` y `PAGE-05` (ausencia total de operaciones transaccionales de escritura) |
| `RF-10` | Trazabilidad por turno | `PAGE-02` (`<details class="trace">Cómo se obtuvo la respuesta</details>`) y `PAGE-05` (`#conversation-trace-section`) |
| `RF-14`, `RF-18` | Vigencia y trazabilidad de FAQs y políticas | `CMP-02` y `PAGE-03` (metadatos de versión, mercado, sección, última verificación y estado `Vigente`) |
| `RF-21` | Escalamiento de casos | `PAGE-02` (aviso normativo `Este caso debe escalarse` y resumen copiable) |
| `RF-22` | Zona horaria Ciudad de México | `PAGE-02`, `PAGE-03`, `PAGE-04`, `PAGE-05` (`America/Mexico_City`, `CST (UTC−06:00)`) |
| `RF-23` | Elección de tipo de búsqueda (`Texto`, `Semántica`, `Híbrida`) | `PAGE-02` (`#search-mode`) y `PAGE-03` (`#results-mode`) |
| `RF-24` | Guía de imagen corporativa | Todas las páginas y componentes (`BRANDING.md` v1.2, 100 % tokens `--wm-*`) |
| `RF-25` | Identificación del cliente al iniciar conversación | `PAGE-02` / `CMP-01` (5 criterios y 5 estados: normal/uno, varios, vacío, cargando, error) |
| `RF-26`, `RF-31` | Búsqueda directa de fuentes en página propia paginada y ordenable | `PAGE-03` (`resultados.html`, listas independientes de FAQs y políticas con orden y paginación) |
| `RF-28` | Protección de datos personales frente al modelo y la memoria | `PAGE-02` (ayuda preventiva en compositor, folios ofuscados en rastro, advertencia en `CMP-04`, dirección colapsada en `CMP-05` y `PAGE-04`) |
| `RF-29` | Inicio de sesión de operador | `PAGE-01` (`login.html`, usuario, contraseña, CSRF, mensaje genérico contra enumeración) |
| `RF-30` | Historial de conversaciones del cliente identificado | `PAGE-02` (`#panel-history`, paginado 50/75/100, retención 30 días) y `PAGE-05` (`conversacion.html`) |
| `RF-32` | Listado de pedidos y resumen de un pedido | `PAGE-04` (`pedidos.html`) y `CMP-05` (`#order-summary-dialog` en el workspace) |
| `RF-36` | Protección de pantallas y caducidad de sesión (8 h) | `PAGE-01` (estado `G` sesión caducada y nota informativa) y cabecera autenticada en `PAGE-02`..`PAGE-05` |
| `RF-37` | Cierre de sesión | Cabecera en `PAGE-02`..`PAGE-05` (`Cerrar sesión` / `POST /logout`) y estado `F` (`Cerraste sesión.`) en `PAGE-01` |
| `RF-39` | Límite de 5 intentos fallidos y bloqueo de 15 minutos | `PAGE-01` (estado `E`: `Demasiados intentos. Espera 15 minutos y vuelve a intentarlo.`) |
| `RF-43` | Exclusión de fuentes no vigentes | `js/servicios.js`, `PAGE-02`, `PAGE-03` y `CMP-02` |
| `RF-44` | Aislamiento entre clientes e ignorar caducados | `js/servicios.js`, `CMP-01`, `CMP-03`, `CMP-05`, `PAGE-04` y `PAGE-05` |
| `RF-46` | Separación de responsabilidades en una sola aplicación | Separación en plantillas, fragmentos Thymeleaf, tokens CSS, interacción UI, adaptador `js/servicios.js` y datos demo |
| `RF-49` | Avisos claros ante fallos de servicio | Estados de error recuperables con `Reintentar` y preservación de entrada en `PAGE-01` a `PAGE-05` |
| `RF-51` | Chat tradicional entre el operador y el agente de IA | `chat.html` (`.chat-panel`, `#chat-mensajes`, `#chat-form`) |
| `RF-52` | Conectar al agente | `chat.html` (`#conectar`; estados `conectando`, `conectado`, `general-conectado` y `error-conexion`) |
| `RF-53` | Desconectar al agente | `chat.html` (`#desconectar`; estado `despedida`) |
| `RF-54` | Identidad del agente en un documento propio | `chat.html` (texto del saludo y de la despedida) |
| `RF-55` | Recordar los mensajes anteriores de la conversación | `chat.html` (estado `conversacion`, marca «De esta conversación») |
| `RF-56` | Conversar con naturalidad | `chat.html` (respuestas a un saludo y a un agradecimiento) |
| `RF-57` | Elegir el campo de búsqueda del cliente | `chat.html` (`#client-form`; estados `general` y `cliente-*`) |
| `RF-58` | Menú principal con FAQs y Políticas | `fragments/navigation.html` y las siete páginas con el menú nuevo |
| `RF-59` | Catálogo de FAQs | `faqs.html` |
| `RF-60` | Detalle de una FAQ | `faq-detalle.html` |
| `RF-61` | Catálogo de políticas | `politicas.html` |
| `RF-62` | Detalle de una política | `politica-detalle.html` |
| `RF-63` | Actividad del agente en tiempo real (opcional, ola 6) | [Chat](chat.html?estado=trabajando) |

---

## 8. Propuesta inicial de integración con el backend

> Los cinco puntos siguientes registran el encargo original. Los nombres de plantillas, las alternativas de implementación y los componentes de las maquetas pueden diferir de lo entregado. Consulta la correspondencia al inicio del archivo y las [plantillas de la aplicación](../src/main/resources/templates/).

1. **Seguridad y sesiones (`Spring Security`):** incorporar `spring-boot-starter-security` y limitador por `username + IP` (p. ej., Bucket4j para `RF-39`: 5 intentos / 15 min sin escribir en `wellmart.USUARIO`, donde `wellmart_app` tiene solo lectura), `BCryptPasswordEncoder(12)`, CSRF activo en `POST /login` y `POST /logout`, `timeout=8h`, `HttpOnly`, `SameSite=Lax` y rotación de ID de sesión (`RF-29`, `RF-36`, `RF-37`).
2. **Controladores Spring MVC y plantillas Thymeleaf:** trasladar `login.html`, `inicio.html`, `resultados.html`, `pedidos.html`, `conversacion.html` y `fragments/*.html` a `src/main/resources/templates/`, manteniendo el contexto del cliente identificado y de la conversación activa en la sesión del servidor en lugar de parámetros de URL (la URL nunca debe operar como mecanismo de autorización).
3. **Consultas PostgreSQL (`JdbcClient`):** conectar `CMP-01`, `CMP-05` y `PAGE-04` a las consultas de pantalla `pan_*` (`04-consultas-copiloto.sql`) con rol de solo lectura `wellmart_copilot`, y conectar las herramientas de Spring AI exclusivamente a las consultas sin PII `cop_*` restringidas por `(:numeroOrden, :clienteId)` (`PG-03`, `RF-28`).
4. **Búsqueda RAG en MongoDB Search:** conectar `PAGE-02`, `PAGE-03` y `CMP-02` a las agregaciones de `02-consultas-busqueda.js` (`busquedaTexto`, `busquedaSemantica`, `busquedaHibrida` con `voyage-4-nano` local a 1024 dimensiones normalizadas `RF-34` y filtro obligatorio de estado vigente `RF-43`).
5. **Orquestación conversacional y memoria (`Spring AI 2.1.0` + MongoDB):** implementar `ChatClient` con `SessionMemory` sobre `session` y `session_event` (`05-consultas-memoria.js`, control optimista `event_version` y filtro `expires_at > ahora`) y persistencia en `customer_memory` únicamente tras los endpoints de aprobación explícita de `CMP-04` y `CMP-06`.

---

## 9. Decisiones de la aplicación local

1. **Ruta tras iniciar sesión.** [SeguridadConfig](../src/main/java/cloud/bigfito/rag/config/acceso/SeguridadConfig.java) gestiona el acceso correcto y dirige al operador a `/home`. La ruta conceptual `/atencion` no forma parte del recorrido.
2. **Historial.** [RF-30](../docs/matriz-trazabilidad.md) ofrece búsqueda de texto, semántica e híbrida sobre el título de conversaciones vigentes del cliente seleccionado. Los mensajes quedan fuera de estos índices.
3. **Datos del cliente.** El campo País de la maqueta antigua queda como referencia histórica. El [perfil de cliente](../src/main/resources/templates/fragments/customer-profile.html) muestra el número y nombre completo. Contacto permite desplegar correo y teléfono.
4. **Pie de acceso.** El [controlador de acceso](../src/main/java/cloud/bigfito/rag/controller/acceso/LoginController.java) entrega el año actual a [login.html](../src/main/resources/templates/login.html). La versión ilustrativa de la maqueta no identifica la versión del servidor.
