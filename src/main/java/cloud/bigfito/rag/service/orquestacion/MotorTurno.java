package cloud.bigfito.rag.service.orquestacion;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import cloud.bigfito.rag.model.copiloto.RespuestaCopiloto;
import cloud.bigfito.rag.service.actividad.ActividadTurno;
import cloud.bigfito.rag.service.copiloto.CopilotoService;
import cloud.bigfito.rag.service.copiloto.PermisoTurnoJava;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Admision;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.CierreIncierto;
import cloud.bigfito.rag.service.orquestacion.canal.CanalGrafo;
import cloud.bigfito.rag.service.orquestacion.canal.FalloCanal;
import org.jspecify.annotations.Nullable;

/** La selección es inmutable. El cierre se confirma en el mismo hilo que conserva el ámbito del turno. */
public record MotorTurno(ServicioAdmisionEjecucion admision, @Nullable CanalGrafo canal,
                         boolean registroEnModelo) {
    private static final ScopedValue<Contador> CONTADOR_MODELO = ScopedValue.newInstance();

    public MotorTurno(ServicioAdmisionEjecucion admision, @Nullable CanalGrafo canal) {
        this(admision, canal, false);
    }

    /** Para modelos que confirman el envío tras aplicar sus propios controles de admisión. */
    public MotorTurno conRegistroEnModelo() {
        return new MotorTurno(admision, canal, true);
    }

    /** Sin control adicional, el asesor es el último punto antes de invocar al proveedor. */
    public static void prepararSolicitudModelo(Runnable contarRonda) {
        if (CONTADOR_MODELO.isBound()) CONTADOR_MODELO.get().preparar(contarRonda);
        else contarRonda.run();
    }

    /** Solo confirma la ronda pendiente del CALL_MODEL actual, una vez. */
    public static void registrarSolicitudModelo() {
        if (CONTADOR_MODELO.isBound()) CONTADOR_MODELO.get().registrar();
    }

    public String nombre() {
        return canal == null ? "java" : "langgraph";
    }

    public RespuestaCopiloto responder(CopilotoService servicio, Admision reserva, String operador,
                                       @Nullable Long cliente, String consulta, TipoBusqueda tipo, long inicioNanos) {
        var actividad = ActividadTurno.actual();
        BooleanSupplier vigente = () -> !actividad.cancelado() && admision.vigente(reserva.turnId());
        if (!reserva.nueva() || !reserva.turnId().equals(ActividadTurno.identificador()) || !vigente.getAsBoolean())
            throw new FalloCanal("TIMEOUT");
        if (canal == null) {
            var respuesta = PermisoTurnoJava.ejecutar(vigente,
                    () -> servicio.responder(consulta, tipo, cliente, reserva.conversacionId()));
            if (!actividad.cancelado()) comprobar(reserva, operador, cliente, respuesta, null);
            return respuesta;
        }
        var resultado = new AtomicReference<RespuestaCopiloto>();
        var supervisor = new AtomicReference<Runnable>(() -> {});
        BooleanSupplier permiso = () -> {
            supervisor.get().run();
            return vigente.getAsBoolean();
        };
        try (var operaciones = servicio.abrirTurno(consulta, tipo, cliente, reserva.conversacionId(), permiso)) {
            canal.ejecutar(new Contador(operaciones, reserva.turnId()), vigente, outcome -> {
                // FINISH ya fue validado. Perder el acuse no revoca la decisión local.
                supervisor.set(() -> {});
                if (!vigente.getAsBoolean() || !actividad.aceptarResultado()) throw new FalloCanal("CANCELLED");
                var respuesta = operaciones.respuesta(outcome);
                comprobar(reserva, operador, cliente, respuesta, outcome);
                resultado.set(respuesta);
            }, inicioNanos, supervisor::set);
        }
        return Objects.requireNonNull(resultado.get(), "Falta el cierre confirmado");
    }

    private void comprobar(Admision reserva, String operador, @Nullable Long cliente,
                           RespuestaCopiloto respuesta, @Nullable String esperado) {
        var actual = admision.recuperar(operador, cliente, reserva.conversacionId(), reserva.executionId())
                .orElseThrow(() -> new CierreIncierto(null));
        if (actual.activa()) throw new FalloCanal("STORE");
        boolean coincide = switch (respuesta.estado()) {
            case FALLO_MODELO -> actual.estado() == ServicioAdmisionEjecucion.Estado.FAILED
                    && "FAILED".equals(actual.outcome());
            case CON_FUENTES -> actual.estado() == ServicioAdmisionEjecucion.Estado.COMPLETED
                    && ("ANSWER".equals(actual.outcome()) || "LOCAL".equals(actual.outcome()));
            case SIN_INFORMACION -> actual.estado() == ServicioAdmisionEjecucion.Estado.COMPLETED
                    && ("LOCAL".equals(actual.outcome()) || "ABSTAIN".equals(actual.outcome()));
        };
        if (!coincide || !actual.turnId().equals(reserva.turnId())
                || !actual.executionId().equals(reserva.executionId())
                || !actual.conversacionId().equals(reserva.conversacionId())
                || (esperado != null && !esperado.equals(actual.outcome()))) {
            throw new CierreIncierto(null);
        }
    }

    /** La respuesta a una secuencia repetida la sirve el canal sin volver a ejecutar el paso. */
    private final class Contador implements OperacionesTurno {
        private final OperacionesTurno pasos;
        private final String turno;
        private int rondas;
        private int llamadas;
        private @Nullable Runnable pendiente;

        Contador(OperacionesTurno pasos, String turno) {
            this.pasos = pasos;
            this.turno = turno;
        }

        private void preparar(Runnable contarRonda) {
            pendiente = contarRonda;
            if (!registroEnModelo) registrar();
        }

        private void registrar() {
            var contarRonda = pendiente;
            if (contarRonda == null) return;
            pendiente = null;
            admision.contadores(turno, rondas + 1, llamadas);
            rondas++;
            contarRonda.run();
        }

        @Override public Map<String,Object> ejecutar(String op, String argumento) {
            try {
                if ("CALL_MODEL".equals(op)) {
                    return ScopedValue.where(CONTADOR_MODELO, this)
                            .call(() -> pasos.ejecutar(op, argumento));
                }
                return pasos.ejecutar(op, argumento);
            } finally {
                pendiente = null;
                int intentos = pasos.intentosHerramientas();
                if (intentos > llamadas) {
                    llamadas = intentos;
                    admision.contadores(turno, rondas, llamadas);
                }
            }
        }
        @Override public RespuestaCopiloto respuesta(String outcome) { return pasos.respuesta(outcome); }
        @Override public void close() { /* El propietario del ámbito cierra las operaciones. */ }
    }
}
