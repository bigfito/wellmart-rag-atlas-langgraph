package cloud.bigfito.rag.evaluacion;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import tools.jackson.databind.json.JsonMapper;

import static cloud.bigfito.rag.evaluacion.ChatModelMedidorTests.respuesta;
import static cloud.bigfito.rag.evaluacion.MetricasEvaluacion.Etapa.AUXILIAR;
import static cloud.bigfito.rag.evaluacion.MetricasEvaluacion.Etapa.JUEZ;
import static cloud.bigfito.rag.evaluacion.MetricasEvaluacion.Etapa.PREVIO;
import static cloud.bigfito.rag.evaluacion.MetricasEvaluacion.Etapa.PRINCIPAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MetricasEvaluacionTests {
    private final ConfiguracionEvaluacion tarifa = ConfiguracionEvaluacion.cargar();
    private final Prompt prompt = new Prompt(List.of(new UserMessage("pregunta privada")));

    @Test
    void separaPreviosPrincipalYJuezSinDuplicarAuxiliaresNiReemplazarControles() {
        var medidor = new ChatModelMedidor(p -> respuesta(10, 3));
        medidor.call(prompt);
        var recibidas = new ArrayList<ChatModelMedidor.Llamada>();
        medidor.setDespuesDeLlamada(recibidas::add);
        var metricas = new MetricasEvaluacion(medidor, "java", tarifa, false);
        medidor.call(prompt);
        try (var previo = metricas.previo("Q19")) {
            medidor.call(prompt);
            previo.herramientas(1);
        }
        var antes = medidor.snapshot();
        try (var principal = metricas.principal("Q19")) {
            medidor.call(prompt);
            medidor.call(prompt);
            principal.herramientas(0);
        }
        try (var juez = metricas.juez("Q19")) {
            medidor.call(prompt);
            medidor.call(prompt);
        }
        assertThat(medidor.entre(antes)).isEqualTo(new ChatModelMedidor.Tokens(40, 12));
        medidor.call(prompt);
        var informe = metricas.informe();
        assertThat(informe).isEqualTo(metricas.informe());
        assertThat(recibidas).hasSize(7);
        assertThat(informe.turnos()).extracting(MetricasEvaluacion.Detalle::etapa)
                .containsExactly(AUXILIAR, PREVIO, PRINCIPAL, JUEZ, AUXILIAR);
        assertThat(informe.resumen()).extracting(MetricasEvaluacion.Resumen::llamadas)
                .containsExactly(1, 2, 2, 2);
        assertThat(informe.resumen()).extracting(MetricasEvaluacion.Resumen::rondasPrincipales)
                .containsExactly(0, 2, 0, 0);
        assertThat(informe.consumo()).isEqualTo(new MetricasEvaluacion.Consumo(7, 7, 0, 0, 70, 21,
                tarifa.costo(70, 21)));
    }

    @Test
    void contabilizaSoloElIntentoAdmitidoAnteParadaPorUsoParcial() {
        var medidor = new ChatModelMedidor(p -> respuesta(31, null));
        var metricas = new MetricasEvaluacion(medidor, "java", tarifa, false);
        medidor.setDespuesDeLlamada(uso -> { throw new IllegalStateException("parada privada"); });
        try (var turno = metricas.principal("Q01")) {
            assertThatThrownBy(() -> medidor.call(prompt)).hasMessage("parada privada");
            medidor.setAntesDeLlamada(() -> { throw new IllegalStateException("bloqueo privado"); });
            assertThatThrownBy(() -> medidor.call(prompt)).hasMessage("bloqueo privado");
        }
        var informe = metricas.informe();
        assertThat(informe.consumo()).isEqualTo(new MetricasEvaluacion.Consumo(1, 1, 0, 1, 31, 0,
                tarifa.costo(31, 0)));
        assertThat(informe.turnos().getFirst().rondasPrincipales()).isOne();
        assertThat(JsonMapper.builder().build().writeValueAsString(informe)).doesNotContain("privad");
    }

    @Test
    void mideLatenciaPorTurnoInclusoSinModeloYConFallo() {
        var reloj = new AtomicLong();
        var medidor = new ChatModelMedidor(p -> { throw new IllegalStateException("fallo privado"); });
        var metricas = new MetricasEvaluacion(medidor, "langgraph", tarifa, false, reloj::get);
        try (var turno = metricas.principal("Q01")) {
            reloj.addAndGet(15_000_000);
            turno.herramientas(0);
        }
        assertThatThrownBy(() -> {
            try (var turno = metricas.principal("Q02")) {
                reloj.addAndGet(43_000_000);
                medidor.call(prompt);
            }
        }).hasMessage("fallo privado");
        var resumen = metricas.resumen().getFirst();
        assertThat(resumen.motor()).isEqualTo("langgraph");
        assertThat(resumen.turnos()).isEqualTo(2);
        assertThat(resumen.duracionMs()).isEqualTo(58);
        assertThat(resumen.p50Ms()).isEqualTo(15);
        assertThat(resumen.p95Ms()).isEqualTo(43);
        assertThat(resumen.fallidas()).isOne();
        assertThat(resumen.sinUsoInformado()).isOne();
        assertThat(resumen.turnosSinConteoHerramientas()).isOne();
        assertThat(metricas.turnos().getLast().herramientas()).isNull();
    }

    @Test
    void mantieneMotoresIndependientesYPermiteTurnosCerradosUnaSolaVez() {
        var medidor = new ChatModelMedidor(p -> respuesta(2, 5));
        var java = new MetricasEvaluacion(medidor, "java", tarifa, true);
        var turno = java.principal("Q01");
        assertThatThrownBy(() -> java.juez("Q01")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> turno.herramientas(-1)).isInstanceOf(IllegalArgumentException.class);
        medidor.call(prompt);
        turno.close();
        turno.close();
        var primera = java.informe();
        assertThat(primera.turnos()).hasSize(1);
        assertThat(primera.consumo().costoUsd()).isZero();
        var grafo = new MetricasEvaluacion(medidor, "langgraph", tarifa, true);
        assertThat(grafo.turnos()).isEmpty();
        try (var juez = grafo.juez("Q01")) {
            medidor.call(prompt);
        }
        assertThat(grafo.informe().consumo().llamadas()).isOne();
        assertThat(primera.turnos().getFirst().etapa()).isEqualTo(PRINCIPAL);
        assertThatThrownBy(() -> new MetricasEvaluacion(medidor, "../otro", tarifa, true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void conservaArchivosDe8HYExcluyeDatosPrivadosDeLasMetricas(@TempDir Path directorio) throws Exception {
        var herramienta = new AssistantMessage.ToolCall("id privado", "function", "nombre privado", "argumento privado");
        var salida = AssistantMessage.builder().content("texto privado").toolCalls(List.of(herramienta, herramienta)).build();
        var medidor = new ChatModelMedidor(p -> new ChatResponse(List.of(new Generation(salida))));
        var metricas = new MetricasEvaluacion(medidor, "langgraph", tarifa, true);
        try (var turno = metricas.principal("Q12")) {
            medidor.call(prompt);
            turno.herramientas(1);
        }
        try (var previo = metricas.previo("identificador privado")) {
            medidor.call(prompt);
        }
        var pregunta = new InformeEvaluacion.ResultadoPregunta("Q12", "grupo privado", true, false,
                List.of(), "CON_FUENTES", "respuesta privada", List.of(), List.of(), List.of(), 5, 0, 0,
                BigDecimal.ZERO, List.of());
        var informe = new InformeEvaluacion("simulado", "aprobado", 1, 1, 0, 1, Map.of(), List.of(pregunta),
                InformeEvaluacion.ResumenFrases.de(List.of(pregunta)), List.of(), 0, 0, BigDecimal.ZERO, BigDecimal.ZERO);
        informe.escribir(directorio, null);
        Path json = directorio.resolve("simulado.json");
        Path md = directorio.resolve("simulado.md");
        byte[] json8h = Files.readAllBytes(json);
        byte[] md8h = Files.readAllBytes(md);
        informe.escribir(directorio, metricas);
        assertThat(Files.readAllBytes(json)).isEqualTo(json8h);
        assertThat(Files.readAllBytes(md)).isEqualTo(md8h);
        String datos = Files.readString(directorio.resolve("simulado-metricas-langgraph.json"));
        String tabla = Files.readString(directorio.resolve("simulado-metricas-langgraph.md"));
        assertThat(datos).doesNotContain("privad");
        assertThat(tabla).contains("Q12", "PRINCIPAL", "PREVIO").doesNotContain("privad");
        var raiz = JsonMapper.builder().build().readTree(datos);
        assertThat(raiz.at("/consumo/sinUsoInformado").asInt()).isEqualTo(2);
        assertThat(raiz.at("/turnos/0/herramientasSolicitadas").asInt()).isEqualTo(2);
        assertThat(raiz.at("/turnos/0/herramientas").asInt()).isOne();
        assertThat(raiz.at("/turnos/1/id").isNull()).isTrue();
    }
}
