// Extrae las declaraciones del esquema versionado. No abre conexiones ni almacena documentos.
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const assert = require("node:assert/strict");
// No cruzan identificadores ni credenciales. PyMongo enlaza ambos parámetros
// con sus tipos BSON después de leer las sesiones en la transacción.
if (process.argv[2] === "--rf33") {
  const file = path.join(__dirname, "../../data-models/mongodb-model/05-consultas-memoria.js");
  const lib = vm.createContext({});
  vm.runInContext(fs.readFileSync(file, "utf8"), lib, {filename: file, timeout: 2000});
  process.stdout.write(JSON.stringify({
    select: lib.seleccionCliente("@cliente"),
    deletes: lib.borradosCliente("@cliente", "@sesiones")
  }));
  return;
}

const catalog = {};
const schema = {
  getCollectionNames: () => Object.keys(catalog),
  getCollectionInfos: () => [],
  getCollection: name => schema[name],
  createCollection(name, options) {
    assert(!catalog[name]);
    const model = {options, indexes: [], search: []};
    catalog[name] = model;
    schema[name] = {
      createIndex(key, opts) { model.indexes.push({key, ...opts}); },
      createSearchIndex(name, type, definition) { model.search.push({name, type, definition}); },
      getSearchIndexes() { return []; }
    };
  }
};
const env = { WELLMART_DB: "wellmart_prueba", WELLMART_VECTOR_MODE: "atlas_autoembed" };
for (const [file, stop] of [
  ["01-colecciones-e-indices.js", "function esperarIndices("],
  ["04-memoria-colecciones-e-indices.js", "const INDICES_DE_MEMORIA"],
  ["08-operadores-coleccion-e-indices.js", 'print("Base:']
]) {
  const code = fs.readFileSync(path.join(__dirname, "../../data-models/mongodb-model", file), "utf8");
  const end = code.indexOf(stop);
  assert(end > 0, "Revisar el esquema fuente " + file);
  vm.runInNewContext(code.slice(0, end), {
    db: {getSiblingDB: () => schema}, process: {env}, print() {}
  }, {filename: file, timeout: 2000});
}
assert.equal(Object.keys(catalog).length, 6);
assert.equal(Object.values(catalog).flatMap(c => c.search).length, 7);
for (const c of [catalog.faq, catalog.policy, catalog.session, catalog.customer_memory]) {
  const field = c.search.find(s => s.type === "vectorSearch").definition.fields[0];
  assert(field.type === "autoEmbed" && field.model === "voyage-4" && field.path === (c === catalog.session ? "metadata.title" : "content"));
}
process.stdout.write(JSON.stringify(catalog));
