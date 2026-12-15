/* Maqueta de los catálogos de FAQs (RF-59) y de políticas (RF-61).
 * El estado de la página vive en la dirección: consulta, tipo, orden, direccion, tamano y pagina.
 * La búsqueda es una simulación en el navegador: la semántica usa una lista corta de sinónimos.
 * La aplicación usará $search, $vectorSearch y $rankFusion. */
(function () {
  "use strict";

  var C = window.WM_COMUN;
  var $ = C.$;
  var cual = document.body.dataset.catalogo;
  var esFaq = cual === "faqs";
  var LISTA = cual + ".html";
  var DETALLE = esFaq ? "faq-detalle.html" : "politica-detalle.html";
  var DOCUMENTOS = window.WM_CATALOGO[cual];
  var MAXIMO = 50;

  var url = new URLSearchParams(window.location.search);
  var permitido = function (nombre, valores, omision) { var v = url.get(nombre); return valores.indexOf(v) >= 0 ? v : omision; };
  var consulta = (url.get("consulta") || "").trim();
  var tipo = permitido("tipo", ["texto", "semantica", "hibrida"], "hibrida");
  var tamano = Number(permitido("tamano", ["25", "50", "100"], "25"));
  var estadoMaqueta = url.get("estado");

  var AYUDAS = {
    texto: "Busca las palabras que escribes. Es la mejor para códigos e identificadores, como BIENVENIDA.",
    semantica: "Busca por significado, aunque el documento use otras palabras.",
    hibrida: "Combina las dos: palabras y significado."
  };
  var NOMBRES = { texto: "texto completo", semantica: "semántica", hibrida: "híbrida" };

  /* ---------- Orden ---------- */

  var VALORES = {
    id: function (d) { return d.id; },
    titulo: function (d) { return (d.question || d.policy_name).replace(/^[¿¡]/, ""); },
    categoria: function (d) { return C.CATEGORIAS[d.category] + " " + d.subcategory; },
    tipo: function (d) { return d.authority_level; },
    version: function (d) { return d.version; },
    desde: function (d) { return d.effective_date || ""; },
    hasta: function (d) { return d.expiration_date || ""; },
    verificacion: function (d) { return d.last_verified; },
    secciones: function (d) { return d.sections.length; },
    tamano: function (d) { return d.size; },
    estado: function (d) { return C.ESTADOS[d.status][0]; }
  };
  var ordenes = Array.from($("orden").options).map(function (o) { return o.value; });
  if (consulta) {
    $("orden").prepend(new Option("Relevancia", "relevancia"));
    ordenes.unshift("relevancia");
  }
  var orden = permitido("orden", ordenes, consulta ? "relevancia" : "id");
  var direccion = permitido("direccion", ["asc", "desc"], "asc");

  function ordenar(filas) {
    if (orden === "relevancia") { return filas; }
    var signo = direccion === "asc" ? 1 : -1;
    var valor = VALORES[orden];
    return filas.slice().sort(function (a, b) {
      var x = valor(a.d);
      var y = valor(b.d);
      if (x === "" || y === "") { if (x !== y) { return x === "" ? 1 : -1; } }
      var r = typeof x === "number" ? x - y : String(x).localeCompare(String(y), "es", { numeric: true });
      return r ? r * signo : a.d.id.localeCompare(b.d.id);
    });
  }

  /* ---------- Búsqueda simulada ---------- */

  var VACIAS = " a al algo como con cual cuando cuanto cuanta cuantos de del el en es esta este la las lo los me mi no para pero por que quien se si sin su sus tengo tiene un una uno y ya o ";
  var SINONIMOS = [
    [/arrepent|ya no quier/, "cambio opinion devolucion"], [/regres|retorn/, "devolucion devolver"], [/dinero|plata|pagaron/, "reembolso"],
    [/paquete|paqueteria/, "envio pedido entrega"], [/tard|demor|no llega/, "retraso entrega envio"], [/perdi|extrav/, "extravio entrega"],
    [/roto|rota|quebr|derram/, "dano transito defectuoso"], [/olor|aroma/, "fragancia"], [/alergi|irrit|roncha/, "reaccion ingredientes piel"],
    [/cupon|vale/, "codigo promocional descuento"], [/punto|membres/, "aura circulo puntos"], [/robaron|estafa|hacke/, "fraude seguridad"]
  ];

  function normalizar(t) {
    return t.toLowerCase().normalize("NFD").replace(/[̀-ͯ]/g, "");
  }

  function raices(t) {
    return normalizar(t).split(/[^a-z0-9]+/).filter(function (p) { return p.length > 1 && VACIAS.indexOf(" " + p + " ") < 0; })
      .map(function (p) { return /\d/.test(p) ? p : p.slice(0, 6); });
  }

  function ampliar(t) {
    var n = normalizar(t);
    return SINONIMOS.reduce(function (r, s) { return s[0].test(n) ? r + " " + s[1] : r; }, t);
  }

  function partes(d) {
    if (esFaq) { return [{ titulo: d.id + " " + d.question + " " + d.keywords.join(" "), texto: d.alt_questions.join(" ") + " " + d.answer, muestra: d.answer }]; }
    return d.sections.map(function (s) {
      return { titulo: d.id + " " + d.policy_name + " " + s.title, texto: s.text, muestra: s.text, seccion: s };
    });
  }

  /* Solo busca en documentos vigentes (RF-43). De cada política queda su mejor sección. */
  function puntuar(terminos) {
    var unicos = Array.from(new Set(terminos));
    return DOCUMENTOS.filter(function (d) { return C.ESTADOS[d.status][0] === "Vigente"; }).map(function (d) {
      return partes(d).reduce(function (mejor, p) {
        var titulo = " " + normalizar(p.titulo).replace(/[^a-z0-9]+/g, " ");
        var texto = " " + normalizar(p.texto).replace(/[^a-z0-9]+/g, " ");
        var puntos = unicos.reduce(function (s, r) { return s + (titulo.indexOf(" " + r) >= 0 ? 3 : 0) + (texto.indexOf(" " + r) >= 0 ? 1 : 0); }, 0);
        return puntos > mejor.puntos ? { d: d, puntos: puntos, parte: p } : mejor;
      }, { d: d, puntos: 0, parte: null });
    }).filter(function (r) { return r.puntos > (unicos.length > 2 ? 2 : 0); })
      .sort(function (a, b) { return b.puntos - a.puntos || a.d.id.localeCompare(b.d.id); });
  }

  function buscar() {
    var texto = puntuar(raices(consulta));
    var semantica = puntuar(raices(ampliar(consulta)));
    var posicion = function (lista, d) { return lista.findIndex(function (r) { return r.d === d; }) + 1; };
    var lista;
    if (tipo === "texto") { lista = texto; }
    else if (tipo === "semantica") { lista = semantica; }
    else {
      lista = semantica.map(function (r) {
        var t = posicion(texto, r.d);
        var s = posicion(semantica, r.d);
        return { d: r.d, parte: r.parte, rrf: 1 / (60 + s) + (t ? 1 / (60 + t) : 0), origen: (t ? "Texto: " + t + ".º · " : "") + "Semántica: " + s + ".º" };
      }).sort(function (a, b) { return b.rrf - a.rrf; });
    }
    return lista.slice(0, MAXIMO).map(function (r, i) { r.lugar = i + 1; return r; });
  }

  /* ---------- Tabla ---------- */

  function celda(principal, secundario, clase) {
    var td = C.crear("td", clase);
    td.append(principal instanceof Node ? principal : C.crear("span", "", principal));
    if (secundario) { td.append(secundario instanceof Node ? secundario : C.crear("span", "celda-secundaria", secundario)); }
    return td;
  }

  function aDetalle(d, seccion) {
    return C.direccion(DETALLE, url, { id: d.id }) + (seccion ? "#seccion-" + seccion.n : "");
  }

  function celdaTitulo(r) {
    var td = celda(C.enlace("", r.d.question || r.d.policy_name, aDetalle(r.d)));
    td.className = "celda-titulo";
    if (r.parte) {
      if (r.parte.seccion) {
        td.appendChild(C.enlace("celda-secundaria", "Sección " + r.parte.seccion.n + ". " + r.parte.seccion.title, aDetalle(r.d, r.parte.seccion)));
      }
      td.appendChild(C.crear("span", "celda-fragmento", r.parte.muestra));
      if (r.origen) { td.appendChild(C.crear("span", "celda-secundaria", r.origen)); }
    } else if (r.d.is_time_sensitive) {
      td.appendChild(C.crear("span", "celda-secundaria", "Información que cambia con el tiempo"));
    }
    return td;
  }

  function fila(r) {
    var d = r.d;
    var tr = C.crear("tr");
    if (consulta) { tr.appendChild(celda(r.lugar + ".º", null, "num")); }
    tr.append(celda(C.crear("span", "mono", d.id), esFaq ? null : "Versión " + d.version), celdaTitulo(r), celda(C.CATEGORIAS[d.category], d.subcategory));
    if (esFaq) {
      tr.append(celda(d.product_name ? "Producto" : d.scope === "general" ? "General" : "Categoría", d.product_name), celda(C.fecha(d.last_verified), null, "celda-fecha"));
    } else {
      tr.append(celda(C.TIPOS[d.policy_type], "Autoridad " + d.authority_level, "celda-tipo"), celda(C.CANALES[d.channel]),
        celda("Desde " + C.fecha(d.effective_date), d.expiration_date ? "Hasta " + C.fecha(d.expiration_date) : "Sin fecha de fin", "celda-fecha"), celda(String(d.sections.length), null, "num"));
    }
    tr.append(celda(d.size.toLocaleString("es-MX"), "caracteres", "num"), celda(C.insignia(d.status)));
    return tr;
  }

  function cabecera() {
    var lugar;
    document.querySelectorAll("th[data-col]").forEach(function (th) {
      var col = th.dataset.col;
      if (ordenes.indexOf(col) < 0) { return; }
      var activa = col === orden;
      var siguiente = activa && direccion === "asc" ? "desc" : "asc";
      var boton = C.enlace("orden-columna", th.textContent, C.direccion(LISTA, url, { orden: col, direccion: siguiente, pagina: null }));
      boton.setAttribute("aria-label", th.textContent + ". Ordenar de forma " + (siguiente === "asc" ? "ascendente" : "descendente"));
      if (activa) {
        th.setAttribute("aria-sort", direccion === "asc" ? "ascending" : "descending");
        boton.dataset.icon = direccion === "asc" ? "chevron-up" : "chevron-down";
      }
      th.replaceChildren(boton);
    });
    if (consulta) {
      lugar = C.crear("th", "num", "Lugar");
      lugar.scope = "col";
      document.querySelector(".catalogo-tabla thead tr").prepend(lugar);
    }
  }

  function paginar(total, pagina, paginas) {
    var nav = $("paginacion");
    var botones = C.crear("div", "pagination-buttons");
    function boton(contenido, destino, icono, activa) {
      var b;
      if (!destino) { b = C.crear("button", "btn btn-tertiary", contenido); b.type = "button"; b.disabled = true; if (icono) { b.dataset.icon = icono; } }
      else { b = C.enlace("btn btn-tertiary", contenido, C.direccion(LISTA, url, { pagina: destino }), icono); }
      if (activa) { b.classList.add("page-number"); b.setAttribute("aria-current", "page"); }
      if (/^\d+$/.test(contenido)) { b.setAttribute("aria-label", "Página " + contenido); }
      botones.appendChild(b);
    }
    nav.appendChild(C.crear("p", "pagination-summary", ((pagina - 1) * tamano + 1) + "–" + Math.min(total, pagina * tamano) + " de " + total));
    if (paginas === 1) { return; }
    boton("Anterior", pagina > 1 ? pagina - 1 : null, "chevron-left");
    for (var n = 1; n <= paginas; n += 1) { boton(String(n), n, null, n === pagina); }
    boton("Siguiente", pagina < paginas ? pagina + 1 : null, "chevron-right");
    nav.appendChild(botones);
  }

  function ocultarTabla() {
    $("tabla-contenedor").hidden = true;
    $("paginacion").hidden = true;
    document.querySelector(".catalogo-selectores").hidden = true;
  }

  function mostrar() {
    var filas;
    var paginas;
    var pagina;
    if (estadoMaqueta === "cargando") {
      $("resumen").textContent = "Cargando…";
      $("filas").innerHTML = new Array(6).join("<tr><td colspan=\"12\"><div class=\"skeleton\"></div></td></tr>");
      $("tabla-contenedor").setAttribute("aria-busy", "true");
      return;
    }
    if (estadoMaqueta === "error") {
      ocultarTabla();
      $("resumen").textContent = "Sin datos";
      $("avisos").appendChild(C.aviso("error", "alert-circle", "No pudimos consultar los documentos", "Inténtalo de nuevo. Tu consulta se conservó.",
        C.enlace("btn btn-secondary", "Reintentar", C.direccion(LISTA, url), "refresh")));
      return;
    }
    if (estadoMaqueta === "sin-vectores") {
      ocultarTabla();
      $("resumen").textContent = "Búsqueda sin resultados";
      $("avisos").appendChild(C.aviso("warning", "alert-triangle", "No pude usar la búsqueda de vectores", "La búsqueda de texto completo sigue disponible. No cambié el tipo que elegiste.",
        C.enlace("btn btn-secondary", "Buscar en texto completo", C.direccion(LISTA, url, { tipo: "texto" }), "search")));
      return;
    }
    filas = consulta ? buscar() : DOCUMENTOS.map(function (d) { return { d: d }; });
    if (!filas.length) {
      ocultarTabla();
      $("resumen").textContent = "0 resultados";
      $("avisos").appendChild(C.aviso("info", "info-circle", "No encontramos documentos vigentes para «" + consulta + "»", "Prueba con otras palabras o con otro tipo de búsqueda.",
        C.enlace("btn btn-secondary", esFaq ? "Ver todas las FAQs" : "Ver todas las políticas", LISTA)));
      return;
    }
    $("resumen").textContent = consulta
      ? filas.length + (filas.length === 1 ? " resultado" : " resultados") + " de la búsqueda " + NOMBRES[tipo]
      : filas.length + (esFaq ? " FAQs" : " políticas");
    paginas = Math.ceil(filas.length / tamano);
    pagina = Math.min(paginas, Math.max(1, parseInt(url.get("pagina"), 10) || 1));
    ordenar(filas).slice((pagina - 1) * tamano, pagina * tamano).forEach(function (r) { $("filas").appendChild(fila(r)); });
    paginar(filas.length, pagina, paginas);
  }

  /* ---------- Controles ---------- */

  $("consulta").value = consulta;
  $("orden").value = orden;
  $("direccion").value = direccion;
  $("direccion").disabled = orden === "relevancia";
  $("tamano").value = String(tamano);
  $("limpiar").hidden = !consulta;
  document.querySelector("input[name=tipo][value=" + tipo + "]").checked = true;
  $("consulta-ayuda").textContent = AYUDAS[tipo];

  ["orden", "direccion", "tamano"].forEach(function (id) {
    $(id).addEventListener("change", function () {
      var cambios = { pagina: null };
      cambios[id] = $(id).value;
      window.location.href = C.direccion(LISTA, url, cambios);
    });
  });
  $("busqueda").addEventListener("change", function (ev) {
    if (ev.target.name === "tipo") { $("consulta-ayuda").textContent = AYUDAS[ev.target.value]; }
  });
  $("busqueda").addEventListener("submit", function (ev) {
    if (!$("consulta").value.trim()) {
      ev.preventDefault();
      $("consulta-error").hidden = false;
      $("consulta").setAttribute("aria-invalid", "true");
      $("consulta").focus();
    }
  });
  $("consulta").addEventListener("input", function () {
    $("consulta-error").hidden = true;
    $("consulta").removeAttribute("aria-invalid");
  });

  cabecera();
  mostrar();
  C.pintarIconos();
})();
