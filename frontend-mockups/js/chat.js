/* Maqueta del chat con el agente de IA (RF-51 a RF-56). El cliente se identifica en identificar-cliente.js (RF-57).
 * Los mensajes son de ejemplo: aquí no se llama a ningún servicio. En la aplicación, el saludo,
 * las respuestas y la despedida los escribe el LLM según prompts/identidad-agente.md. */
(function () {
  "use strict";

  var $ = function (id) { return document.getElementById(id); };
  var lista = $("chat-mensajes");
  var historial = $("chat-historial");
  var texto = $("chat-texto");
  var estadoInicial = new URLSearchParams(window.location.search).get("estado") || "desconectado";
  var conCliente = !/^(general|cliente-)/.test(estadoInicial);
  var clienteId = 1;
  var primeraPregunta = null;
  var hora = { h: 10, m: 41 };

  var PREGUNTA_PLAZO = "¿Cuántos días tiene para devolver algo que ya no quiere?";
  var CONSULTANDO = "Consultando políticas y pedidos…";
  var SALUDO = "Hola. Soy Copiloto ROC, el agente de IA de Wellmart. Puedo ayudarte con políticas y preguntas frecuentes, pedidos, productos y precios, y con casos que deban escalarse.";
  var SALUDO_CLIENTE = "Ya hay un cliente identificado, así que también puedo consultar sus pedidos. ¿Qué tipo de consulta o ayuda necesitas?";
  var SALUDO_GENERAL = "No hay un cliente identificado. Para consultar pedidos, primero identifícalo. ¿Qué tipo de consulta o ayuda necesitas?";
  var DESPEDIDA = "Gracias por la consulta. Cierro esta conversación. Hasta luego.";

  var FUENTES = {
    "POL-DEVO-001, sección 2": {
      titulo: "Plazo oficial para solicitar una devolución",
      texto: "Dispones de un plazo único de 30 días naturales contados a partir de la fecha de entrega registrada del pedido para solicitar la devolución de uno o varios artículos elegibles."
    }
  };
  var PLAZO = {
    parrafos: ["Tiene 30 días naturales desde la fecha de entrega registrada del pedido. El plazo aplica a los artículos elegibles."],
    fuente: "POL-DEVO-001, sección 2",
    rastro: ["Memoria de corto plazo: conversación leída", "Políticas y preguntas frecuentes: búsqueda híbrida", "Comprobación de la respuesta: correcta"]
  };
  var PEDIDO = {
    parrafos: ["El pedido WM-0016 está enviado con Centro Envíos. La guía es CE-1016."],
    pedido: "WM-0016",
    rastro: ["Memoria de corto plazo: conversación leída", "Consulta de pedido: correcta", "Comprobación de la respuesta: correcta"]
  };

  function icono(nombre) {
    return "<svg class=\"icon\" viewBox=\"0 0 24 24\" aria-hidden=\"true\" focusable=\"false\">" +
      ((window.WM_ICONOS || {})[nombre] || "") + "</svg>";
  }

  function pintarIconos(raiz) {
    raiz.querySelectorAll("[data-icon]").forEach(function (nodo) {
      if (!nodo.querySelector("svg.icon")) {
        nodo.insertAdjacentHTML("afterbegin", icono(nodo.dataset.icon));
      }
    });
  }

  function crear(etiqueta, clase, contenido) {
    var nodo = document.createElement(etiqueta);
    if (clase) { nodo.className = clase; }
    if (contenido !== undefined) { nodo.textContent = contenido; }
    return nodo;
  }

  function crearBoton(clase, contenido, nombreIcono) {
    var boton = crear("button", clase, contenido);
    boton.type = "button";
    if (nombreIcono) { boton.dataset.icon = nombreIcono; }
    return boton;
  }

  function avanzarHora() {
    hora.m += 1;
    if (hora.m === 60) { hora.m = 0; hora.h += 1; }
  }

  function horaTexto() {
    return String(hora.h).padStart(2, "0") + ":" + String(hora.m).padStart(2, "0");
  }

  /* Un mensaje nuevo no mueve al operador si está leyendo más arriba. */
  function agregar(nodo, forzar) {
    var estabaAbajo = historial.scrollHeight - historial.scrollTop - historial.clientHeight < 120;
    lista.appendChild(nodo);
    pintarIconos(nodo);
    if (estabaAbajo || forzar) {
      historial.scrollTop = historial.scrollHeight;
    } else {
      $("chat-nuevo").hidden = false;
    }
  }

  function marca(contenido) {
    agregar(crear("li", "chat-marca", contenido + ", 13 dic 2026, " + horaTexto() + " CST (UTC−06:00)"), true);
  }

  function crearMensaje(deOperador) {
    var li = crear("li", "chat-mensaje " + (deOperador ? "chat-mensaje-operador" : "chat-mensaje-agente"));
    var avatar = crear("span", "chat-avatar " + (deOperador ? "chat-avatar-operador" : "chat-avatar-agente"), deOperador ? "ML" : "");
    var burbuja = crear("div", "chat-burbuja");
    avatar.setAttribute("aria-hidden", "true");
    if (deOperador) {
      li.append(burbuja, avatar);
    } else {
      avatar.dataset.icon = "sparkles";
      li.append(avatar, burbuja);
    }
    return { li: li, burbuja: burbuja };
  }

  function ponerHora(li, autor) {
    var tiempo = crear("time", "chat-hora", autor + ", " + horaTexto());
    tiempo.dateTime = "2026-12-13T" + horaTexto() + ":00-06:00";
    li.appendChild(tiempo);
  }

  function decirOperador(contenido) {
    var m = crearMensaje(true);
    avanzarHora();
    if (primeraPregunta === null) { primeraPregunta = contenido; }
    m.burbuja.appendChild(crear("p", "", contenido));
    ponerHora(m.li, "Tú");
    agregar(m.li, true);
  }

  function crearPie(respuesta) {
    var pie = crear("div", "chat-pie");
    if (respuesta.fuente) {
      var cita = crearBoton("cite", respuesta.fuente, "book-2");
      cita.dataset.fuente = respuesta.fuente;
      pie.appendChild(cita);
    }
    if (respuesta.pedido) {
      var enlace = crear("a", "cite", "Pedido " + respuesta.pedido);
      enlace.href = "pedidos.html?cliente=1&pedido=" + respuesta.pedido + "&origen=inicio";
      enlace.dataset.icon = "package";
      pie.appendChild(enlace);
    }
    if (respuesta.recuerdo) {
      var origen = crear("span", "chat-origen", "De esta conversación");
      origen.dataset.icon = "message-circle";
      pie.appendChild(origen);
    }
    if (respuesta.rastro) {
      var copiar = crearBoton("btn btn-tertiary btn-icon", "", "copy");
      copiar.setAttribute("aria-label", "Copiar respuesta");
      copiar.dataset.copiar = respuesta.parrafos.join("\n");
      pie.appendChild(copiar);
    }
    return pie;
  }

  function crearRastro(pasos) {
    var rastro = crear("details", "chat-rastro");
    var listaPasos = crear("ol");
    var titulo = crear("summary", "", "Cómo se obtuvo la respuesta");
    titulo.dataset.icon = "chevron-right";
    rastro.appendChild(titulo);
    pasos.forEach(function (paso) { listaPasos.appendChild(crear("li", "", paso)); });
    rastro.appendChild(listaPasos);
    return rastro;
  }

  function decirAgente(respuesta) {
    var m = crearMensaje(false);
    var pie = crearPie(respuesta);
    respuesta.parrafos.forEach(function (p) { m.burbuja.appendChild(crear("p", "", p)); });
    if (pie.childElementCount) { m.burbuja.appendChild(pie); }
    if (respuesta.rastro) { m.burbuja.appendChild(crearRastro(respuesta.rastro)); }
    ponerHora(m.li, "Copiloto ROC");
    agregar(m.li);
  }

  function escribiendo(contenido) {
    var m = crearMensaje(false);
    var puntos = crear("span", "chat-puntos");
    m.li.id = "chat-escribiendo";
    m.burbuja.classList.add("chat-escribiendo");
    puntos.setAttribute("aria-hidden", "true");
    puntos.innerHTML = "<i></i><i></i><i></i>";
    m.burbuja.append(puntos, crear("span", "", contenido));
    agregar(m.li, true);
  }

  function dejarDeEscribir() {
    var nodo = $("chat-escribiendo");
    if (nodo) { nodo.remove(); }
  }

  function aviso(tipo, titulo, contenido, boton) {
    var li = crear("li", "chat-aviso alert alert-" + tipo);
    var simbolo = crear("span");
    var cuerpo = crear("div");
    simbolo.dataset.icon = tipo === "error" ? "alert-circle" : "arrow-up-right";
    cuerpo.append(crear("strong", "alert-title", titulo), crear("p", "", contenido));
    if (boton) {
      var b = crearBoton("btn btn-secondary", boton.texto, "refresh");
      b.addEventListener("click", function () { li.remove(); boton.accion(); });
      cuerpo.appendChild(b);
    }
    li.append(simbolo, cuerpo);
    agregar(li, true);
  }

  function tarjeta(titulo, contenido, botones) {
    var li = crear("li", "chat-tarjeta");
    var fila = crear("div", "cluster");
    li.append(crear("h2", "", titulo), crear("p", "", contenido));
    botones.forEach(function (b) {
      var boton = crearBoton("btn " + b.clase, b.texto);
      boton.addEventListener("click", function () {
        var resultado = crear("p", "muted", b.resultado);
        resultado.tabIndex = -1;
        fila.replaceWith(resultado);
        resultado.focus();
      });
      fila.appendChild(boton);
    });
    li.appendChild(fila);
    agregar(li, true);
  }

  /* conexion: desconectado, conectando, conectado, respondiendo o cerrando */
  function fijarConexion(conexion) {
    var etiquetas = {
      desconectado: "Agente desconectado",
      conectando: "Conectando…",
      conectado: "Agente conectado",
      respondiendo: "Agente conectado",
      cerrando: "Desconectando…"
    };
    var hayConversacion = conexion === "conectado" || conexion === "respondiendo";
    $("chat-estado").dataset.conexion = hayConversacion ? "conectado" : conexion;
    $("chat-estado-texto").textContent = etiquetas[conexion];
    $("conectar").disabled = conexion !== "desconectado";
    $("desconectar").disabled = conexion !== "conectado";
    $("chat-enviar").disabled = conexion !== "conectado";
    texto.disabled = !hayConversacion;
    texto.placeholder = hayConversacion ? "Escribe un mensaje…" : "Conecta al agente para escribir";
    texto.closest(".chat-caja").classList.toggle("esta-inactiva", !hayConversacion);
    $("chat-vacio").hidden = conexion !== "desconectado" || lista.childElementCount > 0;
  }

  function saludar() {
    dejarDeEscribir();
    marca("Agente conectado");
    decirAgente({ parrafos: [SALUDO, conCliente ? SALUDO_CLIENTE : SALUDO_GENERAL] });
    fijarConexion("conectado");
  }

  function conectar() {
    lista.replaceChildren();
    primeraPregunta = null;
    fijarConexion("conectando");
    escribiendo("Conectando al agente…");
    window.setTimeout(function () { saludar(); texto.focus(); }, 1100);
  }

  function despedirse() {
    dejarDeEscribir();
    avanzarHora();
    decirAgente({ parrafos: [DESPEDIDA] });
    marca("Agente desconectado");
    if (conCliente && primeraPregunta !== null) {
      tarjeta("¿Guardar el resumen en la memoria del cliente?",
        "Preguntó por el plazo de devolución y por el estado de un pedido.", [
          { texto: "Guardar resumen", clase: "btn-primary", resultado: "Resumen guardado con tu aprobación." },
          { texto: "No guardar", clase: "btn-secondary", resultado: "No se guardó ningún resumen." }
        ]);
    }
    fijarConexion("desconectado");
  }

  function desconectar() {
    fijarConexion("cerrando");
    escribiendo("Cerrando la conversación…");
    window.setTimeout(function () { despedirse(); $("conectar").focus({ preventScroll: true }); }, 1100);
  }

  function respuestaPara(consulta) {
    var c = consulta.toLowerCase();
    if (/primero|al inicio|te pregunt/.test(c)) {
      return { parrafos: ["Lo primero que me preguntaste fue: «" + primeraPregunta + "»."], recuerdo: true };
    }
    if (/wm-0016/.test(c)) {
      if (!conCliente) { return { parrafos: ["Para consultar un pedido, primero identifica al cliente."] }; }
      return clienteId === 1 ? PEDIDO : { parrafos: ["No encontré el pedido WM-0016 entre los pedidos de este cliente."] };
    }
    if (/devol|regres/.test(c)) { return PLAZO; }
    if (/gracias/.test(c)) { return { parrafos: ["Con gusto. ¿Necesitas algo más?"] }; }
    if (/^hola|^buen/.test(c)) { return { parrafos: ["Hola. ¿Qué tipo de consulta o ayuda necesitas?"] }; }
    return { parrafos: ["Esta maqueta solo responde a mensajes de ejemplo: el plazo de devolución, el pedido WM-0016, qué preguntaste primero, un saludo o un agradecimiento."] };
  }

  function responder(respuesta) {
    fijarConexion("respondiendo");
    escribiendo(CONSULTANDO);
    window.setTimeout(function () {
      dejarDeEscribir();
      decirAgente(respuesta);
      fijarConexion("conectado");
      texto.focus({ preventScroll: true });
    }, 1200);
  }

  function enviar(consulta) {
    decirOperador(consulta);
    responder(respuestaPara(consulta));
  }

  function conversacionDeEjemplo() {
    saludar();
    [PREGUNTA_PLAZO, "¿Dónde está su pedido WM-0016?", "¿Qué fue lo primero que te pregunté?"].forEach(function (pregunta) {
      decirOperador(pregunta);
      decirAgente(respuestaPara(pregunta));
    });
  }

  /* Catálogo de estados: chat.html?estado=… */
  var ESTADOS = {
    trabajando: mostrarActividad,
    expandido: mostrarActividad,
    "actividad-fallida": mostrarActividad,
    cancelado: mostrarActividad,
    reconectando: mostrarActividad,
    desconectado: function () { fijarConexion("desconectado"); },
    general: function () { fijarConexion("desconectado"); },
    conectando: function () { fijarConexion("conectando"); escribiendo("Conectando al agente…"); },
    conectado: saludar,
    "general-conectado": saludar,
    conversacion: conversacionDeEjemplo,
    respondiendo: function () {
      saludar();
      decirOperador(PREGUNTA_PLAZO);
      fijarConexion("respondiendo");
      escribiendo(CONSULTANDO);
    },
    "propuesta-memoria": function () {
      saludar();
      decirOperador("La clienta prefiere devolver siempre sus compras en la tienda.");
      decirAgente({ parrafos: ["Entendido. Puedo recordar esta preferencia si la apruebas."] });
      tarjeta("¿Recordar esta preferencia para futuras conversaciones?", "Prefiere devolver sus compras en la tienda física de su país.", [
        { texto: "Aprobar y guardar", clase: "btn-primary", resultado: "Memoria guardada con tu aprobación." },
        { texto: "Descartar", clase: "btn-secondary", resultado: "La propuesta se descartó." }
      ]);
    },
    escalamiento: function () {
      saludar();
      decirOperador("El cliente no reconoce un cargo en su tarjeta.");
      aviso("warning", "Este caso debe escalarse", "Motivo: un cargo que el cliente no reconoce. Destino: Seguridad y Prevención de Fraude (seguridad@wellmart.example).");
    },
    despedida: function () { conversacionDeEjemplo(); despedirse(); },
    "error-conexion": function () {
      aviso("error", "No pudimos conectar al agente", "La conversación no empezó. Inténtalo de nuevo.", { texto: "Reintentar", accion: conectar });
      fijarConexion("desconectado");
    },
    "error-respuesta": function () {
      saludar();
      decirOperador(PREGUNTA_PLAZO);
      aviso("error", "No pudimos generar la respuesta", "Tu mensaje se conservó. Inténtalo de nuevo.", {
        texto: "Reintentar",
        accion: function () { responder(PLAZO); }
      });
    }
  };

  // RF-63. Estados de ejemplo del mismo turno, sin llamadas al servidor.
  function mostrarActividad() {
    var fallo = estadoInicial === "actividad-fallida";
    var sinCanal = estadoInicial === "reconectando";
    var panel = $("actividad");
    var pasos = $("actividad-pasos");
    var vista = $("actividad-vista");
    var cancelar = $("actividad-cancelar");
    var titulo = $("actividad-titulo");
    var nota = $("actividad-nota");
    var anuncio = $("actividad-anuncio");
    var estados = {
      COMPLETED: ["circle-check", "Completada"],
      RUNNING: ["loader-2", "En curso"],
      FAILED: ["alert-circle", "Fallida"],
      PENDING: ["clock", "Pendiente"]
    };
    saludar();
    decirOperador("¿Dónde está el pedido WM-0016 y qué puede hacer si ya se retrasó?");
    var pregunta = lista.lastElementChild;

    function mostrarEnPantalla() {
      if (window.matchMedia("(max-width: 767px)").matches) {
        historial.closest(".chat-panel").scrollIntoView({ block: "center" });
      }
    }

    function cancelarTurno() {
      panel.hidden = true;
      var marcaTurno = crear("span", "actividad-cancelada", "Turno cancelado");
      marcaTurno.dataset.icon = "circle-x";
      pregunta.querySelector(".chat-burbuja").appendChild(marcaTurno);
      pintarIconos(pregunta);
      fijarConexion("conectado");
      anuncio.textContent = "Turno cancelado. Tu pregunta se ha conservado.";
      historial.scrollTop = historial.scrollHeight;
    }
    if (estadoInicial === "cancelado") { cancelarTurno(); mostrarEnPantalla(); return; }
    fijarConexion("respondiendo");
    panel.hidden = false;
    panel.classList.toggle("actividad-sin-canal", sinCanal);
    var actual = sinCanal ? "Reconectando…" : "Redactando la respuesta";
    var filas = [
      ["Conversación leída", "COMPLETED"],
      [fallo ? "No se pudieron consultar las memorias del cliente" : "Memorias del cliente consultadas", fallo ? "FAILED" : "COMPLETED"],
      ["Políticas y preguntas frecuentes consultadas", "COMPLETED"],
      ["Pedido consultado", "COMPLETED"]
    ];
    if (!sinCanal) { filas.push([actual, "RUNNING"]); }
    filas.push(["Comprobación de la respuesta", "PENDING"]);
    filas.forEach(function (paso) {
      var estado = estados[paso[1]];
      var fila = crear("li", "actividad-paso");
      var simbolo = crear("span");
      fila.dataset.estado = paso[1];
      simbolo.dataset.icon = estado[0];
      simbolo.setAttribute("aria-hidden", "true");
      fila.append(simbolo, crear("span", "", paso[0]), crear("span", "sr-only", estado[1]));
      pasos.appendChild(fila);
    });
    pintarIconos(pasos);
    if (sinCanal) {
      nota.textContent = "El turno continúa. Se muestran los últimos pasos recibidos. Podrás cancelar cuando vuelva la conexión.";
      cancelar.disabled = true;
    } else if (fallo) {
      nota.textContent = "El agente puede continuar sin las memorias del cliente.";
    }
    function cambiarVista(expandida) {
      vista.setAttribute("aria-expanded", String(expandida));
      $("actividad-vista-texto").textContent = expandida ? "Ver menos" : "Ver actividades";
      pasos.hidden = !expandida;
      nota.hidden = !sinCanal && !(fallo && expandida);
      titulo.textContent = expandida && !sinCanal ? "Actividad del agente" : actual;
      historial.scrollTop = historial.scrollHeight;
    }
    cambiarVista(estadoInicial !== "trabajando");
    mostrarEnPantalla();
    anuncio.textContent = fallo ? "Falló la consulta de memorias. El agente sigue redactando." : actual;
    vista.addEventListener("click", function () { cambiarVista(pasos.hidden); });
    cancelar.addEventListener("click", function () { cancelarTurno(); texto.focus({ preventScroll: true }); });
  }

  function avisar(contenido) {
    var toast = $("toast");
    toast.textContent = contenido;
    toast.hidden = false;
    window.setTimeout(function () { toast.hidden = true; }, 4000);
  }

  function configurarMensajes() {
    var dialogo = $("source-dialog");
    var origen = null;
    function cerrar() {
      dialogo.hidden = true;
      if (origen) { origen.focus(); }
    }
    lista.addEventListener("click", function (ev) {
      var cita = ev.target.closest("[data-fuente]");
      var copiar = ev.target.closest("[data-copiar]");
      if (cita) {
        origen = cita;
        $("source-dialog-title").textContent = FUENTES[cita.dataset.fuente].titulo;
        $("source-identifier").textContent = cita.dataset.fuente;
        $("source-fragment").textContent = FUENTES[cita.dataset.fuente].texto;
        dialogo.hidden = false;
        $("source-dialog-title").focus();
      } else if (copiar) {
        (navigator.clipboard ? navigator.clipboard.writeText(copiar.dataset.copiar) : Promise.reject()).then(
          function () { avisar("Respuesta copiada."); },
          function () { avisar("No se pudo copiar. Selecciona el texto manualmente."); });
      }
    });
    $("source-close").addEventListener("click", cerrar);
    $("source-back").addEventListener("click", cerrar);
    dialogo.addEventListener("keydown", function (ev) {
      var alFinal = document.activeElement === $("source-back");
      if (ev.key === "Escape") { cerrar(); }
      if (ev.key === "Tab" && ev.shiftKey && !alFinal) { ev.preventDefault(); $("source-back").focus(); }
      if (ev.key === "Tab" && !ev.shiftKey && alFinal) { ev.preventDefault(); $("source-close").focus(); }
    });
  }

  function mostrarCliente() {
    var esAna = conCliente && clienteId === 1;
    $("identify-title").textContent = conCliente ? "Perfil del cliente" : "Identifica al cliente";
    document.querySelectorAll("[data-con-cliente]").forEach(function (n) { n.hidden = !conCliente; });
    document.querySelectorAll("[data-sin-cliente]").forEach(function (n) { n.hidden = conCliente; });
    document.querySelectorAll("[data-solo-ana]").forEach(function (n) { n.hidden = !esAna; });
    document.querySelectorAll("[data-otro-cliente]").forEach(function (n) { n.hidden = !conCliente || esAna; });
  }

  /* Identificar a un cliente empieza otra conversación: el agente queda desconectado (RF-53). */
  function cambiarCliente(cliente) {
    $("actividad").hidden = true;
    $("actividad-anuncio").textContent = "";
    conCliente = true;
    clienteId = cliente.id;
    $("perfil-nombre").textContent = cliente.nombre;
    $("perfil-numero").textContent = "N.º " + cliente.id;
    $("perfil-pais").textContent = cliente.pais;
    $("perfil-correo").textContent = cliente.correo;
    $("perfil-pedidos").href = "pedidos.html?cliente=" + cliente.id + "&origen=inicio";
    lista.replaceChildren();
    mostrarCliente();
    fijarConexion("desconectado");
  }

  function configurarPaneles() {
    var pestanas = [$("tab-historial"), $("tab-memoria")];
    var cajones = [["nav-toggle", "app-nav"], ["context-toggle", "context-panel"]];
    function elegir(indice, enfocar) {
      pestanas.forEach(function (p, i) {
        p.setAttribute("aria-selected", String(i === indice));
        p.tabIndex = i === indice ? 0 : -1;
        $(p.getAttribute("aria-controls")).hidden = i !== indice;
      });
      if (enfocar) { pestanas[indice].focus(); }
    }
    function cerrarCajones() {
      cajones.forEach(function (par) {
        $(par[0]).setAttribute("aria-expanded", "false");
        $(par[1]).classList.remove("is-open");
      });
      $("drawer-backdrop").classList.remove("is-open");
    }
    pestanas.forEach(function (p, i) {
      p.addEventListener("click", function () { elegir(i); });
      p.addEventListener("keydown", function (ev) {
        if (ev.key === "ArrowRight" || ev.key === "ArrowLeft") { elegir(1 - i, true); }
      });
    });
    cajones.forEach(function (par) {
      $(par[0]).addEventListener("click", function () {
        var abrir = !$(par[1]).classList.contains("is-open");
        cerrarCajones();
        $(par[1]).classList.toggle("is-open", abrir);
        $("drawer-backdrop").classList.toggle("is-open", abrir);
        $(par[0]).setAttribute("aria-expanded", String(abrir));
      });
    });
    $("drawer-backdrop").addEventListener("click", cerrarCajones);
    document.addEventListener("keydown", function (ev) { if (ev.key === "Escape") { cerrarCajones(); } });
    mostrarCliente();
    document.addEventListener("wm:iconos", function () { pintarIconos(document); });
    document.addEventListener("wm:cliente", function (ev) { cambiarCliente(ev.detail); });
    $("historial-form").addEventListener("submit", function (ev) { ev.preventDefault(); });
  }

  function configurarChat() {
    $("conectar").addEventListener("click", conectar);
    $("desconectar").addEventListener("click", desconectar);
    $("ir-respuesta").addEventListener("click", function () {
      historial.scrollTop = historial.scrollHeight;
      historial.focus();
    });
    historial.addEventListener("scroll", function () {
      if (historial.scrollHeight - historial.scrollTop - historial.clientHeight < 40) { $("chat-nuevo").hidden = true; }
    });
    texto.addEventListener("input", function () {
      texto.style.height = "auto";
      texto.style.height = texto.scrollHeight + "px";
    });
    texto.addEventListener("keydown", function (ev) {
      if (ev.key === "Enter" && !ev.shiftKey && !ev.isComposing) { ev.preventDefault(); $("chat-form").requestSubmit(); }
    });
    $("chat-form").addEventListener("submit", function (ev) {
      var consulta = texto.value.trim();
      ev.preventDefault();
      if (!consulta || $("chat-enviar").disabled) { return; }
      texto.value = "";
      texto.style.height = "auto";
      enviar(consulta);
    });
  }

  pintarIconos(document);
  configurarMensajes();
  configurarPaneles();
  configurarChat();
  (ESTADOS[estadoInicial] || ESTADOS.desconectado)();
})();
