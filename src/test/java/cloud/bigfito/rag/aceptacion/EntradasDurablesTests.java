package cloud.bigfito.rag.aceptacion;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import cloud.bigfito.rag.controller.conversacion.ConversacionController;
import cloud.bigfito.rag.model.conversacion.FormularioConsulta;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository.Contadores;
import cloud.bigfito.rag.service.actividad.ActividadTurno;
import cloud.bigfito.rag.service.ejecucion.AdmisionDurable;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Admision;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.CierreIncierto;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Estado;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import cloud.bigfito.rag.service.orquestacion.canal.CanalGrafo;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.EventType;
import org.springframework.ai.session.SessionEvent;
import org.springframework.test.util.ReflectionTestUtils;

import static cloud.bigfito.rag.aceptacion.BancoTurnos.*;
import static cloud.bigfito.rag.model.busqueda.TipoBusqueda.HIBRIDA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    private Admision reservaInterrumpida() {
        var inicio = RELOJ.instant();
        return new Admision("ejecucion", "turno", ana.id(), Estado.FAILED, false, 3L,
                inicio, inicio.plusSeconds(90), "FAILED", "INTERRUPTED");
    }

    @Test void reservaInterrumpidaSinPreguntaPermiteReintentoVoluntarioConYSinIndice() throws Exception {
        var fin = reservaInterrumpida();
        when(repo.porClave(any(), anyString())).thenReturn(Optional.of(fin));
        String texto = "  " + PEDIDO + "  ";
        String anterior = ENVIO;
        for (int intento = 0; intento < 3; intento++) {
            if (intento == 2) {
                ReflectionTestUtils.invokeMethod(banco.servicio, "retirar", banco.servicio.buscar(fin.executionId()));
            }
            var modelo = ana.mvc().perform(post("/home").session(ana.http()).param("conversacionId", ana.id())
                            .param("envioId", ENVIO).param("consulta", texto).param("modo", "texto"))
                    .andExpect(status().isOk())
                    .andExpect(model().attribute("conversacionActivaId", ana.id()))
                    .andExpect(model().attribute("formulario", new FormularioConsulta(texto, "texto")))
                    .andExpect(model().attribute("turnos", List.of()))
                    .andExpect(model().attributeDoesNotExist("avisoConcurrencia", "errorConexion", "vista"))
                    .andReturn().getModelAndView().getModel();
            assertThat((String) modelo.get("errorSistema")).contains("interrumpió");
            String nuevo = (String) modelo.get("envioId");
            assertThat(UUID.fromString(nuevo).toString()).isNotIn(ENVIO, anterior);
            anterior = nuevo;
        }
        verify(repo, times(2)).porClave(any(), anyString());
        verify(repo, never()).insertar(any(), any(), anyString(), anyString());
        assertThat(banco.sesiones.getEvents(ana.id(), EventFilter.all())).isEmpty();
        assertThat(banco.rondas).isEmpty();
        assertThat(banco.pendientes).isEmpty();
    }

    @Test void chatRecuperaInterrupcionSinPreguntaConYSinIndiceSinGenerarOtroTurno() throws Exception {
        var fin = reservaInterrumpida();
        guardada.set(fin);
        when(repo.porClave(any(), anyString())).thenReturn(Optional.of(fin));
        for (int intento = 0; intento < 2; intento++) {
            ana.mvc().perform(post("/home/ejecuciones").session(ana.http()).param("conversacionId", ana.id())
                            .param("envioId", ENVIO).param("consulta", PEDIDO).param("modo", "hibrida"))
                    .andExpect(status().isAccepted())
                    .andExpect(jsonPath("$.executionId").value(fin.executionId()))
                    .andExpect(jsonPath("$.envioId").value(ENVIO))
                    .andExpect(jsonPath("$.repetido").value(true))
                    .andExpect(jsonPath("$.estado").value("FALLIDA"))
                    .andExpect(jsonPath("$.motivo").doesNotExist());
            if (intento == 1) {
                ReflectionTestUtils.invokeMethod(banco.servicio, "retirar", banco.servicio.buscar(fin.executionId()));
            }
            ana.mvc().perform(get("/home/ejecuciones/{id}", fin.executionId()).session(ana.http())
                            .param("conversacionId", ana.id()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.executionId").value(fin.executionId()))
                    .andExpect(jsonPath("$.conversationId").value(ana.id()))
                    .andExpect(jsonPath("$.estado").value("FALLIDA"))
                    .andExpect(jsonPath("$.motivo").value("INTERRUMPIDA_SIN_PREGUNTA"))
                    .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("interrumpió")))
                    .andExpect(jsonPath("$.turno").doesNotExist())
                    .andExpect(jsonPath("$.consulta").doesNotExist());
        }
        verify(repo).porClave(any(), anyString());
        verify(repo).porId(any(), eq(fin.executionId()));
        verify(repo, never()).insertar(any(), any(), anyString(), anyString());
        assertThat(banco.sesiones.getEvents(ana.id(), EventFilter.all())).isEmpty();
        assertThat(banco.rondas).isEmpty();
        assertThat(banco.pendientes).isEmpty();
    }

    @Test void chatNoOfreceOtroEnvioPorUnFalloDurableDistintoSinVista() throws Exception {
        var inicio = RELOJ.instant();
        guardada.set(new Admision("ejecucion", "turno", ana.id(), Estado.FAILED, false, 2L,
                inicio, inicio.plusSeconds(90), "FAILED", "SERVICE"));
        ana.mvc().perform(get("/home/ejecuciones/ejecucion").session(ana.http()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("FALLIDA"))
                .andExpect(jsonPath("$.motivo").doesNotExist())
                .andExpect(jsonPath("$.mensaje").doesNotExist());
    }

    @Test void chatRecuperaLaPreguntaYElFalloSiLaInterrupcionTieneHistorial() throws Exception {
        var fin = reservaInterrumpida();
        guardada.set(fin);
        banco.repo.appendEvent(SessionEvent.builder().id("question/" + fin.turnId()).sessionId(ana.id())
                .timestamp(fin.inicio()).message(new UserMessage(PEDIDO))
                .metadata("turn_id", fin.turnId()).metadata("search_type", "hybrid").build());
        banco.repo.appendEvent(SessionEvent.builder().id("end/" + fin.turnId()).sessionId(ana.id())
                .timestamp(fin.limite()).type(EventType.of("TURN_FAILED"))
                .metadata("turn_id", fin.turnId()).metadata("search_type", "hybrid")
                .payload("reason", "orchestration_error").build());
        ana.mvc().perform(get("/home/ejecuciones/{id}", fin.executionId()).session(ana.http()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("FALLIDA"))
                .andExpect(jsonPath("$.turno.consulta").value(PEDIDO))
                .andExpect(jsonPath("$.turno.estado").value("FALLO_MODELO"))
                .andExpect(jsonPath("$.motivo").doesNotExist())
                .andExpect(jsonPath("$.mensaje").doesNotExist());
        assertThat(banco.sesiones.getEvents(ana.id(), EventFilter.all())).extracting(SessionEvent::getId)
                .containsExactly("question/" + fin.turnId(), "end/" + fin.turnId());
        assertThat(banco.rondas).isEmpty();
        assertThat(banco.pendientes).isEmpty();
    }

    @Test void desconectarNoDesplazaAlPropietarioNiCierraSiNoSePuedeConfirmarLaReserva() throws Exception {
        var admision = new AdmisionDurable(repo, RELOJ);
        ReflectionTestUtils.invokeMethod(banco.servicio, "configurarMotor", new MotorTurno(admision, null));
        var a = admision.admitir("ana", 1L, ana.id(), ENVIO, "java");
        when(repo.activa(any())).thenReturn(Optional.of(a)).thenThrow(new CierreIncierto(null));
        for (int intento = 0; intento < 2; intento++) {
            ana.mvc().perform(post("/home/desconectar").session(ana.http()).param("conversacionId", ana.id()))
                    .andExpect(status().isConflict());
            assertThat(ana.http().getAttribute(ConversacionController.CONVERSACION_SESION)).isEqualTo(ana.id());
        }
        assertThat(admision.vigente(a.turnId())).isTrue();
        assertThat(banco.rondas).isEmpty();
        assertThat(banco.memoria.estaCerrada(ana.id())).isFalse();
        verify(repo, never()).conciliar(any(), any());
        verify(repo, never()).cerrar(any(), any(), anyList(), anyString(), any(), any());
    }

    @Test void desconectarAlVencerConPreguntaConciliaUnaSolaVezAntesDeLaDespedida() throws Exception {
        Clock reloj = mock(Clock.class);
        when(reloj.instant()).thenReturn(RELOJ.instant());
        var admision = new AdmisionDurable(repo, reloj);
        ReflectionTestUtils.invokeMethod(banco.servicio, "configurarMotor", new MotorTurno(admision, null));
        var titular = new MongoEjecucionRepository.Titular("ana", 1L, ana.id());
        when(repo.activa(titular)).thenAnswer(i -> Optional.ofNullable(guardada.get()).filter(Admision::activa));
        var a = admision.admitir("ana", 1L, ana.id(), ENVIO, "java");
        var pregunta = SessionEvent.builder().id("question/" + a.turnId()).sessionId(ana.id()).timestamp(a.inicio())
                .message(new UserMessage(PEDIDO)).metadata("turn_id", a.turnId()).metadata("search_type", "hybrid").build();
        doAnswer(i -> {
            banco.repo.appendEvent(pregunta);
            return null;
        }).when(repo).preguntar(titular, a, pregunta);
        admision.preguntar(a.turnId(), pregunta);
        var pendiente = new Admision(a.executionId(), a.turnId(), ana.id(), Estado.RECONCILING, false,
                2L, a.inicio(), a.limite(), null, null);
        doAnswer(i -> {
            assertThat(guardada.compareAndSet(a, pendiente)).isTrue();
            return null;
        }).when(repo).conciliar(titular, a);
        var fallo = SessionEvent.builder().id("end/" + a.turnId()).sessionId(ana.id()).timestamp(a.limite())
                .type(EventType.of("TURN_FAILED")).metadata("turn_id", a.turnId()).metadata("search_type", "hybrid")
                .payload("reason", "orchestration_error").build();
        doAnswer(i -> {
            assertThat(banco.memoria.estaCerrada(ana.id())).isFalse();
            banco.repo.appendEvent(fallo);
            assertThat(guardada.compareAndSet(pendiente, new Admision(a.executionId(), a.turnId(), ana.id(),
                    Estado.FAILED, false, 3L, a.inicio(), a.limite(), "FAILED", "INTERRUPTED"))).isTrue();
            return null;
        }).when(repo).cerrar(titular, pendiente, List.of(), "FAILED", "INTERRUPTED", null);
        when(reloj.instant()).thenReturn(a.limite());
        assertThatThrownBy(() -> admision.cerrar(a.turnId(), List.of(pregunta, fallo), "FAILED", "TIMEOUT"))
                .isInstanceOf(CierreIncierto.class);
        assertThat(guardada.get()).isEqualTo(pendiente);
        banco.proveedor = prompt -> {
            assertThat(guardada.get().activa()).isFalse();
            return respuesta(new AssistantMessage("Hasta pronto."), "stop");
        };
        // BancoTurnos resuelve todas las vistas sin escribir la respuesta HTTP.
        var resultado = ana.mvc().perform(post("/home/desconectar").session(ana.http()).param("conversacionId", ana.id()))
                .andReturn();
        assertThat(resultado.getModelAndView().getViewName()).isEqualTo("redirect:/home");
        assertThat(repo.activa(titular)).isEmpty();
        verify(repo).cerrar(titular, pendiente, List.of(), "FAILED", "INTERRUPTED", null);
        assertThat(banco.sesiones.getEvents(ana.id(), EventFilter.all())).extracting(e -> e.getType().name())
                .containsExactly("MESSAGE", "TURN_FAILED", "AGENT_DISCONNECTED");
        assertThat(ana.http().getAttribute(ConversacionController.CONVERSACION_SESION)).isNull();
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
