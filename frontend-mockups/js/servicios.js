/**
 * Adaptador de servicios del frontend de Wellmart ROC (modo demostración).
 *
 * Separa el acceso a datos demostrativos (WM_EJEMPLO, WM_DATOS, WM_FUENTES)
 * de la lógica de presentación e interacción de las pantallas (mockups.js).
 *
 * En la integración definitiva con Spring Boot 4.2 / Spring MVC / Spring AI 2.1,
 * el backend resuelve autorización, sesión, consultas parametrizadas (pan_* y cop_*),
 * MongoDB Search ($search, $vectorSearch, $rankFusion) y persistencia de memoria.
 * Ninguna decisión de seguridad ni aislamiento de clientes depende del navegador.
 */
(() => {
  "use strict";

  const KNOWN_OPERATORS = {
    marialopez: "María López",
    teresaaguilar: "Teresa Aguilar",
    raulceballos: "Raúl Ceballos",
    inesmolinari: "Inés Molinari"
  };

  const HISTORY_TOPICS = [
    { title: "Devolución de un pedido", tags: "reembolso regresar paquete tienda cambio opinion envio flete plazo 30 dias" },
    { title: "Seguimiento de envío", tags: "paqueteria guia retraso demora transito paquete perdido entrega domicilio" },
    { title: "Duda sobre métodos de pago", tags: "tarjeta credito debito paypal regalo efectivo combinar monedero" },
    { title: "Cambio de fragancia", tags: "aroma locion bruma crema vela sucursal mostrador linea tamano" },
    { title: "Consulta sobre recogida en tienda", tags: "sucursal retirar recoger horario 4 horas 7 dias" },
    { title: "Reembolso pendiente", tags: "dinero devolucion banco abono dias naturales parcialmente reembolsado" },
    { title: "Condiciones de una promoción", tags: "descuento cupon codigo bienvenida nubes15 trio3x2 3x2 oferta" },
    { title: "Actualización de dirección", tags: "domicilio calle entrega modificar antes preparacion envio" }
  ];

  const runtimeMemories = [];

  function normalize(value = "") {
    return String(value)
      .toLowerCase()
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .replace(/[^a-z0-9]+/g, " ")
      .trim();
  }

  function clientsData() {
    return window.WM_EJEMPLO?.clients || [];
  }

  function ordersData() {
    return window.WM_EJEMPLO?.orders || [];
  }

  function faqsData() {
    return (window.WM_DATOS?.faqs || []).filter(item => !item.status || item.status === "Vigente" || item.status === "activo");
  }

  function policiesData() {
    return (window.WM_DATOS?.policies || []).filter(item => !item.status || item.status === "Vigente" || item.status === "active");
  }

  function resolveOperatorName(rawValue = "") {
    const key = normalize(rawValue).replace(/ /g, "");
    if (KNOWN_OPERATORS[key]) return KNOWN_OPERATORS[key];
    const local = String(rawValue).trim().split("@")[0].replace(/[._-]+/g, " ");
    return local
      .split(" ")
      .filter(Boolean)
      .map(part => part.charAt(0).toUpperCase() + part.slice(1))
      .join(" ") || (window.WM_EJEMPLO?.operator?.name || "María López");
  }

  function getOperatorSession(params) {
    const fallback = window.WM_EJEMPLO?.operator || { name: "María López", username: "maria.lopez" };
    const rawAgent = params?.get("agente") || "";
    const rawUser = params?.get("usuario") || "";
    const name = rawAgent ? (KNOWN_OPERATORS[normalize(rawAgent).replace(/ /g, "")] || rawAgent) : (rawUser ? resolveOperatorName(rawUser) : fallback.name);
    const username = rawUser
      ? rawUser.trim().toLowerCase()
      : (normalize(name) === normalize(fallback.name) ? fallback.username : normalize(name).replace(/ /g, "."));
    const parts = name.split(" ").filter(Boolean);
    const initials = ((parts[0]?.[0] || "W") + (parts.length > 1 ? parts.at(-1)[0] : "")).toUpperCase();
    return { name, username, initials, authenticated: true, adapterMode: "demo" };
  }

  function getClientOrders(clientId) {
    if (!clientId) return [];
    return ordersData().filter(order => order.clientId === String(clientId));
  }

  function getClientOrderDetail(clientId, folio) {
    if (!clientId || !folio) return null;
    const target = String(folio).trim().toUpperCase();
    return getClientOrders(clientId).find(order => order.folio.toUpperCase() === target) || null;
  }

  function findOrderAnyClient(folio) {
    if (!folio) return null;
    const target = String(folio).trim().toUpperCase();
    return ordersData().find(order => order.folio.toUpperCase() === target) || null;
  }

  function listClientMemories(clientId) {
    if (!clientId) return [];
    const now = Date.now();
    const all = [...runtimeMemories, ...(window.WM_EJEMPLO?.memories || [])];
    return all
      .filter(item => String(item.customerId) === String(clientId) && new Date(item.expiresAt).getTime() > now)
      .sort((a, b) => String(b.approvedAt).localeCompare(String(a.approvedAt)));
  }

  function approveClientMemory({ clientId, kind = "fact", key = "", content, approvedBy, sessionId = "SES-ACTIVA" }) {
    if (!clientId || !content || !content.trim()) return null;
    const now = new Date();
    const expires = new Date(now.getTime());
    expires.setUTCFullYear(expires.getUTCFullYear() + 1);
    if (kind === "fact" && key) {
      const existingIdx = runtimeMemories.findIndex(m => String(m.customerId) === String(clientId) && m.kind === "fact" && m.key === key);
      if (existingIdx >= 0) runtimeMemories.splice(existingIdx, 1);
    }
    const created = {
      id: `m-demo-${Date.now()}`,
      customerId: String(clientId),
      kind,
      key: kind === "fact" ? (key || "operator_note") : undefined,
      content: content.trim(),
      sessionId,
      approvedBy: approvedBy || "María López",
      approvedAt: now.toISOString(),
      lastUsedAt: now.toISOString(),
      expiresAt: expires.toISOString()
    };
    runtimeMemories.unshift(created);
    return created;
  }

  function enrichClient(client) {
    if (!client) return null;
    const orders = getClientOrders(client.id);
    const memories = listClientMemories(client.id);
    const inferredCountry = client.country || orders[0]?.country || "No registrado";
    return {
      ...client,
      country: inferredCountry,
      ordersCount: orders.length,
      memoriesCount: memories.length
    };
  }

  function getClientById(clientId) {
    if (!clientId) return null;
    const found = clientsData().find(client => String(client.id) === String(clientId));
    return enrichClient(found);
  }

  function searchClients(rawCriteria) {
    const value = String(rawCriteria || "").trim();
    if (!value) return { status: "empty", matches: [] };
    if (normalize(value) === "error") return { status: "error", matches: [] };
    const normalized = normalize(value);
    const digits = value.replace(/\D/g, "");
    const matches = clientsData().filter(client => {
      const nameMatch = normalized.length >= 2 && normalize(client.name).includes(normalized);
      const emailMatch = normalize(client.email) === normalized;
      const idMatch = normalize(client.id) === normalized;
      const phoneDigits = String(client.phone || "").replace(/\D/g, "");
      const phoneMatch = digits.length >= 7 && (phoneDigits === digits || phoneDigits.endsWith(digits));
      const folioMatch = getClientOrders(client.id).some(order => normalize(order.folio) === normalized);
      return nameMatch || emailMatch || idMatch || phoneMatch || folioMatch;
    }).map(enrichClient);
    return { status: "ok", matches };
  }

  function scoreCollection(items, query, mode = "hibrida") {
    const stop = new Set(["para", "como", "cuando", "sobre", "esta", "este", "esto", "tengo", "puedo", "hacer", "wellmart", "quiero", "debo", "donde", "cuanto", "cuanta", "unos", "unas", "del", "las", "los", "que", "con", "por", "una", "uno", "the"]);
    const tokens = normalize(query).split(" ").filter(token => token.length > 2 && !stop.has(token));
    const q = normalize(query);
    const boosts = { returns: 0, shipping: 0, purchase: 0, payments: 0, loyalty: 0, discounts: 0, product: 0 };
    if (/devol|reembols|regres/.test(q)) boosts.returns += 7;
    if (/envio|entrega|paquete|guia|transito/.test(q)) boosts.shipping += 5;
    if (/pago|pagar|tarjeta|paypal/.test(q)) { boosts.payments += 6; boosts.purchase += 3; }
    if (/punto|fidel|aura/.test(q)) boosts.loyalty += 6;
    if (/promo|descuento|cupon/.test(q)) boosts.discounts += 6;
    if (/ingrediente|crema|fragancia|vela|difusor/.test(q)) boosts.product += 5;
    const featured = {
      "FAQ-DEVO-009": /costo envio original|reembolsan.*envio|devolucion/.test(q) ? 24 : 0,
      "FAQ-DEVO-001": /tiempo|plazo|devol/.test(q) ? 14 : 0,
      "FAQ-COMP-006": /combinar.*metodo|dos metodos|pago/.test(q) ? 18 : 0,
      "POL-DEVO-002#5": /devol|reembols/.test(q) ? 22 : 0,
      "POL-DEVO-001#6": /costo envio|reembols/.test(q) ? 20 : 0,
      "POL-ENVI-004#1": /transito|retras|vencid/.test(q) ? 24 : 0
    };
    const scored = items.map((item, index) => {
      const haystack = normalize(`${item.title} ${item.fragment} ${item.keywords || ""} ${item.subcategory || ""}`);
      const matches = tokens.filter(token => haystack.includes(token)).length;
      const categoryBoost = boosts[item.category] || (item.category === "product_ingredients" ? boosts.product : 0);
      const bonus = featured[item.id] || 0;
      const deterministic = ((index * 17) % 13) / 100;
      const text = Math.min(9.99, 1.2 + matches * 0.58 + categoryBoost * 0.28 + bonus * 0.15 + deterministic);
      const semantic = Math.min(0.99, 0.42 + matches * 0.018 + categoryBoost * 0.035 + bonus * 0.008 + deterministic);
      return { ...item, text, semantic, matches, textRank: 0, semanticRank: 0, combined: 0 };
    });
    const textMatches = scored.filter(item => item.matches > 0).sort((a, b) => b.text - a.text || a.id.localeCompare(b.id));
    const semanticMatches = [...scored].sort((a, b) => b.semantic - a.semantic || a.id.localeCompare(b.id)).slice(0, 50);
    textMatches.forEach((item, index) => { item.textRank = index + 1; });
    semanticMatches.forEach((item, index) => { item.semanticRank = index + 1; });
    if (mode === "texto") return textMatches;
    if (mode === "semantica") return semanticMatches;
    const union = new Map();
    [...textMatches, ...semanticMatches].forEach(item => union.set(item.id, item));
    const hybrid = [...union.values()];
    hybrid.forEach(item => {
      item.combined = (item.textRank ? 1 / (60 + item.textRank) : 0) + (item.semanticRank ? 1 / (60 + item.semanticRank) : 0);
    });
    return hybrid.filter(item => item.combined > 0);
  }

  function searchKnowledge(query, mode = "hibrida") {
    return {
      executedAt: new Date().toISOString(),
      mode,
      faqs: scoreCollection(faqsData(), query, mode),
      policies: scoreCollection(policiesData(), query, mode)
    };
  }

  function makeConversationId(clientId, num) {
    return `SES-C${clientId}-${String(num).padStart(4, "0")}`;
  }

  function generateClientConversations(client) {
    if (!client || !client.conversations) return [];
    const agents = window.WM_EJEMPLO?.historyAgents || ["María López"];
    return Array.from({ length: client.conversations }, (_, index) => {
      const topic = HISTORY_TOPICS[index % HISTORY_TOPICS.length];
      const timestamp = new Date(Date.UTC(2026, 11, 10, 20, 35, 8) - index * 5 * 60 * 60 * 1000).toISOString();
      const num = index + 1;
      return {
        id: num,
        sessionId: makeConversationId(client.id, num),
        customerId: String(client.id),
        timestamp,
        agent: agents[index % agents.length],
        title: `${topic.title}${index > 7 ? ` · seguimiento ${num}` : ""}`,
        semanticTags: topic.tags
      };
    });
  }

  function listClientConversations(clientId, { query = "", mode = "hibrida", sort = "desc", page = 1, size = 50 } = {}) {
    const client = getClientById(clientId);
    if (!client) return { total: 0, page: 1, size, items: [], allCount: 0 };
    const all = generateClientConversations(client);
    if (!all.length) return { total: 0, page: 1, size, items: [], allCount: 0 };

    const q = normalize(query);
    const tokens = q.split(" ").filter(Boolean);
    let filtered = all;

    if (tokens.length) {
      const scored = all.map(item => {
        const titleNorm = normalize(`${item.title} ${item.id} ${item.sessionId}`);
        const semanticNorm = normalize(`${item.title} ${item.semanticTags}`);
        const exactHits = tokens.filter(t => titleNorm.includes(t)).length;
        const semanticHits = tokens.filter(t => semanticNorm.includes(t) || (t.length >= 4 && semanticNorm.includes(t.slice(0, 4)))).length;
        return { item, exactHits, semanticHits };
      });
      if (mode === "texto") {
        filtered = scored
          .filter(s => s.exactHits === tokens.length)
          .map(s => s.item);
      } else if (mode === "semantica") {
        filtered = scored
          .filter(s => s.semanticHits > 0)
          .sort((a, b) => b.semanticHits - a.semanticHits || b.item.timestamp.localeCompare(a.item.timestamp))
          .map(s => s.item);
      } else {
        filtered = scored
          .filter(s => s.exactHits > 0 || s.semanticHits > 0)
          .sort((a, b) => (b.exactHits * 2 + b.semanticHits) - (a.exactHits * 2 + a.semanticHits) || b.item.timestamp.localeCompare(a.item.timestamp))
          .map(s => s.item);
      }
    }

    if (!tokens.length || mode === "texto") {
      filtered = [...filtered].sort((a, b) => sort === "desc" ? b.timestamp.localeCompare(a.timestamp) : a.timestamp.localeCompare(b.timestamp));
    } else if (sort === "asc") {
      filtered = [...filtered].sort((a, b) => a.timestamp.localeCompare(b.timestamp));
    }

    const pages = Math.max(1, Math.ceil(filtered.length / size));
    const safePage = Math.min(Math.max(1, page), pages);
    const start = (safePage - 1) * size;
    return {
      allCount: all.length,
      total: filtered.length,
      page: safePage,
      size,
      mode,
      items: filtered.slice(start, start + size)
    };
  }

  window.WM_SERVICIOS = {
    adapterMode: "demo",
    normalize,
    resolveOperatorName,
    getOperatorSession,
    getClientById,
    searchClients,
    getClientOrders,
    getClientOrderDetail,
    findOrderAnyClient,
    listClientMemories,
    approveClientMemory,
    scoreCollection,
    searchKnowledge,
    makeConversationId,
    listClientConversations
  };
})();
