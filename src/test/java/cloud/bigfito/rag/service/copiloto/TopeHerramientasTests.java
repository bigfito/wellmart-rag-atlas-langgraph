package cloud.bigfito.rag.service.copiloto;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntSupplier;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import cloud.bigfito.rag.config.copiloto.CopilotoAiConfig;
import cloud.bigfito.rag.config.copiloto.CopilotoProperties;
import cloud.bigfito.rag.model.busqueda.ResultadosBusqueda;
import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import cloud.bigfito.rag.model.copiloto.EstadoRespuestaCopiloto;
import cloud.bigfito.rag.model.copiloto.RespuestaCopiloto;
import cloud.bigfito.rag.model.pedido.PedidoDetalle;
import cloud.bigfito.rag.repository.copiloto.herramientas.CopilotoPedidoRepository;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository;
import cloud.bigfito.rag.service.actividad.EventoAgente;
import cloud.bigfito.rag.service.actividad.ServicioEjecucionAgente;
import cloud.bigfito.rag.service.busqueda.BusquedaConocimientoService;
import cloud.bigfito.rag.service.copiloto.herramientas.EjecutorHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.PedidoHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.ProductoHerramientas;
import cloud.bigfito.rag.service.ejecucion.AdmisionDurable;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.CierreIncierto;
import cloud.bigfito.rag.service.memoria.ControlConcurrenciaConversacion;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TopeHerramientasTests {

    @Mock
    private BusquedaConocimientoService busquedaService;

    @Mock
    private CopilotoPedidoRepository repository;

    @Test
    void modeloQueNoDejaDePedirHerramientasSeDetieneEnElTope() {
        AtomicInteger llamadasModelo = new AtomicInteger();
        var servicio = servicio(llamadasModelo::incrementAndGet, false);
        when(repository.pedidoPorFolio("WM-0010", 1)).thenReturn(java.util.Optional.of(pedido()));

        RespuestaCopiloto respuesta = servicio.responder("pedido", TipoBusqueda.TEXTO, 1L);

        assertThat(llamadasModelo).hasValueLessThanOrEqualTo(4);
        verify(repository, times(3)).pedidoPorFolio("WM-0010", 1);
        assertThat(respuesta.estado()).isEqualTo(EstadoRespuestaCopiloto.SIN_INFORMACION);
        assertThat(respuesta.mensaje()).isEqualTo(CopilotoService.MENSAJE_LIMITE_HERRAMIENTAS);
        assertThat(respuesta.mensaje()).doesNotContain("ToolCall").doesNotContain("WM-0010");
    }

    @ParameterizedTest
    @CsvSource({"84999,false", "84999,true", "85000,false", "86000,false", "89999,false", "90000,false"})
    void javaRespetaElPlazoDeTrabajoYElMargenDeCierre(int llegada, boolean enLote) throws Exception {
        var inicio = Instant.parse("2026-12-11T18:00:00Z");
        var ahora = new AtomicReference<>(inicio);
        var reloj = mock(Clock.class);
        when(reloj.instant()).thenAnswer(i -> ahora.get());
        var repo = mock(MongoEjecucionRepository.class);
        var admision = new AdmisionDurable(repo, reloj);
        var rondas = new AtomicInteger();
        var servicio = servicio(() -> {
            ahora.set(inicio.plusMillis(llegada));
            return rondas.incrementAndGet();
        }, enLote);
        if (llegada < 85_000) {
            when(repository.pedidoPorFolio("WM-0010", 1)).thenAnswer(i -> {
                ahora.set(inicio.plusSeconds(85));
                return java.util.Optional.of(pedido());
            });
        }

        var agente = agenteSincrono(servicio);
        ReflectionTestUtils.invokeMethod(agente, "configurarMotor", new MotorTurno(admision, null));
        if (llegada < 90_000) {
            var fin = agente.formulario("operador", 1L, "hilo", "pedido", TipoBusqueda.TEXTO, "envio");
            assertThat(fin.estado()).isEqualTo("FALLIDA");
            assertThat(fin.desde(0)).extracting(EventoAgente::eventType).containsOnlyOnce("AGENT_FAILED");
            verify(repo).cerrar(any(), any(), any(), eq("FAILED"), eq("TIMEOUT"), any());
            verify(repo, never()).conciliar(any(), any());
        } else {
            assertThatThrownBy(() -> agente.formulario("operador", 1L, "hilo", "pedido", TipoBusqueda.TEXTO, "envio"))
                    .isInstanceOf(CierreIncierto.class);
            verify(repo, never()).cerrar(any(), any(), any(), any(), any(), any());
            verify(repo).conciliar(any(), any());
        }
        verify(repository, times(llegada < 85_000 ? 1 : 0)).pedidoPorFolio("WM-0010", 1);
        verify(repository, never()).pedidoPorFolio("WM-0011", 1);
        assertThat(rondas).hasValue(1);
        PermisoTurnoJava.comprobar(); // El hilo ya salió del ámbito de la reserva.
    }

    @Test
    void fallosDeHerramientaYModeloNoExponenElMensajeEnLogsNiEventosSse() throws Exception {
        String marca = "MARCADOR_PRIVADO_10H";
        when(repository.pedidoPorFolio("WM-0010", 1)).thenThrow(new DataAccessResourceFailureException(marca));
        var rondas = new AtomicInteger();
        var servicio = servicio(() -> {
            if (rondas.incrementAndGet() == 2) throw new IllegalStateException(marca);
            return 1;
        }, false);
        var agente = agenteSincrono(servicio);
        var registros = new ListAppender<ILoggingEvent>();
        var logger = (Logger) LoggerFactory.getLogger(CopilotoService.class.getPackageName());
        registros.start();
        logger.addAppender(registros);
        try {
            var envio = agente.iniciar("operador", 1L, "hilo", "envio", "pedido", TipoBusqueda.TEXTO);
            var fin = agente.buscar(envio.executionId());
            assertThat(fin.estado()).isEqualTo("FALLIDA");
            assertThat(fin.resultado()).isNull();
            assertThat(fin.desde(0)).extracting(EventoAgente::json)
                    .noneMatch(json -> json.contains(marca))
                    .anyMatch(json -> json.contains("No se pudo consultar pedidos o productos"))
                    .anyMatch(json -> json.contains("No se pudo redactar la respuesta"))
                    .anyMatch(json -> json.contains("AGENT_FAILED"));
        } finally {
            logger.detachAppender(registros);
            registros.stop();
        }
        assertThat(registros.list).allSatisfy(evento -> {
            assertThat(evento.getFormattedMessage()).doesNotContain(marca);
            assertThat(evento.getThrowableProxy()).isNull();
        });
        assertThat(registros.list).extracting(ILoggingEvent::getFormattedMessage)
                .anyMatch(m -> m.contains("DATA_ACCESS") && m.contains("DataAccessResourceFailureException"))
                .anyMatch(m -> m.contains("model_error") && m.contains("IllegalStateException"));
    }

    private static ServicioEjecucionAgente agenteSincrono(CopilotoService servicio) throws Exception {
        var constructor = ServicioEjecucionAgente.class.getDeclaredConstructor(CopilotoService.class,
                ControlConcurrenciaConversacion.class, Clock.class, ZoneId.class, Executor.class);
        constructor.setAccessible(true);
        return constructor.newInstance(servicio, new ControlConcurrenciaConversacion(),
                Clock.systemUTC(), ZoneId.of("UTC"), (Executor) Runnable::run);
    }

    private CopilotoService servicio(IntSupplier siguienteRonda, boolean enLote) {
        ChatModel modeloInfinito = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                int turno = siguienteRonda.getAsInt();
                AssistantMessage.ToolCall llamada = new AssistantMessage.ToolCall(
                        "llamada-" + turno, "function", "detalle_pedido", "{\"folio\":\"WM-0010\"}"
                );
                var llamadas = enLote ? List.of(llamada, new AssistantMessage.ToolCall(
                        "segunda-" + turno, "function", "detalle_pedido", "{\"folio\":\"WM-0011\"}")) : List.of(llamada);
                AssistantMessage mensaje = AssistantMessage.builder().content("").toolCalls(llamadas).build();
                ChatGenerationMetadata metadata = ChatGenerationMetadata.builder()
                        .finishReason("tool_calls").finishReasonCategory(FinishReasonCategory.COMPLETED).build();
                return new ChatResponse(List.of(new Generation(mensaje, metadata)));
            }

            @Override
            public ChatOptions getOptions() {
                return ToolCallingChatOptions.builder().build();
            }
        };
        when(busquedaService.buscar(any(), any(), anyInt()))
                .thenReturn(new ResultadosBusqueda("pedido", TipoBusqueda.TEXTO, List.of(), List.of()));

        EjecutorHerramientas ejecutor = new EjecutorHerramientas(3);
        PedidoHerramientas pedidoHerramientas = new PedidoHerramientas(repository, ejecutor);
        ProductoHerramientas productoHerramientas = new ProductoHerramientas(repository, ejecutor);
        CopilotoProperties properties = CopilotoProperties.basicas(5, Duration.ofSeconds(30));
        ChatClient chatClient = new CopilotoAiConfig().copilotoChatClient(modeloInfinito, properties, 3);
        return new CopilotoService(
                busquedaService, chatClient, properties,
                Clock.fixed(Instant.parse("2026-12-11T18:00:00Z"), ZoneId.of("America/Mexico_City")),
                () -> true, new ClassPathResource(CopilotoService.RUTA_INSTRUCCIONES),
                pedidoHerramientas, productoHerramientas, ejecutor
        );
    }

    private static PedidoDetalle pedido() {
        return new PedidoDetalle(
                "WM-0010", 1L, "entregada", "ecommerce", "MX", "MXN", "envio",
                OffsetDateTime.parse("2026-12-04T18:00:00Z"), "STORE-1", "Wellmart Reforma", "CDMX",
                new BigDecimal("697.00"), new BigDecimal("34.90"), new BigDecimal("99.00"),
                new BigDecimal("602.10"), null, "capturado", "Centro Envíos", "CE-1010",
                null, null, null, 0L, 0L, new BigDecimal("0.00")
        );
    }
}
