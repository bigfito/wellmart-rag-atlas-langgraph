package cloud.bigfito.rag.service.copiloto;

import java.util.ArrayList;
import java.util.List;

import cloud.bigfito.rag.model.memoria.MotivoFalloTurno;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import cloud.bigfito.rag.service.orquestacion.canal.FalloCanal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Conserva el prompt original, incluido el razonamiento firmado, solo en el hilo de este turno. */
final class RondasModelo implements CallAdvisor {
    private static final Logger log = LoggerFactory.getLogger(RondasModelo.class);
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
    private final List<Message> historial = new ArrayList<>();
    private final SessionMemoryAdvisor memoria;
    private final Runnable comprobar;
    private int rondas;

    RondasModelo(SessionMemoryAdvisor memoria, Runnable comprobar) {
        this.memoria = memoria;
        this.comprobar = comprobar;
    }

    int rondas() {
        return rondas;
    }

    static SalidaModelo leerSalida(String texto) {
        var objeto = JSON.readTree(texto);
        if (!objeto.path("informacionSuficiente").isBoolean() || !objeto.path("respuestaDirecta").isArray()
                || !objeto.path("detalles").isArray() || !objeto.path("condiciones").isArray()) {
            throw new FalloCanal("MODEL");
        }
        var salida = JSON.treeToValue(objeto, SalidaModelo.class);
        for (var frases : List.of(salida.respuestaDirecta(), salida.detalles(), salida.condiciones())) {
            if (frases.stream().anyMatch(f -> f == null || f.texto() == null || f.tipo() == null)) {
                throw new FalloCanal("MODEL");
            }
        }
        return salida;
    }

    void incorporar(AssistantMessage solicitud, ToolResponseMessage resultados) {
        historial.add(solicitud);
        historial.add(resultados);
    }

    AssistantMessage llamar(ChatClient.ChatClientRequestSpec solicitud, String conversacionId) {
        if (rondas >= 4) throw new FalloCanal("LIMIT");
        if (rondas > 0) solicitud.messages(List.copyOf(historial));
        if (memoria != null) {
            solicitud.advisors(a -> a.param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, conversacionId));
        }
        solicitud.advisors(AdvisorParams.toolCallingAdvisorAutoRegister(false)).advisors(this);
        int anterior = rondas;
        try {
            ChatResponse respuesta = solicitud.call().chatResponse();
            comprobar.run();
            MotivoFalloTurno fallo = CopilotoService.clasificarFalloRespuesta(respuesta);
            if (fallo != null) {
                log.warn("Ronda de modelo descartada ({})", fallo.codigo());
                throw FalloCanal.modelo(fallo);
            }
            if (rondas != anterior + 1 || respuesta.getResults().size() != 1) throw new FalloCanal("MODEL");
            return respuesta.getResult().getOutput();
        } catch (FalloCanal ex) {
            throw ex;
        } catch (RuntimeException ex) {
            comprobar.run();
            throw new FalloCanal(CopilotoService.esExcepcionDeTimeout(ex) ? "TIMEOUT" : "MODEL");
        }
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest solicitud, CallAdvisorChain cadena) {
        comprobar.run();
        if (memoria != null) {
            try {
                if (rondas == 0) {
                    solicitud = memoria.before(solicitud, cadena);
                } else {
                    // Solo se registra un lote ya ejecutado, sin texto libre ni razonamiento del asistente.
                    var anterior = (AssistantMessage) historial.get(historial.size() - 2);
                    var llamadas = AssistantMessage.builder().content("").toolCalls(anterior.getToolCalls()).build();
                    var lote = new ChatResponse(List.of(new Generation(llamadas)));
                    memoria.after(new ChatClientResponse(lote, solicitud.context()), cadena);
                    comprobar.run();
                    // El asesor guarda el último resultado. El prompt completo ya está en memoria local.
                    memoria.before(solicitud, cadena);
                }
            } catch (FalloCanal ex) {
                throw ex;
            } catch (RuntimeException ex) {
                throw new FalloCanal("SERVICE");
            }
        }
        if (rondas == 0) historial.addAll(solicitud.prompt().getInstructions());
        comprobar.run();
        MotorTurno.prepararSolicitudModelo(() -> rondas++);
        return cadena.nextCall(solicitud);
    }

    @Override public String getName() { return "RondasModelo"; }
    @Override public int getOrder() { return SessionMemoryAdvisor.DEFAULT_ORDER; }
}
