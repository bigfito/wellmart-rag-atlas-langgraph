// Maqueta local. Pasajes del corpus de Wellmart. Orden, posiciones y citas ilustrativos.
const fuentes = [
  [
    {
      "codigo": "POL-ENVI-003 · Sec. 4",
      "extracto": "…ni tú ni atención a clientes pueden modificar la dirección de entrega ni redirigir el paquete hacia otro domicilio o sucursal.",
      "titulo": "Pedidos que ya iniciaron preparación o salieron a ruta",
      "origen": "Cambio de dirección de entrega",
      "texto": "Una vez que el pedido pasa al estado de orden en preparación o de orden enviada con Centro Envíos, Andes Express o Rio Guía, ni tú ni atención a clientes pueden modificar la dirección de entrega ni redirigir el paquete hacia otro domicilio o sucursal. Si el operador logístico no logra concretar la entrega porque la dirección registrada era incompleta o incorrecta y el paquete retorna al almacén de Wellmart, el envío se procesa como entrega fallida y atención a clientes coordina contigo el reembolso de los productos descontando el flete utilizado.",
      "version": "1",
      "fecha": "2026-12-10",
      "posTexto": 1,
      "posSemantica": 1,
      "citada": true
    },
    {
      "codigo": "POL-ENVI-003 · Sec. 2",
      "extracto": "…exclusivamente mientras el pedido se encuentre en estado de orden recibida o de orden pagada, antes de que ingrese a preparación.",
      "titulo": "Ventana permitida para solicitar corrección de domicilio",
      "origen": "Cambio de dirección de entrega",
      "texto": "Si detectas un error en los datos de entrega de un pedido recién creado, puedes solicitar la actualización del domicilio exclusivamente mientras el pedido se encuentre en estado de orden recibida o de orden pagada, antes de que ingrese a preparación. Debes comunicarte de inmediato al chat en soporte.wellmart.example de lunes a domingo de 08:00 a 22:00 hora local o a la línea +00-800-000-0100 extensión 100 de lunes a sábado de 09:00 a 20:00, proporcionando tu folio WM-XXXX y la nueva dirección registrada bajo tu mismo perfil de cliente.",
      "version": "1",
      "fecha": "2026-12-10",
      "posTexto": 2,
      "posSemantica": 3,
      "citada": false
    },
    {
      "codigo": "POL-PEDI-002 · Sec. 1",
      "extracto": "La única modificación puntual admitida antes de preparación es la corrección de errores en la dirección de entrega dentro del mismo país a través de atención a clientes…",
      "titulo": "Imposibilidad de modificar artículos, cantidades o cupones",
      "origen": "Modificación y cancelación de pedidos",
      "texto": "Una vez que tu pedido ha sido creado con un folio WM-XXXX, el sistema no permite agregar ni quitar productos, alterar las cantidades solicitadas, cambiar la forma de pago elegida ni aplicar de manera retroactiva un código promocional o un Bono Aura que hayas olvidado ingresar al pagar. La única modificación puntual admitida antes de preparación es la corrección de errores en la dirección de entrega dentro del mismo país a través de atención a clientes; para cualquier otro ajuste de productos o promociones debes cancelar el pedido si aún es elegible y crear uno nuevo.",
      "version": "1",
      "fecha": "2026-12-10",
      "posTexto": 4,
      "posSemantica": 2,
      "citada": false
    },
    {
      "codigo": "POL-ENVI-003 · Sec. 3",
      "titulo": "Prohibición de cambio de país o de modalidad de entrega",
      "origen": "Cambio de dirección de entrega",
      "texto": "Cualquier actualización de domicilio autorizada antes de preparación debe ubicarse obligatoriamente dentro del mismo país en que se registró y cobró la orden original, ya que los precios, impuestos, moneda y paqueterías de Wellmart operan por mercado nacional. No se permite cambiar la dirección de entrega de un pedido de un país a otro, ni convertir un pedido con envío a domicilio en recogida en tienda o viceversa; si necesitas cambiar de modalidad en los países con tienda física, debes cancelar el pedido elegible y realizar una nueva compra.",
      "version": "1",
      "fecha": "2026-12-10",
      "posTexto": 3,
      "posSemantica": 5,
      "citada": false
    },
    {
      "codigo": "POL-ENVI-003 · Sec. 1",
      "titulo": "Copia histórica de la dirección en el pedido al comprar",
      "origen": "Cambio de dirección de entrega",
      "texto": "Cada pedido con envío a domicilio guarda una copia histórica fija de la calle, interior, ciudad, región, código postal y país seleccionados de tu libreta de direcciones en el instante exacto de confirmar la compra. Si posteriormente agregas, editas o marcas otra dirección predeterminada dentro de tu perfil en tienda.wellmart.example, ese cambio se aplica únicamente a compras futuras y no modifica de manera automática los pedidos que ya fueron creados con anterioridad en el sistema de Wellmart.",
      "version": "1",
      "fecha": "2026-12-10",
      "posTexto": 5,
      "posSemantica": 4,
      "citada": false
    },
    {
      "codigo": "POL-PEDI-002 · Sec. 2",
      "titulo": "Ventana de cancelación en pedidos con envío a domicilio",
      "origen": "Modificación y cancelación de pedidos",
      "texto": "En compras con modalidad de envío estándar a domicilio puedes solicitar la cancelación total sin costo únicamente mientras tu pedido se encuentre en estado de orden recibida o de orden pagada, antes de que el almacén inicie el empaque. En cuanto el pedido cambia a orden en preparación o a orden enviada con paquetería asignada, ya no puede cancelarse en tránsito; en ese caso deberás esperar la entrega efectiva del paquete en tu domicilio y tramitar después una devolución dentro de los 30 días naturales posteriores a la recepción.",
      "version": "1",
      "fecha": "2026-12-10",
      "posTexto": 6,
      "posSemantica": 6,
      "citada": false
    }
  ],
  [
    {
      "codigo": "FAQ-COMP-016",
      "mostrarCondiciones": true,
      "titulo": "¿Cómo puedo corregir la dirección de entrega de un pedido que acabo de hacer?",
      "texto": "Editar tu libreta de direcciones no cambia pedidos ya creados; solo puedes solicitar que soporte actualice el domicilio dentro del mismo país mientras tu pedido esté en estado recibido o pagado, antes de pasar a preparación.",
      "condiciones": "No se permite cambiar el país de entrega, cambiar de envío a recogida en tienda ni redirigir paquetes que ya están en preparación o enviados.",
      "fecha": "2026-12-10",
      "posTexto": 1,
      "posSemantica": 1,
      "citada": true
    },
    {
      "codigo": "FAQ-COMP-015",
      "mostrarCondiciones": true,
      "titulo": "¿Puedo agregar o quitar productos o aplicar un cupón olvidado después de crear mi pedido?",
      "texto": "No, una vez creado el pedido con su folio WM-XXXX no es posible agregar ni eliminar artículos, cambiar cantidades, modificar el medio de pago ni aplicar códigos promocionales o Bonos Aura de manera retroactiva.",
      "condiciones": "La única corrección puntual permitida antes de que inicie la preparación es actualizar errores en la dirección de entrega dentro del mismo país a través de atención a clientes.",
      "fecha": "2026-12-10",
      "posTexto": 2,
      "posSemantica": 2,
      "citada": false
    },
    {
      "codigo": "FAQ-COMP-017",
      "titulo": "¿Hasta qué estado puedo cancelar mi pedido sin costo?",
      "texto": "En envíos a domicilio puedes cancelar sin costo solo mientras el pedido esté recibido o pagado antes de preparación; en recogida en tienda puedes cancelar en cualquier momento antes de retirarlo en sucursal; y en mostrador de tienda física solo antes de que te entreguen los productos.",
      "condiciones": "Si el pedido con envío ya pasó a preparación o enviado no admite cancelación y deberás esperar su entrega para devolverlo; en cancelaciones válidas con pago ya capturado, Wellmart emite el reembolso íntegro en 1 a 3 días naturales.",
      "fecha": "2026-12-10",
      "posTexto": 4,
      "posSemantica": 3,
      "citada": false
    },
    {
      "codigo": "FAQ-COMP-012",
      "titulo": "¿Cuánto tiempo tarda en llegar un pedido con envío estándar a domicilio?",
      "texto": "El plazo total estimado de entrega del envío estándar a domicilio es de 2 a 8 días naturales contados desde la fecha de compra, rango que incluye de 1 a 2 días naturales de preparación en almacén.",
      "condiciones": "El despacho se realiza mediante Centro Envíos en México, Andes Express en Colombia, Perú y Chile, y Rio Guía en Argentina, España y Portugal, asignando número de guía cuando el pedido pasa a orden enviada.",
      "fecha": "2026-12-10",
      "posTexto": 3,
      "posSemantica": 5,
      "citada": false
    }
  ]
];

const detalle = document.querySelector('#detalle');
const solo = document.querySelector('#solo');
const tabs = [...document.querySelectorAll('.pestanas button')];
const icono = (clave, clase = '') =>
  `<svg class="icon ${clase}" aria-hidden="true"><use href="#${clave}"/></svg>`;
// Solo textos estáticos de la maqueta. Destacar términos no implica que el fragmento esté citado.
const marcar = texto => texto.replace(/dirección de entrega|domicilio|preparación/gi,'<mark>$&</mark>');
const grupos = ['Políticas', 'Preguntas frecuentes'];
const total = fuentes.flat().filter(f => f.citada).length;
document.querySelector('#total').textContent = '(' + total + ')';

function abrir(codigo, titulo, contenido) {
  document.querySelector('#codigo').textContent = codigo;
  document.querySelector('#ficha').innerHTML = `<h2 id="titulo-ficha">${titulo}</h2>${contenido}`;
  detalle.showModal();
  detalle.scrollTop = 0;
}

detalle.querySelector('button').onclick = () => detalle.close();
document.querySelector('#metodo').onclick = () => abrir('Búsqueda híbrida', '¿Cómo se ordenan los resultados?', `
  <p>La búsqueda por texto encuentra palabras de la consulta. La búsqueda semántica encuentra pasajes de significado parecido, aunque usen otras palabras. Por ejemplo, «domicilio» y «dirección de entrega».</p>
  <p>El sistema combina las posiciones de ambas búsquedas mediante la fusión de rangos recíprocos (RRF). Las políticas y las preguntas frecuentes se ordenan por separado.</p>
  <p>Abre una fuente para ver su fragmento, sus posiciones y su puntaje. Un puntaje alto indica relevancia para la búsqueda. La marca de cita indica que la respuesta se apoya en esa fuente.</p>
  <p class="dato">Esta maqueta utiliza fragmentos del catálogo local. La consulta, las posiciones y las citas son ejemplos.</p>`);

function verFuente(f, i) {
  const puntaje = (1/(60 + f.posTexto) + 1/(60 + f.posSemantica)).toFixed(4);
  abrir(f.codigo, f.titulo, `
    <p><strong>${f.origen || 'Pregunta frecuente'}</strong> · Vigente · ${f.citada ? 'Citada en la respuesta' : 'Fuente de contexto'}</p>
    <p class="pasaje">${marcar(f.texto)}</p>
    ${f.condiciones ? '<p><strong>Condiciones</strong><br>' + marcar(f.condiciones) + '</p>' : ''}
    <p class="dato">Categoría · ${i ? 'Compra' : (f.codigo.includes('ENVI') ? 'Envíos' : 'Pedidos')}${f.version ? ' · Versión ' + f.version : ''}<br>Última verificación · ${f.fecha}</p>
    <p class="dato"><strong>Búsqueda híbrida · RRF ${puntaje}</strong><br>Posición por texto · ${f.posTexto} &nbsp; / &nbsp; Posición semántica · ${f.posSemantica}</p>`);
}

function crearPanel(panel, i) {
  const titulo = 'titulo-' + panel.id;
  panel.innerHTML = `
    <div class="panel-titulo">${icono(i ? 'faq' : 'libro')}
      <h3 id="${titulo}">${grupos[i]}</h3><span class="cuenta"></span>
    </div>
    <ol class="lista" tabindex="0" aria-label="${grupos[i]} por relevancia"></ol>
    <p class="vacio" hidden></p>
    <div class="pie"><span></span><div>
      <button aria-label="Subir en ${grupos[i].toLowerCase()}">${icono('flecha')}</button>
      <button aria-label="Bajar en ${grupos[i].toLowerCase()}">${icono('flecha')}</button>
    </div></div>`;
  const lista = panel.querySelector('ol');
  const [subir, bajar] = panel.querySelectorAll('.pie button');
  const vacio = panel.querySelector('.vacio');
  const pie = panel.querySelector('.pie');
  let desplazamiento = 0;
  function actualizar() {
    if (!lista.clientHeight) return;
    const alto = lista.clientHeight;
    const y = lista.getBoundingClientRect().top;
    const visibles = [...lista.children].map((fila, n) => {
      const r = fila.getBoundingClientRect();
      return r.top < y + alto - 28 && r.bottom > y + 28 ? n+1 : 0;
    }).filter(Boolean);
    const inicio = visibles[0] || 1;
    const fin = visibles.at(-1) || inicio;
    pie.querySelector('span').textContent = (inicio === fin ? inicio : inicio + '–' + fin) + ' de ' + lista.children.length;
    subir.disabled = lista.scrollTop <= 1;
    bajar.disabled = lista.scrollTop + alto >= lista.scrollHeight - 1;
    pie.hidden = lista.scrollHeight <= alto + 1;
  }
  function avanzar(sentido) {
    const paso = Math.max(lista.clientHeight - 55, 64);
    lista.scrollBy({top:paso * sentido, behavior:matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth'});
  }
  subir.onclick = () => avanzar(-1);
  bajar.onclick = () => avanzar(1);
  lista.addEventListener('scroll', actualizar);
  new ResizeObserver(actualizar).observe(lista);
  tabs[i].onclick = () => {
    tabs.forEach((b, j) => {
      b.setAttribute('aria-pressed', String(i === j));
      document.getElementById(b.getAttribute('aria-controls')).classList.toggle('actual', i === j);
    });
    actualizar();
  };
  return () => {
    if (solo.checked) desplazamiento = lista.scrollTop;
    lista.replaceChildren();
    fuentes[i].forEach((f,n) => {
      if (solo.checked && !f.citada) return;
      const li = document.createElement('li');
      const boton = document.createElement('button');
      boton.setAttribute('aria-haspopup','dialog');
      const extracto = f.extracto || (f.mostrarCondiciones ? f.condiciones : f.texto);
      boton.innerHTML = `<span class="indice">${n+1}</span>
        <span class="resumen"><span class="codigo">${f.codigo}</span>
        ${f.citada ? '<span class="citada">' + icono('cita') + 'Citada</span>' : ''}</span>
        <span class="nombre">${f.titulo}</span>
        <span class="extracto">${marcar(extracto)}</span>${icono('flecha','abrir')}`;
      boton.onclick = () => verFuente(f,i);
      li.append(boton);
      lista.append(li);
    });
    const n = lista.children.length;
    const unidad = i ? (n === 1 ? 'pregunta' : 'preguntas') : (n === 1 ? 'sección' : 'secciones');
    panel.querySelector('.cuenta').textContent = n + ' ' + unidad;
    tabs[i].textContent = grupos[i] + ' (' + n + ')';
    vacio.hidden = n > 0;
    vacio.textContent = solo.checked ? 'La respuesta no cita fuentes de este tipo.' : 'Sin coincidencias vigentes para esta consulta.';
    lista.hidden = !n;
    pie.hidden = !n;
    lista.scrollTop = solo.checked ? 0 : desplazamiento;
    actualizar();
  };
}
const mostrar = [...document.querySelectorAll('.colecciones section')].map(crearPanel);
tabs[0].click();
solo.onchange = () => {
  mostrar.forEach(pintar => pintar());
  document.querySelector('#anuncio').textContent = tabs.map(b => b.textContent).join('. ');
};
solo.onchange();
