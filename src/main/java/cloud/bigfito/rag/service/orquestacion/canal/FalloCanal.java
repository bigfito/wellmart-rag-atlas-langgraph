package cloud.bigfito.rag.service.orquestacion.canal;

import java.util.Set;

/** Error interno saneado. Nunca incluye el mensaje remoto ni la causa con datos del turno. */
public final class FalloCanal extends RuntimeException {
    private static final Set<String> CODIGOS = Set.of("AUTH", "PROTOCOL", "LIMIT", "GRAPH",
            "TRANSPORT", "TIMEOUT", "SERVICE", "MODEL", "VECTOR", "STORE", "CANCELLED");

    /** Permite a las operaciones conservar su clasificación sin exponer el error original. */
    public FalloCanal(String codigo) {
        super(codigo != null && CODIGOS.contains(codigo) ? codigo : "SERVICE");
    }

    /** Código del contrato o CANCELLED si el propietario retiró la vigencia. */
    public String codigo() {
        return getMessage();
    }

    static void exigir(boolean valido) {
        if (!valido) throw new FalloCanal("PROTOCOL");
    }
}
