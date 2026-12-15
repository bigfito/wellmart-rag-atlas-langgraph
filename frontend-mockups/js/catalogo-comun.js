/* Partes comunes de los catálogos de FAQs y políticas: textos visibles, iconos, estados y menú. */
window.WM_COMUN = (function () {
  "use strict";

  var $ = function (id) { return document.getElementById(id); };

  var CATEGORIAS = {
    product: "Productos", purchase: "Compras y pagos", returns: "Devoluciones", discounts: "Descuentos y promociones",
    loyalty: "Círculo Aura", shipping: "Envíos y recogida", orders: "Pedidos", payments: "Pagos", gift_cards: "Tarjetas de regalo",
    privacy: "Privacidad", security: "Seguridad", customer_care: "Atención al cliente", product_availability: "Disponibilidad",
    product_ingredients: "Ingredientes", product_safety: "Seguridad de producto", terms: "Términos de uso", accessibility: "Accesibilidad"
  };
  var TIPOS = { policy: "Política", terms: "Términos", promotion: "Promoción", operational: "Procedimiento operativo" };
  var CANALES = { all: "Todos", online: "En línea", store: "Tienda física" };
  var ORIGENES = { online: "En línea", store: "Tienda física", authorized_seller: "Vendedor autorizado" };
  var ESTADOS = {
    activo: ["Vigente", "success", "circle-check"], active: ["Vigente", "success", "circle-check"],
    "revisión": ["En revisión", "warning", "eye"], under_review: ["En revisión", "warning", "eye"],
    obsoleto: ["Obsoleta", "neutral", "archive"], expired: ["Obsoleta", "neutral", "archive"],
    superseded: ["Obsoleta", "neutral", "archive"], archived: ["Obsoleta", "neutral", "archive"]
  };
  var MOTIVOS = {
    "revisión": "está en revisión", under_review: "está en revisión", obsoleto: "es obsoleta",
    expired: "venció", superseded: "fue sustituida por otra", archived: "está archivada"
  };
  var MESES = ["ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"];

  function fecha(iso) {
    var p = (iso || "").split("-");
    return p.length === 3 ? Number(p[2]) + " " + MESES[Number(p[1]) - 1] + " " + p[0] : "—";
  }

  function crear(etiqueta, clase, contenido) {
    var nodo = document.createElement(etiqueta);
    if (clase) { nodo.className = clase; }
    if (contenido !== undefined && contenido !== null) { nodo.textContent = contenido; }
    return nodo;
  }

  function enlace(clase, contenido, destino, icono) {
    var a = crear("a", clase, contenido);
    a.href = destino;
    if (icono) { a.dataset.icon = icono; }
    return a;
  }

  function insignia(estado) {
    var e = ESTADOS[estado];
    var nodo = crear("span", "badge badge-" + e[1], e[0]);
    nodo.dataset.icon = e[2];
    return nodo;
  }

  function aviso(tipo, icono, titulo, contenido, boton) {
    var caja = crear("div", "alert alert-" + tipo);
    var simbolo = crear("span");
    var cuerpo = crear("div");
    caja.setAttribute("role", tipo === "error" ? "alert" : "status");
    simbolo.dataset.icon = icono;
    cuerpo.append(crear("strong", "alert-title", titulo), crear("p", "", contenido));
    if (boton) { cuerpo.appendChild(boton); }
    caja.append(simbolo, cuerpo);
    return caja;
  }

  function pintarIconos() {
    document.querySelectorAll("[data-icon]").forEach(function (nodo) {
      if (!nodo.querySelector("svg.icon")) {
        nodo.insertAdjacentHTML("afterbegin", "<svg class=\"icon\" viewBox=\"0 0 24 24\" aria-hidden=\"true\" focusable=\"false\">" +
          ((window.WM_ICONOS || {})[nodo.dataset.icon] || "") + "</svg>");
      }
    });
  }

  /* Conserva en los enlaces la consulta, el tipo, el orden y la página. */
  function direccion(archivo, parametros, cambios) {
    var p = new URLSearchParams(parametros);
    Object.keys(cambios || {}).forEach(function (k) {
      if (cambios[k] === null) { p.delete(k); } else { p.set(k, cambios[k]); }
    });
    p.delete("estado");
    return archivo + (p.toString() ? "?" + p : "");
  }

  function configurarMenu() {
    var menu = $("app-nav");
    var boton = $("nav-toggle");
    var fondo = $("drawer-backdrop");
    function abrir(si) {
      menu.classList.toggle("is-open", si);
      fondo.classList.toggle("is-open", si);
      boton.setAttribute("aria-expanded", String(si));
    }
    boton.addEventListener("click", function () { abrir(!menu.classList.contains("is-open")); });
    fondo.addEventListener("click", function () { abrir(false); boton.focus(); });
    document.addEventListener("keydown", function (ev) {
      if (ev.key === "Escape" && menu.classList.contains("is-open")) { abrir(false); boton.focus(); }
    });
  }
  configurarMenu();

  return {
    $: $, crear: crear, enlace: enlace, insignia: insignia, aviso: aviso, fecha: fecha, direccion: direccion, pintarIconos: pintarIconos,
    CATEGORIAS: CATEGORIAS, TIPOS: TIPOS, CANALES: CANALES, ORIGENES: ORIGENES, ESTADOS: ESTADOS, MOTIVOS: MOTIVOS
  };
})();
