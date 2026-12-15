window.WM_EJEMPLO = {
  operator: { name: "María López", username: "maria.lopez" },
  memories: [
    { id: "m1", customerId: "1", kind: "fact", key: "return_preference", content: "Prefiere devolver en la tienda.", sessionId: "SES-2026-0004", approvedBy: "María López", approvedAt: "2026-12-01T15:00:00-06:00", lastUsedAt: "2026-12-08T17:20:00-06:00", expiresAt: "2027-12-08T17:20:00-06:00" },
    { id: "m2", customerId: "1", kind: "summary", content: "Consultó condiciones del código BIENVENIDA en WM-0010; se confirmó descuento del 10 % en Cuidado corporal.", sessionId: "SES-2026-0002", approvedBy: "Teresa Aguilar", approvedAt: "2026-12-04T11:15:00-06:00", lastUsedAt: "2026-12-04T11:15:00-06:00", expiresAt: "2027-12-04T11:15:00-06:00" },
    { id: "m3", customerId: "5", kind: "fact", key: "contact_channel", content: "Solicita confirmación de seguimiento por correo electrónico.", sessionId: "SES-2026-0001", approvedBy: "Raúl Ceballos", approvedAt: "2026-12-05T10:30:00-06:00", lastUsedAt: "2026-12-05T10:30:00-06:00", expiresAt: "2027-12-05T10:30:00-06:00" },
    { id: "m0", customerId: "1", kind: "fact", key: "expired_demo", content: "Esta memoria ya caducó y no debe mostrarse.", sessionId: "SES-2019-0001", approvedBy: "maria.lopez", approvedAt: "2019-01-01T15:00:00-06:00", lastUsedAt: "2019-01-01T15:00:00-06:00", expiresAt: "2020-01-01T15:00:00-06:00" }
  ],
  clients: [
    { id: "1", name: "Ana Solís", email: "ana.solis@correo.demo", phone: "+525500010001", country: "México", countryCode: "MX", conversations: 128 },
    { id: "2", name: "Bruno Keller", email: "bruno.keller@correo.demo", phone: "+525500010002", country: "México", countryCode: "MX", conversations: 0 },
    { id: "3", name: "Camila Restrepo", email: "camila.restrepo@correo.demo", phone: "+57100010003", country: "Colombia", countryCode: "CO", conversations: 0 },
    { id: "5", name: "Elena Vargas", email: "elena.vargas@correo.demo", phone: "+56200010005", country: "Chile", countryCode: "CL", conversations: 1 },
    { id: "9", name: "Irene Campos", email: "irene.campos@correo.demo", phone: "+525500010009", country: "México", countryCode: "MX", conversations: 0 },
    { id: "15", name: "Camila Benítez", email: "vol0005@correo.demo", phone: "+549110000005", country: "Argentina", countryCode: "AR", conversations: 0 }
  ],
  historyAgents: ["María López", "Teresa Aguilar", "Raúl Ceballos", "Inés Molinari"],
  orders: [
    {
      folio: "WM-0001", clientId: "1", status: "recibida", channel: "ecommerce", delivery: "envio",
      at: "2026-12-10T13:07:00-06:00", date: "2026-12-10", promotion: "",
      store: null, country: "México", currency: "MXN",
      address: { lines: ["Avenida Reforma 100", "Piso 2"], locality: "Ciudad de México", postal: "06600", country: "México" },
      lines: [{ name: "Luna de Azahar", size: "226 g", sku: "WM-CC-2401", qty: 1, unit: 349, discount: 0, amount: 349 }],
      subtotal: 349, discount: 0, shipping: 99, total: 448,
      payments: [{ method: "tarjeta", status: "pendiente", amount: 448, reference: "", at: "" }],
      shipment: { carrier: "", guide: "", shipped: "", estimated: "2026-12-16", delivered: "" },
      returns: []
    },
    {
      folio: "WM-0034", clientId: "1", status: "entregada", channel: "pos", delivery: "mostrador",
      at: "2026-12-08T18:58:00-06:00", date: "2026-12-08", promotion: "",
      store: { name: "Wellmart Reforma", city: "Ciudad de México" }, country: "México", currency: "MXN",
      address: null,
      lines: [{ name: "Jardín de Higo", size: "88 ml", sku: "WM-CC-2404", qty: 1, unit: 149, discount: 0, amount: 149 }],
      subtotal: 149, discount: 0, shipping: 0, total: 149,
      payments: [{ method: "efectivo_tienda", status: "capturado", amount: 149, reference: "POS-0034", at: "2026-12-08T18:58:00-06:00" }],
      shipment: { carrier: "", guide: "", shipped: "", estimated: "", delivered: "" },
      returns: []
    },
    {
      folio: "WM-0010", clientId: "1", status: "entregada", channel: "ecommerce", delivery: "envio",
      at: "2026-12-03T15:10:00-06:00", date: "2026-12-03", promotion: "BIENVENIDA",
      store: null, country: "México", currency: "MXN",
      address: { lines: ["Avenida Reforma 100", "Piso 2"], locality: "Ciudad de México", postal: "06600", country: "México" },
      lines: [
        { name: "Luna de Azahar", size: "226 g", sku: "WM-CC-2401", qty: 1, unit: 349, discount: 34.9, amount: 314.1 },
        { name: "Lino Limpio", size: "411 g", sku: "WM-HG-4202", qty: 1, unit: 189, discount: 0, amount: 189 }
      ],
      subtotal: 538, discount: 34.9, shipping: 99, total: 602.1,
      payments: [
        { method: "tarjeta", status: "capturado", amount: 402.1, reference: "AUT-2010", at: "2026-12-03T15:10:00-06:00" },
        { method: "gift_card", status: "capturado", amount: 200, reference: "GC-5010", at: "2026-12-03T15:10:00-06:00" }
      ],
      shipment: { carrier: "Centro Envíos", guide: "CE-1010", shipped: "2026-12-05", estimated: "2026-12-06", delivered: "2026-12-06" },
      returns: []
    },
    {
      folio: "WM-0016", clientId: "1", status: "enviada", channel: "ecommerce", delivery: "envio",
      at: "2026-11-30T14:52:00-06:00", date: "2026-11-30", promotion: "NUBES15",
      store: null, country: "México", currency: "MXN",
      address: { lines: ["Avenida Reforma 100", "Piso 2"], locality: "Ciudad de México", postal: "06600", country: "México" },
      lines: [{ name: "Ámbar de Mercado", size: "236 ml", sku: "WM-FR-3101", qty: 1, unit: 329, discount: 32.9, amount: 296.1 }],
      subtotal: 329, discount: 32.9, shipping: 99, total: 395.1,
      payments: [{ method: "tarjeta", status: "capturado", amount: 395.1, reference: "AUT-2016", at: "2026-11-30T14:52:00-06:00" }],
      shipment: { carrier: "Centro Envíos", guide: "CE-1016", shipped: "2026-12-02", estimated: "2026-12-08", delivered: "" },
      returns: []
    },
    {
      folio: "WM-0032", clientId: "1", status: "entregada", channel: "pos", delivery: "envio",
      at: "2026-11-28T16:44:00-06:00", date: "2026-11-28", promotion: "",
      store: { name: "Wellmart Reforma", city: "Ciudad de México" }, country: "México", currency: "MXN",
      address: { lines: ["Avenida Reforma 100", "Piso 2"], locality: "Ciudad de México", postal: "06600", country: "México" },
      lines: [{ name: "Luna de Azahar", size: "226 g", sku: "WM-CC-2401", qty: 1, unit: 349, discount: 0, amount: 349 }],
      subtotal: 349, discount: 0, shipping: 99, total: 448,
      payments: [{ method: "tarjeta", status: "capturado", amount: 448, reference: "POS-0032", at: "2026-11-28T16:44:00-06:00" }],
      shipment: { carrier: "Centro Envíos", guide: "CE-0032", shipped: "2026-11-29", estimated: "2026-12-02", delivered: "2026-12-02" },
      returns: []
    },
    {
      folio: "WM-0035", clientId: "1", status: "entregada", channel: "pos", delivery: "mostrador",
      at: "2026-11-25T12:05:00-06:00", date: "2026-11-25", promotion: "TRIO3X2",
      store: { name: "Wellmart Reforma", city: "Ciudad de México" }, country: "México", currency: "MXN",
      address: null,
      lines: [{ name: "Bosque de Pino", size: "236 ml", sku: "WM-FR-3105", qty: 3, unit: 329, discount: 329, amount: 658 }],
      subtotal: 987, discount: 329, shipping: 0, total: 658,
      payments: [{ method: "tarjeta", status: "capturado", amount: 658, reference: "POS-0035", at: "2026-11-25T12:05:00-06:00" }],
      shipment: { carrier: "", guide: "", shipped: "", estimated: "", delivered: "" },
      returns: []
    },
    {
      folio: "WM-0008", clientId: "9", status: "parcialmente_devuelta", channel: "ecommerce", delivery: "envio",
      at: "2026-11-26T13:56:00-06:00", date: "2026-11-26", promotion: "",
      store: null, country: "México", currency: "MXN",
      address: { lines: ["Calle Durango 25"], locality: "Ciudad de México", postal: "06700", country: "México" },
      lines: [{ name: "Cedro Nocturno", size: "226 g", sku: "WM-CC-2402", qty: 2, unit: 349, discount: 0, amount: 698 }],
      subtotal: 698, discount: 0, shipping: 99, total: 797,
      payments: [{ method: "tarjeta", status: "parcialmente_reembolsado", amount: 797, reference: "AUT-2008", at: "2026-11-26T13:56:00-06:00" }],
      shipment: { carrier: "Centro Envíos", guide: "CE-1008", shipped: "2026-11-28", estimated: "2026-11-28", delivered: "2026-11-28" },
      returns: [{ name: "Cedro Nocturno", size: "226 g", sku: "WM-CC-2402", reason: "producto_defectuoso", qty: 1, status: "reembolsada", amount: 349, requested: "2026-11-29", resolved: "2026-11-30" }]
    }
  ]
};
