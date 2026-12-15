package cloud.bigfito.rag.service.memoria;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import cloud.bigfito.rag.config.memoria.MemoriaProperties;
import cloud.bigfito.rag.model.busqueda.ResultadosBusqueda;
import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import cloud.bigfito.rag.model.copiloto.EstadoRespuestaCopiloto;
import cloud.bigfito.rag.model.copiloto.RespuestaCopiloto;
import cloud.bigfito.rag.model.memoria.MotivoFalloTurno;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion;
import cloud.bigfito.rag.service.embeddings.EmbeddingsService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionRepository;
import org.springframework.ai.session.SessionService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AdmisionMemoriaTests {
    private static final Instant AHORA = Instant.parse("2026-12-15T12:00:00Z");
    private static final String CONSULTA = "¿Dónde está mi pedido WM-0010 y qué política aplica si llega tarde?";
    private static final TipoBusqueda TIPO = TipoBusqueda.HIBRIDA;
    private final SessionService delegado = mock(SessionService.class);
    private final ServicioAdmisionEjecucion admision = mock(ServicioAdmisionEjecucion.class);
    private final TurnoMemoriaSessionService sesiones = new TurnoMemoriaSessionService(delegado);
    private final ConversacionMemoriaService memoria = new ConversacionMemoriaService(sesiones,
            mock(SessionRepository.class), mock(EmbeddingsService.class), MemoriaProperties.porOmision(),
            Clock.fixed(AHORA, ZoneOffset.UTC));

    AdmisionMemoriaTests() {
        sesiones.configurarAdmision(admision);
    }

    @Test
    void pedidoEnDosRondasSoloConfirmaUnaPreguntaYUnCierreVerificado() {
        try (var ambito = sesiones.abrirAmbitoTurno("hilo", "turno", "hybrid")) {
            for (int ronda = 1; ronda <= 2; ronda++) {
                sesiones.appendEvent(SessionEvent.builder().id("user-" + ronda).sessionId("hilo")
                        .timestamp(AHORA).message(new UserMessage(CONSULTA)).build());
                var llamada = new AssistantMessage.ToolCall("reqA", "function", "detalle_pedido",
                        "{\"folio\":\"WM-0010\"}");
                AssistantMessage borrador = ronda == 1
                        ? AssistantMessage.builder().content("").toolCalls(List.of(llamada)).build()
                        : new AssistantMessage("Borrador descartado");
                sesiones.appendEvent(SessionEvent.builder().id("draft-" + ronda).sessionId("hilo")
                        .timestamp(AHORA).message(borrador).build());
            }
            assertThat(ambito.seGuardoPregunta()).isTrue();
        }
        ArgumentCaptor<SessionEvent> pregunta = ArgumentCaptor.forClass(SessionEvent.class);
        verify(admision).preguntar(eq("turno"), pregunta.capture());
        assertThat(pregunta.getValue().getId()).isEqualTo("question/turno");
        verifyNoInteractions(delegado);
        doThrow(new IllegalStateException("Compactación")).when(delegado).compact(anyString(), any(), any());
        memoria.registrarRespuestaVerificada("hilo", "turno", true, respuesta(EstadoRespuestaCopiloto.CON_FUENTES),
                AHORA, 0, List.of("detalle_pedido"), ZoneOffset.UTC);
        verificar("turno", "ANSWER", null);
    }

    @Test
    void cierresJavaUsanElMismoCaminoInclusoConLaMarcaLocalDePregunta() {
        var local = respuesta(EstadoRespuestaCopiloto.SIN_INFORMACION);
        doThrow(new IllegalStateException("Compactación")).when(delegado).compact(anyString(), any(), any());
        memoria.registrarTurnoSinModelo("hilo", "local", local, AHORA, 0, ZoneOffset.UTC,
                ConversacionMemoriaService.BusquedaConocimiento.OMITIDA);
        memoria.registrarTurnoSinModelo("hilo", "abstencion", local, AHORA, 0, ZoneOffset.UTC);
        memoria.registrarTurnoSinModelo("hilo", "sin-modelo", respuesta(EstadoRespuestaCopiloto.FALLO_MODELO),
                AHORA, 0, ZoneOffset.UTC);
        memoria.marcarPreguntaCancelada("hilo", "marca", true, CONSULTA, TIPO, AHORA);
        memoria.registrarTurnoFallido("hilo", "fallo", true, CONSULTA, TIPO, MotivoFalloTurno.TIMEOUT,
                List.of(), AHORA, 0, List.of());
        verificar("local", "LOCAL", null);
        verificar("abstencion", "ABSTAIN", null);
        verificar("sin-modelo", "FAILED", "MODEL");
        verificar("marca", "CANCELLED", null);
        verificar("fallo", "FAILED", "TIMEOUT");
    }

    private void verificar(String turno, String outcome, String motivo) {
        verify(admision).cerrar(eq(turno), argThat(lote -> lote.size() == 2
                && lote.getFirst().getId().equals("question/" + turno)
                && lote.getLast().getId().equals("end/" + turno)), eq(outcome), eq(motivo));
        verify(delegado, never()).appendEvents(anyString(), anyList(), anyLong());
    }

    private static RespuestaCopiloto respuesta(EstadoRespuestaCopiloto estado) {
        return new RespuestaCopiloto(estado, CONSULTA, TIPO, AHORA, List.of(), List.of(), List.of(),
                "Consulta atendida", null, List.of(), List.of(),
                new ResultadosBusqueda(CONSULTA, TIPO, List.of(), List.of()));
    }
}
