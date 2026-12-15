package cloud.bigfito.rag.aceptacion;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import cloud.bigfito.rag.aceptacion.BancoTurnos.Entrada;
import cloud.bigfito.rag.controller.cliente.ClienteController;
import cloud.bigfito.rag.model.conversacion.VistaTurno;
import cloud.bigfito.rag.model.copiloto.RespuestaCopiloto;
import cloud.bigfito.rag.service.actividad.ActividadTurno;
import cloud.bigfito.rag.service.actividad.EventoAgente;
import cloud.bigfito.rag.service.actividad.NotificadorActividad;
import cloud.bigfito.rag.service.actividad.ServicioEjecucionAgente.Ejecucion;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.SessionEvent;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static cloud.bigfito.rag.aceptacion.BancoTurnos.ENVIO;
import static cloud.bigfito.rag.aceptacion.BancoTurnos.PEDIDO;
import static cloud.bigfito.rag.aceptacion.BancoTurnos.ZONA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EntradasTurnoTests {
    private static final String SSE = "/home/ejecuciones";
    private BancoTurnos banco;
    private Entrada ana;

    @BeforeEach
    void preparar() throws Exception {
        banco = new BancoTurnos();
        ana = banco.abrir("ana", 1L);
    }

    @Test
    void i5SinFolioSePideAclaracionSinConsultarPedidos() throws Exception {
        var vista = formulario(ana, "¿Dónde está mi pedido y qué política aplica si llega tarde?", ENVIO);
        assertThat(vista.respuestaDirecta()).singleElement()
                .satisfies(frase -> assertThat(frase.texto()).contains("folio", "WM-"));
        assertThat(banco.rondas).isEmpty();
        verifyNoInteractions(banco.pedidos);
    }

    @Test
    void i1I5MismoHiloYEnvioEnDosConversacionesNoMezclaPedidosNiOperadores() throws Exception {
        var otra = banco.abrir("luz", 2L);
        var vista = formulario(ana, PEDIDO, ENVIO);
        assertThat(vista.esConFuentes()).isTrue();
        assertThat(banco.memoria.pedidoDelUltimoTurno(ana.id(), 1L)).contains("WM-0010");
        assertThat(banco.memoria.pedidoDelUltimoTurno(ana.id(), 2L)).isEmpty();
        sinActividadResidual();

        var propio = iniciar(ana, PEDIDO, ENVIO, true);
        var ajeno = iniciar(otra, PEDIDO, ENVIO, false);
        assertThat(ajeno.executionId()).isNotEqualTo(propio.executionId());
        assertThat(ajeno.turnId()).isNotEqualTo(propio.turnId());
        assertThat(ajeno.operador()).isEqualTo("luz");
        assertThat(ajeno.clienteId()).isEqualTo(2L);
        banco.pendientes.remove().run();
        sinActividadResidual();
        terminal(ajeno, "AGENT_COMPLETED");
        assertThat(ajeno.resultado().mensaje()).isEqualTo(RespuestaCopiloto.AVISO_PRIVACIDAD_PEDIDOS);
        assertThat(ajeno.resultado().respuestaDirecta()).isEmpty();
        assertThat(banco.memoria.pedidoDelUltimoTurno(otra.id(), 2L)).isEmpty();
        assertThat(banco.rondas).extracting(BancoTurnos.Ronda::turno)
                .containsExactly(propio.turnId(), propio.turnId(), ajeno.turnId(), ajeno.turnId());
        comprobarRondas(propio, true);
        comprobarRondas(ajeno, false);
        verify(banco.pedidos).pedidoPorFolio("WM-0010", 1L);
        verify(banco.pedidos).pedidoPorFolio("WM-0010", 2L);
        verifyNoMoreInteractions(banco.pedidos);
    }

    @Test
    void i1I8LaIdentidadDelPostNoConcedeLecturaNiCancelacion() throws Exception {
        var otra = banco.abrir("luz", 1L);
        var turno = iniciar(ana, PEDIDO, ENVIO, false);
        String ruta = SSE + "/" + turno.executionId();
        otra.mvc().perform(get(ruta).session(ana.http())).andExpect(status().isForbidden());
        otra.mvc().perform(get(ruta + "/eventos").session(ana.http()).accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isForbidden());
        otra.mvc().perform(post(ruta + "/cancelacion").session(ana.http())).andExpect(status().isForbidden());
        ana.http().setAttribute(ClienteController.CLIENTE_SESION, 2L);
        ana.mvc().perform(get(ruta).session(ana.http())).andExpect(status().isConflict())
                .andExpect(jsonPath("$.turno").doesNotExist());
        ana.mvc().perform(post(ruta + "/cancelacion").session(ana.http())).andExpect(status().isConflict());
        assertThat(turno.terminal()).isFalse();
        ana.http().setAttribute(ClienteController.CLIENTE_SESION, 1L);
        banco.pendientes.remove().run();
        terminal(turno, "AGENT_COMPLETED");
        verify(banco.pedidos).pedidoPorFolio("WM-0010", 1L);
        verifyNoMoreInteractions(banco.pedidos);
    }

    @Test
    void i2UnSoloTrabajoInclusoConReenviosCruzadosYCompetidores() throws Exception {
        var turno = iniciar(ana, PEDIDO, ENVIO, false);
        assertThat(iniciar(ana, "  " + PEDIDO + " ", ENVIO, true)).isSameAs(turno);
        ana.mvc().perform(envio(ana, "/home", PEDIDO, ENVIO)).andExpect(status().isConflict());
        ana.mvc().perform(envio(ana, SSE, PEDIDO, UUID.randomUUID().toString()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("turno_en_curso"));
        ana.mvc().perform(envio(ana, SSE, "Otra consulta", ENVIO)).andExpect(status().isConflict());
        assertThat(banco.pendientes).hasSize(1);
        assertThat(eventos()).isEmpty();
        banco.pendientes.remove().run();
        terminal(turno, "AGENT_COMPLETED");
        assertThat(formulario(ana, PEDIDO, ENVIO)).isEqualTo(turno.resultado());
        assertThat(iniciar(ana, PEDIDO, ENVIO, true).executionId()).isEqualTo(turno.executionId());
        assertThat(banco.pendientes).isEmpty();
        assertThat(banco.memoria.listarTurnosDeConversacion(ana.id(), ZONA)).hasSize(1);
        assertThat(banco.memoria.eventosOriginalesDeConversacion(ana.id())).hasSize(2)
                .allMatch(e -> turno.turnId().equals(e.getMetadata().get("turn_id")));
        comprobarRondas(turno, true);
        verify(banco.pedidos).pedidoPorFolio("WM-0010", 1L);
        verifyNoMoreInteractions(banco.pedidos);
    }

    @Test
    void i3CancelacionAntesDeLaPreguntaYTrabajadorViejoNoLiberaAlSiguiente() throws Exception {
        var turno = iniciar(ana, PEDIDO, ENVIO, false);
        cancelar(turno);
        cancelar(turno);
        terminal(turno, "AGENT_CANCELLED");
        var nuevo = iniciar(ana, "Gracias", UUID.randomUUID().toString(), false);
        banco.pendientes.remove().run();
        assertThat(banco.control.estaEnCurso(ana.id())).isTrue();
        comprobarMarca(turno);
        assertThat(banco.rondas).isEmpty();
        banco.pendientes.remove().run();
        terminal(nuevo, "AGENT_COMPLETED");
        assertThat(banco.memoria.listarTurnosDeConversacion(ana.id(), ZONA))
                .extracting(VistaTurno::consulta).containsExactly(PEDIDO, "Gracias");
    }

    @Test
    void i3CancelacionConPreguntaPersistidaDescartaBorradorTardio() throws Exception {
        var dentro = new CountDownLatch(1);
        var soltar = new CountDownLatch(1);
        banco.proveedor = prompt -> {
            if (prompt.getInstructions().getLast() instanceof ToolResponseMessage) {
                dentro.countDown();
                esperar(soltar);
            }
            return BancoTurnos.pedido(prompt);
        };
        var turno = iniciar(ana, PEDIDO, ENVIO, false);
        var trabajo = new FutureTask<>(banco.pendientes.remove(), null);
        Thread.startVirtualThread(trabajo);
        try {
            esperar(dentro);
            assertThat(banco.memoria.eventosOriginalesDeConversacion(ana.id())).hasSize(1);
            cancelar(turno);
        } finally {
            soltar.countDown();
            trabajo.get(10, TimeUnit.SECONDS);
        }
        comprobarMarca(turno);
        terminal(turno, "AGENT_CANCELLED");
        assertThat(turno.resultado()).isNull();
        assertThat(banco.rondas).hasSize(2);
        verify(banco.pedidos).pedidoPorFolio("WM-0010", 1L);
        verifyNoMoreInteractions(banco.pedidos);
    }

    @Test
    void i3I4DosPestanasRecuperanElSufijoYCancelarDespuesNoReescribe() throws Exception {
        var turno = iniciar(ana, PEDIDO, ENVIO, false);
        var dentro = new CountDownLatch(1);
        var soltar = new CountDownLatch(1);
        banco.proveedor = prompt -> {
            dentro.countDown();
            esperar(soltar);
            return BancoTurnos.pedido(prompt);
        };
        var trabajo = new FutureTask<>(banco.pendientes.remove(), null);
        Thread.startVirtualThread(trabajo);
        MvcResult a;
        MvcResult b;
        int cursor;
        try {
            esperar(dentro);
            cursor = turno.desde(0).size();
            assertThat(cursor).isGreaterThan(1);
            banco.servicio.simularCorte(turno);
            a = reconectar(turno, cursor);
            b = reconectar(turno, cursor - 1);
        } finally {
            soltar.countDown();
            trabajo.get(10, TimeUnit.SECONDS);
        }
        var publicados = turno.desde(0);
        terminal(turno, "AGENT_COMPLETED");
        assertThat(publicados).extracting(EventoAgente::eventType)
                .endsWith("RESPONSE_COMPLETED", "AGENT_COMPLETED");
        comprobarEntrega(a, publicados, cursor);
        comprobarEntrega(b, publicados, cursor - 1);
        ana.mvc().perform(post(SSE + "/{id}/cancelacion", turno.executionId()).session(ana.http()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("ya_terminada"));
        assertThat(turno.desde(0)).isEqualTo(publicados);
        assertThat(banco.memoria.pedidoDelUltimoTurno(ana.id(), 1L)).contains("WM-0010");
        assertThat(eventos()).noneMatch(e -> "TURN_CANCELLED".equals(e.getType().toString()));
    }

    @Test
    void i4I9TimeoutNoRelanzaElModeloYUnEnvioNuevoPuedeContinuar() throws Exception {
        banco.proveedor = prompt -> { throw new IllegalStateException(new TimeoutException("demora sintética")); };
        var fallo = iniciar(ana, PEDIDO, ENVIO, false);
        banco.pendientes.remove().run();
        terminal(fallo, "AGENT_FAILED");
        sinActividadResidual();
        assertThat(eventos()).hasSize(2);
        assertThat(eventos().getLast().getType().toString()).isEqualTo("TURN_FAILED");
        assertThat(eventos().getLast().getPayload()).containsEntry("reason", "timeout");
        assertThat(iniciar(ana, PEDIDO, ENVIO, true).executionId()).isEqualTo(fallo.executionId());
        assertThat(banco.rondas).hasSize(1);
        assertThat(banco.pendientes).isEmpty();
        verifyNoInteractions(banco.pedidos);
        banco.proveedor = BancoTurnos::pedido;
        var nuevo = iniciar(ana, PEDIDO, UUID.randomUUID().toString(), false);
        banco.pendientes.remove().run();
        terminal(nuevo, "AGENT_COMPLETED");
        assertThat(nuevo.resultado().esConFuentes()).isTrue();
        assertThat(banco.rondas).hasSize(3);
        assertThat(banco.memoria.listarTurnosDeConversacion(ana.id(), ZONA)).hasSize(2);
    }

    private MockHttpServletRequestBuilder envio(Entrada e, String ruta, String texto, String envio) {
        return post(ruta).session(e.http()).param("conversacionId", e.id()).param("envioId", envio)
                .param("consulta", texto).param("modo", "hibrida").param("operador", "intruso").param("clienteId", "99");
    }

    private VistaTurno formulario(Entrada e, String texto, String envio) throws Exception {
        var resultado = e.mvc().perform(envio(e, "/home", texto, envio)).andExpect(status().isOk()).andReturn();
        return (VistaTurno) resultado.getModelAndView().getModel().get("vista");
    }

    private Ejecucion iniciar(Entrada e, String texto, String envio, boolean repetido) throws Exception {
        var resultado = e.mvc().perform(envio(e, SSE, texto, envio)).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.repetido").value(repetido))
                .andExpect(jsonPath("$.conversationId").value(e.id())).andReturn();
        String id = new ObjectMapper().readTree(resultado.getResponse().getContentAsString()).get("executionId").asText();
        return banco.servicio.buscar(id);
    }

    private void cancelar(Ejecucion turno) throws Exception {
        ana.mvc().perform(post(SSE + "/{id}/cancelacion", turno.executionId()).session(ana.http()))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.estado").value("CANCELADA"));
    }

    private MvcResult reconectar(Ejecucion turno, int ultimo) throws Exception {
        return ana.mvc().perform(get(SSE + "/{id}/eventos", turno.executionId()).session(ana.http())
                        .header("Last-Event-ID", Integer.toString(ultimo)).accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(request().asyncStarted()).andReturn();
    }

    private void comprobarEntrega(MvcResult canal, List<EventoAgente> eventos, int cursor) throws Exception {
        canal.getAsyncResult(5000);
        ana.mvc().perform(asyncDispatch(canal)).andExpect(status().isOk());
        String cuerpo = canal.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(cuerpo.lines().filter(l -> l.startsWith("data:")).map(l -> l.substring(l.startsWith("data: ") ? 6 : 5)).toList())
                .containsExactlyElementsOf(eventos.stream().skip(cursor).map(EventoAgente::json).toList());
    }

    private void comprobarMarca(Ejecucion turno) {
        var mensajes = banco.memoria.eventosOriginalesDeConversacion(ana.id());
        assertThat(mensajes).singleElement().satisfies(e -> {
            assertThat(e.getMessage()).isInstanceOf(UserMessage.class);
            assertThat(e.getMessage().getText()).isEqualTo(PEDIDO);
        });
        assertThat(eventos()).allMatch(e -> turno.turnId().equals(e.getMetadata().get("turn_id")))
                .filteredOn(e -> !e.hasMessage()).singleElement()
                .satisfies(e -> assertThat(e.getType().toString()).isEqualTo("TURN_CANCELLED"));
    }

    private List<SessionEvent> eventos() {
        return banco.sesiones.getEvents(ana.id(), EventFilter.all());
    }

    private void comprobarRondas(Ejecucion turno, boolean autorizado) {
        var rondas = banco.rondas.stream().filter(r -> turno.turnId().equals(r.turno())).toList();
        assertThat(rondas).hasSize(2);
        for (var ronda : rondas) {
            assertThat(ronda.prompt().getInstructions()).filteredOn(UserMessage.class::isInstance)
                    .extracting(m -> m.getText()).containsExactly(PEDIDO);
        }
        var respuestas = rondas.getLast().prompt().getInstructions().stream()
                .filter(ToolResponseMessage.class::isInstance).map(ToolResponseMessage.class::cast)
                .flatMap(m -> m.getResponses().stream()).toList();
        assertThat(respuestas).singleElement().satisfies(r -> {
            assertThat(r.id()).isEqualTo("reqA");
            if (autorizado) {
                assertThat(r.responseData()).contains("WM-0010", "enviado");
            } else {
                assertThat(r.responseData()).doesNotContain("CE-00042", "1250", "Paquetería Demo");
            }
        });
    }

    private void terminal(Ejecucion turno, String tipo) {
        assertThat(banco.control.estaEnCurso(turno.conversationId())).isFalse();
        var eventos = turno.desde(0);
        assertThat(eventos).extracting(EventoAgente::eventType)
                .filteredOn(t -> List.of("AGENT_COMPLETED", "AGENT_FAILED", "AGENT_CANCELLED").contains(t))
                .containsExactly(tipo);
        assertThat(eventos.getLast().eventType()).isEqualTo(tipo);
        for (int i = 0; i < eventos.size(); i++) {
            var evento = eventos.get(i);
            assertThat(evento.eventId()).isEqualTo(Integer.toString(i + 1));
            assertThat(evento.executionId()).isEqualTo(turno.executionId());
            assertThat(evento.conversationId()).isEqualTo(turno.conversationId());
            assertThat(evento.json()).doesNotContain(PEDIDO, "WM-0010", "CE-00042", "demora sintética");
        }
    }

    private static void sinActividadResidual() {
        assertThat(ActividadTurno.actual()).isSameAs(NotificadorActividad.NULO);
        assertThat(ActividadTurno.identificador()).isNull();
    }

    private static void esperar(CountDownLatch barrera) {
        try {
            assertThat(barrera.await(10, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AssertionError(ex);
        }
    }
}
