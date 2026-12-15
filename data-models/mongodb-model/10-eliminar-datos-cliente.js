// RF-33: cuenta o elimina todo lo que MongoDB guarda de un cliente.
// El identificador y la confirmación llegan como datos en variables de entorno.
// No imprime contenidos, títulos ni credenciales.

load(__dirname + "/05-consultas-memoria.js");

const baseEliminacion = db.getSiblingDB("wellmart");
const clienteEliminacion = idClienteValido(process.env.WELLMART_CLIENTE_ID);
const confirmarEliminacion = process.env.WELLMART_CONFIRMAR === "1";

function contarDatosDeCliente(base, clienteId, sesionesAntes) {
  const sesiones = sesionesAntes || base.session
    .find({ "metadata.customer_id": clienteId }, { _id: 1 })
    .toArray()
    .map((sesion) => sesion._id);
  return {
    memorias: base.customer_memory.countDocuments({ "metadata.customer_id": clienteId }),
    conversaciones: base.session.countDocuments({ _id: { $in: sesiones } }),
    ejecuciones: base.agent_execution.countDocuments({ session_id: { $in: sesiones } }),
    eventos: base.session_event.countDocuments({ session_id: { $in: sesiones } }),
  };
}

let resultadoEliminacion;
if (confirmarEliminacion) {
  const sesionesAntes = baseEliminacion.session
    .find({ "metadata.customer_id": clienteEliminacion }, { _id: 1 })
    .toArray()
    .map((sesion) => sesion._id);
  resultadoEliminacion = eliminarDatosDeCliente(baseEliminacion, clienteEliminacion);
  const restantes = contarDatosDeCliente(baseEliminacion, clienteEliminacion, sesionesAntes);
  if (restantes.memorias !== 0 || restantes.conversaciones !== 0 || restantes.eventos !== 0 || restantes.ejecuciones !== 0) {
    throw new Error("La comprobación posterior encontró documentos del cliente.");
  }
  const vectorDeComprobacion = Array(1024).fill(0);
  vectorDeComprobacion[0] = 1;
  if (memoriasRelevantes(baseEliminacion, clienteEliminacion, vectorDeComprobacion, 5).toArray().length !== 0) {
    throw new Error("La búsqueda posterior todavía devuelve memorias del cliente.");
  }
  resultadoEliminacion = {
    memorias: resultadoEliminacion.memorias,
    conversaciones: resultadoEliminacion.sesiones,
    ejecuciones: resultadoEliminacion.ejecuciones,
    eventos: resultadoEliminacion.eventos,
  };
} else {
  resultadoEliminacion = contarDatosDeCliente(baseEliminacion, clienteEliminacion);
}

print("RESULTADO_RF33=" + JSON.stringify({
  cliente: String(clienteEliminacion),
  ejecuciones: resultadoEliminacion.ejecuciones,
  modo: confirmarEliminacion ? "eliminacion" : "conteo",
  memorias: resultadoEliminacion.memorias,
  conversaciones: resultadoEliminacion.conversaciones,
  eventos: resultadoEliminacion.eventos,
}));
