package cloud.bigfito.rag.evaluacion;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import cloud.bigfito.rag.evaluacion.ConjuntoPreguntas.Pregunta;
import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import cloud.bigfito.rag.model.copiloto.EstadoRespuestaCopiloto;
import cloud.bigfito.rag.model.copiloto.RespuestaCopiloto;
import cloud.bigfito.rag.model.embeddings.ExcepcionEmbeddings;
import cloud.bigfito.rag.service.actividad.ActividadTurno;
import cloud.bigfito.rag.service.actividad.NotificadorActividad;
import cloud.bigfito.rag.service.actividad.ServicioEjecucionAgente;
import cloud.bigfito.rag.service.copiloto.CopilotoService;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.CierreIncierto;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Estado;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import cloud.bigfito.rag.service.orquestacion.canal.FalloCanal;
import org.bson.Document;
import org.jspecify.annotations.Nullable;

/** RF-41 ejecuta cada envío en el hilo del banco, incluido el contexto de memoria y de simulación. */
public final class TurnosEvaluacion {
    public static final String OPERADOR = "eval.calidad";
    private static final TipoBusqueda TIPO = TipoBusqueda.HIBRIDA;
    private final CopilotoService copiloto;
    private final @Nullable MotorTurno motor;

    public TurnosEvaluacion(CopilotoService copiloto, @Nullable MotorTurno motor) {
        this.copiloto = copiloto;
        this.motor = motor;
    }

    boolean durable() {
        return motor != null;
    }

    String nombreMotor() {
        return motor == null ? "java" : motor.nombre();
    }

    public void prepararPrevios(ConjuntoPreguntas conjunto, Pregunta pregunta, String conversacionId, boolean simulado) {
        prepararPrevios(conjunto, pregunta, conversacionId, simulado, null);
    }

    void prepararPrevios(ConjuntoPreguntas conjunto, Pregunta pregunta, String conversacionId, boolean simulado,
                         @Nullable MetricasEvaluacion metricas) {
        for (var previo : pregunta.turnosPrevios()) {
            if (!"usuario".equals(previo.rol())) continue;
            Pregunta guion = simulado && "Q19".equals(pregunta.id())
                    ? conjunto.preguntas().stream().filter(p -> "Q14".equals(p.id())).findFirst().orElseThrow()
                    : pregunta;
            try (var turno = metricas == null ? null : metricas.previo(pregunta.id())) {
                var registro = new Registro();
                try {
                    var respuesta = ejecutar(previo.texto(), pregunta.clienteId(), conversacionId,
                            simulado ? guion : null, registro);
                    if (respuesta.estado() == EstadoRespuestaCopiloto.FALLO_MODELO) {
                        throw new IllegalStateException("Falló el turno previo de RF-41");
                    }
                } finally {
                    if (turno != null) turno.herramientas(registro.ejecuciones);
                }
            }
        }
    }

    public RespuestaCopiloto responder(Pregunta pregunta, String conversacionId, boolean simulado) {
        return responder(pregunta, conversacionId, simulado, new Registro());
    }

    RespuestaCopiloto responder(Pregunta pregunta, String conversacionId, boolean simulado, Registro registro) {
        if ("Q30".equals(pregunta.id())) {
            if (!registro.pedidoAjeno || pregunta.clienteId() == null) {
                throw new IllegalStateException("Q30 requiere un pedido existente de otro cliente");
            }
            registro.clienteQ30 = pregunta.clienteId();
        }
        return ejecutar(pregunta.texto(), pregunta.clienteId(), conversacionId, simulado ? pregunta : null, registro);
    }

    /** D3 solo persiste pregunta y desenlace. El juez recibe los resultados del turno en memoria. */
    static final class Registro implements NotificadorActividad {
        final List<Document> herramientas = new ArrayList<>();
        boolean pedidoAjeno;
        @Nullable Long clienteQ30;
        int ejecuciones;

        @Override
        public void iniciar(String tipo, String mensaje) {
            if ("order_tool".equals(tipo)) ejecuciones++;
        }
    }

    private RespuestaCopiloto ejecutar(String texto, Long cliente, String sesion, @Nullable Pregunta guion,
                                       Registro registro) {
        if (guion != null) ModeloSimulado.usar(guion);
        try {
            var resultado = new AtomicReference<RespuestaCopiloto>();
            if (motor == null) {
                ActividadTurno.ejecutar(registro, () -> resultado.set(copiloto.responder(texto, TIPO, cliente, sesion)));
                return Objects.requireNonNull(resultado.get());
            }
            long inicio = System.nanoTime();
            String clave = ServicioEjecucionAgente.claveEnvio(sesion, UUID.randomUUID().toString(), texto, TIPO);
            var reserva = motor.admision().admitir(OPERADOR, cliente, sesion, clave, motor.nombre());
            if (!reserva.nueva() || reserva.estado() != Estado.RUNNING || !sesion.equals(reserva.conversacionId())) {
                throw new IllegalStateException("RF-41 requiere una reserva nueva de la misma conversación");
            }
            try {
                ActividadTurno.ejecutar(registro, reserva.turnId(), () -> resultado.set(
                        motor.responder(copiloto, reserva, OPERADOR, cliente, texto, TIPO, inicio)));
                return Objects.requireNonNull(resultado.get());
            } catch (CierreIncierto ex) {
                throw ex;
            } catch (RuntimeException ex) {
                String motivo = ex instanceof FalloCanal fallo ? fallo.codigo()
                        : ex instanceof ExcepcionEmbeddings ? "VECTOR" : "SERVICE";
                var cierre = ex instanceof FalloCanal canal && canal.motivoModelo() != null
                        ? motor.admision().fallar(reserva, texto, TIPO, motivo, canal.motivoModelo())
                        : motor.admision().fallar(reserva, texto, TIPO,
                                "CANCELLED".equals(motivo) ? "TIMEOUT" : motivo);
                if (cierre.estado() != Estado.FAILED || !"FAILED".equals(cierre.outcome())) {
                    throw new CierreIncierto(ex);
                }
                throw ex;
            }
        } finally {
            if (guion != null) ModeloSimulado.limpiar();
        }
    }
}
