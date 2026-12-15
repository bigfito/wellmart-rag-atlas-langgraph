package cloud.bigfito.rag.aceptacion;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import cloud.bigfito.rag.model.memoria.ExcepcionTurnoEnCurso;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository.Contadores;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository.Titular;
import cloud.bigfito.rag.service.actividad.ServicioEjecucionAgente;
import cloud.bigfito.rag.service.ejecucion.AdmisionDurable;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Admision;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.CierreIncierto;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Estado;
import com.mongodb.MongoException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.SessionEvent;

import static cloud.bigfito.rag.aceptacion.BancoTurnos.ENVIO;
import static cloud.bigfito.rag.aceptacion.BancoTurnos.PEDIDO;
import static cloud.bigfito.rag.aceptacion.BancoTurnos.RELOJ;
import static cloud.bigfito.rag.model.busqueda.TipoBusqueda.HIBRIDA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Prueba la decisión de Java ante lecturas y errores del puerto de persistencia. */
class AdmisionTurnoTests {
    private static final Titular ANA = new Titular("ana", 1L, "hilo-a");
    private static final String CLAVE = ServicioEjecucionAgente.claveEnvio(ANA.sesion(), ENVIO, PEDIDO, HIBRIDA);
    private final MongoEjecucionRepository repo = mock(MongoEjecucionRepository.class);
    private final AdmisionDurable servicio = new AdmisionDurable(repo, RELOJ);

    @Test
    void i2I7InsercionSinAcuseReleeLaMismaClaveYSoloElPropietarioInicia() {
        var persistida = new AtomicReference<Admision>();
        var huella = new AtomicReference<String>();
        doAnswer(inv -> {
            Admision nueva = inv.getArgument(1);
            huella.set(inv.getArgument(2));
            persistida.set(lectura(nueva, Estado.RUNNING, 1, null));
            throw new IllegalStateException("acuse de inserción perdido");
        }).when(repo).insertar(eq(ANA), any(), anyString(), eq("langgraph"));
        when(repo.porClave(eq(ANA), anyString())).thenAnswer(inv ->
                inv.getArgument(1, String.class).equals(huella.get())
                        ? Optional.ofNullable(persistida.get()) : Optional.empty());
        var propia = admitir(servicio, CLAVE, "langgraph");
        assertThat(propia.nueva()).isTrue();
        assertThat(servicio.vigente(propia.turnId())).isTrue();
        assertThat(huella.get()).matches("[0-9a-f]{64}");
        var repetida = admitir(servicio, CLAVE, "java");
        assertThat(repetida.nueva()).isFalse();
        assertThat(repetida.turnId()).isEqualTo(propia.turnId());
        when(repo.activa(ANA)).thenReturn(Optional.of(repetida));
        assertThatThrownBy(() -> admitir(servicio, CLAVE + "-otra", "java"))
                .isInstanceOf(ExcepcionTurnoEnCurso.class);
        verify(repo).insertar(eq(ANA), any(), anyString(), anyString());
        verify(repo, never()).conciliar(any(), any());
        verify(repo, never()).preguntar(any(), any(), any());
    }

    @Test
    void i4I7AlSegundo85SeImpideOtraPreguntaYSeReservaElCierreDeFallo() {
        Clock reloj = mock(Clock.class);
        when(reloj.instant()).thenReturn(RELOJ.instant());
        var admision = new AdmisionDurable(repo, reloj);
        var a = admitir(admision, CLAVE, "langgraph");
        assertThat(a.limite()).isEqualTo(RELOJ.instant().plusSeconds(90));
        when(reloj.instant()).thenReturn(RELOJ.instant().plusMillis(84999));
        assertThat(admision.vigente(a.turnId())).isTrue();
        when(reloj.instant()).thenReturn(RELOJ.instant().plusSeconds(85));
        assertThat(admision.vigente(a.turnId())).isFalse();
        assertThatThrownBy(() -> admision.preguntar(a.turnId(), pregunta(a))).isInstanceOf(IllegalStateException.class);
        verify(repo, never()).preguntar(any(), any(), any());
        var fin = admision.fallar(a, PEDIDO, HIBRIDA, "TIMEOUT");
        assertThat(fin.estado()).isEqualTo(Estado.FAILED);
        var lote = capturarLote();
        verify(repo).cerrar(eq(ANA), eq(a), lote.capture(), eq("FAILED"), eq("TIMEOUT"), eq(new Contadores(0, 0)));
        assertThat(lote.getValue()).extracting(SessionEvent::getId)
                .containsExactly("question/" + a.turnId(), "end/" + a.turnId());
        assertThat(lote.getValue().getLast().getPayload()).containsEntry("reason", "timeout");
    }

    @Test
    void i7I9CierreConfirmadoSinAcuseSeRecuperaTrasCambiarAMotorJava() {
        var a = admitir(servicio, CLAVE, "langgraph");
        servicio.contadores(a.turnId(), 2, 1);
        var lote = respuesta(a);
        var resultado = lectura(a, Estado.COMPLETED, 2, "ANSWER");
        doThrow(incierto()).when(repo).cerrar(eq(ANA), eq(a), eq(lote), eq("ANSWER"), isNull(), any());
        when(repo.porId(ANA, a.executionId())).thenReturn(Optional.of(resultado));
        servicio.cerrar(a.turnId(), lote, "ANSWER", null);
        assertThat(servicio.vigente(a.turnId())).isFalse();
        var huella = ArgumentCaptor.forClass(String.class);
        verify(repo).insertar(eq(ANA), eq(a), huella.capture(), eq("langgraph"));
        when(repo.porClave(ANA, huella.getValue())).thenReturn(Optional.of(resultado));
        var reinicio = new AdmisionDurable(repo, RELOJ);
        assertThat(admitir(reinicio, CLAVE, "java")).isEqualTo(resultado);
        var nueva = admitir(reinicio, CLAVE + "-otra", "java");
        assertThat(nueva.turnId()).isNotEqualTo(a.turnId());
        assertThat(reinicio.vigente(nueva.turnId())).isTrue();
        verify(repo).insertar(eq(ANA), eq(nueva), anyString(), eq("java"));
        verify(repo).cerrar(ANA, a, lote, "ANSWER", null, new Contadores(2, 1));
        verify(repo, never()).conciliar(any(), any());
    }

    @Test
    void i7UnCommitDesconocidoSinTerminalExigeConciliarYRetiraElPermiso() {
        var a = admitir(servicio, CLAVE, "langgraph");
        when(repo.porId(ANA, a.executionId())).thenReturn(Optional.of(lectura(a, Estado.RUNNING, 1, null)));
        doThrow(incierto()).when(repo).cerrar(any(), any(), any(), anyString(), isNull(), any());
        assertThatThrownBy(() -> servicio.cerrar(a.turnId(), respuesta(a), "ANSWER", null))
                .isInstanceOf(CierreIncierto.class);
        assertThat(servicio.vigente(a.turnId())).isFalse();
        assertThatThrownBy(() -> servicio.fallar(a, PEDIDO, HIBRIDA, "TRANSPORT"))
                .isInstanceOf(IllegalStateException.class);
        verify(repo).conciliar(ANA, a);
        verify(repo).cerrar(any(), any(), any(), anyString(), any(), any());
    }

    private static Admision admitir(AdmisionDurable servicio, String clave, String motor) {
        return servicio.admitir(ANA.operador(), ANA.clienteId(), ANA.sesion(), clave, motor);
    }

    private static Admision lectura(Admision a, Estado estado, long version, String outcome) {
        return new Admision(a.executionId(), a.turnId(), a.conversacionId(), estado, false, version,
                a.inicio(), a.limite(), outcome, null);
    }

    private static MongoException incierto() {
        var fallo = new MongoException("sin confirmación");
        fallo.addLabel(MongoException.UNKNOWN_TRANSACTION_COMMIT_RESULT_LABEL);
        return fallo;
    }

    private static SessionEvent pregunta(Admision a) {
        return SessionEvent.builder().id("question/" + a.turnId()).sessionId(a.conversacionId())
                .timestamp(a.inicio()).metadata("turn_id", a.turnId()).message(new UserMessage(PEDIDO)).build();
    }

    private static List<SessionEvent> respuesta(Admision a) {
        var fin = SessionEvent.builder().id("end/" + a.turnId()).sessionId(a.conversacionId())
                .timestamp(a.inicio()).metadata("turn_id", a.turnId())
                .message(new AssistantMessage("El pedido está enviado.")).build();
        return List.of(pregunta(a), fin);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static ArgumentCaptor<List<SessionEvent>> capturarLote() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(List.class);
    }
}
