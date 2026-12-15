package cloud.bigfito.rag.service.ejecucion;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import cloud.bigfito.rag.model.memoria.ExcepcionTurnoEnCurso;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository.Contadores;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository.Titular;
import cloud.bigfito.rag.service.actividad.ServicioEjecucionAgente;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Admision;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.CierreIncierto;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Estado;
import com.mongodb.MongoException;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.EventType;
import org.springframework.ai.session.SessionEvent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AdmisionDurableTests {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZoneOffset.UTC);
    private static final Titular ANA = new Titular("ana", 4L, "hilo");
    private static final String PEDIDO = "¿Dónde está mi pedido WM-0010 y qué política aplica si llega tarde?";
    private static final String CLAVE = ServicioEjecucionAgente.claveEnvio("hilo",
            "18eb9614-982a-47cc-959a-b4229d742a51", PEDIDO, TipoBusqueda.HIBRIDA);
    private final MongoEjecucionRepository repo = mock(MongoEjecucionRepository.class);
    private final AdmisionDurable servicio = new AdmisionDurable(repo, RELOJ);

    @Test
    void duplicadoConCambioDeMotorNoSeConvierteEnPropietario() {
        Admision a = admitir();
        when(repo.porClave(eq(ANA), anyString())).thenReturn(Optional.of(leida(a, Estado.RUNNING, 1, null)));
        var repetida = servicio.admitir("ANA", 4L, "hilo", CLAVE, "java");
        assertThat(repetida.nueva()).isFalse();
        assertThat(repetida.turnId()).isEqualTo(a.turnId());
        assertThatThrownBy(() -> servicio.fallar(repetida, PEDIDO, TipoBusqueda.HIBRIDA, "SERVICE"))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repo).insertar(eq(ANA), same(a), matches("[a-f0-9]{64}"), eq("langgraph"));
        verify(repo, never()).conciliar(any(), any());
    }

    @Test
    void otraClaveActivaBloqueaLaConversacion() {
        Admision a = admitir();
        when(repo.activa(ANA)).thenReturn(Optional.of(leida(a, Estado.RUNNING, 1, null)));
        assertThatThrownBy(() -> servicio.admitir("ana", 4L, "hilo", "otra", "java"))
                .isInstanceOf(ExcepcionTurnoEnCurso.class);
        verify(repo, times(1)).insertar(any(), any(), anyString(), anyString());
    }

    @Test
    void acuseDeInsercionPerdidoSoloAutorizaLaParejaDeIdsOriginal() {
        doAnswer(i -> {
            Admision a = i.getArgument(1);
            when(repo.porClave(eq(ANA), anyString())).thenReturn(Optional.of(leida(a, Estado.RUNNING, 1, null)));
            throw incierto();
        }).when(repo).insertar(any(), any(), anyString(), anyString());
        Admision a = admitir();
        assertThat(a.nueva()).isTrue();
        assertThat(servicio.vigente(a.turnId())).isTrue();
        assertThat(admitir().nueva()).isFalse();
    }

    @Test
    void pedidoDeDosRondasConservaVectorAlRecuperarElCierreSinAcuse() {
        Admision a = admitir();
        servicio.contadores(a.turnId(), 1, 0);
        servicio.contadores(a.turnId(), 1, 1);
        servicio.contadores(a.turnId(), 2, 1);
        doThrow(incierto()).when(repo).cerrar(eq(ANA), same(a), anyList(), eq("FAILED"), eq("VECTOR"),
                eq(new Contadores(2, 1)));
        when(repo.porId(ANA, a.executionId())).thenReturn(Optional.of(leida(a, Estado.FAILED, 2, "VECTOR")));
        var resultado = servicio.fallar(a, PEDIDO, TipoBusqueda.HIBRIDA, "VECTOR");
        assertThat(resultado.motivo()).isEqualTo("VECTOR");
        assertThat(servicio.vigente(a.turnId())).isFalse();
        verify(repo).porId(ANA, a.executionId());
        verify(repo, never()).conciliar(any(), any());
    }

    @Test
    void abortoConfirmadoDeLaMarcaPermiteSeguirPeroResultadoInciertoInvalidaElTurno() {
        Admision a = admitir();
        var lote = cancelacion(a);
        when(repo.porId(ANA, a.executionId())).thenReturn(Optional.of(leida(a, Estado.RUNNING, 1, null)));
        doThrow(new IllegalStateException("aborto")).doThrow(incierto()).when(repo)
                .cerrar(eq(ANA), same(a), eq(lote), eq("CANCELLED"), isNull(), any());
        assertThatThrownBy(() -> servicio.cerrar(a.turnId(), lote, "CANCELLED", null)).hasMessage("aborto");
        assertThat(servicio.vigente(a.turnId())).isTrue();
        assertThatThrownBy(() -> servicio.cerrar(a.turnId(), lote, "CANCELLED", null)).isInstanceOf(CierreIncierto.class);
        verify(repo).conciliar(ANA, a);
        assertThat(servicio.vigente(a.turnId())).isFalse();
    }

    @Test
    void reinicioConservaLaExclusionHastaConfirmarLaInterrupcion() {
        Admision a = admitir();
        var reinicio = new AdmisionDurable(repo, RELOJ);
        var activa = leida(a, Estado.RUNNING, 1, null);
        var conciliando = leida(a, Estado.RECONCILING, 2, null);
        when(repo.porClave(eq(ANA), anyString())).thenReturn(Optional.of(activa));
        when(repo.porId(ANA, a.executionId())).thenReturn(Optional.of(conciliando))
                .thenReturn(Optional.of(leida(a, Estado.FAILED, 3, "INTERRUPTED")));
        var recuperada = reinicio.buscar("ana", 4L, "hilo", CLAVE).orElseThrow();
        assertThat(recuperada.nueva()).isFalse();
        assertThat(recuperada.motivo()).isEqualTo("INTERRUPTED");
        verify(repo).conciliar(ANA, activa);
        verify(repo).cerrar(ANA, conciliando, List.of(), "FAILED", "INTERRUPTED", null);
    }

    private Admision admitir() {
        return servicio.admitir("ana", 4L, "hilo", CLAVE, "langgraph");
    }

    private static Admision leida(Admision a, Estado estado, long version, String motivo) {
        return new Admision(a.executionId(), a.turnId(), "hilo", estado, false, version, a.inicio(), a.limite(),
                estado == Estado.FAILED ? "FAILED" : null, motivo);
    }

    private static MongoException incierto() {
        var error = new MongoException("Acuse perdido");
        error.addLabel(MongoException.UNKNOWN_TRANSACTION_COMMIT_RESULT_LABEL);
        return error;
    }

    private static List<SessionEvent> cancelacion(Admision a) {
        return List.of(SessionEvent.builder().id("question/" + a.turnId()).sessionId("hilo")
                        .timestamp(a.inicio()).message(new UserMessage(PEDIDO)).metadata("turn_id", a.turnId()).build(),
                SessionEvent.builder().id("end/" + a.turnId()).sessionId("hilo").timestamp(a.inicio())
                        .type(EventType.of("TURN_CANCELLED")).metadata("turn_id", a.turnId()).build());
    }
}
