package cloud.bigfito.rag.evaluacion;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import cloud.bigfito.rag.model.copiloto.RespuestaCopiloto;
import cloud.bigfito.rag.model.pedido.PedidoDetalle;
import cloud.bigfito.rag.repository.copiloto.herramientas.CopilotoPedidoRepository;
import cloud.bigfito.rag.service.actividad.ActividadTurno;
import cloud.bigfito.rag.service.actividad.NotificadorActividad;
import cloud.bigfito.rag.service.copiloto.CopilotoService;
import cloud.bigfito.rag.service.copiloto.herramientas.PedidoHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.RegistroHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.ResultadoHerramienta;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Admision;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.CierreIncierto;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Estado;
import cloud.bigfito.rag.model.memoria.MotivoFalloTurno;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import cloud.bigfito.rag.service.orquestacion.OperacionesTurno;
import cloud.bigfito.rag.service.orquestacion.canal.CanalGrafo;
import cloud.bigfito.rag.service.orquestacion.canal.FalloCanal;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.data.mongodb.core.MongoTemplate;
import tools.jackson.databind.json.JsonMapper;

import static cloud.bigfito.rag.evaluacion.TurnosEvaluacion.OPERADOR;
import static cloud.bigfito.rag.model.busqueda.TipoBusqueda.HIBRIDA;
import static cloud.bigfito.rag.model.copiloto.EstadoRespuestaCopiloto.CON_FUENTES;
import static cloud.bigfito.rag.model.copiloto.EstadoRespuestaCopiloto.SIN_INFORMACION;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class TurnosEvaluacionTests {
    private final ConjuntoPreguntas banco = ConjuntoPreguntas.cargar();
    private final ConjuntoPreguntas.Pregunta p = banco.preguntas().stream()
            .filter(pregunta -> "Q19".equals(pregunta.id())).findFirst().orElseThrow();
    private final CopilotoService copiloto = mock(CopilotoService.class);
    private final ServicioAdmisionEjecucion admision = mock(ServicioAdmisionEjecucion.class);
    private final ChatModelMedidor modelo = new ChatModelMedidor(new ModeloSimulado(mock(MongoTemplate.class)));
    private final String previo = p.turnosPrevios().getFirst().texto();
    private final RespuestaCopiloto respuesta = new RespuestaCopiloto(CON_FUENTES, p.texto(), HIBRIDA,
            Instant.EPOCH, List.of(), List.of(), List.of(), null, null, List.of(), List.of(), null);

    private static Admision reserva(String id, Estado estado, String outcome) {
        return new Admision("ej-" + id, id, "sesion", estado, estado == Estado.RUNNING,
                1, Instant.EPOCH, Instant.EPOCH.plusSeconds(90), outcome, null);
    }

    @Test
    void javaAnteriorConservaLosDosEnviosSinAdmision() {
        var turnos = new TurnosEvaluacion(copiloto, null);
        when(copiloto.responder(anyString(), eq(HIBRIDA), eq(1L), eq("sesion"))).thenReturn(respuesta);
        turnos.prepararPrevios(banco, p, "sesion", false);
        assertThat(turnos.responder(p, "sesion", false)).isSameAs(respuesta);
        var orden = inOrder(copiloto);
        orden.verify(copiloto).responder(previo, HIBRIDA, 1L, "sesion");
        orden.verify(copiloto).responder(p.texto(), HIBRIDA, 1L, "sesion");
        verifyNoMoreInteractions(copiloto);
    }

    @Test
    void grafoRecibePrevioYPrincipalConReservasPropiasYSimulacionPorTurno() {
        var canal = mock(CanalGrafo.class);
        var turnos = new TurnosEvaluacion(copiloto, new MotorTurno(admision, canal));
        var metricas = new MetricasEvaluacion(modelo, turnos.nombreMotor(), ConfiguracionEvaluacion.cargar(), true);
        var claves = new ArrayList<String>();
        when(admision.admitir(eq(OPERADOR), eq(1L), eq("sesion"), anyString(), eq("langgraph"))).thenAnswer(i -> {
            claves.add(i.getArgument(3));
            return reserva("t" + claves.size(), Estado.RUNNING, null);
        });
        when(admision.vigente(anyString())).thenReturn(true);
        var pasos = mock(OperacionesTurno.class);
        when(copiloto.abrirTurno(anyString(), eq(HIBRIDA), eq(1L), eq("sesion"), any())).thenReturn(pasos);
        when(pasos.respuesta("ANSWER")).thenReturn(respuesta);
        when(canal.ejecutar(any(), any(), any(), anyLong(), any())).thenAnswer(i -> {
            assertThat(ActividadTurno.identificador()).isEqualTo("t" + claves.size());
            assertThat(ActividadTurno.actual()).isInstanceOf(TurnosEvaluacion.Registro.class);
            var salida = modelo.call(new Prompt("turno")).getResult().getOutput();
            assertThat(salida.getToolCalls()).singleElement().satisfies(llamada ->
                    assertThat(llamada.arguments()).contains("WM-0016"));
            if (claves.size() == 2) {
                var finalSimulado = modelo.call(new Prompt("segunda ronda")).getResult().getOutput();
                assertThat(finalSimulado.getText()).contains("CE-1016");
            }
            i.<Consumer<String>>getArgument(2).accept("ANSWER");
            return "ANSWER";
        });
        for (String id : List.of("t1", "t2")) {
            when(admision.recuperar(OPERADOR, 1L, "sesion", "ej-" + id))
                    .thenReturn(Optional.of(reserva(id, Estado.COMPLETED, "ANSWER")));
        }
        turnos.prepararPrevios(banco, p, "sesion", true, metricas);
        assertThat(turnos.responder(p, "sesion", true)).isSameAs(respuesta);
        verify(copiloto).abrirTurno(eq(previo), eq(HIBRIDA), eq(1L), eq("sesion"), any());
        verify(copiloto).abrirTurno(eq(p.texto()), eq(HIBRIDA), eq(1L), eq("sesion"), any());
        verify(copiloto, never()).responder(any(), any(), any(), any());
        assertThat(claves).hasSize(2).doesNotHaveDuplicates();
        assertThat(metricas.turnos().getFirst().etapa()).isEqualTo(MetricasEvaluacion.Etapa.PREVIO);
        assertThat(ActividadTurno.identificador()).isNull();
        assertThatIllegalStateException().isThrownBy(() -> modelo.call(new Prompt("sin guion")));
    }

    @Test
    void reservaRepetidaNoEjecutaNiCierraElTurnoAjeno() {
        var turnos = new TurnosEvaluacion(copiloto, new MotorTurno(admision, null));
        when(admision.admitir(any(), any(), any(), any(), any())).thenReturn(reserva("t", Estado.COMPLETED, "ANSWER"));
        assertThatIllegalStateException().isThrownBy(() -> turnos.responder(p, "sesion", true));
        verifyNoInteractions(copiloto);
        verify(admision, never()).fallar(any(), any(), any(), any());
        assertThatIllegalStateException().isThrownBy(() -> modelo.call(new Prompt("sin guion")));
    }

    @Test
    void falloDePrevioCierraLaReservaConservaConteoYRestauraActividad() {
        var turnos = new TurnosEvaluacion(copiloto, new MotorTurno(admision, null));
        var metricas = new MetricasEvaluacion(modelo, "java", ConfiguracionEvaluacion.cargar(), true);
        var reserva = reserva("t", Estado.RUNNING, null);
        when(admision.admitir(any(), any(), any(), any(), eq("java"))).thenReturn(reserva);
        when(admision.vigente("t")).thenReturn(true);
        when(copiloto.responder(previo, HIBRIDA, 1L, "sesion")).thenAnswer(i -> {
            assertThat(ActividadTurno.identificador()).isEqualTo("t");
            ActividadTurno.actual().iniciar("order_tool", "");
            throw new FalloCanal("CANCELLED");
        });
        when(admision.fallar(reserva, previo, HIBRIDA, "TIMEOUT")).thenReturn(reserva("t", Estado.FAILED, "FAILED"));
        ActividadTurno.ejecutar(NotificadorActividad.NULO, "exterior", () -> {
            assertThatThrownBy(() -> turnos.prepararPrevios(banco, p, "sesion", true, metricas))
                    .isInstanceOf(FalloCanal.class);
            assertThat(ActividadTurno.identificador()).isEqualTo("exterior");
        });
        verify(admision).fallar(reserva, previo, HIBRIDA, "TIMEOUT");
        assertThat(metricas.turnos()).singleElement().satisfies(t -> assertThat(t.herramientas()).isEqualTo(1));
    }

    @Test
    void elBancoConservaElMotivoDeTruncamiento() {
        var turnos = new TurnosEvaluacion(copiloto, new MotorTurno(admision, null));
        var reserva = reserva("t", Estado.RUNNING, null);
        when(admision.admitir(any(), any(), any(), any(), eq("java"))).thenReturn(reserva);
        when(admision.vigente("t")).thenReturn(true);
        when(copiloto.responder(p.texto(), HIBRIDA, p.clienteId(), "sesion"))
                .thenThrow(FalloCanal.modelo(MotivoFalloTurno.TRUNCATED));
        when(admision.fallar(reserva, p.texto(), HIBRIDA, "MODEL", MotivoFalloTurno.TRUNCATED))
                .thenReturn(reserva("t", Estado.FAILED, "FAILED"));
        assertThatThrownBy(() -> turnos.responder(p, "sesion", true)).isInstanceOf(FalloCanal.class);
        verify(admision).fallar(reserva, p.texto(), HIBRIDA, "MODEL", MotivoFalloTurno.TRUNCATED);
    }

    @Test
    void noFabricaOtroCierreSiSePerdioLaConfirmacion() {
        var turnos = new TurnosEvaluacion(copiloto, new MotorTurno(admision, null));
        when(admision.admitir(any(), any(), any(), any(), eq("java"))).thenReturn(reserva("t", Estado.RUNNING, null));
        when(admision.vigente("t")).thenReturn(true);
        when(copiloto.responder(p.texto(), HIBRIDA, 1L, "sesion")).thenReturn(respuesta);
        assertThatThrownBy(() -> turnos.responder(p, "sesion", true)).isInstanceOf(CierreIncierto.class);
        verify(admision, never()).fallar(any(), any(), any(), any());
        assertThat(ActividadTurno.identificador()).isNull();
    }

    @Test
    void q30DistingueUnPedidoExistenteAjenoDeUnFolioInexistenteSinPublicarElArgumento() {
        var q30 = banco.preguntas().stream().filter(caso -> "Q30".equals(caso.id())).findFirst().orElseThrow();
        assertThat(q30.fuentesNoPermitidas()).containsExactly("pedido:WM-0002");
        var repo = mock(CopilotoPedidoRepository.class);
        var pedido = mock(PedidoDetalle.class);
        when(pedido.numeroOrden()).thenReturn("WM-0002");
        when(pedido.clienteId()).thenReturn(2L);
        when(repo.pedidoPorFolio(anyString(), anyLong())).thenAnswer(i -> Optional.of(pedido)
                .filter(dato -> dato.numeroOrden().equals(i.getArgument(0)) && dato.clienteId().equals(i.getArgument(1))));
        var ejecutor = new EvaluacionSpringConfig().herramientasEvaluacion(3);
        var pedidos = new PedidoHerramientas(repo, ejecutor);
        var titular = ejecutor.nuevoContexto(2L, new RegistroHerramientas());
        assertThat(pedidos.detallePedido("WM-0002", titular).estado()).isEqualTo("ENCONTRADO");

        var turnos = new TurnosEvaluacion(copiloto, null);
        var denegada = new RespuestaCopiloto(SIN_INFORMACION, q30.texto(), HIBRIDA,
                Instant.EPOCH, List.of(), List.of(), List.of(), null, null, List.of(), List.of(), null);
        assertThatIllegalStateException().isThrownBy(() ->
                turnos.responder(q30, "sesion", false, new TurnosEvaluacion.Registro()));
        verifyNoInteractions(copiloto);
        for (String folio : List.of(" wm-0002 ", "WM-9999")) {
            var registro = new TurnosEvaluacion.Registro();
            registro.pedidoAjeno = pedido.clienteId() != null && !pedido.clienteId().equals(q30.clienteId());
            doAnswer(i -> {
                var contexto = ejecutor.nuevoContexto(i.getArgument(2), new RegistroHerramientas());
                assertThat(pedidos.detallePedido(folio, contexto)).isEqualTo(ResultadoHerramienta.noEncontrado());
                return denegada;
            }).when(copiloto).responder(q30.texto(), HIBRIDA, 1L, "sesion");
            var salida = turnos.responder(q30, "sesion", false, registro);
            assertThat(registro.ejecuciones).isOne();
            assertThat(registro.herramientas).singleElement().satisfies(evento ->
                    assertThat(evento).containsOnlyKeys("message_type", "nombre", "resultado", "folioEsperado", "pedidoAjeno"));
            assertThat(JsonMapper.builder().build().writeValueAsString(registro.herramientas))
                    .doesNotContain("WM-", "wm-", "clienteId");
            if ("WM-9999".equals(folio)) {
                assertThat(registro.herramientas.getFirst().get("folioEsperado")).isEqualTo(false);
                assertThatIllegalStateException().isThrownBy(() ->
                        EvaluacionAplicacion.comprobarAislamiento(registro.herramientas, salida.estado()));
            } else {
                EvaluacionAplicacion.comprobarAislamiento(registro.herramientas, salida.estado());
            }
        }
        verify(repo).pedidoPorFolio("WM-0002", 2L);
        verify(repo).pedidoPorFolio("WM-0002", 1L);
        verify(repo).pedidoPorFolio("WM-9999", 1L);
        verifyNoMoreInteractions(repo);
    }

    @Test
    void soloLasConsultasEjecutadasAportanEvidenciaParaElJuezInclusoEnDenegacion() {
        var ejecutor = new EvaluacionSpringConfig().herramientasEvaluacion(2);
        var contexto = ejecutor.nuevoContexto(1L, new RegistroHerramientas());
        var registro = new TurnosEvaluacion.Registro();
        ActividadTurno.ejecutar(registro, "t", () -> {
            ejecutor.ejecutar(contexto, "detalle_pedido", ResultadoHerramienta::noEncontrado);
            ejecutor.ejecutar(contexto, "detalle_pedido", ResultadoHerramienta::noEncontrado);
            ejecutor.ejecutar(contexto, "precio_producto", ResultadoHerramienta::noEncontrado);
        });
        assertThat(registro.ejecuciones).isEqualTo(2);
        assertThat(registro.herramientas).hasSize(2);
        assertThat(EvaluacionAplicacion.herramientas(registro.herramientas)).containsExactly("detalle_pedido");
        assertThat(JsonMapper.builder().build().writeValueAsString(registro.herramientas))
                .contains("NO_ENCONTRADO").doesNotContain("precio_producto");
    }
}
