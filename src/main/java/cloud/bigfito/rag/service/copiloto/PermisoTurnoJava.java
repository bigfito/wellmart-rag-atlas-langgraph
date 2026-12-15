package cloud.bigfito.rag.service.copiloto;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import cloud.bigfito.rag.model.copiloto.RespuestaCopiloto;
import cloud.bigfito.rag.service.orquestacion.canal.FalloCanal;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.model.ChatResponse;

/** Solo la ruta Java de ola10 vincula el permiso al hilo propietario del turno. */
public final class PermisoTurnoJava implements CallAdvisor {
    private static final ScopedValue<BooleanSupplier> VIGENTE = ScopedValue.newInstance();
    private static final PermisoTurnoJava ASESOR = new PermisoTurnoJava();

    private PermisoTurnoJava() { }

    public static RespuestaCopiloto ejecutar(BooleanSupplier vigente, Supplier<RespuestaCopiloto> trabajo) {
        return ScopedValue.where(VIGENTE, vigente).call(trabajo::get);
    }

    public static void comprobar() {
        if (VIGENTE.isBound() && !VIGENTE.get().getAsBoolean()) throw new FalloCanal("TIMEOUT");
    }

    static ChatResponse llamar(ChatClient.ChatClientRequestSpec solicitud) {
        if (VIGENTE.isBound()) {
            comprobar();
            solicitud.advisors(ASESOR);
        }
        return solicitud.call().chatResponse();
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest solicitud, CallAdvisorChain cadena) {
        comprobar();
        var respuesta = cadena.nextCall(solicitud);
        comprobar();
        return respuesta;
    }

    // Dentro del ciclo de herramientas, después de la memoria y antes de cada invocación.
    @Override public int getOrder() { return Integer.MAX_VALUE - 1; }
    @Override public String getName() { return "PermisoTurnoJava"; }
}
