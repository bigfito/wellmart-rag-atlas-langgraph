package cloud.bigfito.rag.service.actividad;

import static cloud.bigfito.rag.model.busqueda.TipoBusqueda.HIBRIDA;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.net.http.HttpTimeoutException;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;

import cloud.bigfito.rag.config.copiloto.CopilotoProperties;
import cloud.bigfito.rag.model.busqueda.ResultadosBusqueda;
import cloud.bigfito.rag.repository.copiloto.herramientas.CopilotoPedidoRepository;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository.Contadores;
import cloud.bigfito.rag.service.busqueda.BusquedaConocimientoService;
import cloud.bigfito.rag.service.copiloto.CopilotoService;
import cloud.bigfito.rag.service.copiloto.herramientas.EjecutorHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.PedidoHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.ProductoHerramientas;
import cloud.bigfito.rag.service.ejecucion.AdmisionDurable;
import cloud.bigfito.rag.service.memoria.ControlConcurrenciaConversacion;
import cloud.bigfito.rag.service.memoria.ConversacionMemoriaService;
import cloud.bigfito.rag.service.memoria.TurnoMemoriaSessionService.AmbitoTurno;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import cloud.bigfito.rag.service.orquestacion.OperacionesTurno;
import cloud.bigfito.rag.service.orquestacion.canal.CanalGrafo;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.core.io.ClassPathResource;

/** Recorre el formulario, el asesor de ronda y el cierre durable sin red ni base de datos. */
public class FallosModeloGrafoTests {
    private static final String CONSULTA = "¿Cómo va el pedido WM-0010?";
    private final Clock reloj = Clock.systemUTC();
    private final MongoEjecucionRepository repo = mock(MongoEjecucionRepository.class);
    private final AdmisionDurable admision = spy(new AdmisionDurable(repo, reloj));
    private final AtomicInteger solicitudes = new AtomicInteger();
    private final SessionMemoryAdvisor asesor = mock(SessionMemoryAdvisor.class);

    @ParameterizedTest
    @CsvSource({
        "preparacion, MODEL, model_error, 0, 0",
        "asesor, SERVICE, orchestration_error, 0, 0",
        "refusal, MODEL, refusal, 1, 0",
        "max_tokens, MODEL, truncated, 1, 0",
        "proveedor, MODEL, model_error, 1, 0",
        "timeout, TIMEOUT, timeout, 1, 0",
        "asesor, SERVICE, orchestration_error, 1, 1",
        "proveedor, MODEL, model_error, 2, 1"
    })
    void conservaMotivoDelEventoYCuentaSoloSolicitudesAdmitidas(
            String caso, String codigo, String motivo, int rondas, int herramientas) {
        comprobar(caso, codigo, motivo, rondas, herramientas, motor -> motor, modelo -> modelo);
    }

    /** Reutiliza el recorrido real del formulario con los controles de evaluación o demostración. */
    public void comprobarConMedidor(int rondas, int herramientas, UnaryOperator<MotorTurno> configurar,
                                   UnaryOperator<ChatModel> decorar) {
        comprobar("proveedor", "MODEL", "model_error", rondas, herramientas, configurar, decorar);
    }

    private void comprobar(String caso, String codigo, String motivo, int rondas, int herramientas,
                           UnaryOperator<MotorTurno> configurar, UnaryOperator<ChatModel> decorar) {
        var canal = mock(CanalGrafo.class);
        when(canal.ejecutar(any(), any(), any(), anyLong(), any())).thenAnswer(inv -> {
            OperacionesTurno pasos = inv.getArgument(0);
            pasos.ejecutar("CONTEXT", "");
            pasos.ejecutar("MEMORY", "");
            pasos.ejecutar("SEARCH", "");
            if (herramientas == 1) {
                var primera = pasos.ejecutar("CALL_MODEL", "DATA");
                assertEquals(1, primera.get("round"));
                var pendientes = (List<?>) primera.get("pending");
                String ref = (String) ((Map<?, ?>) pendientes.getFirst()).get("ref");
                pasos.ejecutar("VALIDATE_TOOL", ref);
                assertEquals(1, pasos.ejecutar("EXECUTE_ORDER", ref).get("calls"));
            }
            pasos.ejecutar("CALL_MODEL", "DATA");
            return fail("El modelo no debe producir una respuesta utilizable");
        });
        var servicio = new ServicioEjecucionAgente(copiloto(caso, herramientas, decorar),
                new ControlConcurrenciaConversacion(), reloj, reloj.getZone(), Runnable::run);
        servicio.configurarMotor(configurar.apply(new MotorTurno(admision, canal)));
        var clave = ServicioEjecucionAgente.claveEnvio("hilo", "envio", CONSULTA, HIBRIDA);
        var ejecucion = servicio.formulario("ana", 1L, "hilo", CONSULTA, HIBRIDA, clave);

        assertEquals("FALLIDA", ejecucion.estado());
        assertEquals(rondas, solicitudes.get());
        verify(admision, times(rondas + herramientas)).contadores(anyString(), anyInt(), anyInt());
        verify(asesor, times("preparacion".equals(caso) ? 0 : herramientas + 1)).before(any(), any());
        verify(repo).cerrar(any(), any(), argThat(lote -> lote.size() == 2
                        && ConversacionMemoriaService.EVENTO_TURN_FAILED.equals(lote.getLast().getType())
                        && motivo.equals(lote.getLast().getPayload().get("reason"))),
                eq("FAILED"), eq(codigo), eq(new Contadores(rondas, herramientas)));
    }

    private CopilotoService copiloto(String caso, int herramientas, UnaryOperator<ChatModel> decorar) {
        var memoria = mock(ConversacionMemoriaService.class);
        var ambito = mock(AmbitoTurno.class);
        when(memoria.abrirAmbitoTurno(eq("hilo"), anyString(), eq(HIBRIDA))).thenReturn(ambito);
        when(memoria.advisor()).thenReturn(asesor);
        when(asesor.before(any(), any())).thenAnswer(inv -> {
            if ("asesor".equals(caso) && solicitudes.get() == herramientas) throw new IllegalStateException("memoria");
            return inv.getArgument(0);
        });
        var busqueda = mock(BusquedaConocimientoService.class);
        when(busqueda.buscar(any(), any(), anyInt()))
                .thenReturn(new ResultadosBusqueda(CONSULTA, HIBRIDA, List.of(), List.of()));
        var datos = mock(CopilotoPedidoRepository.class);
        var ejecutor = new EjecutorHerramientas(3);
        ChatModel modelo = new ChatModel() {
            @Override public ToolCallingChatOptions getOptions() { return ToolCallingChatOptions.builder().build(); }
            @Override public ChatResponse call(Prompt prompt) {
                int intento = solicitudes.incrementAndGet();
                verify(admision).contadores(ActividadTurno.identificador(), intento, intento - 1);
                if (intento == 1 && herramientas == 1) {
                    var llamada = new AssistantMessage.ToolCall("pedido", "function", "pedidos_cliente", "{}");
                    var lote = AssistantMessage.builder().content("").toolCalls(List.of(llamada)).build();
                    var uso = mock(Usage.class);
                    when(uso.getPromptTokens()).thenReturn(100);
                    when(uso.getCompletionTokens()).thenReturn(20);
                    return new ChatResponse(List.of(new Generation(lote)), ChatResponseMetadata.builder().usage(uso).build());
                }
                if ("proveedor".equals(caso)) throw new IllegalStateException("proveedor");
                if ("timeout".equals(caso)) throw new RuntimeException(new HttpTimeoutException("proveedor"));
                var categoria = "refusal".equals(caso) ? FinishReasonCategory.FILTERED : FinishReasonCategory.TRUNCATED;
                var meta = ChatGenerationMetadata.builder().finishReason(caso).finishReasonCategory(categoria).build();
                return new ChatResponse(List.of(new Generation(new AssistantMessage("privado"), meta)));
            }
        };
        return new CopilotoService(busqueda,
                ChatClient.builder(decorar.apply(modelo)).defaultOptions(ToolCallingChatOptions.builder()).build(),
                CopilotoProperties.basicas(5, Duration.ofSeconds(30)), reloj, () -> !"preparacion".equals(caso),
                new ClassPathResource("prompts/instrucciones-sistema.txt"), new PedidoHerramientas(datos, ejecutor),
                new ProductoHerramientas(datos, ejecutor), ejecutor, memoria, reloj.getZone());
    }
}
