package cloud.bigfito.rag.evaluacion;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import cloud.bigfito.rag.service.actividad.FallosModeloGrafoTests;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChatModelMedidorTests {
    private final Prompt prompt = new Prompt(List.of(new UserMessage("prueba")));

    @Test
    void elMedidorSimuladoNoDuplicaLasRondasYaContadasPorElAsesor() {
        new FallosModeloGrafoTests().comprobarConMedidor(2, 1, motor -> motor, ChatModelMedidor::new);
    }

    @ParameterizedTest
    @CsvSource({
            "0.090, 0, 0", // No alcanza para la primera reserva.
            "0.098, 1, 1", // La herramienta se ejecuta, pero ya no alcanza para otra ronda.
            "1.000, 2, 1"  // La segunda solicitud llega al proveedor y falla.
    })
    void presupuestoYReservaDurableCuentanLosMismosIntentos(BigDecimal limite, int rondas, int herramientas) {
        var control = EvaluacionSpringConfig.medidorDeChatModel();
        ChatModel base = p -> { throw new AssertionError("Se esperaba el modelo de una ronda"); };
        var medidor = (ChatModelMedidor) control.postProcessAfterInitialization(base, "modelo");
        Presupuesto10G.proteger(medidor, ConfiguracionEvaluacion.cargar(), limite);

        new FallosModeloGrafoTests().comprobarConMedidor(rondas, herramientas,
                motor -> (MotorTurno) control.postProcessAfterInitialization(motor, "motor"), medidor::envolver);

        assertThat(medidor.cantidadLlamadas()).isEqualTo(rondas);
        assertThat(medidor.snapshot()).isEqualTo(new ChatModelMedidor.Tokens(100L * herramientas, 20L * herramientas));
        assertThatThrownBy(() -> Presupuesto10G.verificar(medidor))
                .isInstanceOf(EvaluacionAplicacion.LimiteCostoException.class);
    }

    @Test
    void controlAnteriorPuedeImpedirUnIntentoSinNotificarNiCobrar() {
        var pasos = new ArrayList<String>();
        var medidor = new ChatModelMedidor(p -> {
            pasos.add("delegado");
            return respuesta(8, 4);
        });
        medidor.setAntesDeLlamada(() -> pasos.add("antes"));
        medidor.setDespuesDeLlamada(uso -> {
            assertThat(medidor.snapshot()).isEqualTo(new ChatModelMedidor.Tokens(8, 4));
            pasos.add("después");
        });
        var inicio = medidor.snapshot();
        medidor.call(prompt);
        medidor.setAntesDeLlamada(() -> { throw new IllegalStateException("bloqueada"); });
        assertThatThrownBy(() -> medidor.call(prompt)).hasMessage("bloqueada");
        assertThat(pasos).containsExactly("antes", "delegado", "después");
        assertThat(medidor.cantidadLlamadas()).isOne();
        assertThat(medidor.entre(inicio)).isEqualTo(new ChatModelMedidor.Tokens(8, 4));
    }

    @Test
    void modeloDeUnaRondaComparteControlesYMetricasConElJuez() {
        var medidor = new ChatModelMedidor(p -> respuesta(7, 3));
        var ejecutadas = new ArrayList<String>();
        ChatModel grafo = medidor.envolver(p -> {
            ejecutadas.add("grafo");
            return respuesta(11, 2);
        });
        var metricas = new MetricasEvaluacion(medidor, "langgraph", ConfiguracionEvaluacion.cargar(), false);
        medidor.setAntesDeLlamada(() -> ejecutadas.add("antes"));
        medidor.setDespuesDeLlamada(l -> ejecutadas.add("después"));
        try (var turno = metricas.principal("Q11")) {
            grafo.call(prompt);
        }
        try (var turno = metricas.juez("Q11")) {
            medidor.call(prompt);
        }
        medidor.setAntesDeLlamada(() -> { throw new IllegalStateException("bloqueada"); });
        assertThatThrownBy(() -> grafo.call(prompt)).hasMessage("bloqueada");
        assertThat(ejecutadas).containsExactly("antes", "grafo", "después", "antes", "después");
        assertThat(medidor.snapshot()).isEqualTo(new ChatModelMedidor.Tokens(18, 5));
        assertThat(metricas.turnos()).extracting(MetricasEvaluacion.Detalle::tokensEntrada).containsExactly(11L, 7L);
        assertThat(metricas.informe().consumo().llamadas()).isEqualTo(2);
    }

    @Test
    void distingueCeroExplicitoDeUsoVacioParcialOInvalido() {
        var respuestas = new ArrayList<>(List.of(
                new ChatResponse(List.of(new Generation(new AssistantMessage("ok")))),
                respuesta(0, 0), respuesta(null, 7), respuesta(4, null), respuesta(-1, 2)));
        var medidor = new ChatModelMedidor(p -> respuestas.removeFirst());
        var recibidas = new ArrayList<ChatModelMedidor.Llamada>();
        medidor.setDespuesDeLlamada(recibidas::add);
        while (!respuestas.isEmpty()) medidor.call(prompt);
        assertThat(recibidas).extracting(ChatModelMedidor.Llamada::usoInformado)
                .containsExactly(false, true, false, false, false);
        assertThat(recibidas).allMatch(l -> l.correcta() && l.duracionMs() >= 0);
        assertThat(medidor.snapshot()).isEqualTo(new ChatModelMedidor.Tokens(4, 9));
    }

    @Test
    void respuestaNulaVaciaOTruncadaEsFalloYConservaElUsoDisponible() {
        var truncada = ChatGenerationMetadata.builder().finishReason("max_tokens").build();
        var respuestas = new ArrayList<ChatResponse>();
        respuestas.add(null);
        respuestas.add(new ChatResponse(List.of()));
        respuestas.add(new ChatResponse(List.of(new Generation(new AssistantMessage("parcial"), truncada)),
                respuesta(30, 2).getMetadata()));
        var medidor = new ChatModelMedidor(p -> respuestas.removeFirst());
        assertThat(medidor.call(prompt)).isNull();
        medidor.call(prompt);
        medidor.call(prompt);
        var llamadas = medidor.llamadasDesde(0);
        assertThat(llamadas).noneMatch(ChatModelMedidor.Llamada::correcta);
        assertThat(llamadas).extracting(ChatModelMedidor.Llamada::usoInformado).containsExactly(false, false, true);
        assertThat(medidor.snapshot()).isEqualTo(new ChatModelMedidor.Tokens(30, 2));
    }

    @Test
    void conservaElFalloOriginalSiTambienFallaElControlPosterior() {
        var fallo = new IllegalStateException("fallo del delegado");
        var control = new IllegalArgumentException("fallo del control");
        var medidor = new ChatModelMedidor(p -> { throw fallo; });
        var recibidas = new ArrayList<ChatModelMedidor.Llamada>();
        medidor.setDespuesDeLlamada(llamada -> {
            recibidas.add(llamada);
            throw control;
        });
        assertThatThrownBy(() -> medidor.call(prompt)).isSameAs(fallo);
        assertThat(fallo.getSuppressed()).containsExactly(control);
        assertThat(recibidas).hasSize(1).isEqualTo(medidor.llamadasDesde(0));
        assertThat(recibidas.getFirst().correcta()).isFalse();
        assertThat(recibidas.getFirst().usoInformado()).isFalse();
    }

    @Test
    void errorPosteriorNoDuplicaNiReclasificaLaLlamada() {
        var medidor = new ChatModelMedidor(p -> respuesta(12, 3));
        medidor.setDespuesDeLlamada(llamada -> { throw new IllegalStateException("detener"); });
        assertThatThrownBy(() -> medidor.call(prompt)).hasMessage("detener");
        assertThat(medidor.llamadasDesde(0)).hasSize(1).allMatch(ChatModelMedidor.Llamada::correcta);
        assertThat(medidor.snapshot()).isEqualTo(new ChatModelMedidor.Tokens(12, 3));
    }

    static ChatResponse respuesta(Integer entrada, Integer salida) {
        var uso = new Usage() {
            @Override public Integer getPromptTokens() { return entrada; }
            @Override public Integer getCompletionTokens() { return salida; }
            @Override public Object getNativeUsage() { return null; }
        };
        return new ChatResponse(List.of(new Generation(new AssistantMessage("respuesta privada"))),
                ChatResponseMetadata.builder().usage(uso).build());
    }
}
