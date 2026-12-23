// Colecciones, validadores e índices de la memoria de Wellmart ROC.
// Se puede ejecutar más de una vez: no borra documentos.
//
//   mongosh "<uri>" 04-memoria-colecciones-e-indices.js
//
// La base se toma de la variable de entorno WELLMART_DB (por omisión, "wellmart").
//
// Contra Atlas es obligatorio WELLMART_VECTOR_MODE=atlas_autoembed: los índices
// vectoriales usan autoEmbed con voyage-4 sobre metadata.title y content, y
// memory_embedding deja de ser obligatorio. Sin esa variable (laboratorio local), el
// validador vuelve a exigir memory_embedding y los índices vuelven a type: vector.
//
//   session          una conversación (corto plazo, RF-03) y su título, que se busca
//                    por texto, por significado o de las dos formas (RF-30)
//   session_event    la bitácora de esa conversación: solo se agregan eventos
//   customer_memory  lo que se recuerda de un cliente entre conversaciones (RF-04)
//
// Los validadores son cerrados en la raíz de las tres colecciones y en los metadatos
// de customer_memory: rechazan un campo que no esté en la lista. Los metadatos de
// session y de session_event quedan abiertos, porque ahí Spring AI agrega sus
// propias marcas (por ejemplo, las de una compactación).

const NOMBRE_BASE_MEMORIA = process.env.WELLMART_DB || "wellmart";
const baseMemoria = db.getSiblingDB(NOMBRE_BASE_MEMORIA);

// Atlas genera vectores en el índice. Los campos históricos siguen siendo válidos.
const autoMemoria = process.env.WELLMART_VECTOR_MODE === "atlas_autoembed";
const campoMemoria = (texto, vector) => autoMemoria
  ? { type: "autoEmbed", path: texto, model: "voyage-4", modality: "text" }
  : { type: "vector", path: vector, numDimensions: DIMENSIONES_MEMORIA, similarity: "cosine" };
const DIMENSIONES_MEMORIA = 1024;

// ---------------------------------------------------------------- session

const validadorSession = {
  $jsonSchema: {
    bsonType: "object",
    required: ["_id", "created_at", "expires_at", "event_version", "last_seq", "metadata"],
    additionalProperties: false,
    properties: {
      _id: { bsonType: "string", minLength: 1 },
      created_at: { bsonType: "date" },
      expires_at: { bsonType: "date", description: "30 días después del último mensaje" },
      event_version: { bsonType: "long", minimum: 0, description: "Sube en cada escritura a la bitácora" },
      last_seq: { bsonType: "long", minimum: 0, description: "Último número de orden entregado" },
      // Solo cuando la conversación ya tiene título: se guardan juntos (ponerTitulo).
      title_embedding: {
        bsonType: "array",
        minItems: DIMENSIONES_MEMORIA,
        maxItems: DIMENSIONES_MEMORIA,
        items: { bsonType: "double" },
        description: "Vector de metadata.title, calculado como documento (RF-34)",
      },
      metadata: {
        bsonType: "object",
        required: ["principal_name"],
        properties: {
          principal_name: { bsonType: "string", minLength: 1, description: "Operador dueño de la conversación" },
          customer_id: { bsonType: "long", minimum: 1, description: "cliente_id de PostgreSQL, si la conversación es de un cliente. Siempre entero de 64 bits (Long en Java)" },
          title: { bsonType: "string", minLength: 1 },
        },
      },
    },
  },
};

// ---------------------------------------------------------------- session_event

const validadorSessionEvent = {
  $jsonSchema: {
    bsonType: "object",
    required: ["_id", "session_id", "seq", "timestamp", "event_type", "payload", "metadata", "expires_at"],
    additionalProperties: false,
    properties: {
      _id: { bsonType: "string", minLength: 1 },
      session_id: { bsonType: "string", minLength: 1 },
      seq: { bsonType: "long", minimum: 1, description: "Orden del evento dentro de su conversación" },
      timestamp: { bsonType: "date" },
      event_type: { bsonType: "string", minLength: 1, description: "MESSAGE, COMPACTION u otro tipo de Spring AI" },
      message_type: { enum: ["USER", "ASSISTANT", "SYSTEM", "TOOL"] },
      message_content: { bsonType: "string", description: "Texto del mensaje, aparte para que searchEvents de Spring AI lo busque sin abrir el payload" },
      payload: { bsonType: "object", description: "Partes del mensaje, llamadas a herramientas y sus resultados. Sin datos personales: ver MODELO-MEMORIA-MONGODB.md" },
      // Abierto: Spring AI agrega sus marcas. Estas claves son las de la aplicación y
      // forman el rastro del turno (RF-10). Van en el evento de la respuesta.
      metadata: {
        bsonType: "object",
        properties: {
          turn_id: { bsonType: "string", minLength: 1, description: "El mismo en todos los eventos de un turno" },
          search_type: { enum: ["text", "semantic", "hybrid"] },
          sources: { bsonType: "array", minItems: 1, items: { bsonType: "string", minLength: 1 }, description: "Fuentes citadas en la respuesta" },
          retrieved: {
            bsonType: "array",
            minItems: 1,
            description: "Fuentes consultadas, se hayan citado o no",
            items: {
              bsonType: "object",
              required: ["id", "collection"],
              additionalProperties: false,
              properties: {
                id: { bsonType: "string", minLength: 1 },
                collection: { enum: ["faq", "policy"] },
                rank_text: { bsonType: "int", minimum: 0, description: "Posición en la búsqueda de texto; 0 si no salió" },
                rank_semantic: { bsonType: "int", minimum: 0, description: "Posición en la búsqueda semántica; 0 si no salió" },
                status: { bsonType: "string", minLength: 1, description: "Estado del documento al consultarlo" },
                last_verified: { bsonType: "string", pattern: "^[0-9]{4}-[0-9]{2}-[0-9]{2}$" },
              },
            },
          },
          memory_ids: { bsonType: "array", minItems: 1, items: { bsonType: "string", minLength: 1 }, description: "Memorias del cliente usadas en la respuesta" },
          steps: {
            bsonType: "array",
            minItems: 1,
            description: "Pasos del turno, en orden",
            items: {
              bsonType: "object",
              required: ["step", "at", "status"],
              additionalProperties: false,
              properties: {
                step: { enum: ["short_term_memory", "long_term_memory", "knowledge_search", "order_tool", "validity_check", "answer"] },
                at: { bsonType: "date" },
                status: { enum: ["ok", "empty", "error"] },
                count: { bsonType: "int", minimum: 0, description: "Cuántos eventos, memorias, fuentes o pedidos" },
                detail: { bsonType: "string", minLength: 1, description: "Texto para el operador, con el folio ya ofuscado" },
              },
            },
          },
          escalation: {
            bsonType: "object",
            required: ["required"],
            additionalProperties: false,
            description: "Si el caso debe escalarse (RF-21) y a qué canal",
            properties: {
              required: { bsonType: "bool" },
              channel: { bsonType: "string", minLength: 1 },
              reason: { bsonType: "string", minLength: 1 },
            },
          },
        },
      },
      expires_at: { bsonType: "date", description: "Igual que el de su conversación. Es el único campo de un evento que se mueve" },
    },
  },
};

// ---------------------------------------------------------------- customer_memory

const validadorCustomerMemory = {
  $jsonSchema: {
    bsonType: "object",
    required: autoMemoria ? ["_id", "content", "metadata"] : ["_id", "content", "metadata", "memory_embedding"],
    additionalProperties: false,
    properties: {
      _id: { bsonType: "string", minLength: 1 },
      content: { bsonType: "string", minLength: 1, description: "Lo que se recuerda, en una frase" },
      memory_embedding: {
        bsonType: "array",
        minItems: DIMENSIONES_MEMORIA,
        maxItems: DIMENSIONES_MEMORIA,
        items: { bsonType: "double" },
      },
      metadata: {
        bsonType: "object",
        required: ["customer_id", "kind", "session_id", "approved_by", "approved_at", "last_used_at", "expires_at"],
        additionalProperties: false,
        properties: {
          customer_id: { bsonType: "long", minimum: 1, description: "cliente_id de PostgreSQL. Siempre entero de 64 bits (Long en Java)" },
          kind: { enum: ["fact", "summary"] },
          key: { bsonType: "string", pattern: "^[a-z0-9_]+$", description: "Solo en los datos: una por cliente" },
          session_id: { bsonType: "string", minLength: 1, description: "Conversación en la que se propuso" },
          approved_by: { bsonType: "string", minLength: 1, description: "Operador que aprobó guardarla" },
          approved_at: { bsonType: "date" },
          last_used_at: { bsonType: "date" },
          expires_at: { bsonType: "date", description: "12 meses después del último uso" },
        },
        // Un dato (fact) siempre lleva clave. Un resumen (summary) no la lleva.
        oneOf: [
          { properties: { kind: { enum: ["fact"] } }, required: ["key"] },
          { properties: { kind: { enum: ["summary"] } }, not: { required: ["key"] } },
        ],
      },
    },
  },
};

function asegurarColeccionDeMemoria(nombre, validador) {
  if (baseMemoria.getCollectionNames().includes(nombre)) {
    baseMemoria.runCommand({ collMod: nombre, validator: validador, validationLevel: "strict", validationAction: "error" });
  } else {
    baseMemoria.createCollection(nombre, { validator: validador, validationLevel: "strict", validationAction: "error" });
  }
}

asegurarColeccionDeMemoria("session", validadorSession);
asegurarColeccionDeMemoria("session_event", validadorSessionEvent);
asegurarColeccionDeMemoria("customer_memory", validadorCustomerMemory);

// ---------------------------------------------------------------- índices

// TTL: MongoDB borra el documento cuando llega la fecha del campo.
baseMemoria.session.createIndex({ expires_at: 1 }, { name: "session_caducidad", expireAfterSeconds: 0 });
baseMemoria.session.createIndex(
  { "metadata.customer_id": 1, created_at: -1 },
  { name: "session_cliente", partialFilterExpression: { "metadata.customer_id": { $exists: true } } }
);
baseMemoria.session.createIndex({ "metadata.principal_name": 1, created_at: -1 }, { name: "session_operador" });

baseMemoria.session_event.createIndex({ session_id: 1, seq: 1 }, { name: "evento_orden", unique: true });
baseMemoria.session_event.createIndex({ expires_at: 1 }, { name: "evento_caducidad", expireAfterSeconds: 0 });
// La compactación más reciente de una conversación: de ahí parte la vista activa.
baseMemoria.session_event.createIndex(
  { session_id: 1, seq: -1 },
  { name: "evento_compactacion", partialFilterExpression: { event_type: "COMPACTION" } }
);

baseMemoria.customer_memory.createIndex(
  { "metadata.expires_at": 1 },
  { name: "memoria_caducidad", expireAfterSeconds: 0 }
);
baseMemoria.customer_memory.createIndex(
  { "metadata.customer_id": 1, "metadata.key": 1 },
  { name: "memoria_dato_unico", unique: true, partialFilterExpression: { "metadata.kind": "fact" } }
);
baseMemoria.customer_memory.createIndex(
  { "metadata.customer_id": 1, "metadata.kind": 1, "metadata.approved_at": -1 },
  { name: "memoria_cliente" }
);

// ---------------------------------------------------------------- índices de búsqueda

// Toda búsqueda filtra por cliente y por vigencia (expires_at > ahora).

// Historial (RF-30): el título de la conversación, por palabras. Texto en español, como
// en faq y policy: "devoluciones" encuentra "devolución".
const textoSesion = {
  analyzer: "lucene.spanish",
  searchAnalyzer: "lucene.spanish",
  mappings: {
    dynamic: false,
    fields: {
      expires_at: { type: "date" },
      metadata: {
        type: "document",
        fields: {
          title: { type: "string" },
          customer_id: { type: "number" },
        },
      },
    },
  },
};

// Historial (RF-30): el título de la conversación, por significado.
const vectorSesion = {
  fields: [
    campoMemoria("metadata.title", "title_embedding"),
    { type: "filter", path: "metadata.customer_id" },
    { type: "filter", path: "expires_at" },
  ],
};

// Memoria del cliente (RF-04), por significado.
const vectorMemoria = {
  fields: [
    campoMemoria("content", "memory_embedding"),
    { type: "filter", path: "metadata.customer_id" },
    { type: "filter", path: "metadata.kind" },
    { type: "filter", path: "metadata.expires_at" },
  ],
};

function asegurarIndiceDeMemoria(coleccion, nombre, tipo, definicion) {
  if (coleccion.getSearchIndexes().some((i) => i.name === nombre)) {
    coleccion.updateSearchIndex(nombre, definicion);
  } else {
    coleccion.createSearchIndex(nombre, tipo, definicion);
  }
}

asegurarIndiceDeMemoria(baseMemoria.session, "session_text_index", "search", textoSesion);
asegurarIndiceDeMemoria(baseMemoria.session, "session_autoembed_index", "vectorSearch", vectorSesion);
asegurarIndiceDeMemoria(baseMemoria.customer_memory, "memory_autoembed_index", "vectorSearch", vectorMemoria);

// Los índices de búsqueda se construyen en segundo plano.
const INDICES_DE_MEMORIA = { session: ["session_text_index", "session_autoembed_index"], customer_memory: ["memory_autoembed_index"] };
function indicesDeMemoriaListos() {
  return Object.keys(INDICES_DE_MEMORIA).every((c) => {
    const ix = baseMemoria.getCollection(c).getSearchIndexes();
    return INDICES_DE_MEMORIA[c].every((n) => ix.some((x) => x.name === n && x.queryable && x.status === "READY"));
  });
}
let indiceDeMemoriaListo = false;
for (let i = 0; i < 90 && !indiceDeMemoriaListo; i++) {
  indiceDeMemoriaListo = indicesDeMemoriaListos();
  if (!indiceDeMemoriaListo) sleep(2000);
}

print("Base: " + NOMBRE_BASE_MEMORIA);
print("Colecciones de memoria: " + baseMemoria.getCollectionNames().filter((n) => ["session", "session_event", "customer_memory"].includes(n)).sort().join(", "));
print("Índices de búsqueda de memoria consultables: " + (indiceDeMemoriaListo ? "sí" : "todavía no; vuelve a revisar con getSearchIndexes()"));
