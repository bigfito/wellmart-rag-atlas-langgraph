package cloud.bigfito.rag.repository.ejecucion;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import cloud.bigfito.rag.model.memoria.ExcepcionConversacionAjena;
import cloud.bigfito.rag.repository.memoria.MongoSessionRepository;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Admision;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Estado;
import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.session.EventType;
import org.springframework.ai.session.SessionEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import static cloud.bigfito.rag.repository.memoria.MongoSessionRepository.*;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;

/** D3. Solo guarda referencias opacas y datos operativos en agent_execution. */
@Repository
@Profile("ola10")
public class MongoEjecucionRepository {

    public record Titular(String operador, @Nullable Long clienteId, String sesion) {
        public Titular {
            if (operador == null || operador.isBlank() || sesion == null || sesion.isBlank()) {
                throw new ExcepcionConversacionAjena(sesion);
            }
            operador = operador.trim().toLowerCase(Locale.ROOT);
        }
    }

    public record Contadores(int rondas, int llamadas) {
        public Contadores {
            if (rondas < 0 || rondas > 4 || llamadas < 0 || llamadas > 3) {
                throw new IllegalArgumentException("Contadores fuera de los límites del turno");
            }
        }
    }

    private final MongoSessionRepository historial;
    private final Clock reloj;

    public MongoEjecucionRepository(MongoSessionRepository historial, Clock reloj) {
        this.historial = historial;
        this.reloj = reloj;
    }

    /** La reserva hereda el TTL sin tocar la bitácora ni renovar la conversación. */
    public void insertar(Titular titular, Admision a, String huella, String motor) {
        historial.enTransaccion((tx, db) -> {
            Document sesion = autorizar(tx, db, titular);
            Date inicio = Date.from(a.inicio());
            Document doc = new Document("_id", a.executionId()).append("session_id", titular.sesion())
                    .append("turn_id", a.turnId()).append("idempotency_key", huella)
                    .append("engine", motor).append("status", "RUNNING").append("active", true)
                    .append("version", 1L).append("created_at", inicio).append("updated_at", inicio)
                    .append("deadline_at", Date.from(a.limite())).append("expires_at", sesion.getDate("expires_at"));
            if ("langgraph".equals(motor)) {
                doc.append("protocol", 2);
            }
            db.getCollection(COLECCION_EJECUCION).insertOne(tx, doc);
            return null;
        });
    }

    public Optional<Admision> porClave(Titular titular, String huella) {
        return buscar(titular, eq("idempotency_key", huella));
    }

    public Optional<Admision> porId(Titular titular, String id) {
        return buscar(titular, eq("_id", id));
    }

    public Optional<Admision> activa(Titular titular) {
        return buscar(titular, eq("active", true));
    }

    private Optional<Admision> buscar(Titular titular, Bson criterio) {
        return historial.enTransaccion((tx, db) -> {
            autorizar(tx, db, titular);
            Document doc = db.getCollection(COLECCION_EJECUCION).find(tx, and(criterio,
                    eq("session_id", titular.sesion()), gt("expires_at", ahora()))).first();
            if (doc == null) {
                return Optional.empty();
            }
            Admision a = new Admision(doc.getString("_id"), doc.getString("turn_id"), titular.sesion(),
                    Estado.valueOf(doc.getString("status")), false, doc.getLong("version"),
                    doc.getDate("created_at").toInstant(), doc.getDate("deadline_at").toInstant(),
                    doc.getString("outcome"), doc.getString("reason"));
            if (a.activa() != doc.getBoolean("active")) {
                throw new IllegalStateException("Estado de ejecución inconsistente");
            }
            if (!a.activa()) {
                verificarTerminal(tx, db, a);
            }
            return Optional.of(a);
        });
    }

    /** Las lecturas y las escrituras verifican la identidad en su propia transacción. */
    private Document autorizar(ClientSession tx, MongoDatabase db, Titular titular) {
        Date instante = ahora();
        Document sesion = db.getCollection(COLECCION_SESSION).find(tx, and(
                eq("_id", titular.sesion()), eq("metadata.principal_name", titular.operador()),
                eq("metadata.customer_id", titular.clienteId()), gt("expires_at", instante))).first();
        if (sesion == null || db.getCollection(COLECCION_SESSION_EVENT).find(tx, and(
                eq("session_id", titular.sesion()), eq("event_type", "AGENT_DISCONNECTED"),
                gt("expires_at", instante))).first() != null) {
            throw new ExcepcionConversacionAjena(titular.sesion());
        }
        return sesion;
    }

    private Bson condicion(Admision a) {
        return and(eq("_id", a.executionId()), eq("turn_id", a.turnId()), eq("session_id", a.conversacionId()),
                eq("version", a.version()), eq("status", a.estado().name()), eq("active", true),
                gt("expires_at", ahora()));
    }

    /** Una pregunta repetida queda confirmada por el registro del mismo turno. */
    public void preguntar(Titular titular, Admision a, SessionEvent pregunta) {
        historial.enTransaccion((tx, db) -> {
            Document sesion = autorizar(tx, db, titular);
            if (db.getCollection(COLECCION_EJECUCION).find(tx, and(condicion(a),
                    gt("deadline_at", Date.from(reloj.instant().plusSeconds(5))))).first() == null) {
                throw new IllegalStateException("El turno ya no admite preguntas");
            }
            if (pregunta(tx, db, a) == null) {
                anexar(tx, db, sesion, List.of(pregunta));
            }
            return null;
        });
    }

    /** Invalida al trabajador previo sin soltar la exclusión parcial por sesión. */
    public void conciliar(Titular titular, Admision a) {
        historial.enTransaccion((tx, db) -> {
            autorizar(tx, db, titular);
            db.getCollection(COLECCION_EJECUCION).updateOne(tx, and(condicion(a), eq("status", "RUNNING")),
                    combine(set("status", "RECONCILING"), inc("version", 1L), set("updated_at", ahora())));
            return null;
        });
    }

    /** El CAS, el contador de secuencia y el historial comparten ClientSession y commit. */
    public void cerrar(Titular titular, Admision a, List<SessionEvent> lote, String outcome,
                       @Nullable String motivo, @Nullable Contadores contadores) {
        historial.enTransaccion((tx, db) -> {
            Document sesion = autorizar(tx, db, titular);
            boolean interrumpida = a.estado() == Estado.RECONCILING;
            Date instante = ahora();
            Bson filtro = condicion(a);
            if (!interrumpida) {
                filtro = and(filtro, gt("deadline_at", instante));
            }
            String estado = switch (outcome) {
                case "ANSWER", "ABSTAIN", "LOCAL" -> "COMPLETED";
                case "FAILED", "CANCELLED" -> outcome;
                default -> throw new IllegalArgumentException("Desenlace desconocido");
            };
            List<Bson> cambios = new ArrayList<>(List.of(set("status", estado), set("active", false),
                    set("outcome", outcome), inc("version", 1L), set("updated_at", instante)));
            if (motivo != null) {
                cambios.add(set("reason", motivo));
            }
            if (contadores != null) {
                cambios.add(set("model_rounds", contadores.rondas()));
                cambios.add(set("tool_calls", contadores.llamadas()));
            }
            if (db.getCollection(COLECCION_EJECUCION).updateOne(tx, filtro, combine(cambios))
                    .getModifiedCount() != 1) {
                throw new IllegalStateException("El turno perdió la reserva o agotó el plazo");
            }
            Document pregunta = pregunta(tx, db, a);
            if (interrumpida) {
                if (fin(tx, db, a) != null || !"INTERRUPTED".equals(motivo) || !"FAILED".equals(outcome)) {
                    throw new IllegalStateException("La interrupción requiere revisión");
                }
                if (pregunta != null) {
                    String tipo = pregunta.get("metadata", Document.class).getString("search_type");
                    SessionEvent fallo = SessionEvent.builder().id("end/" + a.turnId())
                            .sessionId(a.conversacionId()).timestamp(reloj.instant()).type(EventType.of("TURN_FAILED"))
                            .metadata("turn_id", a.turnId()).metadata("search_type", tipo)
                            .payload("reason", "orchestration_error").build();
                    anexar(tx, db, sesion, List.of(fallo));
                }
            } else {
                anexar(tx, db, sesion, pregunta == null ? lote : List.of(lote.getLast()));
            }
            return null;
        });
    }

    private void anexar(ClientSession tx, MongoDatabase db, Document sesion, List<SessionEvent> eventos) {
        if (!historial.anexarEnTransaccion(tx, db, sesion.getString("_id"), eventos, sesion.getLong("event_version"))) {
            throw new IllegalStateException("La sesión venció o cambió su versión");
        }
    }

    private @Nullable Document pregunta(ClientSession tx, MongoDatabase db, Admision a) {
        return db.getCollection(COLECCION_SESSION_EVENT).find(tx, and(eq("_id", "question/" + a.turnId()),
                eq("session_id", a.conversacionId()), eq("metadata.turn_id", a.turnId()),
                eq("message_type", "USER"), gt("expires_at", ahora()))).first();
    }

    private @Nullable Document fin(ClientSession tx, MongoDatabase db, Admision a) {
        return db.getCollection(COLECCION_SESSION_EVENT).find(tx, and(eq("_id", "end/" + a.turnId()),
                eq("session_id", a.conversacionId()), eq("metadata.turn_id", a.turnId()),
                gt("expires_at", ahora()))).first();
    }

    private void verificarTerminal(ClientSession tx, MongoDatabase db, Admision a) {
        Document pregunta = pregunta(tx, db, a);
        Document fin = fin(tx, db, a);
        if (pregunta == null && fin == null && a.estado() == Estado.FAILED && "INTERRUPTED".equals(a.motivo())) {
            return;
        }
        if (pregunta == null || fin == null || !(switch (a.estado()) {
            case COMPLETED -> "ASSISTANT".equals(fin.getString("message_type"));
            case FAILED -> "TURN_FAILED".equals(fin.getString("event_type"));
            case CANCELLED -> "TURN_CANCELLED".equals(fin.getString("event_type"));
            default -> false;
        })) {
            throw new IllegalStateException("El desenlace no coincide con el historial");
        }
    }

    private Date ahora() {
        return Date.from(reloj.instant());
    }
}
