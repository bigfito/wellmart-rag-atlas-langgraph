package cloud.bigfito.rag.evaluacion;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import cloud.bigfito.rag.service.copiloto.DecoradorModeloRonda;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import org.springframework.ai.chat.metadata.EmptyUsage;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

/** Contabiliza intentos del ChatModel de RF-41 sin conservar mensajes ni errores del proveedor. */
public final class ChatModelMedidor implements ChatModel, DecoradorModeloRonda {

    /** El uso solo está informado si el proveedor entregó ambos contadores, incluso si valen cero. */
    public record Llamada(boolean correcta, boolean usoInformado, long entrada, long salida,
                          long duracionMs, int herramientasSolicitadas) {
    }

    public record Tokens(long entrada, long salida) {
        public Tokens sumar(Tokens otro) {
            return new Tokens(entrada + otro.entrada, salida + otro.salida);
        }
    }

    private final ChatModel delegate;
    private final ChatOptions options;
    private final List<Llamada> llamadas = new ArrayList<>();
    private volatile Runnable antesDeLlamada = () -> {};
    private volatile Consumer<Llamada> despuesDeLlamada = llamada -> {};
    private long entrada;
    private long salida;

    public ChatModelMedidor(ChatModel delegate) {
        this(delegate, delegate.getOptions());
    }

    public ChatModelMedidor(ChatModel delegate, ChatOptions options) {
        this.delegate = delegate;
        this.options = options;
    }

    /** Si el control deniega el intento, no hay llamada, cargo ni notificación posterior. */
    public void setAntesDeLlamada(Runnable control) {
        antesDeLlamada = Objects.requireNonNull(control);
    }

    /** Se invoca una vez por intento después de actualizar los contadores, también ante fallos. */
    public void setDespuesDeLlamada(Consumer<Llamada> control) {
        despuesDeLlamada = Objects.requireNonNull(control);
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        return llamar(delegate, prompt);
    }

    /**
     * Comparte los controles y el registro con un modelo de una ronda construido fuera de Spring.
     * Conserva las opciones de ese modelo, incluidos sus límites de reintentos.
     */
    @Override
    public ChatModel envolver(ChatModel modelo) {
        Objects.requireNonNull(modelo);
        if (modelo == this) return this;
        if (modelo instanceof ChatModelMedidor) {
            throw new IllegalArgumentException("El modelo ya tiene otro medidor de evaluación.");
        }
        return new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                return llamar(modelo, prompt);
            }

            @Override
            public ChatOptions getOptions() {
                return modelo.getOptions();
            }
        };
    }

    private ChatResponse llamar(ChatModel modelo, Prompt prompt) {
        antesDeLlamada.run();
        MotorTurno.registrarSolicitudModelo();
        long inicio = System.nanoTime();
        ChatResponse respuesta;
        Llamada llamada;
        try {
            respuesta = modelo.call(prompt);
            llamada = medir(respuesta, transcurrido(inicio));
        } catch (RuntimeException | Error fallo) {
            try {
                registrar(new Llamada(false, false, 0, 0, transcurrido(inicio), 0));
            } catch (RuntimeException | Error falloControl) {
                if (fallo != falloControl) fallo.addSuppressed(falloControl);
            }
            throw fallo;
        }
        registrar(llamada);
        return respuesta;
    }

    private static long transcurrido(long inicio) {
        return (System.nanoTime() - inicio) / 1_000_000;
    }

    private static Llamada medir(ChatResponse respuesta, long duracionMs) {
        Usage uso = respuesta == null || respuesta.getMetadata() == null ? null : respuesta.getMetadata().getUsage();
        Integer entrada = uso == null ? null : uso.getPromptTokens();
        Integer salida = uso == null ? null : uso.getCompletionTokens();
        boolean informado = !(uso instanceof EmptyUsage) && entrada != null && entrada >= 0
                && salida != null && salida >= 0;
        boolean correcta = respuesta != null && respuesta.getResults() != null && !respuesta.getResults().isEmpty();
        int herramientas = 0;
        if (correcta) {
            for (var generacion : respuesta.getResults()) {
                if (generacion == null || generacion.getOutput() == null) {
                    correcta = false;
                    continue;
                }
                herramientas += generacion.getOutput().getToolCalls().size();
                var meta = generacion.getMetadata();
                if (meta != null && ("refusal".equalsIgnoreCase(meta.getFinishReason())
                        || "max_tokens".equalsIgnoreCase(meta.getFinishReason())
                        || meta.getFinishReasonCategory() == FinishReasonCategory.FILTERED
                        || meta.getFinishReasonCategory() == FinishReasonCategory.TRUNCATED)) {
                    correcta = false;
                }
            }
        }
        return new Llamada(correcta, informado, entrada == null ? 0 : Math.max(0, entrada),
                salida == null ? 0 : Math.max(0, salida), duracionMs, herramientas);
    }

    private void registrar(Llamada llamada) {
        synchronized (this) {
            llamadas.add(llamada);
            entrada += llamada.entrada();
            salida += llamada.salida();
        }
        despuesDeLlamada.accept(llamada);
    }

    synchronized int cantidadLlamadas() {
        return llamadas.size();
    }

    synchronized List<Llamada> llamadasDesde(int inicio) {
        return List.copyOf(llamadas.subList(inicio, llamadas.size()));
    }

    @Override
    public ChatOptions getOptions() {
        return options;
    }

    public synchronized Tokens snapshot() {
        return new Tokens(entrada, salida);
    }

    public synchronized Tokens entre(Tokens inicio) {
        return new Tokens(entrada - inicio.entrada, salida - inicio.salida);
    }
}
