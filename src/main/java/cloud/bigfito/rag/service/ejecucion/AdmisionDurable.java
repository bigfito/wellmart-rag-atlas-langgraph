package cloud.bigfito.rag.service.ejecucion;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import cloud.bigfito.rag.model.memoria.ExcepcionConversacionAjena;
import cloud.bigfito.rag.model.memoria.ExcepcionTurnoEnCurso;
import cloud.bigfito.rag.model.memoria.MotivoFalloTurno;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository.Contadores;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository.Titular;
import cloud.bigfito.rag.service.memoria.ConversacionMemoriaService;
import com.mongodb.MongoException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.SessionEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/** Una JVM por entorno. La propiedad local no se reconstruye a partir de una lectura de Atlas. */
@Service
@Profile("ola10")
public class AdmisionDurable implements ServicioAdmisionEjecucion {
    private static final Logger log = LoggerFactory.getLogger(AdmisionDurable.class);
    private static final Set<String> MOTIVOS = Set.of("AUTH", "PROTOCOL", "LIMIT", "GRAPH", "TRANSPORT",
            "TIMEOUT", "SERVICE", "MODEL", "VECTOR", "STORE");

    private static final class Propietario {
        final Titular titular;
        final Admision reserva;
        final long inicio = System.nanoTime();
        volatile boolean confirmado;
        volatile @Nullable Contadores contadores;

        Propietario(Titular titular, Admision reserva, String motor) {
            this.titular = titular;
            this.reserva = reserva;
            if ("langgraph".equals(motor)) {
                contadores = new Contadores(0, 0);
            }
        }

        boolean dentroDePlazo(int segundos) {
            return System.nanoTime() - inicio < Duration.ofSeconds(segundos).toNanos();
        }
    }

    private final ConcurrentHashMap<String, Propietario> propietarios = new ConcurrentHashMap<>();
    private final MongoEjecucionRepository repo;
    private final Clock reloj;

    public AdmisionDurable(MongoEjecucionRepository repo, Clock reloj) {
        this.repo = repo;
        this.reloj = reloj;
    }

    @Override
    public Optional<Admision> buscar(String operador, @Nullable Long clienteId, String conversacionId, String clave) {
        Titular titular = new Titular(operador, clienteId, conversacionId);
        try {
            return repo.porClave(titular, huella(clave)).map(a -> recuperarSiHuerfana(titular, a));
        } catch (ExcepcionConversacionAjena ex) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<Admision> recuperar(String operador, @Nullable Long clienteId, String conversacionId, String id) {
        Titular titular = new Titular(operador, clienteId, conversacionId);
        try {
            return repo.porId(titular, id).map(a -> recuperarSiHuerfana(titular, a));
        } catch (ExcepcionConversacionAjena ex) {
            return Optional.empty();
        }
    }

    @Override
    public Admision admitir(String operador, @Nullable Long clienteId, String conversacionId, String clave, String motor) {
        if (!Set.of("java", "langgraph").contains(motor)) {
            throw new IllegalArgumentException("Motor desconocido");
        }
        Titular titular = new Titular(operador, clienteId, conversacionId);
        String hash = huella(clave);
        var previa = repo.porClave(titular, hash);
        if (previa.isPresent()) {
            return recuperarSiHuerfana(titular, previa.get());
        }
        var activa = repo.activa(titular).map(a -> recuperarSiHuerfana(titular, a));
        if (activa.isPresent() && activa.get().activa()) {
            return repo.porClave(titular, hash).orElseThrow(() -> new ExcepcionTurnoEnCurso(conversacionId));
        }
        Instant inicio = reloj.instant().truncatedTo(ChronoUnit.MILLIS);
        Admision nueva = new Admision(UUID.randomUUID().toString(), UUID.randomUUID().toString(),
                conversacionId, Estado.RUNNING, true, 1L, inicio, inicio.plusSeconds(90), null, null);
        Propietario p = new Propietario(titular, nueva, motor);
        // Una lectura concurrente puede ver la inserción antes de que llegue el acuse a este hilo.
        propietarios.put(nueva.turnId(), p);
        try {
            repo.insertar(titular, nueva, hash, motor);
            p.confirmado = true;
            return nueva;
        } catch (RuntimeException error) {
            Optional<Admision> repetida = repo.porClave(titular, hash);
            if (repetida.isPresent()) {
                Admision encontrada = repetida.get();
                if (encontrada.executionId().equals(nueva.executionId()) && encontrada.turnId().equals(nueva.turnId())
                        && encontrada.estado() == Estado.RUNNING && encontrada.version() == nueva.version()) {
                    p.confirmado = true;
                    return nueva;
                }
                return recuperarSiHuerfana(titular, encontrada);
            }
            if (repo.activa(titular).isPresent()) {
                throw new ExcepcionTurnoEnCurso(conversacionId);
            }
            throw error;
        } finally {
            if (!p.confirmado) {
                propietarios.remove(nueva.turnId(), p);
            }
        }
    }

    @Override
    public boolean prepararDesconexion(String operador, @Nullable Long clienteId, String conversacionId) {
        Titular titular = new Titular(operador, clienteId, conversacionId);
        return repo.activa(titular).map(a -> !recuperarSiHuerfana(titular, a).activa()).orElse(true);
    }

    private Admision recuperarSiHuerfana(Titular titular, Admision a) {
        if (!a.activa() || propietarios.containsKey(a.turnId())) {
            return a;
        }
        // Solo la pérdida del propietario permite conciliar. El reloj solo limita trabajo nuevo.
        if (a.estado() == Estado.RUNNING) {
            repo.conciliar(titular, a);
        }
        Admision actual = repo.porId(titular, a.executionId()).orElseThrow(() -> new CierreIncierto(null));
        if (actual.estado() != Estado.RECONCILING) {
            return actual;
        }
        try {
            repo.cerrar(titular, actual, List.of(), "FAILED", "INTERRUPTED", null);
        } catch (RuntimeException ex) {
            // Otra solicitud de recuperación puede haber confirmado el mismo cierre.
            return repo.porId(titular, a.executionId()).filter(r -> !r.activa())
                    .orElseThrow(() -> new CierreIncierto(ex));
        }
        return repo.porId(titular, a.executionId()).orElseThrow(() -> new CierreIncierto(null));
    }

    @Override
    public boolean vigente(String turnId) {
        Propietario p = propietarios.get(turnId);
        return p != null && p.confirmado && p.dentroDePlazo(85)
                && reloj.instant().isBefore(p.reserva.limite().minusSeconds(5));
    }

    @Override
    public void contadores(String turnId, int rondas, int llamadas) {
        Propietario p = propietario(turnId);
        Contadores anteriores = p.contadores;
        if (anteriores != null && (rondas < anteriores.rondas() || llamadas < anteriores.llamadas())) {
            throw new IllegalArgumentException("Los totales del turno no pueden decrecer");
        }
        p.contadores = new Contadores(rondas, llamadas);
    }

    private Propietario propietario(String turnId) {
        Propietario p = propietarios.get(turnId);
        if (p == null || !p.confirmado) {
            throw new IllegalStateException("El turno no tiene propietario local");
        }
        return p;
    }

    @Override
    public void preguntar(String turnId, SessionEvent pregunta) {
        Propietario p = propietario(turnId);
        validarPregunta(p.reserva, pregunta);
        if (!vigente(turnId)) {
            throw new IllegalStateException("Se agotó el plazo de trabajo");
        }
        repo.preguntar(p.titular, p.reserva, pregunta);
    }

    @Override
    public Admision fallar(Admision a, String consulta, TipoBusqueda modalidad, String motivo,
                           @Nullable MotivoFalloTurno motivoModelo) {
        Propietario p = propietario(a.turnId());
        if (p.reserva != a || !MOTIVOS.contains(motivo)) {
            throw new IllegalArgumentException("Reserva o motivo de fallo inválido");
        }
        String tipo = ConversacionMemoriaService.codigoSearchType(modalidad);
        SessionEvent pregunta = SessionEvent.builder().id("question/" + a.turnId()).sessionId(a.conversacionId())
                .timestamp(a.inicio()).message(new UserMessage(consulta)).metadata("turn_id", a.turnId())
                .metadata("search_type", tipo).build();
        MotivoFalloTurno causa = switch (motivo) {
            case "TIMEOUT" -> MotivoFalloTurno.TIMEOUT;
            case "MODEL" -> motivoModelo == MotivoFalloTurno.REFUSAL || motivoModelo == MotivoFalloTurno.TRUNCATED
                    ? motivoModelo : MotivoFalloTurno.MODEL_ERROR;
            default -> MotivoFalloTurno.ORCHESTRATION_ERROR;
        };
        SessionEvent fallo = SessionEvent.builder().id("end/" + a.turnId()).sessionId(a.conversacionId())
                .timestamp(reloj.instant()).type(ConversacionMemoriaService.EVENTO_TURN_FAILED)
                .metadata("turn_id", a.turnId()).metadata("search_type", tipo).payload("reason", causa.codigo()).build();
        cerrar(a.turnId(), List.of(pregunta, fallo), "FAILED", motivo);
        return new Admision(a.executionId(), a.turnId(), a.conversacionId(), Estado.FAILED, false,
                a.version() + 1, a.inicio(), a.limite(), "FAILED", motivo);
    }

    @Override
    public void cerrar(String turnId, List<SessionEvent> lote, String outcome, @Nullable String motivo) {
        Propietario p = propietario(turnId);
        Admision a = p.reserva;
        validarPregunta(a, lote.getFirst());
        SessionEvent fin = lote.getLast();
        boolean valido = switch (outcome) {
            case "FAILED" -> ConversacionMemoriaService.EVENTO_TURN_FAILED.equals(fin.getType())
                    && motivo != null && MOTIVOS.contains(motivo);
            case "CANCELLED" -> ConversacionMemoriaService.EVENTO_TURN_CANCELLED.equals(fin.getType());
            case "ANSWER", "ABSTAIN", "LOCAL" -> fin.hasMessage()
                    && fin.getMessageType() == MessageType.ASSISTANT && !fin.hasToolCalls();
            default -> false;
        };
        if (!valido || lote.size() != 2 || !("end/" + turnId).equals(fin.getId())
                || !turnId.equals(fin.getMetadata().get("turn_id")) || !a.conversacionId().equals(fin.getSessionId())
                || (motivo != null && !"FAILED".equals(outcome))) {
            throw new IllegalArgumentException("El cierre no corresponde a la reserva");
        }
        if (!p.dentroDePlazo(90) || !reloj.instant().isBefore(a.limite())) {
            pasarAConciliacion(p);
            throw new CierreIncierto(new IllegalStateException("Se agotó el plazo de cierre"));
        }
        try {
            repo.cerrar(p.titular, a, lote, outcome, motivo, p.contadores);
        } catch (RuntimeException error) {
            resolverCierre(p, outcome, motivo, error);
        }
        propietarios.remove(turnId, p);
    }

    private void resolverCierre(Propietario p, String outcome, @Nullable String motivo, RuntimeException error) {
        Admision a = p.reserva;
        Admision leida;
        try {
            leida = repo.porId(p.titular, a.executionId()).orElseThrow();
        } catch (RuntimeException lectura) {
            propietarios.remove(a.turnId(), p);
            throw new CierreIncierto(lectura);
        }
        if (!leida.activa()) {
            propietarios.remove(a.turnId(), p);
            if (a.turnId().equals(leida.turnId()) && a.version() + 1 == leida.version()
                    && outcome.equals(leida.outcome())
                    && Objects.equals(motivo, leida.motivo())) {
                return;
            }
            throw new CierreIncierto(error);
        }
        if (leida.estado() == Estado.RUNNING && !"FAILED".equals(outcome) && !confirmacionDesconocida(error)) {
            // Aborto confirmado. La cancelación puede retirarse sin invalidar al trabajador.
            throw error;
        }
        pasarAConciliacion(p);
        throw new CierreIncierto(error);
    }

    private void pasarAConciliacion(Propietario p) {
        p.confirmado = false;
        try {
            repo.conciliar(p.titular, p.reserva);
        } catch (RuntimeException ex) {
            log.warn("Pendiente de conciliación por indisponibilidad de memoria ({})", ex.getClass().getSimpleName());
        } finally {
            propietarios.remove(p.reserva.turnId(), p);
        }
    }

    private static boolean confirmacionDesconocida(Throwable error) {
        for (Throwable causa = error; causa != null; causa = causa.getCause()) {
            if (causa instanceof MongoException mongo
                    && mongo.hasErrorLabel(MongoException.UNKNOWN_TRANSACTION_COMMIT_RESULT_LABEL)) {
                return true;
            }
        }
        return false;
    }

    private static void validarPregunta(Admision a, SessionEvent pregunta) {
        if (!a.conversacionId().equals(pregunta.getSessionId()) || !pregunta.hasMessage()
                || pregunta.getMessageType() != MessageType.USER || !("question/" + a.turnId()).equals(pregunta.getId())
                || !a.turnId().equals(pregunta.getMetadata().get("turn_id"))) {
            throw new IllegalArgumentException("Pregunta ajena al turno");
        }
    }

    private static String huella(String clave) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(clave.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }
}
