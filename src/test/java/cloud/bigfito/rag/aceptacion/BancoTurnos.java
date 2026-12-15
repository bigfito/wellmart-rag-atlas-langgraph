package cloud.bigfito.rag.aceptacion;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Function;

import cloud.bigfito.rag.config.copiloto.CopilotoAiConfig;
import cloud.bigfito.rag.config.copiloto.CopilotoProperties;
import cloud.bigfito.rag.config.memoria.MemoriaProperties;
import cloud.bigfito.rag.config.memoriacliente.MemoriaClienteProperties;
import cloud.bigfito.rag.controller.cliente.ClienteController;
import cloud.bigfito.rag.controller.conversacion.ConversacionController;
import cloud.bigfito.rag.model.busqueda.ResultadosBusqueda;
import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import cloud.bigfito.rag.model.cliente.ClientePerfil;
import cloud.bigfito.rag.model.pedido.PedidoDetalle;
import cloud.bigfito.rag.repository.copiloto.herramientas.CopilotoPedidoRepository;
import cloud.bigfito.rag.repository.memoriacliente.MemoriaClienteRepository;
import cloud.bigfito.rag.service.acceso.OperadorAutenticadoService;
import cloud.bigfito.rag.service.actividad.ActividadTurno;
import cloud.bigfito.rag.service.actividad.ServicioEjecucionAgente;
import cloud.bigfito.rag.service.busqueda.BusquedaConocimientoService;
import cloud.bigfito.rag.service.cliente.ClienteService;
import cloud.bigfito.rag.service.copiloto.CopilotoService;
import cloud.bigfito.rag.service.copiloto.herramientas.EjecutorHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.PedidoHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.ProductoHerramientas;
import cloud.bigfito.rag.service.embeddings.EmbeddingsService;
import cloud.bigfito.rag.service.memoria.ControlConcurrenciaConversacion;
import cloud.bigfito.rag.service.memoria.ConversacionMemoriaService;
import cloud.bigfito.rag.service.memoria.TurnoMemoriaSessionService;
import cloud.bigfito.rag.service.memoriacliente.MemoriaClienteService;
import cloud.bigfito.rag.service.pedido.PresentadorEstados;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Servicios reales y fronteras de E/S sintéticas. Una instancia por prueba. */
final class BancoTurnos {
    static final String PEDIDO = "¿Dónde está mi pedido WM-0010 y qué política aplica si llega tarde?";
    static final String ENVIO = "18eb9614-982a-47cc-959a-b4229d742a51";
    static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-15T18:00:00Z"), ZONA);
    static final List<Double> VECTOR = Collections.nCopies(1024, 0.03125d);

    final BusquedaConocimientoService busqueda = mock(BusquedaConocimientoService.class);
    final CopilotoPedidoRepository pedidos = mock(CopilotoPedidoRepository.class);
    final ClienteService clientes = mock(ClienteService.class);
    final MemoriaClienteRepository recuerdos = mock(MemoriaClienteRepository.class);
    final ControlConcurrenciaConversacion control = new ControlConcurrenciaConversacion();
    final InMemorySessionRepository repo = InMemorySessionRepository.builder().build();
    final TurnoMemoriaSessionService sesiones;
    final ConversacionMemoriaService memoria;
    final MemoriaClienteService preferencias;
    final CopilotoService copiloto;
    final ServicioEjecucionAgente servicio;
    final ArrayDeque<Runnable> pendientes = new ArrayDeque<>();
    final ArrayDeque<Ronda> rondas = new ArrayDeque<>();
    Function<Prompt, ChatResponse> proveedor = BancoTurnos::pedido;

    record Ronda(String turno, Prompt prompt) { }
    record Entrada(String id, MockHttpSession http, MockMvc mvc) { }

    BancoTurnos() throws ReflectiveOperationException {
        this(new EjecutorHerramientas(3));
    }

    BancoTurnos(EjecutorHerramientas ejecutor) throws ReflectiveOperationException {
        var config = new MemoriaProperties(3, 1, 30, 120);
        sesiones = new TurnoMemoriaSessionService(repo, config);
        var embeddings = mock(EmbeddingsService.class);
        when(embeddings.vectorizarDocumento(anyString())).thenReturn(VECTOR);
        when(embeddings.vectorizarPregunta(anyString())).thenReturn(VECTOR);
        memoria = new ConversacionMemoriaService(sesiones, repo, embeddings, config, RELOJ);
        preferencias = new MemoriaClienteService(recuerdos, embeddings, clientes,
                MemoriaClienteProperties.conPuntaje(0.66), RELOJ);
        when(clientes.revalidar(anyLong())).thenAnswer(inv -> Optional.of(new ClientePerfil(
                inv.getArgument(0), "Bruno", "Prueba", "ejemplo@example.test", "0000000", 1L)));
        when(busqueda.buscar(anyString(), any(), anyInt())).thenAnswer(inv ->
                new ResultadosBusqueda(inv.getArgument(0), inv.getArgument(1), List.of(), List.of()));
        when(busqueda.esFuenteVigente(any(), any())).thenReturn(true);
        when(pedidos.pedidoPorFolio("WM-0010", 1L)).thenReturn(Optional.of(new PedidoDetalle(
                "WM-0010", 1L, "enviado", "web", "MX", "MXN", "domicilio",
                OffsetDateTime.parse("2026-12-10T18:00:00Z"), "STORE-1", "Tienda Demo", "CDMX",
                new BigDecimal("1200.00"), BigDecimal.ZERO, new BigDecimal("50.00"),
                new BigDecimal("1250.00"), null, "pagado", "Paquetería Demo", "CE-00042",
                null, null, null, 0L, 0L, BigDecimal.ZERO)));
        var opciones = new CopilotoProperties(5, Duration.ofSeconds(30), "medium",
                new CopilotoProperties.UmbralRelevancia(0, 0.667, 0.667), 3);
        var chat = new CopilotoAiConfig().copilotoChatClient(new ChatModel() {
            @Override
            public ChatOptions getOptions() {
                return ToolCallingChatOptions.builder().build();
            }

            @Override
            public ChatResponse call(Prompt prompt) {
                rondas.add(new Ronda(ActividadTurno.identificador(), prompt));
                return proveedor.apply(prompt);
            }
        }, opciones, 3);
        copiloto = new CopilotoService(busqueda, chat, opciones, RELOJ, () -> true,
                new ClassPathResource("prompts/instrucciones-sistema.txt"),
                new PedidoHerramientas(pedidos, ejecutor), new ProductoHerramientas(pedidos, ejecutor),
                ejecutor, memoria, ZONA, preferencias);

        // El constructor de pruebas con Executor tiene visibilidad de paquete.
        var constructor = ServicioEjecucionAgente.class.getDeclaredConstructor(CopilotoService.class,
                ControlConcurrenciaConversacion.class, Clock.class, ZoneId.class, Executor.class,
                ConversacionMemoriaService.class);
        constructor.setAccessible(true);
        servicio = constructor.newInstance(copiloto, control, RELOJ, ZONA, (Executor) pendientes::add, memoria);
    }

    Entrada abrir(String operador, Long cliente) {
        String id = memoria.asegurarConversacionActiva(null, operador, cliente).id();
        var http = new MockHttpSession();
        http.setAttribute(ConversacionController.CONVERSACION_SESION, id);
        if (cliente != null) {
            http.setAttribute(ClienteController.CLIENTE_SESION, cliente);
        }
        var identidad = mock(OperadorAutenticadoService.class);
        when(identidad.obtenerUsernameActual()).thenReturn(Optional.of(operador));
        var controlador = new ConversacionController(copiloto, clientes, new PresentadorEstados(),
                ZONA, memoria, control, identidad, servicio);
        var mvc = MockMvcBuilders.standaloneSetup(controlador)
                .setViewResolvers((nombre, locale) -> (modelo, peticion, respuesta) -> { })
                .build();
        return new Entrada(id, http, mvc);
    }

    // El proveedor solo emite la solicitud y el borrador. Spring AI despacha la herramienta.
    static ChatResponse pedido(Prompt prompt) {
        if (!(prompt.getInstructions().getLast() instanceof ToolResponseMessage)) {
            var solicitud = new AssistantMessage.ToolCall("reqA", "function", "detalle_pedido",
                    "{\"folio\":\"WM-0010\"}");
            return respuesta(AssistantMessage.builder().content("").toolCalls(List.of(solicitud)).build(),
                    "tool_calls");
        }
        // Proponer la misma afirmación incluso sin datos obliga al verificador a rechazarla.
        return respuesta(new AssistantMessage("""
                {"informacionSuficiente":true,"respuestaDirecta":[{"texto":"El pedido WM-0010 está enviado.",
                "tipo":"DATO","fuenteId":"pedido:WM-0010","citaTextual":""}],
                "detalles":[],"condiciones":[],"explicacion":""}
                """), "end_turn");
    }

    static ChatResponse respuesta(AssistantMessage mensaje, String motivo) {
        var meta = ChatGenerationMetadata.builder().finishReason(motivo)
                .finishReasonCategory(FinishReasonCategory.COMPLETED).build();
        return new ChatResponse(List.of(new Generation(mensaje, meta)));
    }
}
