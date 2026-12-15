package cloud.bigfito.rag.service.orquestacion.canal;

import cloud.bigfito.rag.model.memoria.MotivoFalloTurno;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Error interno saneado. Nunca incluye el mensaje remoto ni la causa con datos del turno. */
public final class FalloCanal extends RuntimeException {
    private static final Set<String> CODIGOS = Set.of("AUTH", "PROTOCOL", "LIMIT", "GRAPH",
            "TRANSPORT", "TIMEOUT", "SERVICE", "MODEL", "VECTOR", "STORE", "CANCELLED");
    private final @Nullable MotivoFalloTurno motivoModelo;

    /** Permite a las operaciones conservar su clasificación sin exponer el error original. */
    public FalloCanal(String codigo) {
        this(codigo, null);
    }

    private FalloCanal(String codigo, @Nullable MotivoFalloTurno motivoModelo) {
        super(codigo != null && CODIGOS.contains(codigo) ? codigo : "SERVICE");
        this.motivoModelo = motivoModelo;
    }

    public static FalloCanal modelo(MotivoFalloTurno motivo) {
        return new FalloCanal("MODEL", motivo);
    }

    /** Solo para el historial local. El canal transmite exclusivamente codigo(). */
    public @Nullable MotivoFalloTurno motivoModelo() {
        return motivoModelo;
    }

    /** Código del contrato o CANCELLED si el propietario retiró la vigencia. */
    public String codigo() {
        return getMessage();
    }

    static void exigir(boolean valido) {
        if (!valido) throw new FalloCanal("PROTOCOL");
    }
}
