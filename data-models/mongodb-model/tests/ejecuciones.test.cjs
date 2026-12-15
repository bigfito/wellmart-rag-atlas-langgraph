const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const modelo = require('../11-ejecuciones-atlas.json');

test('Una reserva por envío, por turno y por sesión activa con TTL absoluto', () => {
  const indices = Object.fromEntries(modelo.indexes.map(i => [i.name, i]));
  for (const [name, key] of Object.entries({
    envio_unico: 'idempotency_key', turno_unico: 'turn_id', activa_por_hilo: 'session_id'
  })) {
    assert.equal(indices[name].unique, true);
    assert.deepEqual(indices[name].key, { [key]: 1 });
  }
  assert.deepEqual(indices.activa_por_hilo.partialFilterExpression, {active: true});
  assert.deepEqual(indices.ejecucion_ttl.key, {expires_at: 1});
  assert.equal(indices.ejecucion_ttl.expireAfterSeconds, 0);
});

test('El contrato solo admite metadatos, una huella y contadores acotados', () => {
  const [schema, motores, estados] = modelo.options.validator.$and;
  const {additionalProperties, properties} = schema.$jsonSchema;
  assert.equal(additionalProperties, false);
  assert.deepEqual(Object.keys(properties).sort(), [
    '_id','session_id','turn_id','created_at','updated_at','deadline_at','expires_at',
    'idempotency_key','engine','status','active','version','protocol','model_rounds',
    'tool_calls','outcome','reason'
  ].sort());
  assert.equal(properties.idempotency_key.pattern, '^[a-f0-9]{64}$');
  assert.equal(properties.model_rounds.maximum, 4);
  assert.equal(properties.tool_calls.maximum, 3);
  assert.deepEqual(motores.$or.find(m => m.engine === 'langgraph'), {engine:'langgraph', protocol:2});
  assert.deepEqual(estados.$or.find(e => e.active).status.$in, ['RUNNING','RECONCILING']);
  assert.ok(estados.$or.filter(e => !e.active).every(e => e.outcome));
});

test('Borrado limitado a las sesiones del cliente en la misma transacción', () => {
  const ctx = vm.createContext({NumberLong: BigInt});
  vm.runInContext(fs.readFileSync(path.join(__dirname, '..', '05-consultas-memoria.js'), 'utf8'), ctx);
  const filtros = {};
  let enCurso = false, cerrada = false;
  const coleccion = nombre => ({deleteMany: filtro => {
    assert.ok(enCurso);
    filtros[nombre] = structuredClone(filtro);
    return {deletedCount: 2};
  }});
  const datos = {
    session: {...coleccion('sesiones'), find: filtro => {
      assert.ok(enCurso);
      assert.equal(filtro['metadata.customer_id'], 8n);
      return {toArray: () => [{_id:'uno'}, {_id:'dos'}]};
    }},
    session_event: coleccion('eventos'), agent_execution: coleccion('ejecuciones'),
    customer_memory: coleccion('memorias')
  };
  const tx = {
    withTransaction(fn) {enCurso = true; try {fn();} finally {enCurso = false;}},
    getDatabase: () => datos, endSession() {cerrada = true;}
  };
  const db = {getMongo: () => ({startSession: () => tx}), getName: () => 'wellmart'};
  assert.throws(() => ctx.eliminarDatosDeCliente(db, {$ne: 8}));
  assert.equal(ctx.eliminarDatosDeCliente(db, 8).ejecuciones, 2);
  assert.ok(cerrada);
  assert.deepEqual(filtros.ejecuciones, {session_id: {$in:['uno','dos']}});
  assert.deepEqual(filtros.eventos, filtros.ejecuciones);
});
