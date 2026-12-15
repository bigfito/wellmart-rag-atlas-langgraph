package cloud.bigfito.rag.aceptacion;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository.Contadores;
import cloud.bigfito.rag.service.actividad.ActividadTurno;
import cloud.bigfito.rag.service.ejecucion.AdmisionDurable;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Admision;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Estado;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import cloud.bigfito.rag.service.orquestacion.canal.CanalGrafo;
import org.junit.jupiter.api.Test;
import org.springframework.ai.session.SessionEvent;
import org.springframework.test.util.ReflectionTestUtils;

import static cloud.bigfito.rag.aceptacion.BancoTurnos.*;
import static cloud.bigfito.rag.model.busqueda.TipoBusqueda.HIBRIDA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class EntradasDurablesTests {
    private final MongoEjecucionRepository repo = mock(MongoEjecucionRepository.class);
    private final AtomicReference<Admision> guardada = new AtomicReference<>();
    private final BancoTurnos banco;
    private final Entrada ana;

    public EntradasDurablesTests() throws Exception {
        banco = new BancoTurnos();
        ana = banco.abrir("ana", 1L);
        doAnswer(inv -> {
            Admision a = inv.getArgument(1);
            assertThat(guardada.compareAndSet(null, a)).isTrue();
            return null;
        }).when(repo).insertar(any(), any(), anyString(), anyString());
        doAnswer(inv -> {
            Admision a = inv.getArgument(1);
            List<SessionEvent> lote = inv.getArgument(2);
            assertThat(lote).extracting(SessionEvent::getId)
                    .containsExactly("question/" + a.turnId(), "end/" + a.turnId());
            String fin = inv.getArgument(3);
            var estado = switch (fin) {
                case "CANCELLED" -> Estado.CANCELLED;
                case "FAILED" -> Estado.FAILED;
                default -> Estado.COMPLETED;
            };
            var cierre = new Admision(a.executionId(), a.turnId(), ana.id(), estado, false,
                    2, a.inicio(), a.limite(), fin, inv.getArgument(4));
            assertThat(guardada.compareAndSet(a, cierre)).isTrue();
            return null;
        }).when(repo).cerrar(any(), any(), anyList(), anyString(), any(), any());
        when(repo.porId(any(), anyString())).thenAnswer(inv -> Optional.ofNullable(guardada.get())
                .filter(a -> a.executionId().equals(inv.getArgument(1))));
        configurar(banco, null);
    }

    private void configurar(BancoTurnos banco, CanalGrafo canal) {
        var admision = new AdmisionDurable(repo, RELOJ);
        ReflectionTestUtils.invokeMethod(banco.sesiones, "configurarAdmision", admision);
        ReflectionTestUtils.invokeMethod(banco.servicio, "configurarMotor", new MotorTurno(admision, canal));
    }

    private void enviar(String ruta, String texto, int estado) throws Exception {
        ana.mvc().perform(post(ruta).session(ana.http()).param("conversacionId", ana.id())
                .param("envioId", ENVIO).param("consulta", texto).param("modo", "hibrida"))
                .andExpect(status().is(estado));
    }

    @Test void formularioLocalYReenvioSseTrasPerderElIndice() throws Exception {
        enviar("/home", "Gracias", 200);
        var fin = guardada.get();
        assertThat(fin.outcome()).isEqualTo("LOCAL");
        assertThat(banco.servicio.buscar(fin.executionId()).resultado()).isNotNull();
        var frio = new BancoTurnos();
        configurar(frio, null);
        when(repo.porClave(any(), anyString())).thenReturn(Optional.of(fin));
        var repetido = frio.servicio.iniciar("ana", 1L, ana.id(), ENVIO, "Gracias", HIBRIDA);
        assertThat(repetido.repetido()).isTrue();
        assertThat(repetido.executionId()).isEqualTo(fin.executionId());
        assertThat(frio.servicio.recuperarDurable("ana", 1L, ana.id(), fin.executionId()).turnId())
                .isEqualTo(fin.turnId());
        assertThat(frio.pendientes).isEmpty();
        assertThat(frio.rondas).isEmpty();
        verify(repo).insertar(any(), any(), anyString(), eq("java"));
        assertThat(ActividadTurno.identificador()).isNull();
    }

    @Test void cancelacionAntesDelTrabajadorNoAbreElModelo() throws Exception {
        enviar("/home/ejecuciones", PEDIDO, 202);
        var ejecucion = banco.servicio.buscar(guardada.get().executionId());
        assertThat(banco.servicio.cancelar(ejecucion)).isTrue();
        banco.pendientes.remove().run();
        assertThat(guardada.get().estado()).isEqualTo(Estado.CANCELLED);
        assertThat(ejecucion.cancelado()).isTrue();
        assertThat(banco.rondas).isEmpty();
        verifyNoInteractions(banco.pedidos);
    }

    @Test void cierreSinConfirmarNoPublicaExitoNiRepiteTrabajo() throws Exception {
        enviar("/home/ejecuciones", "Gracias", 202);
        var id = guardada.get().executionId();
        var e = banco.servicio.buscar(id);
        when(repo.porId(any(), eq(id))).thenReturn(Optional.empty());
        banco.pendientes.remove().run();
        assertThat(e.terminal()).isFalse();
        assertThat(e.resultado()).isNull();
        assertThat(banco.servicio.buscar(id)).isNull();
        verify(repo).cerrar(any(), any(), anyList(), eq("LOCAL"), isNull(), any());
        assertThat(banco.control.intentarAdquirir(ana.id())).isTrue();
        assertThat(ActividadTurno.identificador()).isNull();
    }

    /** También se ejecuta con el servidor Python real en InteropGrafoTests. */
    public void pedidoConGrafo(CanalGrafo canal) throws Exception {
        configurar(banco, canal);
        enviar("/home/ejecuciones", PEDIDO, 202);
        assertThat(guardada.get().estado()).isEqualTo(Estado.RUNNING);
        banco.pendientes.remove().run();
        var fin = guardada.get();
        assertThat(fin.outcome()).isEqualTo("ANSWER");
        var e = banco.servicio.buscar(fin.executionId());
        assertThat(e.resultado().esConFuentes()).isTrue();
        assertThat(banco.rondas).hasSize(2);
        verify(banco.pedidos).pedidoPorFolio("WM-0010", 1L);
        verify(repo).insertar(any(), any(), anyString(), eq("langgraph"));
        verify(repo).preguntar(any(), any(), any());
        verify(repo).cerrar(any(), any(), anyList(), eq("ANSWER"), isNull(), eq(new Contadores(2, 1)));
        assertThat(ActividadTurno.identificador()).isNull();
    }
}
