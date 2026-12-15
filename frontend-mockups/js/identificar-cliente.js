/* Maqueta de la identificación del cliente por el campo que elige el operador (RF-57).
 * Busca en cuatro clientes de ejemplo. Al identificar a uno avisa a chat.js con «wm:cliente». */
(function () {
  "use strict";

  var $ = function (id) { return document.getElementById(id); };
  var formulario = $("client-form");
  var campo = $("client-query");
  var resultado = $("client-resultado");

  var CLIENTES = [
    { id: 1, nombre: "Ana Solís", correo: "ana.solis@correo.demo", telefono: "+525500010001", pais: "México", folios: ["WM-0010", "WM-0016"] },
    { id: 3, nombre: "Camila Restrepo", correo: "camila.restrepo@correo.demo", telefono: "+57100010003", pais: "Colombia", folios: ["WM-0002", "WM-0009"] },
    { id: 9, nombre: "Irene Campos", correo: "irene.campos@correo.demo", telefono: "+525500010009", pais: "México", folios: ["WM-0008"] },
    { id: 15, nombre: "Camila Benítez", correo: "vol0005@correo.demo", telefono: "+549110000005", pais: "Argentina", folios: [] }
  ];

  var digitos = function (v) { return v.replace(/\D/g, ""); };

  /* Cada opción trae su etiqueta, su ejemplo, su ayuda, su formato y su forma de comparar. */
  var CAMPOS = {
    nombre: {
      etiqueta: "Nombre del cliente", ejemplo: "Ejemplo: Ana Solís", teclado: "text",
      ayuda: "Escribe el nombre, el apellido o una parte. Respeta los acentos.",
      valido: function (v) { return !/[@\d]/.test(v); },
      error: "Escribe un nombre sin números ni arroba.",
      coincide: function (c, v) { return c.nombre.toLowerCase().indexOf(v.toLowerCase()) >= 0; }
    },
    correo: {
      etiqueta: "Correo electrónico", ejemplo: "Ejemplo: ana.solis@correo.demo", teclado: "email",
      ayuda: "Escribe el correo completo.",
      valido: function (v) { return /^\S+@\S+\.\S+$/.test(v); },
      error: "Escribe un correo como ana.solis@correo.demo.",
      coincide: function (c, v) { return c.correo === v.toLowerCase(); }
    },
    numero: {
      etiqueta: "Número de cliente", ejemplo: "Ejemplo: 1", teclado: "numeric",
      ayuda: "Escribe solo el número, sin prefijo.",
      valido: function (v) { return /^\d+$/.test(v) && Number(v) > 0; },
      error: "El número de cliente debe ser un entero mayor que cero.",
      coincide: function (c, v) { return c.id === Number(v); }
    },
    telefono: {
      etiqueta: "Teléfono celular", ejemplo: "Ejemplo: +52 55 0001 0001", teclado: "tel",
      ayuda: "Escribe el número completo. El código del país es opcional.",
      valido: function (v) { return /^\+?[\d\s()-]+$/.test(v) && digitos(v).length >= 8; },
      error: "Escribe un teléfono como +52 55 0001 0001.",
      coincide: function (c, v) {
        return v.charAt(0) === "+" ? digitos(c.telefono) === digitos(v) : new RegExp("^\\+\\d{2,3}" + digitos(v) + "$").test(c.telefono);
      }
    },
    folio: {
      etiqueta: "Folio de pedido", ejemplo: "Ejemplo: WM-0010", teclado: "text",
      ayuda: "Escribe el folio completo. Se identifica al titular del pedido.",
      valido: function (v) { return /^WM-\d+$/i.test(v); },
      error: "Escribe un folio como WM-0010.",
      coincide: function (c, v) { return c.folios.indexOf(v.toUpperCase()) >= 0; }
    }
  };

  function elegido() {
    return formulario.elements.campo.value;
  }

  function crear(etiqueta, clase, contenido) {
    var nodo = document.createElement(etiqueta);
    if (clase) { nodo.className = clase; }
    if (contenido) { nodo.textContent = contenido; }
    return nodo;
  }

  function limpiar() {
    resultado.replaceChildren();
    $("client-query-error").hidden = true;
    campo.removeAttribute("aria-invalid");
  }

  /* Cambiar de opción conserva lo escrito: solo cambian la etiqueta, el ejemplo y la ayuda. */
  function adaptarCampo() {
    var c = CAMPOS[elegido()];
    limpiar();
    $("client-query-label").textContent = c.etiqueta;
    $("client-query-help").textContent = c.ayuda;
    campo.placeholder = c.ejemplo;
    campo.inputMode = c.teclado;
  }

  function errorDeCampo(mensaje) {
    $("client-query-error").textContent = mensaje;
    $("client-query-error").hidden = false;
    campo.setAttribute("aria-invalid", "true");
    campo.focus();
  }

  function aviso(tipo, icono, mensaje) {
    var caja = crear("div", "alert alert-" + tipo);
    var simbolo = crear("span");
    simbolo.dataset.icon = icono;
    caja.append(simbolo, crear("p", "", mensaje));
    resultado.appendChild(caja);
  }

  function identificar(cliente) {
    limpiar();
    document.dispatchEvent(new CustomEvent("wm:cliente", { detail: cliente }));
    $("identify-title").tabIndex = -1;
    $("identify-title").focus();
  }

  function mostrarCoincidencias(lista) {
    var ul = crear("ul", "client-coincidencias");
    aviso("info", "info-circle", "Encontramos varias coincidencias. Selecciona el cliente correcto.");
    lista.forEach(function (c) {
      var li = crear("li", "match-row");
      var datos = crear("div", "client-data");
      var boton = crear("button", "btn btn-secondary", "Seleccionar");
      boton.type = "button";
      boton.setAttribute("aria-label", "Seleccionar a " + c.nombre + ", cliente " + c.id);
      boton.addEventListener("click", function () { identificar(c); });
      datos.append(crear("strong", "", c.nombre), crear("span", "", "Cliente " + c.id + " · " + c.pais), crear("span", "", c.correo));
      li.append(datos, boton);
      ul.appendChild(li);
    });
    resultado.appendChild(ul);
  }

  function buscar() {
    var opcion = CAMPOS[elegido()];
    var valor = campo.value.trim();
    var lista;
    limpiar();
    if (!valor) { errorDeCampo("Escribe un dato para buscar."); return; }
    if (!opcion.valido(valor)) { errorDeCampo(opcion.error); return; }
    lista = CLIENTES.filter(function (c) { return opcion.coincide(c, valor); });
    if (lista.length === 1) { identificar(lista[0]); return; }
    if (lista.length > 1) { mostrarCoincidencias(lista); }
    else { aviso("warning", "info-circle", "No encontramos clientes con ese dato. Revisa la información o busca por otro campo."); }
    document.dispatchEvent(new CustomEvent("wm:iconos"));
    resultado.scrollIntoView({ block: "nearest" });
  }

  function probar(opcion, valor) {
    formulario.elements.campo.value = opcion;
    adaptarCampo();
    campo.value = valor;
    buscar();
  }

  formulario.addEventListener("change", function (ev) { if (ev.target.name === "campo") { adaptarCampo(); } });
  formulario.addEventListener("submit", function (ev) { ev.preventDefault(); buscar(); });
  adaptarCampo();

  /* Catálogo de estados: chat.html?estado=cliente-… */
  switch (new URLSearchParams(window.location.search).get("estado")) {
    case "cliente-varios": probar("nombre", "Camila"); break;
    case "cliente-ninguno": probar("correo", "nadie@correo.demo"); break;
    case "cliente-formato": probar("folio", "10"); break;
    case "cliente-error":
      campo.value = "Ana Solís";
      aviso("error", "alert-circle", "No pudimos consultar los clientes en este momento. Inténtalo de nuevo.");
      document.dispatchEvent(new CustomEvent("wm:iconos"));
      break;
    default:
  }
})();
