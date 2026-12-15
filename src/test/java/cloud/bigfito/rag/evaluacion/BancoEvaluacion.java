package cloud.bigfito.rag.evaluacion;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import cloud.bigfito.rag.config.memoria.MemoriaProperties;
import cloud.bigfito.rag.config.memoriacliente.MemoriaClienteProperties;
import cloud.bigfito.rag.evaluacion.ConjuntoPreguntas.Pregunta;
import cloud.bigfito.rag.repository.memoria.MongoSessionRepository;
import cloud.bigfito.rag.repository.memoriacliente.MongoMemoriaClienteRepository;
import org.bson.Document;
import org.springframework.ai.session.Session;
import org.springframework.data.mongodb.core.MongoTemplate;

import static cloud.bigfito.rag.evaluacion.TurnosEvaluacion.OPERADOR;
import static cloud.bigfito.rag.repository.memoria.MongoSessionRepository.*;
import static com.mongodb.client.model.Filters.*;

/** Datos temporales de una pregunta. Nunca adopta una sesión ni reemplaza un dato ya existente. */
final class BancoEvaluacion {
    private final MongoSessionRepository sesiones;
    private final MongoTemplate mongo;
    private final Clock reloj;
    private final MemoriaProperties memoria;
    private final MemoriaClienteProperties cliente;
    private final boolean durable;

    BancoEvaluacion(MongoSessionRepository sesiones, MongoTemplate mongo, Clock reloj,
                    MemoriaProperties memoria, MemoriaClienteProperties cliente, boolean durable) {
        this.sesiones = sesiones;
        this.mongo = mongo;
        this.reloj = reloj;
        this.memoria = memoria;
        this.cliente = cliente;
        this.durable = durable;
    }

    String abrir(Pregunta pregunta) {
        var ahora = reloj.instant();
        String id = "eval-" + UUID.randomUUID();
        var sesion = Session.builder().id(id).createdAt(ahora).expiresAt(ahora.plus(memoria.duracionCaducidad()))
                .metadata(METADATA_PRINCIPAL_WELLMART, OPERADOR);
        if (pregunta.clienteId() != null) sesion.metadata(METADATA_CUSTOMER_ID, pregunta.clienteId());
        if (!sesiones.saveIfAbsent(sesion.build())) {
            throw new IllegalStateException("No se pudo reservar una conversación exclusiva de RF-41");
        }
        return id;
    }

    // El upsert habitual de un fact reemplazaría la preferencia de otra sesión del mismo cliente.
    void sembrar(Pregunta pregunta, String id, ConjuntoPreguntas.MemoriaSemilla semilla, List<Double> vector) {
        var ahora = reloj.instant();
        Date fecha = Date.from(ahora);
        var meta = new Document("customer_id", pregunta.clienteId()).append("kind", semilla.tipo())
                .append("session_id", id).append("approved_by", OPERADOR)
                .append("approved_at", fecha).append("last_used_at", fecha)
                .append("expires_at", Date.from(ahora.atOffset(ZoneOffset.UTC).plusMonths(cliente.mesesCaducidad()).toInstant()));
        if (semilla.clave() != null) meta.append("key", semilla.clave());
        mongo.getCollection(MongoMemoriaClienteRepository.COLECCION).insertOne(new Document("_id", semilla.id())
                .append("content", semilla.contenido()).append("metadata", meta).append("memory_embedding", vector));
    }

    void limpiar(Pregunta pregunta, String id) {
        if (!pregunta.memorias().isEmpty()) {
            mongo.getCollection(MongoMemoriaClienteRepository.COLECCION).deleteMany(and(
                    in("_id", pregunta.memorias().stream().map(ConjuntoPreguntas.MemoriaSemilla::id).toList()),
                    eq("metadata.customer_id", pregunta.clienteId()), eq("metadata.session_id", id),
                    eq("metadata.approved_by", OPERADOR)));
        }
        // En D3 la ejecución, la sesión y sus eventos comparten TTL. El rol no puede borrar ejecuciones.
        if (durable) return;
        sesiones.enTransaccion((tx, db) -> {
            var propia = and(eq("_id", id), eq("metadata.principal_name", OPERADOR),
                    eq("metadata.customer_id", pregunta.clienteId()));
            var coleccion = db.getCollection(COLECCION_SESSION);
            if (coleccion.find(tx, propia).first() != null) {
                db.getCollection(COLECCION_SESSION_EVENT).deleteMany(tx, eq("session_id", id));
                coleccion.deleteOne(tx, propia);
            }
            return null;
        });
    }
}
