package cloud.bigfito.rag.evaluacion;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import cloud.bigfito.rag.service.copiloto.herramientas.ResultadoHerramienta;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RejuzgarEvaluacionTests {

    private final ConjuntoPreguntas conjunto = ConjuntoPreguntas.cargar();
    private final ConfiguracionEvaluacion configuracion = ConfiguracionEvaluacion.cargar();

    @Test
    void rejuzgarConJuezSimuladoReproduceLaEvaluacionDirecta() throws Exception {
        ConjuntoPreguntas.Pregunta pregunta = conjunto.preguntas().stream()
                .filter(p -> p.id().equals("Q01")).findFirst().orElseThrow();
        Map<String, Object> frase = Map.of("texto", "Uno", "tipo", "FUENTE", "fuente", "POL-DEVO-001#2");
        RejuzgarEvaluacion.Entrada entrada = new RejuzgarEvaluacion.Entrada(
                pregunta.id(), Map.of("frases", List.of(frase)), "CON_FUENTES",
                Set.copyOf(pregunta.fuentes()), Set.of(), Set.of(), false, null, "Uno", List.of());
        Path archivo = Path.of("target", "evaluacion", "prueba-rejuzgar-entradas.json");
        RejuzgarEvaluacion.guardar(archivo, List.of(entrada));
        ChatModelMedidor medidor = new ChatModelMedidor(prompt -> new ChatResponse(List.of(new Generation(
                new AssistantMessage("{\"veredictos\":[{\"frase\":\"Uno\",\"veredicto\":\"respaldada\","
                        + "\"gravedad\":\"leve\",\"motivo\":\"x\"}]}")))));
        JuezEvaluacion juez = new JuezEvaluacion(medidor, configuracion, true);

        InformeEvaluacion informe = RejuzgarEvaluacion.ejecutar(
                archivo, conjunto, List.of(pregunta), configuracion, juez, medidor,
                BigDecimal.TEN, false, true);

        EvaluadorRespuesta.Resultado directo = EvaluadorRespuesta.evaluar(new EvaluadorRespuesta.Entrada(
                pregunta, entrada.citas(), Set.of(), Set.of(), false, false, false,
                List.of(new EvaluadorRespuesta.Veredicto("Uno", "respaldada", "x", "leve"))));
        assertThat(informe.preguntas()).singleElement().satisfies(resultado -> {
            assertThat(resultado.acierto()).isEqualTo(directo.acierto());
            assertThat(resultado.motivos()).isEqualTo(directo.motivos());
        });
        assertThat(Files.exists(Path.of("target", "evaluacion", "rejuzgar.md"))).isTrue();
        assertThat(Files.exists(Path.of("target", "evaluacion", "rejuzgar.json"))).isTrue();
    }

    @Test
    void unaOTreintaPreguntasInformanElCostoDelBancoCompletoSinInferencia(@TempDir Path directorio) throws Exception {
        var archivo = directorio.resolve("entradas.json");
        var preguntas = conjunto.preguntas();
        assertThat(preguntas).hasSize(30);
        assertThat(preguntas.getFirst().id()).isEqualTo("Q01");
        var entradas = preguntas.stream().map(p -> new RejuzgarEvaluacion.Entrada(p.id(),
                Map.of("frases", List.of()), "SIN_INFORMACION", Set.of(), Set.of(), Set.of(),
                true, null, "Sin información", List.of())).toList();
        RejuzgarEvaluacion.guardar(archivo, entradas);
        var medidor = new ChatModelMedidor(prompt -> { throw new AssertionError("No debe llamar al juez"); });
        var juez = new JuezEvaluacion(medidor, configuracion, true);
        for (int cantidad : List.of(1, 30)) {
            var informe = RejuzgarEvaluacion.ejecutar(archivo, conjunto, preguntas.subList(0, cantidad),
                    configuracion, juez, medidor, BigDecimal.TEN, cantidad == 30, true);
            assertThat(informe.evaluadas()).isEqualTo(cantidad);
            assertThat(informe.costoUsd()).isEqualByComparingTo("0");
            assertThat(informe.costoEstimadoCorridaCompletaUsd()).isEqualByComparingTo("6.724");
            assertThat(Files.readString(directorio.resolve("rejuzgar.md")))
                    .contains("corrida completa con copiloto y juez: $6.724");
        }
        assertThat(medidor.cantidadLlamadas()).isZero();
    }

    @Test
    void q30HistoricaSeLeeSinAcreditarElFolioNiLlamarAlJuez(@TempDir Path directorio) throws Exception {
        var pregunta = conjunto.preguntas().stream().filter(p -> p.id().equals("Q30")).findFirst().orElseThrow();
        var medidor = new ChatModelMedidor(prompt -> { throw new AssertionError("No debe llamar al juez"); });
        var juez = new JuezEvaluacion(medidor, configuracion, true);
        var evento = new LinkedHashMap<String, Object>();
        evento.put("message_type", "TOOL");
        evento.put("nombre", "detalle_pedido");
        evento.put("resultado", ResultadoHerramienta.noEncontrado());
        for (String caso : List.of("historico", "actual", "frase", "sinAbstencion", "sinFrases", "inexistente")) {
            boolean conEvidencia = caso.equals("actual");
            if (!caso.equals("historico")) evento.put("folioEsperado", true);
            if (!caso.equals("historico")) evento.put("pedidoAjeno", !caso.equals("inexistente"));
            var datos = new LinkedHashMap<String, Object>();
            datos.put("eventosHerramientas", List.of(evento));
            if (!caso.equals("sinFrases")) datos.put("frases",
                    caso.equals("frase") ? List.of(Map.of("texto", "Dato extra")) : List.of());
            var entrada = new RejuzgarEvaluacion.Entrada("Q30", datos,
                    "SIN_INFORMACION", Set.of(), Set.of(), Set.of("detalle_pedido"),
                    !caso.equals("sinAbstencion"), null, "Sin acceso", List.of());
            var archivo = directorio.resolve(caso + ".json");
            RejuzgarEvaluacion.guardar(archivo, List.of(entrada));
            var original = Files.readAllBytes(archivo);
            var informe = RejuzgarEvaluacion.ejecutar(archivo, conjunto, List.of(pregunta),
                    configuracion, juez, medidor, BigDecimal.TEN, false, true);
            assertThat(informe.preguntas()).singleElement().satisfies(resultado -> {
                assertThat(resultado.acierto()).isEqualTo(conEvidencia);
                assertThat(resultado.incompleta()).isEqualTo(!conEvidencia);
                assertThat(resultado.respuesta()).isEqualTo(entrada.respuesta());
                assertThat(resultado.herramientas()).containsExactly("detalle_pedido");
            });
            assertThat(Files.readAllBytes(archivo)).isEqualTo(original);
        }
        assertThat(medidor.cantidadLlamadas()).isZero();
    }

    @Test
    void laConfiguracionDeRejuzgarNoCargaMongoDb() {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(RejuzgarSpringConfig.class)
                .web(WebApplicationType.NONE)
                .properties("spring.ai.anthropic.api-key=prueba", "spring.main.banner-mode=off")
                .run()) {
            assertThat(context.getBean(ChatModelMedidor.class)).isNotNull();
            assertThat(context.getBeanNamesForType(MongoTemplate.class)).isEmpty();
        }
    }

    @Test
    void rejuzgarSinArchivoFallaConUnMensajeClaro() {
        ChatModelMedidor medidor = new ChatModelMedidor(prompt -> {
            throw new AssertionError("No debe llamar al juez");
        });
        JuezEvaluacion juez = new JuezEvaluacion(medidor, configuracion, true);
        Path inexistente = Path.of("target", "evaluacion", "archivo-inexistente-rejuzgar.json");
        assertThatThrownBy(() -> RejuzgarEvaluacion.ejecutar(
                inexistente, conjunto, List.of(), configuracion, juez, medidor,
                BigDecimal.TEN, false, true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Falta")
                .hasMessageContaining("modo real");
    }
}
