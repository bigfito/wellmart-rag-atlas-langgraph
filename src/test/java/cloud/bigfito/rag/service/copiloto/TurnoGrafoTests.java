package cloud.bigfito.rag.service.copiloto;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cloud.bigfito.rag.config.copiloto.CopilotoProperties;
import cloud.bigfito.rag.config.memoria.MemoriaProperties;
import cloud.bigfito.rag.model.busqueda.ColeccionConocimiento;
import cloud.bigfito.rag.model.busqueda.OrigenHibrido;
import cloud.bigfito.rag.model.busqueda.ResultadoFuente;
import cloud.bigfito.rag.model.busqueda.ResultadosBusqueda;
import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import cloud.bigfito.rag.model.copiloto.EstadoRespuestaCopiloto;
import cloud.bigfito.rag.model.pedido.PedidoDetalle;
import cloud.bigfito.rag.repository.copiloto.herramientas.CopilotoPedidoRepository;
import cloud.bigfito.rag.service.actividad.ActividadTurno;
import cloud.bigfito.rag.service.actividad.NotificadorActividad;
import cloud.bigfito.rag.service.busqueda.BusquedaConocimientoService;
import cloud.bigfito.rag.service.copiloto.herramientas.EjecutorHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.PedidoHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.ProductoHerramientas;
import cloud.bigfito.rag.service.embeddings.EmbeddingsService;
import cloud.bigfito.rag.service.memoria.ConversacionMemoriaService;
import cloud.bigfito.rag.service.memoria.TurnoMemoriaSessionService;
import cloud.bigfito.rag.service.orquestacion.OperacionesTurno;
import cloud.bigfito.rag.service.orquestacion.canal.FalloCanal;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionEvent;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TurnoGrafoTests {
    private static final String CONSULTA = "¿Cómo va el pedido WM-0010?";
    private static final ToolCall PEDIDO = new ToolCall("id-privado", "function", "detalle_pedido",
            "{\"folio\":\"WM-0010\"}");
    private static final AssistantMessage FINAL = new AssistantMessage("""
            {"informacionSuficiente":true,"respuestaDirecta":[
              {"texto":"El pedido WM-0010 está enviado.","tipo":"DATO","fuenteId":"pedido:WM-0010","citaTextual":""}
            ],"detalles":[],"condiciones":[],"explicacion":""}
            """);
    private final CopilotoPedidoRepository datos = mock(CopilotoPedidoRepository.class);
    private final BusquedaConocimientoService busqueda = mock(BusquedaConocimientoService.class);
    private final ArrayDeque<AssistantMessage> respuestas = new ArrayDeque<>();
    private final List<Prompt> entradas = new ArrayList<>();
    private final MemoriaProperties config = MemoriaProperties.porOmision();
    private final InMemorySessionRepository repo = InMemorySessionRepository.builder().build();
    private final TurnoMemoriaSessionService sesiones = new TurnoMemoriaSessionService(repo, config);
    private final Clock reloj = Clock.systemUTC();
    private final ConversacionMemoriaService memoria = new ConversacionMemoriaService(
            sesiones, repo, mock(EmbeddingsService.class), config, reloj);
    private boolean vigente = true;
    private String hilo;

    private CopilotoService servicio() {
        var ejecutor = new EjecutorHerramientas(3);
        ChatModel modelo = new ChatModel() {
            @Override public ToolCallingChatOptions getOptions() { return ToolCallingChatOptions.builder().build(); }
            @Override public ChatResponse call(Prompt prompt) {
                entradas.add(prompt);
                return new ChatResponse(List.of(new Generation(respuestas.remove())));
            }
        };
        when(busqueda.buscar(any(), any(), anyInt()))
                .thenReturn(new ResultadosBusqueda(CONSULTA, TipoBusqueda.HIBRIDA, List.of(), List.of()));
        return new CopilotoService(busqueda,
                ChatClient.builder(modelo).defaultOptions(ToolCallingChatOptions.builder()).build(),
                CopilotoProperties.basicas(5, Duration.ofSeconds(30)), reloj, () -> true,
                new ClassPathResource(CopilotoService.RUTA_INSTRUCCIONES), new PedidoHerramientas(datos, ejecutor),
                new ProductoHerramientas(datos, ejecutor), ejecutor, memoria, reloj.getZone());
    }

    private OperacionesTurno abrir(String consulta, Long cliente) {
        hilo = memoria.asegurarConversacionActiva(null, "ana.operadora", cliente).id();
        return servicio().abrirTurno(consulta, TipoBusqueda.HIBRIDA, cliente, hilo, () -> vigente);
    }

    private OperacionesTurno pedido() {
        var t = abrir(CONSULTA, 1L);
        assertThat(t.ejecutar("CONTEXT", "")).isEqualTo(Map.of("customer", true, "history", false, "intent", "QUERY"));
        assertThat(t.ejecutar("MEMORY", "")).isEqualTo(Map.of("memory", "EMPTY"));
        assertThat(t.ejecutar("SEARCH", "")).containsEntry("dataAllowed", true);
        return t;
    }

    private List<SessionEvent> eventos() {
        return sesiones.getEvents(hilo, EventFilter.all()).stream().filter(SessionEvent::hasMessage).toList();
    }

    private static AssistantMessage lote(ToolCall... solicitudes) {
        return AssistantMessage.builder().content("").toolCalls(List.of(solicitudes)).build();
    }

    private static String referencia(Map<String, Object> ronda, int posicion) {
        var pendientes = (List<?>) ronda.get("pending");
        return (String) ((Map<?, ?>) pendientes.get(posicion)).get("ref");
    }

    @Test
    void ejemploPedidoV2CorrelacionaDosRondasYSoloRegistraLaRespuestaAlConfirmar() {
        when(datos.pedidoPorFolio("WM-0010", 1L)).thenReturn(Optional.of(new PedidoDetalle(
                "WM-0010", 1L, "enviado", "web", "MX", "MXN", "domicilio",
                OffsetDateTime.parse("2026-12-10T18:00:00Z"), "STORE-1", "Wellmart Centro", "CDMX",
                BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.TEN, null, "pagado",
                "Paquetería Demo", "CE-00042", null, null, null, 0L, 0L, BigDecimal.ZERO)));
        respuestas.add(lote(PEDIDO));
        respuestas.add(FINAL);
        ActividadTurno.ejecutar(NotificadorActividad.NULO, "turno-prueba", () -> {
            try (var t = pedido()) {
                var ronda = t.ejecutar("CALL_MODEL", "DATA");
                String reqA = referencia(ronda, 0);
                assertThat(reqA).matches("[A-Za-z0-9_-]{1,64}").isNotEqualTo(PEDIDO.id());
                assertThat(ronda).isEqualTo(Map.of("kind", "TOOLS", "round", 1, "calls", 0,
                        "pending", List.of(Map.of("ref", reqA, "category", "ORDER"))));
                assertThat(t.ejecutar("VALIDATE_TOOL", reqA))
                        .isEqualTo(Map.of("ref", reqA, "allowed", true, "category", "ORDER"));
                verifyNoInteractions(datos);
                assertThat(t.ejecutar("EXECUTE_ORDER", reqA))
                        .isEqualTo(Map.of("ref", reqA, "result", "OK", "calls", 1));
                assertThat(t.ejecutar("CALL_MODEL", "DATA"))
                        .isEqualTo(Map.of("kind", "FINAL", "round", 2, "calls", 1, "pending", List.of()));
                assertThat(entradas).hasSize(2);
                var mensajes = entradas.getLast().getInstructions();
                assertThat(mensajes.stream().filter(UserMessage.class::isInstance).count()).isOne();
                assertThat(((ToolResponseMessage) mensajes.getLast()).getResponses().getFirst().id()).isEqualTo(PEDIDO.id());
                assertThat(t.ejecutar("VERIFY", "")).isEqualTo(Map.of("supported", true, "citedRefs", List.of()));
                assertThat(t.ejecutar("REVIEW", "")).isEqualTo(Map.of("proposal", false, "escalation", false));
                assertThat(eventos()).extracting(SessionEvent::getMessageType)
                        .containsExactly(MessageType.USER, MessageType.ASSISTANT, MessageType.TOOL);
                assertThat(t.respuesta("ANSWER").estado()).isEqualTo(EstadoRespuestaCopiloto.CON_FUENTES);
                assertThatThrownBy(() -> t.respuesta("ANSWER")).hasMessage("PROTOCOL");
                assertThat(eventos()).hasSize(4).allSatisfy(e ->
                        assertThat(e.getMetadata()).containsEntry("turn_id", "turno-prueba"));
                assertThat(eventos().getLast().getMessage().getText()).doesNotContain("informacionSuficiente");
                verify(datos).pedidoPorFolio("WM-0010", 1L);
            }
        });
    }

    @Test
    void noGuardaBorradorNiPermiteCerrarAntesDeVerificar() {
        respuestas.add(FINAL);
        try (var t = pedido()) {
            t.ejecutar("CALL_MODEL", "DATA");
            assertThatThrownBy(() -> t.respuesta("ANSWER")).hasMessage("PROTOCOL");
        }
        assertThat(eventos()).extracting(SessionEvent::getMessageType).containsExactly(MessageType.USER);
    }

    @Test
    void datoInventadoSeDescartaYSeGuardaSoloLaAbstencion() {
        respuestas.add(FINAL);
        try (var t = pedido()) {
            t.ejecutar("CALL_MODEL", "DATA");
            assertThat(t.ejecutar("VERIFY", "")).containsEntry("supported", false);
            assertThat(t.respuesta("ABSTAIN").respuestaDirecta()).isEmpty();
        }
        assertThat(eventos()).hasSize(2);
        assertThat(eventos().getLast().getMessage().getText()).doesNotContain("enviado");
    }

    @Test
    void cancelacionAntesDelRegistroLocalNoEscribeNada() {
        try (var t = abrir("Gracias", null)) {
            t.ejecutar("CONTEXT", "");
            assertThat(t.ejecutar("LOCAL_REPLY", "")).containsEntry("kind", "LOCAL");
            vigente = false;
            assertThatThrownBy(() -> t.respuesta("LOCAL")).isInstanceOf(FalloCanal.class).hasMessage("CANCELLED");
        }
        assertThat(eventos()).isEmpty();
    }

    @Test
    void identidadInyectadaDeniegaTodoElLote() {
        respuestas.add(lote(new ToolCall("invalido", "function", "detalle_pedido",
                "{\"folio\":\"WM-0010\",\"clienteId\":2}"), PEDIDO));
        try (var t = pedido()) {
            String ref = referencia(t.ejecutar("CALL_MODEL", "DATA"), 0);
            assertThat(t.ejecutar("VALIDATE_TOOL", ref)).containsEntry("allowed", false);
            assertThat(t.respuesta("ABSTAIN").estado()).isEqualTo(EstadoRespuestaCopiloto.SIN_INFORMACION);
        }
        verifyNoInteractions(datos);
    }

    @Test
    void pedidoAjenoConsumeUnIntentoYDeniegaSinRevelarSiExiste() {
        respuestas.add(lote(PEDIDO));
        try (var t = pedido()) {
            String ref = referencia(t.ejecutar("CALL_MODEL", "DATA"), 0);
            t.ejecutar("VALIDATE_TOOL", ref);
            assertThat(t.ejecutar("EXECUTE_ORDER", ref)).containsEntry("result", "DENIED").containsEntry("calls", 1);
            t.respuesta("ABSTAIN");
        }
        verify(datos).pedidoPorFolio("WM-0010", 1L);
    }

    @Test
    void referenciaValidadaNoPermiteCambiarCategoria() {
        respuestas.add(lote(PEDIDO));
        try (var t = pedido()) {
            String ref = referencia(t.ejecutar("CALL_MODEL", "DATA"), 0);
            t.ejecutar("VALIDATE_TOOL", ref);
            assertThatThrownBy(() -> t.ejecutar("EXECUTE_PRODUCT", ref)).hasMessage("PROTOCOL");
        }
        verifyNoInteractions(datos);
    }

    @Test
    void idRepetidoEsFalloDeModeloSinEfecto() {
        respuestas.add(lote(PEDIDO, PEDIDO));
        try (var t = pedido()) {
            assertThatThrownBy(() -> t.ejecutar("CALL_MODEL", "DATA")).hasMessage("MODEL");
        }
        assertThat(eventos()).hasSize(1);
        verifyNoInteractions(datos);
    }

    private static ToolCall producto(String id) {
        return new ToolCall(id, "function", "precio_producto", "{\"sku\":\"WM-AB-2301\",\"pais\":\"MX\"}");
    }

    @Test
    void tresIntentosVaciosPermitenCuartaRondaPeroNoOtraHerramienta() {
        for (int i = 1; i <= 4; i++) respuestas.add(lote(producto("solicitud" + i)));
        try (var t = abrir("Precio de WM-AB-2301 en México", null)) {
            t.ejecutar("CONTEXT", "");
            t.ejecutar("SEARCH", "");
            for (int i = 1; i <= 3; i++) {
                var ronda = t.ejecutar("CALL_MODEL", "DATA");
                String ref = referencia(ronda, 0);
                assertThat(t.ejecutar("VALIDATE_TOOL", ref)).containsEntry("allowed", true);
                assertThat(t.ejecutar("EXECUTE_PRODUCT", ref)).containsEntry("result", "EMPTY").containsEntry("calls", i);
            }
            assertThat(t.ejecutar("CALL_MODEL", "DATA"))
                    .isEqualTo(Map.of("kind", "TOOL_LIMIT", "calls", 3, "round", 4, "pending", List.of()));
            t.respuesta("ABSTAIN");
        }
        assertThat(entradas).hasSize(4);
    }

    @Test
    void soloExponeElAliasDocumentalYCompruebaOtraVezLaVigenciaAlCerrar() {
        String id = "FAQ-DEVO-001";
        String texto = "Puedes devolver compras hechas en tienda o en línea dentro del plazo de la política.";
        var faq = new ResultadoFuente(1, 0.85, id, ColeccionConocimiento.FAQ, id, null,
                "Devoluciones", null, texto, null, texto, "faq", "returns", null, null, "es",
                "2026-12-10", null, null, "activo", 5, false, new OrigenHibrido(1, 1, 0.85));
        respuestas.add(new AssistantMessage("""
                {"informacionSuficiente":true,"respuestaDirecta":[
                  {"texto":"%s","tipo":"FUENTE","fuenteId":"%s","citaTextual":"devolver compras hechas en tienda o en línea dentro del plazo"}
                ],"detalles":[],"condiciones":[],"explicacion":""}
                """.formatted(texto, id)));
        try (var t = abrir(id, null)) {
            when(busqueda.buscar(any(), any(), anyInt()))
                    .thenReturn(new ResultadosBusqueda(id, TipoBusqueda.HIBRIDA, List.of(faq), List.of()));
            when(busqueda.esFuenteVigente(any(), any())).thenReturn(true);
            t.ejecutar("CONTEXT", "");
            var hechos = t.ejecutar("SEARCH", "");
            assertThat(hechos).containsEntry("exact", true);
            var refs = (List<?>) hechos.get("refs");
            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().toString()).doesNotContain(id);
            t.ejecutar("CALL_MODEL", "KNOWLEDGE");
            assertThat(t.ejecutar("VERIFY", "")).isEqualTo(Map.of("supported", true, "citedRefs", refs));
            t.ejecutar("REVIEW", "");
            when(busqueda.esFuenteVigente(any(), any())).thenReturn(false);
            assertThatThrownBy(() -> t.respuesta("ANSWER")).hasMessage("SERVICE");
        }
        assertThat(eventos()).hasSize(1);
    }

    @Test
    void rechazaTodoElLoteQueSuperaElSaldoSinEjecutarElPrimero() {
        respuestas.add(lote(producto("uno"), producto("dos"), producto("tres"), producto("cuatro")));
        try (var t = pedido()) {
            assertThat(t.ejecutar("CALL_MODEL", "DATA"))
                    .isEqualTo(Map.of("kind", "TOOL_LIMIT", "round", 1, "calls", 0, "pending", List.of()));
            t.respuesta("ABSTAIN");
        }
        verifyNoInteractions(datos);
    }

    @Test
    void sinClienteNoSePuedeConsultarUnPedidoAunqueElModeloLoPida() {
        respuestas.add(lote(PEDIDO));
        try (var t = abrir(CONSULTA, null)) {
            t.ejecutar("CONTEXT", "");
            assertThat(t.ejecutar("SEARCH", "")).containsEntry("dataAllowed", false);
            String ref = referencia(t.ejecutar("CALL_MODEL", "KNOWLEDGE"), 0);
            assertThat(t.ejecutar("VALIDATE_TOOL", ref)).containsEntry("allowed", false);
            t.respuesta("ABSTAIN");
        }
        verifyNoInteractions(datos);
    }

    @Test
    void cancelacionDuranteLecturaDescartaElResultado() {
        respuestas.add(lote(PEDIDO));
        when(datos.pedidoPorFolio("WM-0010", 1L)).thenAnswer(inv -> {
            vigente = false;
            return Optional.empty();
        });
        try (var t = pedido()) {
            String ref = referencia(t.ejecutar("CALL_MODEL", "DATA"), 0);
            t.ejecutar("VALIDATE_TOOL", ref);
            assertThatThrownBy(() -> t.ejecutar("EXECUTE_ORDER", ref)).hasMessage("CANCELLED");
        }
        assertThat(eventos()).hasSize(1);
    }
}
