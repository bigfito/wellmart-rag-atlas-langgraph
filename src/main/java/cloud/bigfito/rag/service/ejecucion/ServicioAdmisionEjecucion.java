package cloud.bigfito.rag.service.ejecucion;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import cloud.bigfito.rag.model.memoria.MotivoFalloTurno;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.session.SessionEvent;

/** Admisión compartida por formulario y SSE. La clave es la que genera ServicioEjecucionAgente. */
public interface ServicioAdmisionEjecucion {

    enum Estado { RUNNING, RECONCILING, COMPLETED, FAILED, CANCELLED }

    /** Solo la llamada que confirma su propia inserción recibe nueva=true. */
    record Admision(String executionId, String turnId, String conversacionId, Estado estado,
                    boolean nueva, long version, Instant inicio, Instant limite,
                    @Nullable String outcome, @Nullable String motivo) {
        public boolean activa() {
            return estado == Estado.RUNNING || estado == Estado.RECONCILING;
        }
    }

    /** No publicar un terminal ni volver a ejecutar. Consultar de nuevo por clave o identificador. */
    final class CierreIncierto extends IllegalStateException {
        public CierreIncierto(@Nullable Throwable causa) {
            super("No se pudo confirmar el cierre del turno.", causa);
        }
    }

    Optional<Admision> buscar(String operador, @Nullable Long clienteId, String conversacionId, String clave);

    /** Otra clave activa produce ExcepcionTurnoEnCurso. Motor java o langgraph. */
    Admision admitir(String operador, @Nullable Long clienteId, String conversacionId, String clave, String motor);

    Optional<Admision> recuperar(String operador, @Nullable Long clienteId, String conversacionId, String executionId);

    /** Bajo exclusión local. Sin confirmación de que la conversación está libre no se puede cerrar. */
    default boolean prepararDesconexion(String operador, @Nullable Long clienteId, String conversacionId) {
        return false;
    }

    /** Cierra fallos externos al flujo normal de memoria. El motivo es un código interno v2. */
    default Admision fallar(Admision admision, String consulta, TipoBusqueda modalidad, String motivo) {
        return fallar(admision, consulta, modalidad, motivo, null);
    }

    /** El detalle del modelo solo se guarda en el evento del historial. */
    Admision fallar(Admision admision, String consulta, TipoBusqueda modalidad, String motivo,
                    @Nullable MotivoFalloTurno motivoModelo);

    /** Permiso local para iniciar trabajo, con cinco segundos reservados para cerrar. */
    boolean vigente(String turnId);

    /** Totales acumulados conocidos por el ejecutor D2. */
    void contadores(String turnId, int rondas, int llamadas);

    /** Uso interno de memoria. Se confirma la pregunta antes de informar al asesor. */
    void preguntar(String turnId, SessionEvent pregunta);

    /** Uso interno de memoria. El lote contiene la pregunta de respaldo y el desenlace verificado. */
    void cerrar(String turnId, List<SessionEvent> lote, String outcome, @Nullable String motivo);
}
