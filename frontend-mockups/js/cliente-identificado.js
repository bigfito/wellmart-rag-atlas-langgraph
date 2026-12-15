// Comparador local. Los controles no envían datos ni cambian la sesión.
const nombres = {
  largo: 'María Fernanda de los Ángeles Gabriela Isabel del Carmen Rodríguez de la Torre y Fernández del Valle',
  corto: 'Ana Solís',
  continuo: 'W'.repeat(100)
};
const muestra = document.querySelector('#muestra');
const nombre = document.querySelector('#nombre');
const contador = document.querySelector('#contador');
const opciones = document.querySelector('#opciones');
const menu = document.querySelector('#acciones-b');
const contacto = document.querySelector('#contacto');
const datos = document.querySelector('#desplegable');

function pintar() {
  const valor = nombre.value.trim();
  const palabras = valor.split(/\s+/);
  const iniciales = palabras.length > 1 ? [palabras[0], palabras.at(-1)] : palabras;
  document.querySelector('#iniciales').textContent = iniciales.map(p => Array.from(p)[0]).join('').toLocaleUpperCase('es');
  document.querySelectorAll('.nombre').forEach(el => el.textContent = valor || 'Sin nombre');
  document.querySelectorAll('[data-correo]').forEach(el => {
    el.textContent = valor === nombres.corto ? 'ana.solis@correo.demo' :
      valor === nombres.largo ? 'maria.fernanda@correo.demo' : 'cliente@correo.demo';
  });
  contador.value = nombre.value.length + ' / 100';
}

function elegir() {
  if (muestra.value === 'propio') {
    nombre.focus();
    nombre.select();
  } else {
    nombre.value = nombres[muestra.value];
    pintar();
  }
}
muestra.addEventListener('change', elegir);
nombre.addEventListener('input', () => { muestra.value = 'propio'; pintar(); });
elegir();

contacto.onclick = () => {
  datos.hidden = !datos.hidden;
  contacto.setAttribute('aria-expanded', String(!datos.hidden));
};
function mostrarMenu(abierto) {
  menu.hidden = !abierto;
  opciones.setAttribute('aria-expanded', String(abierto));
  if (abierto) {
    const rect = opciones.getBoundingClientRect();
    menu.classList.toggle('arriba', innerHeight - rect.bottom < menu.offsetHeight + 14 && rect.top > menu.offsetHeight + 14);
  }
}
opciones.onclick = () => mostrarMenu(menu.hidden);
for (const evento of ['click','focusin']) {
  document.addEventListener(evento, e => {
    if (!menu.hidden && !e.target.closest('.otras')) mostrarMenu(false);
  });
}
document.addEventListener('keydown', e => {
  if (e.key === 'Escape' && !menu.hidden) {
    mostrarMenu(false);
    opciones.focus();
  }
});
const mensajes = {
  pedidos: ['Ver pedidos', 'En la aplicación se abriría la lista de los seis pedidos de este cliente.'],
  cambiar: ['Cambiar cliente', 'En la aplicación se abriría el buscador para identificar a otro cliente.'],
  quitar: ['Quitar cliente', 'En la aplicación se quitaría la selección del cliente. Esta demostración conserva los datos de ejemplo.']
};
document.querySelectorAll('[data-accion]').forEach(boton => {
  boton.onclick = () => {
    const [titulo, texto] = mensajes[boton.dataset.accion];
    if (menu.contains(boton)) {
      mostrarMenu(false);
      opciones.focus();
    }
    document.querySelector('#accion').textContent = titulo;
    document.querySelector('#explicacion').textContent = texto;
    document.querySelector('dialog').showModal();
  };
});
