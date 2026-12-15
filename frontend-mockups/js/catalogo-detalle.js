/* Maqueta del detalle de una FAQ (RF-60) y de una política (RF-62): el documento completo, de solo lectura. */
(function () {
  "use strict";

  var C = window.WM_COMUN;
  var $ = C.$;
  var esFaq = document.body.dataset.catalogo === "faqs";
  var LISTA = esFaq ? "faqs.html" : "politicas.html";
  var url = new URLSearchParams(window.location.search);
  var id = url.get("id");
  var estadoMaqueta = url.get("estado");
  var FAQS = window.WM_CATALOGO.faqs;
  var POLITICAS = window.WM_CATALOGO.politicas;
  var por = function (lista, clave) { return lista.find(function (d) { return d.id === clave; }); };
  var documento = por(esFaq ? FAQS : POLITICAS, id);
  var raiz = $("detalle");

  var siNo = function (v) { return v ? "Sí" : "No"; };
  var caracteres = function (d) { return d.size.toLocaleString("es-MX") + " caracteres"; };

  function bloque(titulo, contenido, idBloque) {
    var s = C.crear("section", "detalle-bloque");
    var h = C.crear("h2", "", titulo);
    if (idBloque) { s.id = idBloque; h.tabIndex = -1; }
    s.append(h, contenido);
    return s;
  }

  function parrafo(contenido) {
    return C.crear("p", "detalle-texto", contenido);
  }

  function enlaces(lista) {
    var ul = C.crear("ul", "detalle-enlaces");
    lista.forEach(function (e) {
      var li = C.crear("li");
      li.append(e.destino ? C.enlace("mono", e.id, e.destino) : C.crear("span", "mono", e.id), C.crear("span", "", e.titulo));
      ul.appendChild(li);
    });
    return ul;
  }

  /* Una FAQ cita secciones de políticas o, si es de un producto, la ficha de su SKU. */
  function aFuentes(refs, producto) {
    return enlaces(refs.map(function (ref) {
      var partes = ref.split("#");
      var p = por(POLITICAS, partes[0]);
      if (!p) { return { id: ref, titulo: "Ficha del producto" + (producto ? " " + producto : "") }; }
      var s = partes[1] && p.sections.find(function (x) { return String(x.n) === partes[1]; });
      return { id: partes[0] + (s ? ", sección " + s.n : ""), titulo: s ? s.title : p.policy_name, destino: "politica-detalle.html?id=" + partes[0] + (s ? "#seccion-" + s.n : "") };
    }));
  }

  function ficha(datos) {
    var dl = C.crear("dl", "detalle-ficha");
    datos.forEach(function (d) {
      var caja;
      if (d[1] === undefined || d[1] === null || d[1] === "") { return; }
      caja = C.crear("div");
      caja.append(C.crear("dt", "", d[0]), d[1] instanceof Node ? C.crear("dd") : C.crear("dd", d[2] || "", String(d[1])));
      if (d[1] instanceof Node) { caja.lastChild.appendChild(d[1]); }
      dl.appendChild(caja);
    });
    return dl;
  }

  function encabezado(d, titulo) {
    var h = C.crear("header", "detalle-encabezado");
    var linea = C.crear("div", "cluster");
    linea.append(C.crear("span", "mono", d.id), C.insignia(d.status));
    h.append(linea, C.crear("h1", "", titulo));
    return h;
  }

  function avisoVigencia(d) {
    if (C.ESTADOS[d.status][0] === "Vigente") { return null; }
    return C.aviso("warning", "alert-triangle", "Este documento no está vigente",
      "El documento " + C.MOTIVOS[d.status] + ". El copiloto no lo usa y no debe servir para responder a un cliente.");
  }

  function armar(d, titulo, contenido, datos) {
    var cuerpo = C.crear("div", "detalle-cuerpo");
    var principal = C.crear("article", "detalle-principal");
    var lateral = C.crear("aside", "detalle-lateral");
    var aviso = avisoVigencia(d);
    lateral.setAttribute("aria-label", "Datos del documento");
    lateral.append(C.crear("h2", "", "Datos del documento"), ficha(datos));
    principal.append.apply(principal, contenido);
    cuerpo.append(principal, lateral);
    raiz.appendChild(encabezado(d, titulo));
    if (aviso) { raiz.appendChild(aviso); }
    raiz.appendChild(cuerpo);
    document.title = d.id + " | Wellmart ROC";
  }

  function mostrarFaq(d) {
    var otras = C.crear("ul", "detalle-lista");
    var claves = C.crear("ul", "detalle-claves");
    d.alt_questions.forEach(function (q) { otras.appendChild(C.crear("li", "", q)); });
    d.keywords.forEach(function (k) { claves.appendChild(C.crear("li", "", k)); });
    armar(d, d.question, [
      bloque("Respuesta", parrafo(d.answer)),
      d.conditions ? bloque("Condiciones", parrafo(d.conditions)) : null,
      bloque("Otras formas de preguntarlo", otras),
      bloque("Palabras clave", claves),
      bloque("Fuentes que la respaldan", aFuentes(d.source_refs, d.product_name))
    ].filter(Boolean), [
      ["Categoría", C.CATEGORIAS[d.category]], ["Subcategoría", d.subcategory], ["Alcance", d.product_name ? "Producto" : d.scope === "general" ? "General" : "Categoría"],
      ["Producto", d.product_name], ["Intención", d.intent, "mono"], ["Idioma", "Español"], ["Cambia con el tiempo", siNo(d.is_time_sensitive)],
      ["Última verificación", C.fecha(d.last_verified)], ["Estado en la base", d.status, "mono"], ["Tamaño", caracteres(d)]
    ]);
  }

  function mostrarPolitica(d) {
    var indice = C.crear("nav", "detalle-indice");
    var ol = C.crear("ol");
    var contenido;
    indice.setAttribute("aria-label", "Secciones de la política");
    d.sections.forEach(function (s) {
      var li = C.crear("li");
      li.appendChild(C.enlace("", s.title, "#seccion-" + s.n));
      ol.appendChild(li);
    });
    indice.append(C.crear("h2", "", "Secciones"), ol);
    contenido = [indice].concat(d.sections.map(function (s) { return bloque(s.n + ". " + s.title, parrafo(s.text), "seccion-" + s.n); }));
    if (d.related_policy_ids && d.related_policy_ids.length) { contenido.push(bloque("Políticas relacionadas", aFuentes(d.related_policy_ids))); }
    if (d.related_faq_ids.length) {
      contenido.push(bloque("FAQs relacionadas", enlaces(d.related_faq_ids.map(function (f) { return { id: f, titulo: por(FAQS, f).question, destino: "faq-detalle.html?id=" + f }; }))));
    }
    armar(d, d.policy_name, contenido, [
      ["Tipo", C.TIPOS[d.policy_type]], ["Nivel de autoridad", d.authority_level + " de 5"], ["Categoría", C.CATEGORIAS[d.category]], ["Subcategoría", d.subcategory],
      ["Versión", d.version], ["Vigente desde", C.fecha(d.effective_date)], ["Vigente hasta", d.expiration_date ? C.fecha(d.expiration_date) : "Sin fecha de fin"],
      ["Última verificación", C.fecha(d.last_verified)], ["Sustituye a", d.supersedes ? C.enlace("mono", d.supersedes, "politica-detalle.html?id=" + d.supersedes) : null],
      ["Canal", C.CANALES[d.channel]], ["Mercado", d.market === "global" ? "Todos los países" : d.market], ["Origen de la compra", C.ORIGENES[d.purchase_origin]],
      ["Tipo de cliente", d.customer_type], ["Categoría de producto", d.product_category], ["Idioma", "Español"], ["Responsable", d.source],
      ["Requiere escalamiento", siNo(d.requires_human_escalation)], ["Cambia con el tiempo", siNo(d.is_time_sensitive)],
      ["Estado en la base", d.status, "mono"], ["Secciones", d.sections.length], ["Tamaño", caracteres(d)]
    ]);
  }

  $("volver").href = C.direccion(LISTA, url, { id: null });
  if (estadoMaqueta === "error") {
    raiz.append(C.crear("h1", "", "Detalle del documento"), C.aviso("error", "alert-circle", "No pudimos consultar el documento", "Inténtalo de nuevo.",
      C.enlace("btn btn-secondary", "Reintentar", C.direccion(window.location.pathname.split("/").pop(), url), "refresh")));
  } else if (!documento) {
    raiz.append(C.crear("h1", "", "Documento no encontrado"), C.aviso("info", "info-circle", "No encontramos ese documento", "Revisa el identificador o vuelve a la lista."));
  } else if (esFaq) {
    mostrarFaq(documento);
  } else {
    mostrarPolitica(documento);
  }
  C.pintarIconos();
  if (/^#seccion-\d$/.test(window.location.hash) && $(window.location.hash.slice(1))) {
    $(window.location.hash.slice(1)).scrollIntoView();
  }
})();
