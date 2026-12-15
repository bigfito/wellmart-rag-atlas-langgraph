(() => {
  "use strict";

  const $ = (selector, root = document) => root.querySelector(selector);
  const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];
  const params = new URLSearchParams(window.location.search);
  const DEFAULT_QUERY = "¿Me reembolsan el costo de envío original cuando devuelvo un pedido?";
  const MODE_NAMES = { texto: "Texto", semantica: "Semántica", hibrida: "Híbrida" };
  const MODE_TECH = {
    texto: "Texto (Text Search · $search)",
    semantica: "Semántica (Vector Search · $vectorSearch)",
    hibrida: "Híbrida (Hybrid Search · $rankFusion)"
  };
  const MODE_HELP = {
    texto: "Busca coincidencias por palabras y muestra su puntaje de texto.",
    semantica: "Busca por significado y muestra una similitud entre 0 y 1.",
    hibrida: "Combina ambos métodos con fusión recíproca de rango y muestra la posición en cada uno."
  };

  const SRV = window.WM_SERVICIOS;
  const normalize = value => SRV ? SRV.normalize(value) : String(value || "").toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[^a-z0-9]+/g, " ").trim();
  const MEMORY_QUERY_TEXT = "El cliente dice que siempre prefiere devolver en la tienda. ¿Qué tiene que llevar?";
  const MEMORY_QUERY = normalize(MEMORY_QUERY_TEXT);
  const SHIPPING_QUERY = normalize(DEFAULT_QUERY);

  const ORDER_BADGE = {
    recibida: ["Recibida", "info", "inbox"],
    pagada: ["Pagada", "success", "credit-card"],
    preparando: ["Preparando", "accent", "package"],
    enviada: ["Enviada", "primary", "truck-delivery"],
    lista_para_recoger: ["Lista para recoger", "secondary", "shopping-bag"],
    entregada: ["Entregada", "success", "circle-check"],
    cancelada: ["Cancelada", "neutral", "circle-x"],
    parcialmente_devuelta: ["Parcialmente devuelta", "warning", "arrow-back-up"],
    devuelta: ["Devuelta", "neutral", "rotate-2"]
  };
  const PAYMENT_BADGE = {
    pendiente: ["Pendiente", "warning", "clock"],
    autorizado: ["Autorizado", "info", "shield-check"],
    capturado: ["Capturado", "success", "credit-card"],
    parcialmente_reembolsado: ["Parcialmente reembolsado", "accent", "arrow-back-up"],
    reembolsado: ["Reembolsado", "neutral", "rotate-2"]
  };
  const RETURN_BADGE = {
    solicitada: ["Solicitada", "info", "file-description"],
    aprobada: ["Aprobada", "success", "circle-check"],
    rechazada: ["Rechazada", "error", "circle-x"],
    reembolsada: ["Reembolsada", "secondary", "cash"]
  };
  const DELIVERY_BADGE = {
    envio: ["Envío a domicilio", "primary", "truck-delivery"],
    recogida: ["Recogida en tienda", "secondary", "shopping-bag"],
    mostrador: ["Entrega en mostrador", "accent", "building-store"]
  };
  const CHANNEL_BADGE = {
    ecommerce: ["Tienda en línea", "info", "world"],
    pos: ["Tienda física", "neutral", "building-store"]
  };
  const PAY_METHOD = {
    tarjeta: "Tarjeta de crédito o débito",
    paypal: "PayPal",
    gift_card: "Tarjeta de regalo",
    efectivo_tienda: "Efectivo en tienda"
  };
  const RETURN_REASON = {
    cambio_de_opinion: "Cambio de opinión",
    producto_defectuoso: "Producto defectuoso",
    producto_equivocado: "Producto equivocado",
    dano_en_transito: "Daño en tránsito"
  };
  const CATEGORY = {
    returns: ["Devoluciones", "arrow-back-up", "secondary"],
    purchase: ["Proceso de compra", "shopping-bag", "info"],
    shipping: ["Envíos y entrega", "truck-delivery", "primary"],
    discounts: ["Descuentos y promociones", "discount", "accent"],
    loyalty: ["Programa de fidelidad", "sparkles", "secondary"],
    product: ["Producto", "package", "secondary"],
    payments: ["Pagos", "credit-card", "info"],
    orders: ["Pedidos", "package", "info"],
    gift_cards: ["Tarjetas de regalo", "credit-card", "neutral"],
    product_safety: ["Uso y seguridad", "shield-check", "neutral"],
    product_ingredients: ["Ingredientes", "package", "secondary"],
    product_availability: ["Disponibilidad", "package", "neutral"],
    customer_care: ["Atención al cliente", "users", "info"],
    privacy: ["Privacidad", "shield-check", "neutral"],
    security: ["Seguridad", "shield-check", "neutral"],
    terms: ["Términos", "file-description", "neutral"],
    accessibility: ["Accesibilidad", "users", "info"]
  };

  let toastTimer = 0;
  let citeTrigger = null;
  let orderSummaryTrigger = null;
  let memoryDialogTrigger = null;

  function escapeHtml(value = "") {
    return String(value).replace(/[&<>'"]/g, char => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", "'": "&#39;", '"': "&quot;" })[char]);
  }

  function icon(name, extra = "") {
    const content = window.WM_ICONOS?.[name] || "";
    const spin = name === "loader-2" ? " spin" : "";
    return `<svg class="icon${spin}${extra ? ` ${extra}` : ""}" viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true" focusable="false">${content}</svg>`;
  }

  function hydrateIcons(root = document) {
    $$("[data-icon]", root).forEach(element => {
      element.insertAdjacentHTML("afterbegin", icon(element.dataset.icon));
      element.removeAttribute("data-icon");
    });
  }

  function alertBlock(type, title, text, iconName, action = "") {
    return `<div class="alert alert-${type}" role="${type === "error" ? "alert" : "status"}">${icon(iconName)}<div><strong class="alert-title">${escapeHtml(title)}</strong><p>${escapeHtml(text)}</p>${action}</div></div>`;
  }

  function emptyState(title, text, iconName = "search", action = "") {
    return `<div class="empty-state"><span class="empty-icon">${icon(iconName, "icon-lg")}</span><h3>${escapeHtml(title)}</h3><p>${escapeHtml(text)}</p>${action}</div>`;
  }

  function loadingState(text, rows = 3) {
    return `<div class="loading-state" aria-busy="true"><p class="loading-label">${icon("loader-2")}${escapeHtml(text)}</p>${Array.from({ length: rows }, () => '<div class="skeleton" aria-hidden="true"></div>').join("")}</div>`;
  }

  function formatMexico(iso) {
    const date = new Date(iso);
    const parts = new Intl.DateTimeFormat("es-MX", {
      timeZone: "America/Mexico_City",
      day: "numeric",
      month: "short",
      year: "numeric",
      hour: "2-digit",
      minute: "2-digit",
      second: "2-digit",
      hourCycle: "h23"
    }).formatToParts(date);
    const get = type => parts.find(part => part.type === type)?.value || "";
    return `${get("day")} ${get("month")} ${get("year")}, ${get("hour")}:${get("minute")}:${get("second")} CST (UTC−06:00)`;
  }

  function formatDate(iso) {
    if (!iso) return "No registrado";
    const [year, month, day] = String(iso).split("-").map(Number);
    const months = ["ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"];
    return `${day} ${months[month - 1]} ${year}`;
  }

  function formatMoney(amount, currency = "MXN") {
    const cents = Math.round(Number(amount) * 100);
    const sign = cents < 0 ? "−" : "";
    const abs = Math.abs(cents);
    const whole = Math.floor(abs / 100).toLocaleString("en-US");
    const code = String(currency || "MXN").toUpperCase();
    return `${sign}${whole}.${String(abs % 100).padStart(2, "0")}\u00a0${code}`;
  }

  function stateBadge(map, value) {
    const [label, tone, iconName] = map[value] || ["No registrado", "neutral", "alert-circle"];
    return `<span class="badge badge-${tone}">${icon(iconName, "icon-sm")}${escapeHtml(label)}</span>`;
  }

  function clientNumber(id) {
    return `N.º ${id}`;
  }

  function addDays(iso, days) {
    const date = new Date(iso);
    date.setUTCDate(date.getUTCDate() + days);
    return date.toISOString();
  }

  function pagination({ page, size, total, prefix }) {
    const pages = Math.max(1, Math.ceil(total / size));
    const start = total ? (page - 1) * size + 1 : 0;
    const end = Math.min(page * size, total);
    const pageNumbers = [...new Set([1, page - 1, page, page + 1, pages].filter(number => number >= 1 && number <= pages))].sort((a, b) => a - b);
    const buttons = [];
    let previous = 0;
    pageNumbers.forEach(number => {
      if (previous && number - previous > 1) buttons.push('<span class="btn btn-tertiary" aria-label="Páginas omitidas">…</span>');
      buttons.push(`<button class="btn btn-tertiary page-number" type="button" data-${prefix}-page="${number}" ${number === page ? 'aria-current="page" aria-label="Página actual"' : `aria-label="Ir a la página ${number}"`}>${number}</button>`);
      previous = number;
    });
    const compact = prefix === "history";
    const previousLabel = compact ? `${icon("chevron-left")}<span class="sr-only">Anterior</span>` : `${icon("chevron-left")}Anterior`;
    const nextLabel = compact ? `<span class="sr-only">Siguiente</span>${icon("chevron-right")}` : `Siguiente${icon("chevron-right")}`;
    return `<nav class="pagination" aria-label="Paginación"><p class="pagination-summary">${start} a ${end} de ${total}</p><div class="pagination-buttons"><button class="btn btn-tertiary" type="button" data-${prefix}-page="${page - 1}" ${page <= 1 ? "disabled" : ""} aria-label="Anterior">${previousLabel}</button>${buttons.join("")}<button class="btn btn-tertiary" type="button" data-${prefix}-page="${page + 1}" ${page >= pages ? "disabled" : ""} aria-label="Siguiente">${nextLabel}</button></div></nav>`;
  }

  function focusListStart(title) {
    if (!title) return;
    if (title.id === "history-title") {
      const scroller = $(".history-scroll");
      if (scroller) scroller.scrollTop = 0;
    }
    title.focus({ preventScroll: true });
    title.scrollIntoView({ block: "start", behavior: window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth" });
  }

  function copyTurns(search) {
    params.getAll("turno").forEach(turn => search.append("turno", turn));
    if (params.get("borrador")) search.set("borrador", params.get("borrador"));
    return search;
  }

  function showToast(message) {
    const toast = $("#toast");
    if (!toast) return;
    toast.hidden = false;
    toast.innerHTML = `${icon("circle-check")}<p>${escapeHtml(message)}</p>`;
    clearTimeout(toastTimer);
    const hide = () => { toast.hidden = true; };
    const arm = () => { clearTimeout(toastTimer); toastTimer = window.setTimeout(hide, 6000); };
    arm();
    toast.onmouseenter = () => clearTimeout(toastTimer);
    toast.onmouseleave = arm;
    toast.onfocusin = () => clearTimeout(toastTimer);
    toast.onfocusout = arm;
  }

  function setDialogInert(active) {
    document.body.classList.toggle("dialog-open", active);
    const main = $("main");
    const topbar = $(".topbar");
    const nav = $(".app-nav");
    const toggle = $(".nav-toggle");
    if (main) main.inert = active;
    if (topbar) topbar.inert = active;
    if (nav) nav.inert = active;
    if (toggle) toggle.inert = active;
  }

  function copyValueButton(value, label, toast) {
    return `<button class="btn btn-secondary" type="button" data-copy-value="${escapeHtml(value)}" data-copy-toast="${escapeHtml(toast)}">${icon("copy")}${escapeHtml(label)}</button><p class="copy-error" hidden>No se pudo copiar. Selecciona el dato manualmente.</p>`;
  }

  /* --------------------------------------------------------------------------
   * Shell común de operador autenticado (PAGE-02 a PAGE-05)
   * -------------------------------------------------------------------------- */
  function initOperatorShell() {
    const session = SRV.getOperatorSession(params);
    const nameNode = $("#agent-name");
    const userNode = $("#agent-username");
    const initialsNode = $("#agent-initials");
    if (nameNode) nameNode.textContent = session.name;
    if (userNode) userNode.textContent = session.username;
    if (initialsNode) initialsNode.textContent = session.initials;

    const nav = $("#app-nav");
    const navToggle = $("#nav-toggle");
    const contextPanel = $("#context-panel");
    const contextToggle = $("#context-toggle");
    const backdrop = $("#drawer-backdrop");

    function closeDrawers() {
      nav?.classList.remove("is-open");
      contextPanel?.classList.remove("is-open");
      backdrop?.classList.remove("is-open");
      navToggle?.setAttribute("aria-expanded", "false");
      contextToggle?.setAttribute("aria-expanded", "false");
    }

    navToggle?.addEventListener("click", () => {
      if (!nav) return;
      const open = !nav.classList.contains("is-open");
      closeDrawers();
      if (open) {
        nav.classList.add("is-open");
        backdrop?.classList.add("is-open");
        navToggle.setAttribute("aria-expanded", "true");
        nav.querySelector("a, button")?.focus();
      }
    });

    backdrop?.addEventListener("click", () => {
      const returnTo = nav?.classList.contains("is-open") ? navToggle : contextToggle;
      closeDrawers();
      returnTo?.focus();
    });

    return { session, closeDrawers };
  }

  function syncSecondaryNav(session, clientId, extra = {}) {
    const base = new URLSearchParams({ agente: session.name, usuario: session.username });
    if (clientId) base.set("cliente", String(clientId));
    if (extra.modo || params.get("modo")) base.set("modo", extra.modo || params.get("modo"));
    copyTurns(base);

    const navHome = $("#nav-home");
    const navOrders = $("#nav-orders");
    const navSources = $("#nav-sources");
    const navHistory = $("#nav-history");
    const page = document.body.dataset.page;

    if (navHome && page !== "inicio") {
      const homeParams = new URLSearchParams(base);
      if (!clientId) homeParams.set("general", "1");
      navHome.href = `inicio.html?${homeParams}`;
    }
    if (navOrders && page !== "pedidos") {
      if (!clientId) {
        navOrders.href = `inicio.html?${new URLSearchParams({ agente: session.name, usuario: session.username })}#cliente`;
      } else {
        const orderParams = new URLSearchParams(base);
        orderParams.set("origen", page || "inicio");
        if (extra.consulta) orderParams.set("consulta", extra.consulta);
        navOrders.href = `pedidos.html?${orderParams}`;
      }
    }
    if (navSources && page !== "resultados") {
      const srcParams = new URLSearchParams(base);
      if (!clientId) srcParams.set("general", "1");
      if (extra.consulta || params.get("consulta")) srcParams.set("consulta", extra.consulta || params.get("consulta"));
      navSources.href = `resultados.html?${srcParams}`;
    }
    if (navHistory && page !== "conversacion") {
      if (!clientId) {
        navHistory.href = `conversacion.html?${new URLSearchParams({ agente: session.name, usuario: session.username })}`;
      } else {
        const histParams = new URLSearchParams(base);
        histParams.set("conversacion", params.get("conversacion") || "1");
        navHistory.href = `conversacion.html?${histParams}`;
      }
    }
  }

  /* --------------------------------------------------------------------------
   * CMP-02: Detalle de fuente (compartido por PAGE-02, PAGE-03 y PAGE-05)
   * -------------------------------------------------------------------------- */
  function findFaq(id) {
    return window.WM_DATOS?.faqs?.find(item => item.id === id) || null;
  }

  function findPolicy(id, section) {
    return window.WM_DATOS?.policies?.find(item => item.id === `${id}#${section}`) || null;
  }

  function faqRecord(id) {
    return window.WM_FUENTES?.faqs?.[id] || {};
  }

  function policyRecord(id) {
    return window.WM_FUENTES?.policies?.[id] || {};
  }

  function sourceFromFaq(faq) {
    const record = faqRecord(faq.id);
    const lines = String(record.answer || faq.fragment || "").split("\n").map(line => line.trim()).filter(Boolean);
    const direct = lines[0] || faq.fragment;
    const extraDetails = lines.slice(1).join(" ");
    return {
      kind: "faq",
      key: faq.id,
      label: faq.id,
      title: faq.title,
      identifier: faq.id,
      direct,
      details: [extraDetails, record.exceptions ? `Excepciones: ${record.exceptions}` : ""].filter(Boolean).join(" "),
      fragment: record.answer || faq.fragment,
      conditions: record.conditions || "",
      exceptions: record.exceptions || "",
      type: "Pregunta frecuente",
      language: record.language || "es",
      verified: faq.lastVerified,
      status: faq.status || "Vigente"
    };
  }

  function sourceFromPolicy(policy) {
    const identifier = policy.id.split("#")[0];
    const record = policyRecord(identifier);
    return {
      kind: "policy",
      key: policy.id,
      label: policy.display,
      title: policy.policyName,
      sectionTitle: policy.title || "",
      identifier,
      section: `sección ${policy.section}`,
      direct: policy.fragment,
      details: "",
      conditions: "",
      fragment: policy.fragment,
      type: "Política comercial",
      version: record.version || "1",
      market: record.market || "global",
      language: record.language || "es",
      verified: policy.lastVerified,
      status: policy.status || "Vigente"
    };
  }

  function citeLink(source) {
    return `<a class="cite" href="#fuente-${escapeHtml(source.key)}" data-cite="${escapeHtml(source.key)}">${icon("book-2", "icon-sm")}<span>${escapeHtml(source.label)}</span>${icon("chevron-right", "icon-sm")}</a>`;
  }

  function openSource(key, trigger) {
    const faq = findFaq(key);
    const policy = key.includes("#") ? window.WM_DATOS?.policies?.find(item => item.id === key) : null;
    const source = faq ? sourceFromFaq(faq) : policy ? sourceFromPolicy(policy) : null;
    const dialog = $("#source-dialog");
    if (!source || !dialog) return;
    citeTrigger = trigger;
    $("#source-dialog-title").textContent = source.title;
    $("#source-identifier").textContent = source.kind === "policy"
      ? `${source.identifier}, ${source.section}${source.sectionTitle ? ` — ${source.sectionTitle}` : ""}.`
      : `${source.identifier}.`;
    const passages = source.kind === "faq"
      ? [["Respuesta", source.fragment], ["Condiciones", source.conditions], ["Excepciones", source.exceptions]].filter(([, text]) => text)
      : [["Fragmento oficial", source.fragment]];
    $("#source-fragment").innerHTML = passages.map(([label, text]) => `${label ? `<h3>${escapeHtml(label)}</h3>` : ""}<blockquote class="source-fragment">${escapeHtml(text)}</blockquote>`).join("");
    const vigencia = source.status === "Vigente"
      ? `<span class="badge badge-success">${icon("circle-check", "icon-sm")}Vigente</span>`
      : `<span class="badge badge-warning">${icon("alert-triangle", "icon-sm")}${escapeHtml(source.status)}</span>`;
    const rows = [["Tipo", escapeHtml(source.type)]];
    if (source.kind === "policy") {
      rows.push(["Sección", escapeHtml(source.section)]);
      if (source.version) rows.push(["Versión", escapeHtml(source.version)]);
      if (source.market) rows.push(["Mercado", escapeHtml(source.market)]);
    }
    if (source.language) rows.push(["Idioma", escapeHtml(source.language)]);
    rows.push(["Última verificación", escapeHtml(formatDate(source.verified))], ["Vigencia", vigencia]);
    $("#source-meta").innerHTML = rows.map(([label, value]) => `<div><dt>${label}</dt><dd>${value}</dd></div>`).join("");
    dialog.hidden = false;
    setDialogInert(true);
    $("#source-dialog-title").focus();
  }

  function closeSource() {
    const dialog = $("#source-dialog");
    if (!dialog || dialog.hidden) return;
    dialog.hidden = true;
    setDialogInert(false);
    const trigger = citeTrigger;
    citeTrigger = null;
    trigger?.focus();
  }

  /* --------------------------------------------------------------------------
   * PAGE-01: HOME / Login
   * -------------------------------------------------------------------------- */
  function resolveLoginState() {
    const explicit = params.get("estado");
    if (explicit) return explicit;
    if (params.has("locked")) return "bloqueado";
    if (params.has("error")) return "incorrecto";
    if (params.has("logout")) return "cerrada";
    if (params.has("expired")) return "caducada";
    return "normal";
  }

  function initLogin() {
    const form = $("#login-form");
    const user = $("#login-user");
    const password = $("#login-password");
    const toggle = $("#toggle-password");
    const submit = $("#login-submit");
    const alert = $("#login-alert");
    if (!form || !user || !password || !submit) return;
    const state = resolveLoginState();
    const serverMode = form.dataset.authMode === "server";
    let submitting = false;

    function resetPasswordVisibility() {
      password.type = "password";
      if (!toggle) return;
      toggle.setAttribute("aria-pressed", "false");
      toggle.setAttribute("aria-label", "Mostrar contraseña");
      toggle.innerHTML = icon("eye");
    }

    function resetControls() {
      submitting = false;
      user.disabled = false;
      password.disabled = false;
      user.readOnly = false;
      password.readOnly = false;
      if (toggle) toggle.disabled = false;
      submit.disabled = false;
      submit.removeAttribute("aria-busy");
      submit.innerHTML = `${icon("login")}<span id="login-submit-label">Iniciar sesión</span>`;
    }

    function clearFieldError(input, selector) {
      input.removeAttribute("aria-invalid");
      const error = $(selector);
      if (!error) return;
      error.hidden = true;
      error.removeAttribute("role");
      error.textContent = "";
    }

    function clearErrors() {
      if (alert) {
        alert.hidden = true;
        alert.innerHTML = "";
      }
      clearFieldError(user, "#login-user-error");
      clearFieldError(password, "#login-password-error");
    }

    function fieldError(input, selector, message) {
      input.setAttribute("aria-invalid", "true");
      const error = $(selector);
      if (!error) return;
      error.setAttribute("role", "alert");
      error.innerHTML = `${icon("alert-circle", "icon-sm")}<span>${escapeHtml(message)}</span>`;
      error.hidden = false;
    }

    function showIncomplete() {
      clearErrors();
      const missingUser = !user.value.trim();
      const missingPassword = password.value.length === 0;
      if (missingUser) fieldError(user, "#login-user-error", "Escribe tu nombre de usuario.");
      if (missingPassword) fieldError(password, "#login-password-error", "Escribe tu contraseña.");
      (missingUser ? user : password).focus();
    }

    function showAuthenticating() {
      clearErrors();
      resetPasswordVisibility();
      submitting = true;
      user.readOnly = true;
      password.readOnly = true;
      if (toggle) toggle.disabled = true;
      submit.setAttribute("aria-busy", "true");
      submit.innerHTML = `${icon("loader-2")}<span id="login-submit-label">Verificando credenciales…</span>`;
    }

    function showIncorrect() {
      resetControls();
      clearErrors();
      resetPasswordVisibility();
      password.value = "";
      if (alert) {
        alert.innerHTML = alertBlock("error", "Credenciales incorrectas.", "Revisa tu nombre de usuario y contraseña e inténtalo de nuevo.", "alert-circle");
        alert.hidden = false;
      }
      password.focus();
    }

    function showLocked() {
      resetControls();
      clearErrors();
      resetPasswordVisibility();
      password.value = "";
      if (alert) {
        alert.innerHTML = alertBlock("error", "Demasiados intentos.", "Espera 15 minutos y vuelve a intentarlo.", "alert-circle");
        alert.hidden = false;
      }
      user.disabled = true;
      password.disabled = true;
      if (toggle) toggle.disabled = true;
      submit.disabled = true;
      submit.innerHTML = `${icon("lock")}<span id="login-submit-label">Cuenta bloqueada temporalmente</span>`;
    }

    function showClosed() {
      resetControls();
      clearErrors();
      resetPasswordVisibility();
      password.value = "";
      if (alert) {
        alert.innerHTML = alertBlock("success", "Cerraste sesión.", "Tu sesión finalizó de forma segura. Ingresa tus credenciales para iniciar una nueva sesión.", "circle-check");
        alert.hidden = false;
      }
    }

    function showExpired() {
      resetControls();
      clearErrors();
      resetPasswordVisibility();
      password.value = "";
      if (alert) {
        alert.innerHTML = alertBlock("warning", "Tu sesión caducó por inactividad.", "Por seguridad, es necesario autenticarte nuevamente para continuar con la atención.", "clock");
        alert.hidden = false;
      }
    }

    if (toggle) {
      toggle.addEventListener("click", () => {
        if (password.disabled || password.readOnly) return;
        const reveal = password.type === "password";
        password.type = reveal ? "text" : "password";
        toggle.setAttribute("aria-pressed", String(reveal));
        toggle.setAttribute("aria-label", reveal ? "Ocultar contraseña" : "Mostrar contraseña");
        toggle.innerHTML = icon(reveal ? "eye-off" : "eye");
      });
    }

    user.addEventListener("input", () => {
      clearFieldError(user, "#login-user-error");
      if (alert && !alert.hidden) alert.hidden = true;
    });
    password.addEventListener("input", () => {
      clearFieldError(password, "#login-password-error");
      if (alert && !alert.hidden) alert.hidden = true;
    });

    form.addEventListener("submit", event => {
      if (submitting || submit.disabled) {
        event.preventDefault();
        return;
      }
      if (!user.value.trim() || password.value.length === 0) {
        event.preventDefault();
        showIncomplete();
        return;
      }
      const normalizedUser = user.value.trim().toLowerCase();
      user.value = normalizedUser;
      if (serverMode) {
        showAuthenticating();
        window.requestAnimationFrame(() => { submit.disabled = true; });
        return;
      }
      event.preventDefault();
      if (normalize(normalizedUser) === "bloqueado") {
        showLocked();
        return;
      }
      if (normalize(normalizedUser) === "incorrecto" || normalize(password.value) === "incorrecta") {
        showIncorrect();
        return;
      }
      showAuthenticating();
      submit.disabled = true;
      password.value = "";
      window.setTimeout(() => {
        const nextParams = new URLSearchParams({
          agente: SRV.resolveOperatorName(normalizedUser),
          usuario: normalizedUser
        });
        window.location.href = `inicio.html?${nextParams}`;
      }, 700);
    });

    if (state === "vacio" || state === "incompleto") showIncomplete();
    if (state === "incorrecto") {
      if (!user.value) user.value = "maria.lopez";
      showIncorrect();
    }
    if (state === "bloqueado") {
      if (!user.value) user.value = "maria.lopez";
      showLocked();
    }
    if (state === "cerrada") showClosed();
    if (state === "caducada") showExpired();
    if (state === "cargando" || state === "autenticando") {
      user.value = "maria.lopez";
      password.value = "••••••••••••";
      showAuthenticating();
      submit.disabled = true;
    }
  }

  /* --------------------------------------------------------------------------
   * Generación estructurada de respuestas del copiloto (Sección 7.4)
   * Orden estricto: 1. Respuesta directa -> 2. Detalles -> 3. Condiciones -> 4. Fuentes -> 5. Acciones
   * -------------------------------------------------------------------------- */
  function maskedFolio(folio) {
    const value = String(folio || "").toUpperCase();
    return `${value.slice(0, 3)}••${value.slice(-2)}`;
  }

  function traceMarkup(sources, query, options = {}) {
    const when = options.at || new Date().toISOString();
    const stamp = formatMexico(when);
    const found = query.match(/WM-\d{4}/i);
    const folio = options.tool?.hideFolio ? "" : (options.tool?.folio || (found ? found[0] : "")).toUpperCase();
    const result = options.tool?.result || (folio ? "sin resultados" : "");
    const folioText = folio ? ` Folio ${maskedFolio(folio)}.` : "";
    const tool = folio || options.tool
      ? `<li><span class="aux">${escapeHtml(stamp)}</span><span>${icon("tool", "icon-sm")}Herramienta usada: consulta de pedido.${escapeHtml(folioText)} ${escapeHtml(result)}.</span></li>`
      : "";
    const memory = options.hasPriorTurns
      ? "Memoria consultada. Alcance: historial de esta conversación."
      : (options.usedCustomerMemory ? "Memoria consultada. Alcance: memoria persistente aprobada del cliente." : "Sin memoria previa disponible.");
    const links = sources.map(source => citeLink(source)).join("");
    const verified = sources[0] ? formatDate(sources[0].verified) : "";
    const consulted = sources.length
      ? `<li><span class="aux">${escapeHtml(stamp)}</span><span>${icon("book-2", "icon-sm")}Fuentes consultadas</span><div class="source-list">${links}</div></li>
      <li><span class="aux">${escapeHtml(stamp)}</span><span>${icon("circle-check", "icon-sm")}Vigencia comprobada. Última verificación: ${escapeHtml(verified)}.</span></li>`
      : "";
    return `<details class="trace"><summary>${icon("chevron-right")}Cómo se obtuvo la respuesta</summary><ol>
      <li><span class="aux">${escapeHtml(stamp)}</span><span>${icon("brain", "icon-sm")}${escapeHtml(memory)}</span></li>
      ${tool}
      ${consulted}
    </ol></details>`;
  }

  function answerCard({ query, title, body, plain, sources, at, tool, hasPriorTurns = false, usedCustomerMemory = false, extraActions = "" }) {
    const when = at || new Date().toISOString();
    const fromOrder = !sources.length && tool;
    const badge = fromOrder
      ? `${icon("package", "icon-sm")}Respuesta con datos del pedido`
      : `${icon("sparkles", "icon-sm")}Respuesta generada con fuentes`;
    const head = `<header class="copilot-head"><h2>${escapeHtml(title)}</h2><span class="copilot-mark">${icon("sparkles")}ROC</span><time datetime="${when}">${escapeHtml(formatMexico(when))}</time><span class="badge badge-secondary">${badge}</span></header>`;
    return `<article class="copilot-card" data-turn="done" data-query="${escapeHtml(query)}">${head}${body}<div class="copilot-actions"><button class="btn btn-secondary" type="button" data-copy="respuesta">${icon("copy")}Copiar respuesta</button>${extraActions}</div><p class="copy-error" hidden>No se pudo copiar. Selecciona el texto manualmente.</p><p class="plain-copy" aria-hidden="true">${escapeHtml(plain)}</p>${traceMarkup(sources, query, { at: when, tool, hasPriorTurns, usedCustomerMemory })}</article>`;
  }

  function shippingAnswer(query, options = {}) {
    const faq = findFaq("FAQ-DEVO-009");
    const policy = findPolicy("POL-DEVO-007", 4);
    const route = findPolicy("POL-ATEN-002", 3);
    const faqSource = sourceFromFaq(faq);
    const policySource = sourceFromPolicy(policy);
    const routeSource = sourceFromPolicy(route);
    const sources = [faqSource, policySource, routeSource];
    const direct = faqSource.direct;
    const partial = "Debido a que el flete inicial no se reintegra en esos casos, el pago original figura como parcialmente reembolsado incluso si devolviste todas las unidades por cambio de opinión.";
    const damaged = "Si todas las unidades de un pedido con envío resultaron afectadas por defecto, producto equivocado o daño en tránsito y se solicita recuperar también el envío inicial, ese ajuste de flete se escala a Supervisión de Operaciones y Reembolsos en supervision@wellmart.example, con respuesta en 2 días hábiles.";
    const condition = faqSource.conditions;
    const body = `<div><p>${escapeHtml(direct)}</p>${citeLink(faqSource)}</div>
      <div class="copilot-extra" hidden>
        <section><h3>Detalles</h3><p>${escapeHtml(partial)}</p>${citeLink(faqSource)}<p>${escapeHtml(damaged)}</p>${citeLink(faqSource)}${citeLink(policySource)}${citeLink(routeSource)}</section>
        <section><h3>Condiciones</h3><p>${escapeHtml(condition)}</p>${citeLink(faqSource)}</section>
        <section><h3>Fuentes</h3><div class="source-list">${sources.map(citeLink).join("")}</div></section>
      </div>
      <button class="btn btn-tertiary" type="button" data-more aria-expanded="false"><span>Ver más</span></button>`;
    const plain = `${direct}\nFuente: ${faqSource.label}\n\n${partial}\nFuente: ${faqSource.label}\n\n${damaged}\nFuente: ${faqSource.label}; ${policySource.label}; ${routeSource.label}\n\n${condition}\nFuente: ${faqSource.label}`;
    return answerCard({ query, title: "Respuesta del copiloto", body, plain, sources, at: options.at, hasPriorTurns: options.hasPriorTurns, extraActions: options.extraActions || "" });
  }

  function isLateOrder(order) {
    const ship = order.shipment || {};
    return order.status === "enviada" && Boolean(ship.shipped && ship.estimated && ship.carrier && ship.guide && !ship.delivered);
  }

  function orderSentence(order) {
    const ship = order.shipment || {};
    if (order.delivery === "mostrador" && order.store) return `El pedido ${order.folio} se entregó en el mostrador de ${order.store.name} (${order.store.city}).`;
    if (order.status === "recibida" && !ship.shipped) {
      return ship.estimated
        ? `El pedido ${order.folio} está recibido y todavía no se envía. Su entrega estimada es el ${formatDate(ship.estimated)}.`
        : `El pedido ${order.folio} está recibido y todavía no se envía.`;
    }
    if (ship.delivered && ship.carrier && ship.guide) {
      const units = (order.returns || []).reduce((sum, item) => sum + Number(item.qty || 0), 0);
      const returned = units === 1 ? " Se registró la devolución de 1 unidad." : units > 1 ? ` Se registró la devolución de ${units} unidades.` : "";
      return `El pedido ${order.folio} se entregó el ${formatDate(ship.delivered)} mediante ${ship.carrier}, guía ${ship.guide}.${returned}`;
    }
    return "No tengo información suficiente para describir ese pedido.";
  }

  function delayedOrderAnswer(query, order, options = {}) {
    const policy = findPolicy("POL-ENVI-004", 1);
    const source = sourceFromPolicy(policy);
    const ship = order.shipment;
    const direct = `El pedido ${order.folio} presenta retraso: salió el ${formatDate(ship.shipped)} con ${ship.carrier} (guía ${ship.guide}), su entrega estimada era el ${formatDate(ship.estimated)} y aún no tiene entrega registrada.`;
    const body = `<div><p>${escapeHtml(direct)}</p></div>
      <section><h3>Detalles</h3><p>${escapeHtml(source.fragment)}</p>${citeLink(source)}</section>
      <section><h3>Condiciones</h3><p>El reporte de investigación con la paquetería procede a partir de 1 día natural después de vencida la fecha estimada de entrega, con respuesta en un máximo de 5 días hábiles.</p></section>
      <section><h3>Fuentes</h3><div class="source-list">${citeLink(source)}</div></section>`;
    const plain = `${direct}\n\n${source.fragment}\nFuente: ${source.label}`;
    return answerCard({
      query,
      title: "Respuesta del copiloto",
      body,
      plain,
      sources: [source],
      at: options.at,
      tool: { folio: order.folio, result: "1 pedido encontrado" },
      hasPriorTurns: options.hasPriorTurns,
      extraActions: options.extraActions || ""
    });
  }

  function orderStatusAnswer(query, order, options = {}) {
    if (isLateOrder(order)) return delayedOrderAnswer(query, order, options);
    const direct = orderSentence(order);
    const totalLine = `Total del pedido: ${formatMoney(order.total, order.currency)} (impuestos incluidos).`;
    const body = `<div><p>${escapeHtml(direct)}</p></div>
      <section><h3>Detalles</h3><p>${escapeHtml(totalLine)}</p></section>`;
    return answerCard({
      query,
      title: "Respuesta del copiloto",
      body,
      plain: `${direct}\n${totalLine}`,
      sources: [],
      at: options.at,
      tool: { folio: order.folio, result: "1 pedido encontrado" },
      hasPriorTurns: options.hasPriorTurns,
      extraActions: options.extraActions || ""
    });
  }

  function generalOrderNotice(query, folio, options = {}) {
    const search = new URLSearchParams({ folio, consulta: query });
    if (options.modo) search.set("modo", options.modo);
    if (options.agente) search.set("agente", options.agente);
    if (options.usuario) search.set("usuario", options.usuario);
    return `<div class="alert alert-info" role="status" data-turn="done" data-query="${escapeHtml(query)}">${icon("info-circle")}<div><strong class="alert-title">Identifica al cliente para consultar un pedido</strong><p>En una consulta general no puedo acceder a pedidos. Identifica primero a la persona titular con su folio, correo, teléfono o nombre y vuelve a consultar.</p><a class="btn btn-secondary" href="inicio.html?${search}">Identificar al cliente</a></div></div>`;
  }

  function orderMissingAnswer(query, folio, identified, hasPriorTurns = false) {
    const text = identified
      ? "No encontré ese pedido entre los del cliente identificado."
      : `No tengo información suficiente para confirmar el estado del pedido ${folio}.`;
    const tool = identified ? { hideFolio: true, result: "sin resultados" } : { folio, result: "sin resultados" };
    return `<div class="alert alert-warning" role="status" data-turn="done" data-query="${escapeHtml(query)}">${icon("info-circle")}<div><strong class="alert-title">No tengo información suficiente</strong><p>${escapeHtml(text)}</p><button class="btn btn-secondary" type="button" data-reformulate>Reformular la consulta</button></div></div>${traceMarkup([], query, { tool, hasPriorTurns })}`;
  }

  function storeReturnAnswer(query, options = {}) {
    const policy = findPolicy("POL-DEVO-003", 4);
    const source = sourceFromPolicy(policy);
    const body = `<div><p>${escapeHtml(source.fragment)}</p>${citeLink(source)}</div>
      <section><h3>Condiciones</h3><p>Aplica en México, Colombia, Perú, Chile y España dentro de los 30 días naturales posteriores a la entrega; en Argentina y Portugal toda devolución se gestiona por paquetería.</p></section>
      <section><h3>Fuentes</h3><div class="source-list">${citeLink(source)}</div></section>`;
    const plain = `${source.fragment}\nFuente: ${source.label}`;
    return answerCard({ query, title: "Respuesta del copiloto", body, plain, sources: [source], at: options.at, hasPriorTurns: options.hasPriorTurns, usedCustomerMemory: Boolean(options.client), extraActions: options.extraActions || "" });
  }

  function faqAnswer(query, faq, options = {}) {
    const source = sourceFromFaq(faq);
    const detailsSection = source.details ? `<section><h3>Detalles</h3><p>${escapeHtml(source.details)}</p>${citeLink(source)}</section>` : "";
    const conditionsSection = source.conditions ? `<section><h3>Condiciones</h3><p>${escapeHtml(source.conditions)}</p>${citeLink(source)}</section>` : "";
    const body = `<div><p>${escapeHtml(source.direct)}</p>${citeLink(source)}</div>${detailsSection}${conditionsSection}<section><h3>Fuentes</h3><div class="source-list">${citeLink(source)}</div></section>`;
    const plain = [source.direct, source.details, source.conditions, `Fuente: ${source.label}`].filter(Boolean).join("\n\n");
    return answerCard({ query, title: "Respuesta del copiloto", body, plain, sources: [source], at: options.at, hasPriorTurns: options.hasPriorTurns, extraActions: options.extraActions || "" });
  }

  function insufficientMarkup(query) {
    return `<div class="alert alert-warning" role="status" data-turn="done" data-query="${escapeHtml(query)}">${icon("info-circle")}<div><strong class="alert-title">No tengo información suficiente</strong><p>No tengo información suficiente para confirmar “${escapeHtml(query)}”. Las fuentes vigentes consultadas no documentan ese dato.</p><button class="btn btn-secondary" type="button" data-reformulate>Reformular la consulta</button></div></div>`;
  }

  function isEscalationQuery(query) {
    const text = normalize(query);
    return text.includes("todas las unidades") && (text.includes("danad") || text.includes("dano")) && text.includes("envio");
  }

  function escalationMarkup(query) {
    const faq = findFaq("FAQ-DEVO-009");
    const policy = findPolicy("POL-DEVO-007", 4);
    const route = findPolicy("POL-ATEN-002", 3);
    const sources = [sourceFromFaq(faq), sourceFromPolicy(policy), sourceFromPolicy(route)];
    const folio = query.match(/WM-\d{4}/i);
    const related = folio ? folio[0].toUpperCase() : "No registrado";
    const summary = [
      `Consulta: ${query}`,
      `Pedido relacionado: ${related}`,
      "Datos comprobados: la consulta indica que todas las unidades llegaron dañadas y que el cliente pide también el envío inicial. FAQ-DEVO-009 y POL-DEVO-007, sección 4, documentan que ese ajuste se escala.",
      "Motivo: todas las unidades de un pedido con envío resultaron afectadas y se solicita recuperar el costo de envío inicial.",
      "Destino: Supervisión de Operaciones y Reembolsos, supervision@wellmart.example, respuesta en 2 días hábiles.",
      "Fuentes: FAQ-DEVO-009; POL-DEVO-007, sección 4; POL-ATEN-002, sección 3",
      "Datos que faltan: importes cobrados y estado de la devolución."
    ].join("\n");
    return `<div class="alert alert-warning" role="status" data-turn="done" data-query="${escapeHtml(query)}">${icon("arrow-up-right")}<div>
      <strong class="alert-title">Este caso debe escalarse</strong>
      <p>Este caso debe escalarse porque todas las unidades de un pedido con envío resultaron afectadas y se solicita recuperar el costo de envío inicial. No confirmes al cliente una excepción, plazo o importe que no conste en las fuentes.</p>
      <p><strong>Motivo.</strong> Todas las unidades llegaron dañadas y el cliente pide también el envío inicial.</p>
      <p><strong>Datos comprobados.</strong> La consulta describe ese caso. Las fuentes documentan el escalamiento de ese ajuste de flete.</p>
      <p><strong>Destino.</strong> Supervisión de Operaciones y Reembolsos, supervision@wellmart.example, respuesta en 2 días hábiles.</p>
      <p><strong>Siguiente paso.</strong> Copia el resumen y no confirmes el reembolso del envío inicial.</p>
      <p><strong>Fuentes.</strong></p>
      <div class="source-list">${sources.map(citeLink).join("")}</div>
      <div class="escalation-summary"><h3>Resumen para escalar</h3><p class="plain-copy" aria-hidden="true">${escapeHtml(summary)}</p><p>${escapeHtml(summary).replaceAll("\n", "<br>")}</p></div>
      <div class="copilot-actions"><button class="btn btn-primary" type="button" data-copy="resumen">${icon("copy")}Copiar resumen para escalar</button><button class="btn btn-secondary" type="button" data-see-sources>Ver fuentes</button></div>
      <p class="copy-error" hidden>No se pudo copiar. Selecciona el resumen manualmente.</p>
    </div></div>`;
  }

  /* --------------------------------------------------------------------------
   * PAGE-02: Workspace conversacional (inicio.html) + CMP-01 a CMP-06
   * -------------------------------------------------------------------------- */
  function initHome() {
    const { session, closeDrawers } = initOperatorShell();
    let selected = null;
    let clientStatus = "normal";
    let historyStatus = "normal";
    let historySort = "desc";
    let historySize = 50;
    let historyPage = 1;
    let historySearch = "";
    let historyMode = "hibrida";
    let sending = false;
    let lastQuery = "";
    let turns = [];
    let memoryChoice = "";
    let pendingMemorySlot = null;
    let answerTimer = 0;
    let answerToken = 0;

    const query = $("#customer-query");
    const clientQuery = $("#client-query");
    const feedback = $("#client-feedback");
    const selectedContainer = $("#client-selected");
    const historyContent = $("#history-content");
    const searchSubmit = $("#search-submit");
    const sendSubmit = $("#send-submit");
    const searchHelp = $("#search-disabled-help");
    const contextToggle = $("#context-toggle");

    function currentMode() {
      return $("#search-mode")?.value || "hibrida";
    }

    function homeSearch(extra) {
      const search = new URLSearchParams({
        agente: session.name,
        usuario: session.username,
        modo: currentMode()
      });
      if (selected) search.set("cliente", selected.id);
      else search.set("general", "1");
      turns.forEach(turn => search.append("turno", turn));
      const draft = query?.value.trim() || "";
      if (draft && !turns.includes(draft)) search.set("borrador", draft);
      if (extra) {
        Object.entries(extra).forEach(([key, value]) => {
          if (value !== undefined && value !== null && value !== "") search.set(key, String(value));
        });
      }
      return search;
    }

    function refreshLeaveHref(link) {
      const raw = link.getAttribute("href") || "";
      const file = raw.split("?")[0];
      if (!["pedidos.html", "resultados.html", "conversacion.html"].includes(file)) return;
      const current = new URLSearchParams(raw.includes("?") ? raw.slice(raw.indexOf("?") + 1) : "");
      const search = homeSearch();
      ["origen", "pedido", "conversacion"].forEach(key => { if (current.get(key)) search.set(key, current.get(key)); });
      if (file === "pedidos.html" && !search.get("origen")) search.set("origen", "inicio");
      if (file === "resultados.html") {
        const asked = current.get("consulta") || query?.value.trim() || turns.at(-1) || "";
        if (asked) search.set("consulta", asked);
      }
      if (file === "conversacion.html" && selected && !search.get("conversacion")) {
        search.set("conversacion", "1");
      }
      link.href = `${file}?${search}`;
    }

    function refreshLeaveLinks() {
      $$("a[href]").forEach(refreshLeaveHref);
    }

    function cancelPending() {
      answerToken += 1;
      window.clearTimeout(answerTimer);
      $(".thread-item-pending")?.remove();
      if (query) query.readOnly = false;
      setSending(false);
    }

    function updateEnd() {
      const end = $("#end-conversation");
      if (end) end.disabled = !$("#thread-list")?.children.length;
    }

    function setSearchOpen(open) {
      const details = $("#client-search");
      if (!details) return;
      details.open = open;
      const label = $("#client-search-label");
      if (label) label.textContent = selected ? "Buscar otro cliente" : "Buscar cliente";
    }

    function updateSearch() {
      const empty = !query?.value.trim();
      if (searchSubmit) searchSubmit.disabled = empty || sending;
      if (sendSubmit) {
        sendSubmit.disabled = empty || sending;
        if (!sending) {
          sendSubmit.textContent = "";
          sendSubmit.insertAdjacentHTML("afterbegin", icon("send"));
          sendSubmit.append(document.createTextNode("Enviar consulta"));
        }
      }
      if (searchHelp) {
        searchHelp.textContent = empty
          ? "Escribe una consulta para enviar."
          : `Enviarás la consulta al copiloto o podrás explorar fuentes en modo ${MODE_NAMES[currentMode()]}.`;
      }
      updateNav();
    }

    function updateNav() {
      const asked = query?.value.trim() || turns.at(-1) || "";
      syncSecondaryNav(session, selected?.id || null, { modo: currentMode(), consulta: asked });
      refreshLeaveLinks();
    }

    /* CMP-01: Perfil del cliente */
    function renderSelected() {
      if (!selectedContainer) return;
      if (!selected) {
        selectedContainer.hidden = true;
        selectedContainer.innerHTML = "";
        setQueryHeading();
        updateNav();
        renderMemory();
        return;
      }
      const enriched = SRV.getClientById(selected.id) || selected;
      selected = enriched;
      selectedContainer.hidden = false;
      const ordersParams = homeSearch({ origen: "inicio" });
      const firstOrder = SRV.getClientOrders(selected.id)[0];
      const summaryBtn = firstOrder
        ? `<button class="btn btn-secondary" type="button" id="open-order-summary" data-open-order="${escapeHtml(firstOrder.folio)}" data-icon="file-description">Resumen de pedido</button>`
        : "";
      selectedContainer.innerHTML = `<div class="client-card">
        <div class="client-data">
          <div class="client-name">${icon("circle-check", "icon-sm")}<strong>${escapeHtml(selected.name)}</strong></div>
          <div><span class="mono">${clientNumber(selected.id)}</span> · <span>País: <strong>${escapeHtml(selected.country || "No registrado")}</strong></span></div>
          <div><span>${escapeHtml(selected.email)}</span></div>
          <div><span>${escapeHtml(selected.phone || "No registrado")}</span></div>
          <div class="small"><span>${selected.ordersCount} ${selected.ordersCount === 1 ? "pedido" : "pedidos"} · ${selected.conversations} ${selected.conversations === 1 ? "conversación" : "conversaciones"} · ${selected.memoriesCount} ${selected.memoriesCount === 1 ? "memoria vigente" : "memorias vigentes"}</span></div>
        </div>
        <div class="cluster">
          ${summaryBtn}
          <a class="btn btn-secondary" data-icon="package" href="pedidos.html?${ordersParams}">Ver pedidos</a>
          <button class="btn btn-secondary" type="button" id="open-client-history" data-icon="clock">Consultar historial</button>
          <button class="btn btn-secondary" type="button" id="open-client-memory" data-icon="brain">Ver memorias</button>
          <button class="btn btn-secondary" type="button" id="clear-client" data-icon="x">Quitar cliente</button>
        </div>
      </div>`;
      hydrateIcons(selectedContainer);
      setQueryHeading();
      setSearchOpen(false);
      updateNav();
      renderMemory();

      $("#clear-client")?.addEventListener("click", () => {
        clearClient();
        clientQuery?.focus();
        setSearchOpen(true);
      });
      $("#open-client-history")?.addEventListener("click", () => {
        selectTab("historial");
        openContextDrawer("historial");
      });
      $("#open-client-memory")?.addEventListener("click", () => {
        selectTab("memoria");
        openContextDrawer("memoria");
      });
      $("#open-order-summary")?.addEventListener("click", event => {
        openOrderSummaryDialog(event.currentTarget.dataset.openOrder, event.currentTarget);
      });
    }

    function setQueryHeading() {
      const title = $("#query-title");
      if (title) title.textContent = selected ? `Atención a ${selected.name} (${clientNumber(selected.id)})` : "Consulta general";
      const identify = $("#identify-title");
      if (identify) identify.textContent = selected ? "Perfil del cliente" : "Identifica al cliente";
    }

    function resetThread() {
      cancelPending();
      lastQuery = "";
      turns = [];
      memoryChoice = "";
      pendingMemorySlot = null;
      const list = $("#thread-list");
      const empty = $("#thread-empty");
      if (list) list.innerHTML = "";
      if (empty) empty.hidden = false;
      const subject = $("#thread-title");
      if (subject) subject.textContent = "Nueva consulta";
      const status = $("#thread-status");
      if (status) status.textContent = "Listo para consultar";
      const banner = $("#new-answer");
      if (banner) banner.hidden = true;
      updateEnd();
    }

    function clearClient() {
      selected = null;
      historyStatus = "normal";
      historyPage = 1;
      historySearch = "";
      const historyInput = $("#history-search");
      if (historyInput) historyInput.value = "";
      resetThread();
      renderSelected();
      renderHistory();
      if (feedback) feedback.innerHTML = "";
      clientQuery?.removeAttribute("aria-invalid");
      setSearchOpen(true);
    }

    function selectClient(client) {
      if (!client) return;
      if (selected && String(selected.id) === String(client.id)) {
        if (feedback) feedback.innerHTML = "";
        setSearchOpen(false);
        return;
      }
      selected = SRV.getClientById(client.id) || client;
      historyStatus = "normal";
      historyPage = 1;
      historySearch = "";
      const historyInput = $("#history-search");
      if (historyInput) historyInput.value = "";
      if (feedback) feedback.innerHTML = "";
      resetThread();
      renderSelected();
      renderHistory();
    }

    function showMatches(clients) {
      if (clients.length === 1) {
        selectClient(clients[0]);
        return;
      }
      setSearchOpen(true);
      feedback.innerHTML = `<div class="stack"><div class="alert alert-info">${icon("users")}<div><strong class="alert-title">Varias coincidencias</strong><p>Encontramos ${clients.length} personas con ese criterio. Compara sus datos y elige una.</p></div></div><div class="matches">${clients.map(client => `<article class="match-row"><div><h3>${escapeHtml(client.name)}</h3><p class="small"><span class="mono">${clientNumber(client.id)}</span> · ${escapeHtml(client.country || "No registrado")}</p><p class="small">${escapeHtml(client.email)}</p><p class="small">${escapeHtml(client.phone || "No registrado")}</p></div><button class="btn btn-secondary" type="button" data-client="${client.id}" data-icon="user">Elegir cliente</button></article>`).join("")}</div></div>`;
      hydrateIcons(feedback);
      $$("[data-client]", feedback).forEach(button => {
        button.addEventListener("click", () => selectClient(SRV.getClientById(button.dataset.client)));
      });
    }

    function identify() {
      const value = clientQuery.value.trim();
      if (!value) {
        clientQuery.setAttribute("aria-invalid", "true");
        const error = $("#client-query-error");
        error.innerHTML = `${icon("alert-circle", "icon-sm")}<span>Escribe un nombre, correo, número de cliente, teléfono o folio.</span>`;
        error.hidden = false;
        clientQuery.focus();
        return;
      }
      $("#client-query-error").hidden = true;
      clientQuery.removeAttribute("aria-invalid");
      if (clientStatus === "cargando") {
        setSearchOpen(true);
        feedback.innerHTML = loadingState("Consultando directorio de clientes…", 2);
        return;
      }
      const res = SRV.searchClients(value);
      if (res.status === "error") {
        setSearchOpen(true);
        feedback.innerHTML = alertBlock("error", "No pudimos consultar el cliente", "La búsqueda no se completó. Conservamos el dato escrito; inténtalo de nuevo.", "alert-circle", '<button class="btn btn-secondary" type="button" id="retry-client" data-icon="refresh">Reintentar</button>');
        hydrateIcons(feedback);
        $("#retry-client")?.addEventListener("click", () => {
          clientQuery.value = "ana.solis@correo.demo";
          identify();
        });
        return;
      }
      if (!res.matches.length) {
        setSearchOpen(true);
        feedback.innerHTML = alertBlock("info", "Sin coincidencias", `No encontramos clientes para “${value}”. Revisa el dato o intenta con correo, número de cliente, teléfono o folio.`, "search");
        return;
      }
      showMatches(res.matches);
    }

    /* Historial lateral con búsqueda por Texto, Semántica e Híbrida (Sección 7.5) */
    function syncHistoryClear() {
      const button = $("#history-clear");
      if (button) button.hidden = !historySearch;
    }

    function renderHistory() {
      syncHistoryClear();
      if (!historyContent) return;
      if (!selected) {
        historyContent.innerHTML = emptyState("Sin cliente identificado", "Identifica a una persona para cargar automáticamente sus conversaciones. Tu consulta también puede ser general.", "message-circle");
        return;
      }
      if (historyStatus === "cargando") {
        historyContent.innerHTML = loadingState("Cargando conversaciones…", 4);
        return;
      }
      if (historyStatus === "error") {
        historyContent.innerHTML = alertBlock("error", "No pudimos cargar el historial", "El cliente sigue identificado. Inténtalo de nuevo para ver sus conversaciones.", "alert-circle", '<button class="btn btn-secondary" type="button" id="history-retry" data-icon="refresh">Reintentar</button>');
        hydrateIcons(historyContent);
        $("#history-retry")?.addEventListener("click", () => {
          historyStatus = "normal";
          renderHistory();
        });
        return;
      }
      const result = SRV.listClientConversations(selected.id, {
        query: historySearch,
        mode: historyMode,
        sort: historySort,
        page: historyPage,
        size: historySize
      });
      if (!result.allCount) {
        historyContent.innerHTML = emptyState("Sin conversaciones", `${selected.name} no tiene conversaciones registradas en los últimos 30 días.`, "message-circle");
        return;
      }
      if (!result.total) {
        historyContent.innerHTML = emptyState("Sin conversaciones para esa búsqueda", `No encontramos conversaciones de ${selected.name} en modo ${MODE_NAMES[historyMode]}. Prueba otra modalidad o limpia el filtro.`, "search");
        return;
      }
      historyPage = result.page;
      const modeNote = historySearch ? ` · modo ${MODE_NAMES[historyMode]}` : "";
      historyContent.innerHTML = `
        <div class="history-top">
          <div class="history-controls">
            <div class="field"><label for="history-sort">Orden</label><div class="select-wrap"><select id="history-sort"><option value="desc" ${historySort === "desc" ? "selected" : ""}>Recientes</option><option value="asc" ${historySort === "asc" ? "selected" : ""}>Antiguas</option></select>${icon("chevron-down")}</div></div>
            <div class="field"><label for="history-size">Por página</label><div class="select-wrap"><select id="history-size">${[50, 75, 100].map(size => `<option value="${size}" ${historySize === size ? "selected" : ""}>${size}</option>`).join("")}</select>${icon("chevron-down")}</div></div>
          </div>
          <p class="meta cluster">${icon(historySort === "desc" ? "chevron-down" : "chevron-up", "icon-sm")}${result.total} conversaciones${escapeHtml(modeNote)} · orden ${historySort === "desc" ? "descendente" : "ascendente"}</p>
        </div>
        <div class="history-scroll" tabindex="0" aria-label="Conversaciones del cliente">
          <ol class="history-list">${result.items.map(item => {
            const href = homeSearch({ conversacion: String(item.id), origen: "inicio" });
            return `<li class="history-item"><a class="history-row" href="conversacion.html?${href}"><span class="history-title">${escapeHtml(item.title)}</span><span class="history-who">Atendió ${escapeHtml(item.agent)} · <span class="mono">${escapeHtml(item.sessionId)}</span></span><time datetime="${item.timestamp}">${formatMexico(item.timestamp)}</time></a></li>`;
          }).join("")}</ol>
        </div>
        <div class="history-footer">${pagination({ page: historyPage, size: historySize, total: result.total, prefix: "history" })}</div>`;
    }

    /* CMP-03: Memorias autorizadas y vigentes del cliente */
    function renderMemory() {
      const memoryContent = $("#memory-content");
      if (!memoryContent) return;
      if (!selected) {
        memoryContent.innerHTML = emptyState("Sin cliente identificado", "Identifica a una persona para consultar sus memorias persistentes autorizadas.", "brain");
        return;
      }
      const memories = SRV.listClientMemories(selected.id);
      if (!memories.length) {
        memoryContent.innerHTML = emptyState("Sin memorias vigentes", `${selected.name} no tiene preferencias ni resúmenes vigentes almacenados.`, "brain");
        return;
      }
      memoryContent.innerHTML = `<ul class="memory-list">${memories.map(item => {
        const kindBadge = item.kind === "summary"
          ? `<span class="badge badge-info">${icon("message-circle", "icon-sm")}Resumen aprobado</span>`
          : `<span class="badge badge-secondary">${icon("user", "icon-sm")}Dato / preferencia</span>`;
        return `<li class="memory-item">
          <div class="cluster">${kindBadge}</div>
          <p>${escapeHtml(item.content)}</p>
          <p class="meta">Aprobó ${escapeHtml(item.approvedBy)} · <time datetime="${item.approvedAt}">${formatMexico(item.approvedAt)}</time></p>
        </li>`;
      }).join("")}</ul>`;
    }

    function selectTab(name) {
      const history = name !== "memoria";
      $("#history-title")?.setAttribute("aria-selected", String(history));
      $("#tab-memory")?.setAttribute("aria-selected", String(!history));
      $("#history-title")?.setAttribute("tabindex", history ? "0" : "-1");
      $("#tab-memory")?.setAttribute("tabindex", history ? "-1" : "0");
      const historyPanel = $("#panel-history");
      const memoryPanel = $("#panel-memory");
      if (historyPanel) historyPanel.hidden = !history;
      if (memoryPanel) memoryPanel.hidden = history;
    }

    function openContextDrawer(tab = "historial") {
      selectTab(tab);
      const panel = $("#context-panel");
      if (panel && window.matchMedia("(max-width: 1279px)").matches) {
        $("#app-nav")?.classList.remove("is-open");
        $("#nav-toggle")?.setAttribute("aria-expanded", "false");
        panel.classList.add("is-open");
        $("#drawer-backdrop")?.classList.add("is-open");
        contextToggle?.setAttribute("aria-expanded", "true");
      }
      (tab === "memoria" ? $("#tab-memory") : $("#history-title"))?.focus();
    }

    /* CMP-04: Propuesta de memoria (banner + diálogo de confirmación explícita) */
    function memoryOfferMarkup(queryText, client, choice) {
      if (!client || normalize(queryText) !== MEMORY_QUERY) return "";
      if (choice === "recordar") {
        return `<div class="alert alert-success" id="memory-saved" tabindex="-1" role="status">${icon("circle-check")}<div><strong class="alert-title">Memoria guardada con tu aprobación</strong><p>Prefiere devolver en la tienda.</p></div></div>`;
      }
      if (choice === "descartar") {
        return `<div class="alert alert-info" id="memory-saved" tabindex="-1" role="status">${icon("info-circle")}<div><strong class="alert-title">Propuesta descartada</strong><p>No se guardó ningún dato en la memoria persistente del cliente.</p></div></div>`;
      }
      return `<section class="memory-proposal" aria-labelledby="memory-offer-title">
        <div class="cluster"><span class="badge badge-secondary">${icon("brain", "icon-sm")}Propuesta de memoria</span></div>
        <h3 id="memory-offer-title">¿Deseas recordar este dato para futuras conversaciones?</h3>
        <p><strong>Dato propuesto:</strong> Prefiere devolver en la tienda.</p>
        <div class="cluster">
          <button class="btn btn-primary" type="button" data-open-memory-dialog>${icon("circle-check")}Revisar y confirmar</button>
          <button class="btn btn-secondary" type="button" data-memory="descartar">Descartar</button>
        </div>
      </section>`;
    }

    function openMemoryDialog(trigger = null, slot = null) {
      const dialog = $("#memory-dialog");
      if (!dialog || !selected) return;
      memoryDialogTrigger = trigger;
      pendingMemorySlot = slot || $(".memory-slot");
      $("#memory-dialog-meta").innerHTML = [
        ["Cliente", `${escapeHtml(selected.name)} <span class="mono">${clientNumber(selected.id)}</span>`],
        ["Tipo de memoria", "Dato o preferencia del cliente (fact)"],
        ["Vigencia", "12 meses desde su último uso"],
        ["Operador que aprueba", `${escapeHtml(session.name)} (<span class="mono">${escapeHtml(session.username)}</span>)`]
      ].map(([dt, dd]) => `<div><dt>${dt}</dt><dd>${dd}</dd></div>`).join("");
      $("#memory-dialog-content").textContent = "Prefiere devolver en la tienda.";
      dialog.hidden = false;
      setDialogInert(true);
      $("#memory-dialog-title").focus();
    }

    function closeMemoryDialog() {
      const dialog = $("#memory-dialog");
      if (!dialog || dialog.hidden) return;
      dialog.hidden = true;
      setDialogInert(false);
      const trigger = memoryDialogTrigger;
      memoryDialogTrigger = null;
      trigger?.focus();
    }

    function applyMemoryDecision(decision) {
      memoryChoice = decision;
      if (decision === "recordar" && selected) {
        SRV.approveClientMemory({
          clientId: selected.id,
          kind: "fact",
          key: "return_preference",
          content: "Prefiere devolver en la tienda.",
          approvedBy: session.name
        });
        renderSelected();
        showToast("Memoria aprobada y guardada.");
      }
      const slot = pendingMemorySlot || $(".memory-slot");
      if (slot) slot.innerHTML = memoryOfferMarkup(MEMORY_QUERY_TEXT, selected, memoryChoice);
      closeMemoryDialog();
      $("#memory-saved")?.focus();
    }

    /* CMP-05: Resumen de pedido contextual en el Workspace (sin abandonar la conversación) */
    function renderWorkspaceOrderBody(folio) {
      const body = $("#order-summary-body");
      const fullLink = $("#order-summary-full");
      if (!body || !selected) return;
      const clientOrders = SRV.getClientOrders(selected.id);
      if (!clientOrders.length) {
        body.innerHTML = emptyState("Sin pedidos registrados", `${selected.name} no tiene pedidos asociados.`, "package");
        if (fullLink) fullLink.href = `pedidos.html?${homeSearch({ origen: "inicio" })}`;
        return;
      }
      const order = clientOrders.find(item => item.folio === folio) || clientOrders[0];
      if (fullLink) fullLink.href = `pedidos.html?${homeSearch({ origen: "inicio", pedido: order.folio })}`;
      const selector = clientOrders.length > 1
        ? `<div class="field"><label for="workspace-order-select">Pedidos de ${escapeHtml(selected.name)} (${clientNumber(selected.id)})</label><div class="select-wrap"><select id="workspace-order-select">${clientOrders.map(item => `<option value="${escapeHtml(item.folio)}" ${item.folio === order.folio ? "selected" : ""}>${escapeHtml(item.folio)} · ${formatDate(item.date)} · ${formatMoney(item.total, item.currency)}</option>`).join("")}</select>${icon("chevron-down")}</div></div>`
        : "";
      const address = order.address
        ? `<p class="address-lines">${[...order.address.lines, `${order.address.locality}, ${order.address.postal}`, order.address.country].map(line => `<span>${escapeHtml(line)}</span>`).join("")}</p>`
        : `<p>No registrado</p>`;
      const ship = order.shipment || {};
      const linesRows = order.lines.map(line => `<tr><th scope="row">${escapeHtml(line.name)} (${escapeHtml(line.size)})</th><td class="mono">${escapeHtml(line.sku)}</td><td class="num">${line.qty}</td><td class="money">${formatMoney(line.amount, order.currency)}</td></tr>`).join("");
      const returnsNote = order.returns.length
        ? `${order.returns.length} devolución registrada (${escapeHtml(RETURN_REASON[order.returns[0].reason] || order.returns[0].reason)}: ${formatMoney(order.returns[0].amount, order.currency)})`
        : "No hay devoluciones registradas";

      body.innerHTML = `${selector}
        <div class="between">
          <div class="cluster"><strong>Folio <span class="mono">${escapeHtml(order.folio)}</span></strong>${stateBadge(ORDER_BADGE, order.status)}</div>
          <div>${copyValueButton(order.folio, "Copiar folio", "Folio copiado.")}</div>
        </div>
        <dl class="meta-list">
          <div><dt>Fecha</dt><dd><time datetime="${order.at}">${escapeHtml(formatMexico(order.at))}</time></dd></div>
          <div><dt>Canal</dt><dd>${stateBadge(CHANNEL_BADGE, order.channel)}</dd></div>
          <div><dt>Entrega</dt><dd>${stateBadge(DELIVERY_BADGE, order.delivery)}</dd></div>
          <div><dt>País y moneda</dt><dd>${escapeHtml(order.country)} · <span class="mono">${escapeHtml(order.currency)}</span></dd></div>
          ${order.promotion ? `<div><dt>Promoción</dt><dd class="mono">${escapeHtml(order.promotion)}</dd></div>` : ""}
          <div><dt>Paquetería y guía</dt><dd>${ship.carrier ? escapeHtml(ship.carrier) : "No registrado"}${ship.guide ? ` · <span class="mono">${escapeHtml(ship.guide)}</span> ${copyValueButton(ship.guide, "Copiar guía", "Guía copiada.")}` : ""}</dd></div>
          <div><dt>Entrega estimada / real</dt><dd>${ship.estimated ? formatDate(ship.estimated) : "No registrado"} / ${ship.delivered ? formatDate(ship.delivered) : "Pendiente"}</dd></div>
          <div><dt>Devoluciones</dt><dd>${returnsNote}</dd></div>
        </dl>
        <div class="table-scroll" tabindex="0" role="region" aria-label="Líneas del pedido ${escapeHtml(order.folio)}">
          <table class="data-table">
            <thead><tr><th scope="col">Producto</th><th scope="col">SKU</th><th scope="col">Cant.</th><th scope="col">Importe</th></tr></thead>
            <tbody>${linesRows}</tbody>
          </table>
        </div>
        <div class="totals">
          <div><span>Subtotal</span><span class="money">${formatMoney(order.subtotal, order.currency)}</span></div>
          <div><span>Descuento</span><span class="money">${formatMoney(order.discount, order.currency)}</span></div>
          <div><span>Envío</span><span class="money">${formatMoney(order.shipping, order.currency)}</span></div>
          <div class="totals-total"><span>Total (impuestos incluidos)</span><span class="money">${formatMoney(order.total, order.currency)}</span></div>
        </div>
        <details class="address-details"><summary>${icon("chevron-right")}Mostrar dirección de entrega</summary>${address}</details>`;

      $("#workspace-order-select", body)?.addEventListener("change", event => {
        renderWorkspaceOrderBody(event.target.value);
        $("#workspace-order-select", body)?.focus();
      });
    }

    function openOrderSummaryDialog(folio, trigger = null) {
      const dialog = $("#order-summary-dialog");
      if (!dialog || !selected) return;
      orderSummaryTrigger = trigger;
      renderWorkspaceOrderBody(folio);
      dialog.hidden = false;
      setDialogInert(true);
      $("#order-summary-title").focus();
    }

    function closeOrderSummaryDialog() {
      const dialog = $("#order-summary-dialog");
      if (!dialog || dialog.hidden) return;
      dialog.hidden = true;
      setDialogInert(false);
      const trigger = orderSummaryTrigger;
      orderSummaryTrigger = null;
      trigger?.focus();
    }

    function workspaceAnswerForTurn(text) {
      const rag = SRV.searchKnowledge(text, currentMode());
      const faqs = rag.faqs;
      const folio = (text.match(/WM-\d{4}/i) || [])[0]?.toUpperCase() || "";
      const known = folio ? SRV.findOrderAnyClient(folio) : null;
      const own = Boolean(selected && known && String(known.clientId) === String(selected.id));
      const hasPriorTurns = turns.length > 1;
      const sourceSearch = homeSearch({ consulta: text });

      const inlineOrderAction = own
        ? `<button class="btn btn-secondary" type="button" data-inline-order="${escapeHtml(known.folio)}">${icon("file-description")}Resumen de pedido</button><a class="btn btn-secondary" href="pedidos.html?${homeSearch({ origen: "inicio", consulta: text, pedido: known.folio })}">${icon("package")}Consultar pedido</a>`
        : "";
      const exploreAction = `<a class="btn btn-secondary" href="resultados.html?${sourceSearch}">${icon("book-2")}Explorar fuentes</a>`;
      const historyAction = selected
        ? `<button class="btn btn-tertiary" type="button" data-open-history>${icon("clock")}Ver historial</button>`
        : "";
      const extraActions = `${inlineOrderAction}${exploreAction}${historyAction}`;

      if (folio && !selected) return generalOrderNotice(text, folio, { modo: currentMode(), agente: session.name, usuario: session.username });
      if (folio && own) return orderStatusAnswer(text, known, { hasPriorTurns, extraActions });
      if (folio) return orderMissingAnswer(text, folio, Boolean(selected), hasPriorTurns);
      if (normalize(text) === MEMORY_QUERY) return storeReturnAnswer(text, { client: selected, hasPriorTurns, extraActions });
      if (!faqs.length) return insufficientMarkup(text);
      if (isEscalationQuery(text)) return escalationMarkup(text);
      if (normalize(text) === SHIPPING_QUERY) return shippingAnswer(text, { hasPriorTurns, extraActions });
      return faqAnswer(text, faqs[0], { hasPriorTurns, extraActions });
    }

    function revealAnswer() {
      const last = $("#thread-list .thread-item-copilot:last-child, #thread-list .thread-item-error:last-child");
      const banner = $("#new-answer");
      if (!last) return;
      if (banner) banner.hidden = true;
      last.scrollIntoView({ block: "nearest", behavior: window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth" });
    }

    function appendOperator(text, at) {
      const list = $("#thread-list");
      const empty = $("#thread-empty");
      if (!list) return;
      if (empty) empty.hidden = true;
      const item = document.createElement("li");
      item.className = "thread-item thread-item-operator";
      item.innerHTML = '<article class="msg-operator"><p></p><time></time></article>';
      item.querySelector("p").textContent = text;
      const time = item.querySelector("time");
      time.dateTime = at;
      time.textContent = formatMexico(at);
      list.append(item);
      const subject = $("#thread-title");
      if (subject && subject.textContent === "Nueva consulta") subject.textContent = text;
    }

    function appendCopilot(html, text) {
      const list = $("#thread-list");
      if (!list) return;
      const item = document.createElement("li");
      item.className = "thread-item thread-item-copilot";
      item.innerHTML = `<div class="msg-copilot">${html}<div class="memory-slot">${memoryOfferMarkup(text, selected, memoryChoice)}</div></div>`;
      list.append(item);
      hydrateIcons(item);
      updateEnd();
    }

    function appendSendError(text) {
      const list = $("#thread-list");
      if (!list) return;
      const item = document.createElement("li");
      item.className = "thread-item thread-item-error";
      item.innerHTML = alertBlock("error", "No se envió", "No pudimos generar una respuesta. Tu consulta se conservó.", "alert-circle", '<button class="btn btn-secondary" type="button" id="send-retry" data-icon="refresh">Reintentar</button>');
      list.append(item);
      hydrateIcons(item);
      $("#send-retry")?.addEventListener("click", () => {
        query.value = text;
        updateSearch();
        sendQuery(text);
      });
    }

    function setSending(active) {
      sending = active;
      if (sendSubmit) {
        sendSubmit.disabled = active || !query.value.trim();
        sendSubmit.replaceChildren();
        sendSubmit.insertAdjacentHTML("afterbegin", icon(active ? "loader-2" : "send"));
        sendSubmit.append(document.createTextNode(active ? "Enviando consulta…" : "Enviar consulta"));
        sendSubmit.setAttribute("aria-busy", String(active));
      }
      const status = $("#thread-status");
      if (status && active) status.textContent = "Consultando pedidos y fuentes…";
    }

    function deliverAnswer(text, delay = 700) {
      const token = ++answerToken;
      const clientAtSend = selected ? selected.id : null;
      const at = new Date().toISOString();
      appendOperator(text, at);
      const pending = document.createElement("li");
      pending.className = "thread-item thread-item-copilot thread-item-pending";
      pending.innerHTML = `<article class="copilot-card" aria-busy="true"><p class="loading-label">${icon("loader-2")}Consultando pedidos y fuentes…</p></article>`;
      $("#thread-list")?.append(pending);
      answerTimer = window.setTimeout(() => {
        if (token !== answerToken) return;
        if ((selected ? selected.id : null) !== clientAtSend) return;
        pending.remove();
        if (normalize(text) === "fallo de respuesta") {
          appendSendError(text);
          query.value = text;
          setSending(false);
          updateSearch();
          const status = $("#thread-status");
          if (status) status.textContent = "No se envió. Reintentar";
          revealAnswer();
          return;
        }
        turns.push(text);
        appendCopilot(workspaceAnswerForTurn(text), text);
        lastQuery = text;
        query.value = "";
        setSending(false);
        updateSearch();
        const status = $("#thread-status");
        if (status) status.textContent = "Respuesta lista";
        revealAnswer();
      }, delay);
    }

    function sendQuery(text) {
      const value = text.trim();
      if (!value || sending) return;
      if ($("#thread-empty")) $("#thread-empty").hidden = true;
      setSending(true);
      deliverAnswer(value);
    }

    function seedTurn(text) {
      if ($("#thread-empty")) $("#thread-empty").hidden = true;
      appendOperator(text, new Date().toISOString());
      turns.push(text);
      appendCopilot(workspaceAnswerForTurn(text), text);
      lastQuery = text;
      const status = $("#thread-status");
      if (status) status.textContent = "Respuesta lista";
      updateEnd();
      refreshLeaveLinks();
    }

    function seedError(text) {
      if ($("#thread-empty")) $("#thread-empty").hidden = true;
      appendOperator(text, new Date().toISOString());
      appendSendError(text);
      query.value = text;
      const status = $("#thread-status");
      if (status) status.textContent = "No se envió. Reintentar";
    }

    /* CMP-06: Finalizar conversación */
    function buildConversationSummary() {
      const current = lastQuery || query.value.trim();
      if (normalize(current) === SHIPPING_QUERY) {
        return "Preguntó si se reembolsa el costo de envío original al devolver un pedido. Se explicó que no aplica en cambio de opinión ni en devoluciones parciales.";
      }
      return current ? `Consulta atendida (${turns.length} ${turns.length === 1 ? "turno" : "turnos"}): ${current}` : "No hay una consulta que resumir.";
    }

    function openEnd() {
      const dialog = $("#end-dialog");
      if (!dialog) return;
      if (selected) {
        $("#end-lead").textContent = `Resumen propuesto para ${selected.name} (${clientNumber(selected.id)}). Nada se guarda en su memoria persistente sin tu aprobación.`;
        $("#end-summary").hidden = false;
        $("#end-summary").textContent = buildConversationSummary();
        $("#end-save").hidden = false;
        $("#end-drop").hidden = false;
        $("#end-confirm").hidden = true;
      } else {
        $("#end-lead").textContent = "Esta es una consulta general sin cliente identificado. ¿Confirmas que deseas finalizar la conversación?";
        $("#end-summary").hidden = true;
        $("#end-save").hidden = true;
        $("#end-drop").hidden = true;
        $("#end-confirm").hidden = false;
      }
      dialog.hidden = false;
      setDialogInert(true);
      $("#end-stay").focus();
    }

    function closeEnd() {
      const dialog = $("#end-dialog");
      if (!dialog || dialog.hidden) return;
      dialog.hidden = true;
      setDialogInert(false);
      $("#end-conversation")?.focus();
    }

    function closeHelp() {
      const dialog = $("#help-dialog");
      if (!dialog || dialog.hidden) return;
      dialog.hidden = true;
      setDialogInert(false);
      $("#help-open")?.focus();
    }

    /* Eventos del Workspace */
    $("#client-form")?.addEventListener("submit", event => {
      event.preventDefault();
      clientStatus = "normal";
      identify();
    });
    clientQuery?.addEventListener("input", () => {
      clientQuery.removeAttribute("aria-invalid");
      if ($("#client-query-error")) $("#client-query-error").hidden = true;
    });
    query?.addEventListener("input", updateSearch);
    $("#search-mode")?.addEventListener("change", updateSearch);

    historyContent?.addEventListener("change", event => {
      const controlId = event.target.id;
      if (controlId === "history-sort") { historySort = event.target.value; historyPage = 1; renderHistory(); }
      if (controlId === "history-size") { historySize = Number(event.target.value); historyPage = 1; renderHistory(); }
      $(`#${controlId}`)?.focus({ preventScroll: true });
    });
    historyContent?.addEventListener("click", event => {
      const button = event.target.closest("[data-history-page]");
      if (!button || button.disabled) return;
      historyPage = Number(button.dataset.historyPage);
      renderHistory();
      focusListStart($("#history-title"));
    });

    $("#query-form")?.addEventListener("submit", event => {
      event.preventDefault();
      if (!query.value.trim() || sending) { updateSearch(); query.focus(); return; }
      sendQuery(query.value);
    });
    query?.addEventListener("keydown", event => {
      if (event.key !== "Enter" || event.shiftKey || event.isComposing || event.keyCode === 229) return;
      event.preventDefault();
      if (!query.value.trim()) { updateSearch(); return; }
      $("#query-form")?.requestSubmit();
    });
    searchSubmit?.addEventListener("click", () => {
      if (!query.value.trim()) { updateSearch(); query.focus(); return; }
      window.location.href = `resultados.html?${homeSearch({ consulta: query.value.trim() })}`;
    });

    $("#history-search-form")?.addEventListener("submit", event => {
      event.preventDefault();
      historySearch = $("#history-search")?.value.trim() || "";
      historyMode = $("#history-mode")?.value || "hibrida";
      historyPage = 1;
      renderHistory();
      $("#history-title")?.focus();
    });
    $("#history-mode")?.addEventListener("change", event => {
      historyMode = event.target.value;
      if (historySearch) {
        historyPage = 1;
        renderHistory();
      }
    });
    $("#history-clear")?.addEventListener("click", () => {
      historySearch = "";
      const historyInput = $("#history-search");
      if (historyInput) historyInput.value = "";
      historyPage = 1;
      renderHistory();
      historyInput?.focus();
    });

    $("#context-panel")?.addEventListener("keydown", event => {
      const tabs = [$("#history-title"), $("#tab-memory")].filter(Boolean);
      const index = tabs.indexOf(document.activeElement);
      if (index < 0) return;
      const move = { ArrowRight: 1, ArrowLeft: -1, Home: -index, End: tabs.length - 1 - index }[event.key];
      if (move === undefined) return;
      event.preventDefault();
      const target = tabs[Math.min(tabs.length - 1, Math.max(0, index + move))];
      target.focus();
      selectTab(target.id === "tab-memory" ? "memoria" : "historial");
    });

    $("#nav-home")?.addEventListener("click", event => event.preventDefault());
    document.addEventListener("click", event => {
      const link = event.target.closest("a[href]");
      if (!link || !link.closest("body")) return;
      refreshLeaveHref(link);
    }, true);

    $("#nav-orders")?.addEventListener("click", event => {
      if (selected) return;
      event.preventDefault();
      closeDrawers();
      setSearchOpen(true);
      feedback.innerHTML = alertBlock("info", "Identifica al cliente", "Los pedidos se consultan únicamente para un cliente identificado.", "info-circle");
      clientQuery?.focus();
    });

    contextToggle?.addEventListener("click", () => {
      const panel = $("#context-panel");
      if (!panel) return;
      const open = !panel.classList.contains("is-open");
      if (open) openContextDrawer("historial");
      else closeDrawers();
    });

    $("#history-title")?.addEventListener("click", () => selectTab("historial"));
    $("#tab-memory")?.addEventListener("click", () => selectTab("memoria"));
    $("#jump-answer")?.addEventListener("click", () => revealAnswer());

    $("#thread")?.addEventListener("click", async event => {
      const cite = event.target.closest("[data-cite]");
      if (cite) {
        event.preventDefault();
        const label = $("#source-back .back-label");
        if (label) label.textContent = "Volver a la respuesta";
        openSource(cite.dataset.cite, cite);
        return;
      }
      const inlineOrder = event.target.closest("[data-inline-order]");
      if (inlineOrder) {
        openOrderSummaryDialog(inlineOrder.dataset.inlineOrder, inlineOrder);
        return;
      }
      const openMemBtn = event.target.closest("[data-open-memory-dialog]");
      if (openMemBtn) {
        openMemoryDialog(openMemBtn, openMemBtn.closest(".memory-slot"));
        return;
      }
      const more = event.target.closest("[data-more]");
      if (more) {
        const extra = more.parentElement?.querySelector(".copilot-extra");
        if (!extra) return;
        const open = extra.hidden;
        extra.hidden = !open;
        more.setAttribute("aria-expanded", String(open));
        const label = more.querySelector("span");
        if (label) label.textContent = open ? "Ver menos" : "Ver más";
        return;
      }
      const copyButton = event.target.closest("[data-copy]");
      if (copyButton) {
        const root = copyButton.closest("[data-turn]");
        const plain = root?.querySelector(".plain-copy");
        const error = root?.querySelector(".copy-error");
        try {
          await navigator.clipboard.writeText(plain?.textContent || "");
          if (error) error.hidden = true;
          showToast(copyButton.dataset.copy === "resumen" ? "Resumen copiado." : "Respuesta copiada.");
        } catch {
          if (error) error.hidden = false;
        }
        return;
      }
      if (event.target.closest("[data-reformulate]")) query?.focus();
      if (event.target.closest("[data-see-sources]")) $("#thread .cite")?.focus();
      if (event.target.closest("[data-open-history]")) openContextDrawer("historial");
      const memory = event.target.closest("[data-memory]");
      if (memory) {
        pendingMemorySlot = memory.closest(".memory-slot");
        applyMemoryDecision(memory.dataset.memory);
      }
    });

    /* Controles de diálogos CMP-02, CMP-04, CMP-05, CMP-06 y Ayuda */
    $("#source-close")?.addEventListener("click", closeSource);
    $("#source-back")?.addEventListener("click", closeSource);

    $("#memory-dialog-close")?.addEventListener("click", closeMemoryDialog);
    $("#memory-dialog-cancel")?.addEventListener("click", closeMemoryDialog);
    $("#memory-dialog-approve")?.addEventListener("click", () => applyMemoryDecision("recordar"));
    $("#memory-dialog-discard")?.addEventListener("click", () => applyMemoryDecision("descartar"));

    $("#order-summary-close")?.addEventListener("click", closeOrderSummaryDialog);
    $("#order-summary-back")?.addEventListener("click", closeOrderSummaryDialog);

    $("#end-conversation")?.addEventListener("click", openEnd);
    $("#end-stay")?.addEventListener("click", closeEnd);
    $("#end-close")?.addEventListener("click", closeEnd);
    $("#end-save")?.addEventListener("click", () => {
      if (selected) {
        SRV.approveClientMemory({
          clientId: selected.id,
          kind: "summary",
          content: buildConversationSummary(),
          approvedBy: session.name
        });
      }
      const endParams = new URLSearchParams({ agente: session.name, usuario: session.username, aviso: "resumen" });
      if (selected) endParams.set("cliente", selected.id);
      window.location.href = `inicio.html?${endParams}`;
    });
    $("#end-drop")?.addEventListener("click", () => {
      window.location.href = `inicio.html?${new URLSearchParams({ agente: session.name, usuario: session.username, aviso: "sin-guardar" })}`;
    });
    $("#end-confirm")?.addEventListener("click", () => {
      window.location.href = `inicio.html?${new URLSearchParams({ agente: session.name, usuario: session.username, aviso: "consulta" })}`;
    });

    $("#help-open")?.addEventListener("click", () => {
      const dialog = $("#help-dialog");
      if (!dialog) return;
      dialog.hidden = false;
      setDialogInert(true);
      $("#help-title").focus();
    });
    $("#help-close")?.addEventListener("click", closeHelp);
    $("#help-close-action")?.addEventListener("click", closeHelp);

    document.addEventListener("keydown", event => {
      const dialogs = [
        [$("#help-dialog"), closeHelp],
        [$("#end-dialog"), closeEnd],
        [$("#memory-dialog"), closeMemoryDialog],
        [$("#order-summary-dialog"), closeOrderSummaryDialog],
        [$("#source-dialog"), closeSource]
      ];
      const activeEntry = dialogs.find(([dlg]) => dlg && !dlg.hidden);
      if (activeEntry) {
        const [openDialog, closeFn] = activeEntry;
        if (event.key === "Escape") {
          event.preventDefault();
          closeFn();
          return;
        }
        if (event.key !== "Tab") return;
        const focusable = [...openDialog.querySelectorAll("button, a[href], select, summary, [tabindex='0']")]
          .filter(el => !el.disabled && !el.hidden && !el.closest("[hidden]"));
        const first = focusable[0];
        const last = focusable.at(-1);
        if (!first || !last) return;
        if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus(); }
        else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus(); }
        return;
      }
      if (event.key === "Escape") closeDrawers();
    });

    /* Inicialización de estado desde URL */
    const requestedMode = params.get("modo");
    if (MODE_NAMES[requestedMode] && $("#search-mode")) $("#search-mode").value = requestedMode;
    query.value = params.get("borrador") || "";
    const requestedClient = SRV.getClientById(params.get("cliente"));
    if (requestedClient) selectClient(requestedClient); else clearClient();

    const notices = {
      resumen: ["success", "circle-check", "Resumen de conversación guardado en la memoria del cliente."],
      "sin-guardar": ["info", "info-circle", "Conversación finalizada sin guardar resumen."],
      consulta: ["info", "info-circle", "Consulta general finalizada."]
    };
    const notice = notices[params.get("aviso")];
    if (notice && feedback) {
      feedback.innerHTML = `<div class="alert alert-${notice[0]}" role="status">${icon(notice[1])}<div><strong class="alert-title">${notice[2]}</strong></div></div>`;
    }

    const state = params.get("estado") || "normal";
    const firstClient = SRV.getClientById("1");
    if (state === "una" && firstClient) { clientQuery.value = "ana.solis@correo.demo"; selectClient(firstClient); }
    if (state === "varias") {
      clientQuery.value = "Camila";
      showMatches(SRV.searchClients("Camila").matches);
    }
    if (state === "sin-cliente") { clientQuery.value = "Cliente inexistente"; identify(); }
    if (state === "cliente-cargando") { clientQuery.value = "Ana Solís"; clientStatus = "cargando"; identify(); }
    if (state === "error-cliente") { clientQuery.value = "error"; identify(); }
    if (state === "identificado" && firstClient) { selectClient(firstClient); query.value = DEFAULT_QUERY; }
    if (state === "sin-conversaciones") selectClient(SRV.getClientById("2"));
    if (state === "historial-cargando" && firstClient) { selectClient(firstClient); historyStatus = "cargando"; renderHistory(); }
    if (state === "historial-error" && firstClient) { selectClient(firstClient); historyStatus = "error"; renderHistory(); }
    if (state === "historial-sin-resultados" && firstClient) {
      selectClient(firstClient);
      historySearch = "xyzzy";
      const historyInput = $("#history-search");
      if (historyInput) historyInput.value = "xyzzy";
      renderHistory();
    }
    if (state === "memorias" && firstClient) {
      selectClient(firstClient);
      selectTab("memoria");
    }

    params.getAll("turno").forEach(text => seedTurn(text));

    if (state === "conversacion" && !params.getAll("turno").length && firstClient) {
      selectClient(firstClient);
      seedTurn(DEFAULT_QUERY);
      query.value = "";
    }
    if (state === "error-envio" || state === "error-copiloto") {
      if (!selected && params.get("general") !== "1" && firstClient) selectClient(firstClient);
      seedError(params.get("consulta") || "¿Dónde está el pedido WM-0016?");
    }
    if (state === "generando") {
      if (params.get("general") !== "1" && firstClient) selectClient(firstClient);
      const text = params.get("consulta") || DEFAULT_QUERY;
      appendOperator(text, new Date().toISOString());
      const pending = document.createElement("li");
      pending.className = "thread-item thread-item-copilot thread-item-pending";
      pending.innerHTML = `<article class="copilot-card" aria-busy="true"><p class="loading-label">${icon("loader-2")}Consultando pedidos y fuentes…</p></article>`;
      $("#thread-list")?.append(pending);
      if ($("#thread-empty")) $("#thread-empty").hidden = true;
      query.value = text;
      setSending(true);
      const status = $("#thread-status");
      if (status) status.textContent = "Consultando pedidos y fuentes…";
    }
    if (state === "insuficiente" && firstClient) {
      selectClient(firstClient);
      if ($("#search-mode")) $("#search-mode").value = "texto";
      seedTurn("xyzzy qwerty");
      query.value = "";
    }
    if (state === "escalamiento" && firstClient) {
      selectClient(firstClient);
      seedTurn(params.get("consulta") || "Todas las unidades llegaron dañadas y el cliente pide también el reembolso del envío inicial.");
      query.value = "";
    }
    if (state === "retrasado" && firstClient) {
      selectClient(firstClient);
      seedTurn("¿Dónde está el pedido WM-0016?");
      query.value = "";
    }
    if (state === "folio-general") {
      clearClient();
      seedTurn("¿Dónde está el pedido WM-0016?");
      query.value = "";
    }
    if (state === "folio-ajeno" && firstClient) {
      selectClient(firstClient);
      seedTurn(params.get("consulta") || "¿Dónde está el pedido WM-0008?");
      query.value = "";
    }
    if ((state === "recordar" || state === "propuesta-memoria") && firstClient) {
      selectClient(firstClient);
      seedTurn(MEMORY_QUERY_TEXT);
      query.value = "";
      if (state === "propuesta-memoria") {
        openMemoryDialog($("[data-open-memory-dialog]"), $(".memory-slot"));
      }
    }
    if (state === "resumen-pedido" && firstClient) {
      if (!selected) selectClient(firstClient);
      if (!turns.length) seedTurn("¿Dónde está el pedido WM-0010?");
      query.value = "";
      openOrderSummaryDialog((params.get("pedido") || "WM-0010").toUpperCase(), $("#open-order-summary"));
    }
    if (state === "terminar") {
      if (params.get("general") === "1") clearClient();
      else if (firstClient) selectClient(firstClient);
      if (!turns.length) seedTurn(DEFAULT_QUERY);
      query.value = "";
      openEnd();
    }
    if (params.get("cita")) {
      const trigger = $(`[data-cite="${CSS.escape(params.get("cita"))}"]`);
      openSource(params.get("cita"), trigger);
    }
    if (params.get("folio") && clientQuery) clientQuery.value = params.get("folio");
    if (turns.includes(query.value.trim())) query.value = "";
    updateSearch();
    refreshLeaveLinks();
  }

  /* --------------------------------------------------------------------------
   * PAGE-03: Explorador de resultados y fuentes RAG (resultados.html)
   * -------------------------------------------------------------------------- */
  function initResults() {
    const { session, closeDrawers } = initOperatorShell();
    let mode = MODE_NAMES[params.get("modo")] ? params.get("modo") : "hibrida";
    let status = params.get("estado") || "normal";
    let executedAt = new Date().toISOString();
    let scored = { faqs: [], policies: [] };
    const listState = {
      faqs: { page: 1, size: 10, order: "default" },
      policies: { page: 1, size: 10, order: "default" }
    };

    const queryInput = $("#results-query");
    const modeSelect = $("#results-mode");
    const grid = $("#results-grid");
    const feedback = $("#results-feedback");
    const execMeta = $("#results-execution-meta");
    const initialQuery = params.has("consulta") ? params.get("consulta") : "";
    const general = params.get("general") === "1" || !params.get("cliente");
    const client = general ? null : SRV.getClientById(params.get("cliente"));

    queryInput.value = initialQuery;
    modeSelect.value = mode;

    function updateNavigationContext() {
      const back = new URLSearchParams({ modo: modeSelect.value, agente: session.name, usuario: session.username });
      if (client) back.set("cliente", client.id);
      else back.set("general", "1");
      copyTurns(back);
      $("#back-home").href = `inicio.html?${back}`;
      syncSecondaryNav(session, client?.id || null, { modo: modeSelect.value, consulta: queryInput.value.trim() });
      renderClientContext();
    }

    function renderClientContext() {
      const container = $("#result-client-context");
      if (!container) return;
      if (!client) {
        container.innerHTML = `<p class="client-context">${icon("world")}<strong>Consulta general</strong><span>Sin cliente identificado</span></p>`;
        return;
      }
      const orders = copyTurns(new URLSearchParams({
        cliente: client.id,
        origen: "resultados",
        consulta: queryInput.value.trim(),
        modo: modeSelect.value,
        agente: session.name,
        usuario: session.username
      }));
      container.innerHTML = `<div class="client-context">${icon("user")}<strong>Contexto: ${escapeHtml(client.name)}</strong><span class="mono">${clientNumber(client.id)}</span><span>· ${escapeHtml(client.country)}</span><a class="btn btn-secondary" data-icon="package" href="pedidos.html?${orders}">Ver pedidos</a></div>`;
      hydrateIcons(container);
    }

    function renderExecutionMeta() {
      if (!execMeta) return;
      const q = queryInput.value.trim();
      if (!q || status === "error") {
        execMeta.hidden = true;
        execMeta.innerHTML = "";
        return;
      }
      execMeta.hidden = false;
      execMeta.innerHTML = `<span><strong>Consulta:</strong> “${escapeHtml(q)}”</span><span><strong>Modalidad:</strong> ${escapeHtml(MODE_TECH[mode])}</span><span><strong>Ejecutada:</strong> <time datetime="${executedAt}">${escapeHtml(formatMexico(executedAt))}</time></span>`;
    }

    function updateModeHelp() {
      const help = $("#results-mode-help");
      if (help) help.textContent = MODE_HELP[modeSelect.value];
    }

    function updateOrderOptions(key) {
      const select = $(`#${key}-order`);
      const current = listState[key].order;
      const options = mode === "hibrida"
        ? [["default", "Puntaje combinado: mayor a menor"], ["textRank", "Posición en búsqueda de texto"], ["semanticRank", "Posición en búsqueda semántica"]]
        : [["default", "Relevancia: mayor a menor"], ["asc", "Relevancia: menor a mayor"]];
      select.innerHTML = options.map(([value, label]) => `<option value="${value}" ${current === value ? "selected" : ""}>${label}</option>`).join("");
      if (!options.some(([value]) => value === current)) listState[key].order = "default";
      select.value = listState[key].order;
    }

    function sortedItems(key) {
      const items = [...scored[key]];
      const order = listState[key].order;
      if (mode === "hibrida" && order === "textRank") return items.sort((a, b) => (a.textRank || 9999) - (b.textRank || 9999) || b.combined - a.combined);
      if (mode === "hibrida" && order === "semanticRank") return items.sort((a, b) => (a.semanticRank || 9999) - (b.semanticRank || 9999) || b.combined - a.combined);
      if (mode === "hibrida") return items.sort((a, b) => b.combined - a.combined || a.id.localeCompare(b.id));
      const field = mode === "texto" ? "text" : "semantic";
      return items.sort((a, b) => order === "asc" ? a[field] - b[field] : b[field] - a[field]);
    }

    function relevance(item) {
      if (mode === "texto") return `<div class="relevance"><strong>Puntaje de texto: ${item.text.toFixed(2)}</strong><span>Coincidencia léxica en analizador español ($search).</span></div>`;
      if (mode === "semantica") return `<div class="relevance"><strong>Similitud coseno: ${item.semantic.toFixed(2)}</strong><span>Escala de 0 a 1 sobre vectores de 1024 dimensiones ($vectorSearch).</span></div>`;
      const textOrigin = item.textRank ? `Texto: posición ${item.textRank}` : "No apareció en búsqueda de texto";
      const semanticOrigin = item.semanticRank ? `Semántica: posición ${item.semanticRank}` : "No apareció en búsqueda semántica";
      const only = !item.textRank ? " Recuperado solo por significado." : !item.semanticRank ? " Recuperado solo por coincidencia textual." : "";
      return `<div class="relevance"><strong>Puntaje combinado RRF: ${item.combined.toFixed(4)}</strong><span>${textOrigin} · ${semanticOrigin}.${only}</span></div>`;
    }

    function resultCard(item, key) {
      const [category, categoryIcon, badge] = CATEGORY[item.category] || [item.subcategory || "General", "book-2", "neutral"];
      if (key === "policies") {
        const policyId = item.id.split("#")[0];
        const meta = policyRecord(policyId);
        return `<li><article class="result-card" id="resultado-${escapeHtml(item.id).replace(/[^a-zA-Z0-9_-]/g, "-")}">
          <div class="between"><span class="mono">${escapeHtml(item.display)}</span><span class="badge badge-${badge}">${icon(categoryIcon, "icon-sm")}${escapeHtml(category)}</span></div>
          <h3><button class="result-title" type="button" data-cite="${escapeHtml(item.id)}" data-back="resultados">${escapeHtml(item.policyName || item.title)}</button></h3>
          <p class="result-meta-row"><span><strong>Sección ${escapeHtml(String(item.section))}:</strong> ${escapeHtml(item.title)}</span><span>· Versión ${escapeHtml(meta.version || "1")}</span><span>· Mercado ${escapeHtml(meta.market || "global")}</span></p>
          <p class="result-fragment">${escapeHtml(item.fragment.slice(0, 150))}${item.fragment.length > 150 ? "…" : ""}</p>
          ${relevance(item)}
          <footer class="result-footer"><span class="source-state">${icon("circle-check", "icon-sm")}Vigente</span><span class="aux">Última verificación: <time datetime="${item.lastVerified}">${formatDate(item.lastVerified)}</time></span></footer>
        </article></li>`;
      }
      return `<li><article class="result-card" id="resultado-${escapeHtml(item.id).replace(/[^a-zA-Z0-9_-]/g, "-")}">
        <div class="between"><span class="mono">${escapeHtml(item.id)}</span><span class="badge badge-${badge}">${icon(categoryIcon, "icon-sm")}${escapeHtml(category)}</span></div>
        <h3><button class="result-title" type="button" data-cite="${escapeHtml(item.id)}" data-back="resultados">${escapeHtml(item.title)}</button></h3>
        <p class="result-meta-row"><span>Subcategoría: ${escapeHtml(item.subcategory || "general")}</span>${item.scope ? `<span>· Ámbito: ${escapeHtml(item.scope)}</span>` : ""}</p>
        <p class="result-fragment">${escapeHtml(item.fragment.slice(0, 150))}${item.fragment.length > 150 ? "…" : ""}</p>
        ${relevance(item)}
        <footer class="result-footer"><span class="source-state">${icon("circle-check", "icon-sm")}Vigente</span><span class="aux">Última verificación: <time datetime="${item.lastVerified}">${formatDate(item.lastVerified)}</time></span></footer>
      </article></li>`;
    }

    function renderCollection(key) {
      const all = sortedItems(key);
      const state = listState[key];
      const pages = Math.max(1, Math.ceil(all.length / state.size));
      state.page = Math.min(state.page, pages);
      const start = (state.page - 1) * state.size;
      const visible = all.slice(start, start + state.size);
      $(`#${key}-count`).textContent = all.length ? `${all.length} resultados · ${MODE_NAMES[mode]}` : `Sin resultados · ${MODE_NAMES[mode]}`;
      if (!all.length) {
        const alternative = mode === "hibrida" ? "texto" : "hibrida";
        $(`#${key}-content`).innerHTML = emptyState("Sin resultados", `No encontramos documentos vigentes para “${queryInput.value.trim()}” en modo ${MODE_NAMES[mode]}. Prueba otro modo o reformula la consulta.`, "search", `<button class="btn btn-secondary" type="button" data-alternative="${alternative}" data-icon="refresh">Probar modo ${MODE_NAMES[alternative]}</button>`);
        hydrateIcons($(`#${key}-content`));
        $(`[data-alternative]`, $(`#${key}-content`))?.addEventListener("click", event => {
          mode = event.currentTarget.dataset.alternative;
          modeSelect.value = mode;
          status = "normal";
          runSearch(false);
        });
        return;
      }
      $(`#${key}-content`).innerHTML = `<ol class="result-list">${visible.map(item => resultCard(item, key)).join("")}</ol>${pagination({ page: state.page, size: state.size, total: all.length, prefix: key })}`;
    }

    function renderAll() {
      ["faqs", "policies"].forEach(key => {
        updateOrderOptions(key);
        renderCollection(key);
      });
    }

    function runSearch(withLoading = true) {
      mode = modeSelect.value;
      executedAt = new Date().toISOString();
      updateNavigationContext();
      updateModeHelp();
      listState.faqs.page = 1;
      listState.policies.page = 1;
      listState.faqs.order = "default";
      listState.policies.order = "default";
      feedback.innerHTML = "";
      grid.hidden = false;

      if (!queryInput.value.trim() && !["cargando", "error", "sin-faqs", "sin-politicas", "sin-resultados"].includes(status)) {
        if ($("#retrieved-note")) $("#retrieved-note").hidden = true;
        renderExecutionMeta();
        const invite = emptyState("Escribe una consulta", "Explora y compara preguntas frecuentes y secciones de políticas vigentes.", "search");
        $("#faqs-content").innerHTML = invite;
        $("#policies-content").innerHTML = invite;
        $("#faqs-count").textContent = "";
        $("#policies-count").textContent = "";
        return;
      }
      if ($("#retrieved-note")) $("#retrieved-note").hidden = false;
      renderExecutionMeta();

      status = withLoading ? "cargando" : status;
      if (status === "cargando") {
        $("#faqs-content").innerHTML = loadingState("Buscando preguntas frecuentes vigentes…", 3);
        $("#policies-content").innerHTML = loadingState("Buscando secciones de políticas vigentes…", 3);
        $("#faqs-count").textContent = "Cargando…";
        $("#policies-count").textContent = "Cargando…";
        if (withLoading) window.setTimeout(() => { status = "normal"; runSearch(false); }, 450);
        return;
      }
      if (status === "error") {
        grid.hidden = true;
        if ($("#retrieved-note")) $("#retrieved-note").hidden = true;
        renderExecutionMeta();
        feedback.innerHTML = alertBlock("error", "No pudimos completar la búsqueda", "Tu consulta y la modalidad seleccionada se conservaron. Inténtalo de nuevo.", "alert-circle", '<button class="btn btn-secondary" type="button" id="results-retry" data-icon="refresh">Reintentar</button>');
        hydrateIcons(feedback);
        $("#results-retry")?.addEventListener("click", () => {
          status = "cargando";
          runSearch(false);
          window.setTimeout(() => { status = "normal"; runSearch(false); }, 450);
        });
        return;
      }

      const rag = SRV.searchKnowledge(queryInput.value, mode);
      executedAt = rag.executedAt;
      renderExecutionMeta();
      scored = {
        faqs: status === "sin-faqs" || status === "sin-resultados" ? [] : rag.faqs,
        policies: status === "sin-politicas" || status === "sin-resultados" ? [] : rag.policies
      };
      renderAll();

      if (params.get("cita") && $("#source-dialog")?.hidden) {
        const trigger = $(`[data-cite="${CSS.escape(params.get("cita"))}"]`);
        openSource(params.get("cita"), trigger);
      }
    }

    queryInput.addEventListener("input", () => {
      queryInput.removeAttribute("aria-invalid");
      $("#results-query-error").hidden = true;
    });
    $("#results-form").addEventListener("submit", event => {
      event.preventDefault();
      if (!queryInput.value.trim()) {
        queryInput.setAttribute("aria-invalid", "true");
        const error = $("#results-query-error");
        error.innerHTML = `${icon("alert-circle", "icon-sm")}<span>Escribe una consulta para buscar en las fuentes.</span>`;
        error.hidden = false;
        queryInput.focus();
        return;
      }
      queryInput.removeAttribute("aria-invalid");
      $("#results-query-error").hidden = true;
      status = "normal";
      runSearch(false);
    });
    modeSelect.addEventListener("change", updateModeHelp);
    ["faqs", "policies"].forEach(key => {
      $(`#${key}-order`).addEventListener("change", event => {
        listState[key].order = event.target.value;
        listState[key].page = 1;
        renderCollection(key);
        event.target.focus({ preventScroll: true });
      });
      $(`#${key}-size`).addEventListener("change", event => {
        listState[key].size = Number(event.target.value);
        listState[key].page = 1;
        renderCollection(key);
        event.target.focus({ preventScroll: true });
      });
      $(`#${key}-content`).addEventListener("click", event => {
        const button = event.target.closest(`[data-${key}-page]`);
        if (!button || button.disabled) return;
        listState[key].page = Number(button.dataset[`${key}Page`]);
        renderCollection(key);
        focusListStart($(`#${key}-title`));
      });
    });

    document.addEventListener("click", event => {
      const cite = event.target.closest("[data-cite]");
      if (cite) {
        event.preventDefault();
        const label = $("#source-back .back-label");
        if (label) label.textContent = "Volver a los resultados";
        openSource(cite.dataset.cite, cite);
      }
    });
    $("#source-close")?.addEventListener("click", closeSource);
    $("#source-back")?.addEventListener("click", closeSource);
    document.addEventListener("keydown", event => {
      const dialog = $("#source-dialog");
      if (dialog && !dialog.hidden) {
        if (event.key === "Escape") { event.preventDefault(); closeSource(); return; }
        if (event.key !== "Tab") return;
        const focusable = [...dialog.querySelectorAll("button, a[href]")].filter(el => !el.disabled);
        const first = focusable[0];
        const last = focusable.at(-1);
        if (!first || !last) return;
        if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus(); }
        else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus(); }
        return;
      }
      if (event.key === "Escape") closeDrawers();
    });

    updateModeHelp();
    runSearch(false);
  }

  /* --------------------------------------------------------------------------
   * PAGE-04: Pedidos del cliente (pedidos.html) — Solo lectura transaccional
   * -------------------------------------------------------------------------- */
  function originHref(session) {
    const origen = params.get("origen") || "inicio";
    const cliente = params.get("cliente") || "";
    const base = new URLSearchParams({ agente: session.name, usuario: session.username });
    if (cliente) base.set("cliente", cliente);
    if (params.get("modo")) base.set("modo", params.get("modo"));
    copyTurns(base);
    if (origen === "resultados") {
      if (params.get("consulta")) base.set("consulta", params.get("consulta"));
      return { href: `resultados.html?${base}`, label: "Volver a resultados RAG" };
    }
    if (origen === "conversacion") {
      base.set("conversacion", params.get("conversacion") || "1");
      if (params.get("consulta")) base.set("consulta", params.get("consulta"));
      return { href: `conversacion.html?${base}`, label: "Volver a la conversación histórica" };
    }
    if (!cliente) base.set("general", "1");
    return { href: `inicio.html?${base}`, label: "Regresar al workspace" };
  }

  function orderHref(folio) {
    const search = new URLSearchParams(window.location.search);
    search.delete("estado");
    if (folio) search.set("pedido", folio);
    else search.delete("pedido");
    return `pedidos.html?${search}`;
  }

  function orderDetail(order, client) {
    const cur = order.currency || "MXN";
    const address = order.address
      ? `<p class="address-lines">${[...order.address.lines, `${order.address.locality}, ${order.address.postal}`, order.address.country].map(line => `<span>${escapeHtml(line)}</span>`).join("")}</p>`
      : `<p>No registrado</p>`;
    const lines = order.lines.map(line => `<tr><th scope="row">${escapeHtml(line.name)}</th><td class="mono">${escapeHtml(line.sku)}</td><td>${escapeHtml(line.size)}</td><td class="num">${line.qty}</td><td class="money">${formatMoney(line.unit, cur)}</td><td class="money">${formatMoney(line.discount, cur)}</td><td class="money">${formatMoney(line.amount, cur)}</td></tr>`).join("");
    const payments = order.payments.map(payment => `<tr><td>${escapeHtml(PAY_METHOD[payment.method] || "No registrado")}</td><td>${stateBadge(PAYMENT_BADGE, payment.status)}</td><td class="money">${formatMoney(payment.amount, cur)}</td><td>${payment.at ? escapeHtml(formatMexico(payment.at)) : "No registrado"}</td><td class="mono">${payment.reference ? escapeHtml(payment.reference) : "No registrado"}</td></tr>`).join("");
    const shipment = order.shipment || {};
    const returns = order.returns.length
      ? `<div class="table-scroll" tabindex="0" role="region" aria-label="Devoluciones del pedido ${escapeHtml(order.folio)}"><table class="data-table"><caption>Devoluciones</caption><thead><tr><th scope="col">Producto</th><th scope="col">Motivo</th><th scope="col">Cantidad</th><th scope="col">Estado</th><th scope="col">Importe reembolsado</th><th scope="col">Solicitud</th><th scope="col">Resolución</th></tr></thead><tbody>${order.returns.map(item => `<tr><th scope="row">${escapeHtml(item.name)} ${escapeHtml(item.size)}</th><td>${escapeHtml(RETURN_REASON[item.reason] || "No registrado")}</td><td class="num">${item.qty}</td><td>${stateBadge(RETURN_BADGE, item.status)}</td><td class="money">${formatMoney(item.amount, cur)}</td><td><time datetime="${item.requested}">${formatDate(item.requested)}</time></td><td><time datetime="${item.resolved}">${formatDate(item.resolved)}</time></td></tr>`).join("")}</tbody></table></div>`
      : `<p>No hay devoluciones registradas.</p>`;
    const store = order.store ? `<div><dt>Tienda</dt><dd>${escapeHtml(order.store.name)}, ${escapeHtml(order.store.city)}</dd></div>` : "";
    const promotion = order.promotion ? `<div><dt>Promoción</dt><dd class="mono">${escapeHtml(order.promotion)}</dd></div>` : "";

    return `<article class="order-panel">
      <header class="order-section"><div class="between"><h2>Pedido <span class="mono">${escapeHtml(order.folio)}</span></h2><div>${copyValueButton(order.folio, "Copiar folio", "Folio copiado.")}</div></div><div class="cluster">${stateBadge(ORDER_BADGE, order.status)}<time datetime="${order.at}">${escapeHtml(formatMexico(order.at))}</time><span class="badge badge-neutral">${icon("shield-check", "icon-sm")}Consulta de solo lectura</span></div></header>
      <section class="order-section" aria-labelledby="order-context-title"><h3 id="order-context-title">Contexto</h3><dl class="meta-list"><div><dt>Canal</dt><dd>${stateBadge(CHANNEL_BADGE, order.channel)}</dd></div><div><dt>Tipo de entrega</dt><dd>${stateBadge(DELIVERY_BADGE, order.delivery)}</dd></div><div><dt>País</dt><dd>${escapeHtml(order.country)}</dd></div><div><dt>Moneda</dt><dd class="mono">${escapeHtml(cur)}</dd></div>${store}${promotion}</dl></section>
      <section class="order-section" aria-labelledby="order-client-title"><h3 id="order-client-title">Cliente titular</h3><p>${escapeHtml(client?.name || "No registrado")} <span class="mono">${clientNumber(order.clientId)}</span></p><details class="address-details"><summary>${icon("chevron-right")}Mostrar dirección de entrega</summary>${address}</details></section>
      <section class="order-section" aria-labelledby="order-lines-title"><h3 id="order-lines-title">Productos y líneas</h3><div class="table-scroll" tabindex="0" role="region" aria-label="Líneas del pedido ${escapeHtml(order.folio)}"><table class="data-table"><caption>Líneas del pedido ${escapeHtml(order.folio)}</caption><thead><tr><th scope="col">Producto</th><th scope="col">SKU</th><th scope="col">Tamaño</th><th scope="col">Cantidad</th><th scope="col">Precio unitario</th><th scope="col">Descuento</th><th scope="col">Importe</th></tr></thead><tbody>${lines}</tbody></table></div></section>
      <section class="order-section" aria-labelledby="order-totals-title"><h3 id="order-totals-title">Totales</h3><div class="totals"><div><span>Subtotal</span><span class="money">${formatMoney(order.subtotal, cur)}</span></div><div><span>Descuento</span><span class="money">${formatMoney(order.discount, cur)}</span></div><div><span>Envío</span><span class="money">${formatMoney(order.shipping, cur)}</span></div><div class="totals-total"><span>Total</span><span class="money">${formatMoney(order.total, cur)}</span></div></div><p class="aux">Impuestos incluidos</p></section>
      <section class="order-section" aria-labelledby="order-payments-title"><h3 id="order-payments-title">Pagos</h3><div class="table-scroll" tabindex="0" role="region" aria-label="Pagos del pedido ${escapeHtml(order.folio)}"><table class="data-table"><caption>Pagos del pedido ${escapeHtml(order.folio)}</caption><thead><tr><th scope="col">Forma</th><th scope="col">Estado</th><th scope="col">Monto</th><th scope="col">Fecha</th><th scope="col">Referencia</th></tr></thead><tbody>${payments}</tbody></table></div></section>
      <section class="order-section" aria-labelledby="order-shipping-title"><h3 id="order-shipping-title">Envío</h3><dl class="meta-list"><div><dt>Paquetería</dt><dd>${shipment.carrier ? escapeHtml(shipment.carrier) : "No registrado"}</dd></div><div><dt>Guía</dt><dd>${shipment.guide ? `<span class="mono">${escapeHtml(shipment.guide)}</span> ${copyValueButton(shipment.guide, "Copiar guía", "Guía copiada.")}` : "No registrado"}</dd></div><div><dt>Fecha de envío</dt><dd>${shipment.shipped ? `<time datetime="${shipment.shipped}">${formatDate(shipment.shipped)}</time>` : "No registrado"}</dd></div><div><dt>Entrega estimada</dt><dd>${shipment.estimated ? `<time datetime="${shipment.estimated}">${formatDate(shipment.estimated)}</time>` : "No registrado"}</dd></div><div><dt>Entrega real</dt><dd>${shipment.delivered ? `<time datetime="${shipment.delivered}">${formatDate(shipment.delivered)}</time>` : "No registrado"}</dd></div></dl></section>
      <section class="order-section" aria-labelledby="order-returns-title"><h3 id="order-returns-title">Devoluciones</h3>${returns}</section>
      <p><a class="btn btn-secondary" href="${orderHref()}">${icon("arrow-left")}Volver al listado de pedidos</a></p>
    </article>`;
  }

  function initOrders() {
    const { session, closeDrawers } = initOperatorShell();
    document.addEventListener("keydown", event => {
      if (event.key === "Escape") { closeDrawers(); return; }
      const region = event.target.closest?.(".table-scroll");
      if (!region) return;
      const step = 48;
      const moves = { ArrowRight: [step, 0], ArrowLeft: [-step, 0], ArrowDown: [0, step], ArrowUp: [0, -step] };
      const move = moves[event.key];
      if (!move) return;
      region.scrollLeft += move[0];
      region.scrollTop += move[1];
      event.preventDefault();
    });

    const origin = originHref(session);
    const backBtn = $("#back-origin");
    if (backBtn) {
      backBtn.href = origin.href;
      backBtn.innerHTML = `${icon("arrow-left")}${escapeHtml(origin.label)}`;
    }

    const client = SRV.getClientById(params.get("cliente"));
    syncSecondaryNav(session, client?.id || null);
    const status = $("#orders-status");
    const banner = $("#orders-context-banner");
    const state = params.get("estado") || "normal";

    if (!client) {
      $("#orders-client").textContent = "Consulta restringida: requiere un cliente identificado en la sesión.";
      status.innerHTML = emptyState("Sin cliente identificado", "Identifica primero a la persona en el workspace para consultar sus pedidos.", "user", `<a class="btn btn-primary" href="inicio.html?${new URLSearchParams({ agente: session.name, usuario: session.username })}#cliente" data-icon="search">Identificar cliente en el workspace</a>`);
      hydrateIcons(status);
      return;
    }

    $("#orders-client").textContent = `Consulta transaccional de solo lectura para ${client.name} (${clientNumber(client.id)}).`;
    if (banner) {
      banner.hidden = false;
      banner.innerHTML = `<div class="cluster">${icon("user")}<strong>${escapeHtml(client.name)}</strong><span class="mono">${clientNumber(client.id)}</span><span>· País: ${escapeHtml(client.country)}</span><span>· ${client.ordersCount} ${client.ordersCount === 1 ? "pedido registrado" : "pedidos registrados"}</span></div><span class="badge badge-neutral">${icon("shield-check", "icon-sm")}Solo lectura · sin modificaciones</span>`;
    }

    if (state === "cargando") {
      status.innerHTML = loadingState("Cargando pedidos del cliente…", 5);
      return;
    }
    if (state === "error") {
      status.innerHTML = alertBlock("error", "No pudimos cargar los pedidos", "El cliente sigue identificado. Inténtalo de nuevo.", "alert-circle", '<button class="btn btn-secondary" type="button" id="orders-retry" data-icon="refresh">Reintentar</button>');
      hydrateIcons(status);
      $("#orders-retry")?.addEventListener("click", () => {
        const search = new URLSearchParams(window.location.search);
        search.delete("estado");
        window.location.search = search.toString();
      });
      return;
    }

    const orders = SRV.getClientOrders(client.id);
    const folio = (params.get("pedido") || "").toUpperCase();
    if (!orders.length) {
      status.innerHTML = emptyState("Sin pedidos", `${client.name} no tiene pedidos registrados.`, "package");
      return;
    }
    if (folio) {
      const order = SRV.getClientOrderDetail(client.id, folio);
      status.innerHTML = order
        ? orderDetail(order, client)
        : emptyState("No encontramos ese pedido", `El folio ${folio} no corresponde a ${client.name}.`, "search", `<a class="btn btn-secondary" href="${orderHref()}">Volver al listado</a>`);
      return;
    }

    const rows = orders.map(order => `<tr>
      <th scope="row"><a class="folio-link" href="${orderHref(order.folio)}">${escapeHtml(order.folio)}</a></th>
      <td><time datetime="${order.date}">${formatDate(order.date)}</time></td>
      <td>${stateBadge(CHANNEL_BADGE, order.channel)}</td>
      <td>${stateBadge(DELIVERY_BADGE, order.delivery)}</td>
      <td>${stateBadge(ORDER_BADGE, order.status)}</td>
      <td class="money">${formatMoney(order.total, order.currency)}</td>
      <td class="mono">${escapeHtml(order.currency || "MXN")}</td>
      <td><div class="cluster"><a class="btn btn-secondary" href="${orderHref(order.folio)}">Consultar detalle</a>${copyValueButton(order.folio, "Copiar folio", "Folio copiado.")}</div></td>
    </tr>`).join("");
    status.innerHTML = `<div class="table-scroll" tabindex="0" role="region" aria-label="Pedidos de ${escapeHtml(client.name)}"><table class="data-table"><caption>Pedidos de ${escapeHtml(client.name)}, del más reciente al más antiguo</caption><thead><tr><th scope="col">Folio</th><th scope="col">Fecha</th><th scope="col">Canal</th><th scope="col">Tipo de entrega</th><th scope="col">Estado</th><th scope="col">Importe</th><th scope="col">Moneda</th><th scope="col">Acciones</th></tr></thead><tbody>${rows}</tbody></table></div>`;
  }

  /* --------------------------------------------------------------------------
   * PAGE-05: Historial de conversación (conversacion.html) — Solo lectura
   * -------------------------------------------------------------------------- */
  function bindReadOnlyAnswer(closeDrawers) {
    document.addEventListener("click", async event => {
      const cite = event.target.closest("[data-cite]");
      if (cite) {
        event.preventDefault();
        const label = $("#source-back .back-label");
        if (label) label.textContent = "Volver a la transcripción";
        openSource(cite.dataset.cite, cite);
        return;
      }
      const more = event.target.closest("[data-more]");
      if (more) {
        const extra = more.parentElement?.querySelector(".copilot-extra");
        if (!extra) return;
        const open = extra.hidden;
        extra.hidden = !open;
        more.setAttribute("aria-expanded", String(open));
        const label = more.querySelector("span");
        if (label) label.textContent = open ? "Ver menos" : "Ver más";
        return;
      }
      const copyButton = event.target.closest("[data-copy]");
      if (!copyButton) return;
      const root = copyButton.closest("[data-turn]");
      const plain = root?.querySelector(".plain-copy");
      const error = root?.querySelector(".copy-error");
      try {
        await navigator.clipboard.writeText(plain?.textContent || "");
        if (error) error.hidden = true;
        showToast("Respuesta copiada.");
      } catch {
        if (error) error.hidden = false;
      }
    });
    $("#source-close")?.addEventListener("click", closeSource);
    $("#source-back")?.addEventListener("click", closeSource);
    document.addEventListener("keydown", event => {
      const dialog = $("#source-dialog");
      if (dialog && !dialog.hidden) {
        if (event.key === "Escape") { event.preventDefault(); closeSource(); return; }
        if (event.key !== "Tab") return;
        const focusable = [...dialog.querySelectorAll("button, a[href]")].filter(el => !el.disabled);
        const first = focusable[0];
        const last = focusable.at(-1);
        if (!first || !last) return;
        if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus(); }
        else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus(); }
        return;
      }
      if (event.key === "Escape") closeDrawers?.();
    });
  }

  function initConversation() {
    const { session, closeDrawers } = initOperatorShell();
    const client = SRV.getClientById(params.get("cliente"));
    syncSecondaryNav(session, client?.id || null);

    const workspaceParams = new URLSearchParams({ agente: session.name, usuario: session.username });
    if (client) workspaceParams.set("cliente", client.id);
    else workspaceParams.set("general", "1");
    if (params.get("modo")) workspaceParams.set("modo", params.get("modo"));
    copyTurns(workspaceParams);

    $("#back-history").href = `inicio.html?${workspaceParams}`;
    if ($("#back-workspace")) $("#back-workspace").href = `inicio.html?${workspaceParams}`;

    const status = $("#conversation-status");
    const state = params.get("estado") || "normal";

    if (!client) {
      status.innerHTML = emptyState("Sin cliente identificado", "Identifica a un cliente en el workspace para consultar su historial de conversaciones autorizadas.", "clock", `<a class="btn btn-primary" href="inicio.html?${new URLSearchParams({ agente: session.name, usuario: session.username })}#cliente" data-icon="search">Ir al workspace</a>`);
      hydrateIcons(status);
      bindReadOnlyAnswer(closeDrawers);
      return;
    }

    if (state === "cargando") {
      status.innerHTML = loadingState("Cargando transcripción y eventos…", 4);
      bindReadOnlyAnswer(closeDrawers);
      return;
    }
    if (state === "error") {
      status.innerHTML = alertBlock("error", "No pudimos abrir la conversación", "El contexto del cliente se conservó. Inténtalo de nuevo.", "alert-circle", '<button class="btn btn-secondary" type="button" id="conversation-retry" data-icon="refresh">Reintentar</button>');
      hydrateIcons(status);
      $("#conversation-retry")?.addEventListener("click", () => {
        const search = new URLSearchParams(window.location.search);
        search.delete("estado");
        window.location.search = search.toString();
      });
      bindReadOnlyAnswer(closeDrawers);
      return;
    }
    if (state === "caducada") {
      $(".page-header p")?.setAttribute("hidden", "");
      status.innerHTML = `<div class="empty-state"><span class="empty-icon">${icon("clock", "icon-lg")}</span><h2>Esta conversación ya no está disponible.</h2><p>Las conversaciones se eliminan automáticamente 30 días después de su último mensaje y no pueden recuperarse.</p></div>`;
      bindReadOnlyAnswer(closeDrawers);
      return;
    }

    const historyList = SRV.listClientConversations(client.id, { size: 50 });
    if (!historyList.allCount) {
      status.innerHTML = emptyState("Sin conversaciones históricas", `${client.name} no registra conversaciones en los últimos 30 días.`, "message-circle");
      bindReadOnlyAnswer(closeDrawers);
      return;
    }

    const id = Math.max(1, Number(params.get("conversacion") || "1"));
    const index = id - 1;
    const sessionCode = SRV.makeConversationId(client.id, id);
    const last = new Date(Date.UTC(2026, 11, 10, 20, 35, 8) - index * 5 * 60 * 60 * 1000).toISOString();
    const first = new Date(new Date(last).getTime() - 20 * 60 * 1000).toISOString();
    const expiry = addDays(last, 30);
    const historyAgents = window.WM_EJEMPLO?.historyAgents || ["María López"];
    const attendedBy = historyAgents[index % historyAgents.length];

    const question = DEFAULT_QUERY;
    const firstAnswer = shippingAnswer(question, { at: first });
    const ownOrder = client.id === "1" ? SRV.getClientOrderDetail("1", "WM-0016") : null;
    const followUp = ownOrder ? "¿Dónde está el pedido WM-0016?" : "¿Puedo combinar dos métodos de pago?";
    const orderHrefValue = `pedidos.html?${new URLSearchParams({ cliente: client.id, pedido: "WM-0016", origen: "conversacion", conversacion: String(id), agente: session.name, usuario: session.username })}`;
    const secondAnswer = ownOrder
      ? orderStatusAnswer(followUp, ownOrder, { at: last, hasPriorTurns: true, extraActions: `<a class="btn btn-secondary" href="${escapeHtml(orderHrefValue)}">${icon("package")}Ver pedido</a>` })
      : faqAnswer(followUp, findFaq("FAQ-COMP-006"), { at: last, hasPriorTurns: true });

    const switcher = historyList.items.length > 1
      ? `<div class="field"><label for="conversation-switcher">Conversaciones recientes de ${escapeHtml(client.name)}</label><div class="select-wrap"><select id="conversation-switcher">${historyList.items.slice(0, 15).map(item => `<option value="${item.id}" ${item.id === id ? "selected" : ""}>${escapeHtml(item.sessionId)} · ${escapeHtml(item.title)} (${formatDate(item.timestamp.slice(0, 10))})</option>`).join("")}</select>${icon("chevron-down")}</div></div>`
      : "";

    const meta = $("#conversation-meta");
    meta.hidden = false;
    meta.innerHTML = `<div class="between"><h2 id="conversation-meta-title">Encabezado de la conversación</h2><span class="badge badge-neutral">${icon("clock", "icon-sm")}Solo lectura · retención 30 días</span></div>
      ${switcher}
      <dl class="meta-list">
        <div><dt>Cliente</dt><dd>${escapeHtml(client.name)} <span class="mono">${clientNumber(client.id)}</span> (${escapeHtml(client.country)})</dd></div>
        <div><dt>Identificador de conversación</dt><dd class="mono">${escapeHtml(sessionCode)}</dd></div>
        <div><dt>Operador asociado</dt><dd>${escapeHtml(attendedBy)}</dd></div>
        <div><dt>Inicio</dt><dd><time datetime="${first}">${escapeHtml(formatMexico(first))}</time></dd></div>
        <div><dt>Último evento</dt><dd><time datetime="${last}">${escapeHtml(formatMexico(last))}</time></dd></div>
        <div><dt>Caducidad programada</dt><dd><time datetime="${expiry}">${escapeHtml(formatMexico(expiry))}</time></dd></div>
      </dl>`;

    $("#conversation-switcher", meta)?.addEventListener("change", event => {
      const next = new URLSearchParams(window.location.search);
      next.set("conversacion", event.target.value);
      window.location.search = next.toString();
    });

    const transcriptSection = $("#conversation-transcript-section");
    if (transcriptSection) transcriptSection.hidden = false;
    $("#conversation-thread").innerHTML = `<ol class="thread">
      <li><article class="thread-question"><h3>Pregunta del operador (turno 1)</h3><p>${escapeHtml(question)}</p><p class="meta">Operador: ${escapeHtml(attendedBy)} · <time datetime="${first}">${escapeHtml(formatMexico(first))}</time></p></article>${firstAnswer}</li>
      <li><article class="thread-question"><h3>Pregunta del operador (turno 2)</h3><p>${escapeHtml(followUp)}</p><p class="meta">Operador: ${escapeHtml(attendedBy)} · <time datetime="${last}">${escapeHtml(formatMexico(last))}</time></p></article>${secondAnswer}</li>
    </ol>`;

    const traceSection = $("#conversation-trace-section");
    if (traceSection) {
      traceSection.hidden = false;
      const toolEvent = ownOrder
        ? `<li class="event-trace-item"><div class="between"><strong class="mono">seq 3 · TOOL (order_tool)</strong><time class="aux" datetime="${last}">${escapeHtml(formatMexico(last))}</time></div><p>Consulta autorizada de solo lectura (<span class="mono">cop_envio</span>) sobre folio ${maskedFolio("WM-0016")}: 1 pedido encontrado.</p></li>`
        : `<li class="event-trace-item"><div class="between"><strong class="mono">seq 3 · TOOL (knowledge_search)</strong><time class="aux" datetime="${last}">${escapeHtml(formatMexico(last))}</time></div><p>Recuperación híbrida sobre documentos vigentes: referencia citada <span class="mono">FAQ-COMP-006</span>.</p></li>`;
      const secondRefs = ownOrder
        ? `${citeLink(sourceFromPolicy(findPolicy("POL-ENVI-004", 1)))}`
        : `${citeLink(sourceFromFaq(findFaq("FAQ-COMP-006")))}`;
      traceSection.innerHTML = `<h2 id="conversation-trace-title">Trazabilidad y bitácora de eventos</h2>
        <p class="muted">Resumen auditable de herramientas, fuentes consultadas y eventos registrados (<span class="mono">session_event</span>), sin exponer datos personales ni cadena interna de pensamiento.</p>
        <ol class="event-trace-list">
          <li class="event-trace-item"><div class="between"><strong class="mono">seq 1 · MESSAGE (USER)</strong><time class="aux" datetime="${first}">${escapeHtml(formatMexico(first))}</time></div><p>Turno 1 registrado por ${escapeHtml(attendedBy)}. Modalidad solicitada: Híbrida.</p></li>
          <li class="event-trace-item"><div class="between"><strong class="mono">seq 2 · MESSAGE (ASSISTANT) · knowledge_search</strong><time class="aux" datetime="${first}">${escapeHtml(formatMexico(first))}</time></div><p>Vigencia comprobada sobre 3 fuentes activas.</p><div class="source-list">${citeLink(sourceFromFaq(findFaq("FAQ-DEVO-009")))}${citeLink(sourceFromPolicy(findPolicy("POL-DEVO-007", 4)))}${citeLink(sourceFromPolicy(findPolicy("POL-ATEN-002", 3)))}</div></li>
          ${toolEvent}
          <li class="event-trace-item"><div class="between"><strong class="mono">seq 4 · MESSAGE (ASSISTANT)</strong><time class="aux" datetime="${last}">${escapeHtml(formatMexico(last))}</time></div><p>Turno 2 respondido con memoria de corto plazo activa y referencias verificadas.</p><div class="source-list">${secondRefs}</div></li>
        </ol>`;
    }

    bindReadOnlyAnswer(closeDrawers);
  }

  /* Copiar valores puntuales (folio, guía) */
  document.addEventListener("click", async event => {
    const button = event.target.closest("[data-copy-value]");
    if (!button) return;
    const error = button.nextElementSibling?.classList.contains("copy-error") ? button.nextElementSibling : null;
    try {
      await navigator.clipboard.writeText(button.dataset.copyValue || "");
      if (error) error.hidden = true;
      showToast(button.dataset.copyToast || "Copiado.");
    } catch {
      if (error) error.hidden = false;
    }
  });

  document.addEventListener("DOMContentLoaded", () => {
    hydrateIcons();
    const page = document.body.dataset.page;
    if (page === "login") initLogin();
    if (page === "inicio") initHome();
    if (page === "resultados") initResults();
    if (page === "pedidos") initOrders();
    if (page === "conversacion") initConversation();
  });
})();
