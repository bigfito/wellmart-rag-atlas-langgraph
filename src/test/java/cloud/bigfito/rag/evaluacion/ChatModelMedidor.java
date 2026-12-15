package cloud.bigfito.rag.evaluacion;

import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

/** Envuelve el ChatModel de prueba y suma los tokens reales informados por el proveedor. */
public final class ChatModelMedidor implements ChatModel {

    public record Tokens(long entrada, long salida) {
        public Tokens sumar(Tokens otro) {
            return new Tokens(entrada + otro.entrada, salida + otro.salida);
        }
    }

    private final ChatModel delegate;
    private final ChatOptions options;
    private long entrada;
    private long salida;

    public ChatModelMedidor(ChatModel delegate) {
        this(delegate, delegate.getOptions());
    }

    public ChatModelMedidor(ChatModel delegate, ChatOptions options) {
        this.delegate = delegate;
        this.options = options;
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        ChatResponse respuesta = delegate.call(prompt);
        if (respuesta != null && respuesta.getMetadata() != null) {
            Usage uso = respuesta.getMetadata().getUsage();
            if (uso != null) {
                entrada += uso.getPromptTokens() == null ? 0 : uso.getPromptTokens();
                salida += uso.getCompletionTokens() == null ? 0 : uso.getCompletionTokens();
            }
        }
        return respuesta;
    }

    @Override
    public ChatOptions getOptions() {
        return options;
    }

    public Tokens snapshot() {
        return new Tokens(entrada, salida);
    }

    public Tokens entre(Tokens inicio) {
        return new Tokens(entrada - inicio.entrada, salida - inicio.salida);
    }
}
