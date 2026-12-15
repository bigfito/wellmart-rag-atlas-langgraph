package cloud.bigfito.rag.aceptacion;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import cloud.bigfito.rag.model.busqueda.ColeccionConocimiento;
import cloud.bigfito.rag.model.busqueda.OrigenHibrido;
import cloud.bigfito.rag.model.busqueda.ResultadoFuente;
import cloud.bigfito.rag.model.busqueda.ResultadosBusqueda;
import cloud.bigfito.rag.model.memoriacliente.DecisionMemoria;
import cloud.bigfito.rag.model.memoriacliente.ExcepcionMemoriaCliente;
import cloud.bigfito.rag.model.memoriacliente.MemoriaCliente;
import cloud.bigfito.rag.model.memoriacliente.NuevaMemoria;
import cloud.bigfito.rag.repository.memoriacliente.MongoMemoriaClienteRepository;
import cloud.bigfito.rag.service.memoriacliente.DecisionMemoriaService;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.SessionEvent;
import org.springframework.data.mongodb.core.MongoTemplate;

import static cloud.bigfito.rag.aceptacion.BancoTurnos.RELOJ;
import static cloud.bigfito.rag.aceptacion.BancoTurnos.VECTOR;
import static cloud.bigfito.rag.aceptacion.BancoTurnos.ZONA;
import static cloud.bigfito.rag.model.busqueda.TipoBusqueda.HIBRIDA;
import static cloud.bigfito.rag.model.memoriacliente.DecisionMemoria.APROBADA;
import static cloud.bigfito.rag.model.memoriacliente.DecisionMemoria.DESCARTADA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MemoriaTurnoTests {
    private static final String PREGUNTA = "Prefiero devolver en tienda, ¿se puede?";
    private static final String POLITICA = "Puedes acudir a la tienda física del mismo país para devolver tus artículos.";
    private static final String PREFERENCIA = "Prefiere devolver sus compras en la tienda física de su país.";
    private BancoTurnos banco;

    @BeforeEach
    void preparar() throws Exception {
        banco = new BancoTurnos();
    }

    @Test
    void i5ElPuntajeFusionadoNoSustituyeAlSemanticoNiElContextoAUnaPreguntaIndependiente() {
        String seguimiento = "¿Y si fue en línea?";
        String otra = "¿Cuáles son las formas de pago en las tiendas Wellmart?";
        String contexto = "¿Cuánto tiempo tengo para devolver un producto comprado en Wellmart?";
        when(banco.busqueda.buscar(anyString(), eq(HIBRIDA), anyInt())).thenAnswer(inv -> {
            String consulta = inv.getArgument(0);
            boolean fuerte = consulta.equals(contexto);
            var faq = new ResultadoFuente(1, fuerte ? 0.01 : 0.99, "FAQ-DEVO-001", ColeccionConocimiento.FAQ,
                    "FAQ-DEVO-001", null, "Devoluciones", null, "30 días desde la recepción", null,
                    "30 días desde la recepción", "faq", "returns", 1, "global", "es", "2026-12-10",
                    "2026-01-01", null, "activo", 1, false, new OrigenHibrido(1, 1, fuerte ? 0.667 : 0.666));
            return new ResultadosBusqueda(consulta, HIBRIDA, List.of(faq), List.of());
        });
        var servicio = banco.copiloto;
        assertThat(servicio.evaluarBusquedaEnConversacion(seguimiento, HIBRIDA, null).superaUmbral()).isFalse();
        assertThat(servicio.evaluarBusquedaEnConversacion(contexto, HIBRIDA, null).superaUmbral()).isTrue();
        var evaluacion = servicio.evaluarBusquedaEnConversacion(seguimiento, HIBRIDA, contexto);
        assertThat(evaluacion.puntajeSola()).isEqualTo(0.666);
        assertThat(evaluacion.puntajeContextualizada()).isEqualTo(0.667);
        assertThat(evaluacion.superaUmbral()).isTrue();
        assertThat(servicio.evaluarBusquedaEnConversacion(otra, HIBRIDA, contexto).superaUmbral()).isFalse();
    }

    @Test
    void i6SoloLaDecisionAutorizadaPuedeCrearUnRecuerdoYNoSeRepiteAlReenviar() {
        var politica = new ResultadoFuente(1, 0.02, "POL-DEVO-002#4", ColeccionConocimiento.POLICY,
                "POL-DEVO-002", 4, "Devoluciones", "Tienda", POLITICA, null, POLITICA, "policy",
                "returns", 1, "global", "es", "2026-12-10", "2026-01-01", null, "active", 1,
                false, new OrigenHibrido(1, 1, 0.9));
        when(banco.busqueda.buscar(anyString(), eq(HIBRIDA), anyInt()))
                .thenReturn(new ResultadosBusqueda(PREGUNTA, HIBRIDA, List.of(), List.of(politica)));
        banco.proveedor = prompt -> BancoTurnos.respuesta(new AssistantMessage("""
                {"informacionSuficiente":true,"respuestaDirecta":[
                {"texto":"Puedes devolver en la tienda física del país.","tipo":"FUENTE",
                 "fuenteId":"POL-DEVO-002#4","citaTextual":"a la tienda física del mismo país para devolver tus artículos"}],
                "detalles":[],"condiciones":[],"explicacion":"",
                "propuestaMemoria":{"clave":"return_preference","opcion":"tienda"}}
                """), "end_turn");
        var decisiones = new DecisionMemoriaService(banco.memoria, banco.preferencias);
        String rechazada = propuesta();
        String aprobada = propuesta();
        verify(banco.recuerdos, never()).guardar(any(), any());
        decidirDosVeces(decisiones, rechazada, DESCARTADA, APROBADA);
        verify(banco.recuerdos, never()).guardar(any(), any());
        when(banco.recuerdos.guardar(any(), any())).thenAnswer(inv -> ((NuevaMemoria) inv.getArgument(0)).id());
        decidirDosVeces(decisiones, aprobada, APROBADA, DESCARTADA);
        var captura = ArgumentCaptor.forClass(NuevaMemoria.class);
        verify(banco.recuerdos).guardar(captura.capture(), eq(RELOJ.instant()));
        var dato = captura.getValue();
        assertThat(dato.sesionId()).isEqualTo(aprobada);
        assertThat(dato.clienteId()).isEqualTo(1L);
        assertThat(dato.aprobadaPor()).isEqualTo("ana");
        assertThat(dato.contenido()).isEqualTo(PREFERENCIA);

        var vigente = new MemoriaCliente(dato.id(), dato.clienteId(), dato.tipo(), dato.clave().codigo(),
                dato.contenido(), aprobada, dato.aprobadaPor(), RELOJ.instant(), RELOJ.instant(),
                Instant.parse("2027-12-15T18:00:00Z"), 0.91);
        when(banco.recuerdos.buscarRelevantes(eq(1L), eq(VECTOR), anyInt(), eq(RELOJ.instant())))
                .thenReturn(List.of(vigente));
        banco.proveedor = prompt -> BancoTurnos.respuesta(new AssistantMessage("""
                {"informacionSuficiente":false,"respuestaDirecta":[],"detalles":[],"condiciones":[],"explicacion":""}
                """), "end_turn");
        assertThat(contextoNuevo(1L)).contains("<memoria>" + PREFERENCIA + "</memoria>").doesNotContain(PREGUNTA);
        assertThat(contextoNuevo(2L)).doesNotContain(PREFERENCIA, PREGUNTA);
        assertThat(contextoNuevo(null)).doesNotContain(PREFERENCIA, PREGUNTA);
        verify(banco.recuerdos, never()).renovarUso(any(), any(), any());
    }

    @Test
    void i6ElTextoOrdinarioNoSeApruebaAunqueElOperadorEnvieElIdCorrecto() {
        String id = banco.abrir("ana", 1L).id();
        banco.copiloto.responder(BancoTurnos.PEDIDO, HIBRIDA, 1L, id);
        String turno = banco.memoria.vistasPorTurno(id, ZONA).firstEntry().getKey();
        var decisiones = new DecisionMemoriaService(banco.memoria, banco.preferencias);
        assertThatThrownBy(() -> decisiones.decidir(id, "ana", 1L, turno, APROBADA))
                .isInstanceOf(ExcepcionMemoriaCliente.class)
                .extracting(ex -> ((ExcepcionMemoriaCliente) ex).codigo())
                .isEqualTo(ExcepcionMemoriaCliente.Codigo.PROPUESTA_NO_ENCONTRADA);
        verify(banco.recuerdos, never()).guardar(any(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void i6RenovacionAcotaClienteIdYVigenciaYUsaDoceMesesDeCalendarioUtc() {
        var plantilla = mock(MongoTemplate.class);
        MongoCollection<Document> coleccion = mock(MongoCollection.class);
        when(plantilla.getCollection("customer_memory")).thenReturn(coleccion);
        when(coleccion.updateMany(any(Bson.class), any(Bson.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));
        var repo = new MongoMemoriaClienteRepository(plantilla, 12);
        Instant uso = Instant.parse("2027-03-01T18:00:00Z");
        repo.renovarUso(1L, List.of("mem2-uno"), uso);
        var filtro = ArgumentCaptor.forClass(Bson.class);
        var cambio = ArgumentCaptor.forClass(Bson.class);
        verify(coleccion).updateMany(filtro.capture(), cambio.capture());
        var condiciones = Document.parse(filtro.getValue().toBsonDocument().toJson());
        assertThat(condiciones.getList("$and", Document.class)).containsExactlyInAnyOrder(
                new Document("_id", new Document("$in", List.of("mem2-uno"))),
                new Document("metadata.customer_id", 1),
                new Document("metadata.expires_at", new Document("$gt", Date.from(uso))));
        var campos = Document.parse(cambio.getValue().toBsonDocument().toJson()).get("$set", Document.class);
        assertThat(campos).containsEntry("metadata.last_used_at", Date.from(uso))
                .containsEntry("metadata.expires_at", Date.from(Instant.parse("2028-03-01T18:00:00Z")));
    }

    @Test
    void i7LaCompactacionConservaLosTurnosOriginalesYLaVistaPorIdentificador() {
        String id = banco.abrir("ana", null).id();
        var preguntas = List.of("Hola", "Gracias", "Buenos días", "Muchas gracias");
        for (String pregunta : preguntas) {
            banco.copiloto.responder(pregunta, HIBRIDA, null, id);
        }
        assertThat(banco.sesiones.getEvents(id, EventFilter.active())).anyMatch(SessionEvent::isSynthetic);
        var originales = banco.memoria.eventosOriginalesDeConversacion(id);
        assertThat(originales).hasSize(8);
        var vistas = banco.memoria.vistasPorTurno(id, ZONA);
        assertThat(vistas).hasSize(4);
        for (int i = 0; i < preguntas.size(); i++) {
            String turno = (String) originales.get(2 * i).getMetadata().get("turn_id");
            assertThat(originales.get(2 * i + 1).getMetadata()).containsEntry("turn_id", turno);
            assertThat(banco.memoria.vistaDelTurno(id, turno, ZONA)).contains(vistas.get(turno));
            assertThat(vistas.get(turno).consulta()).isEqualTo(preguntas.get(i));
        }
    }

    private String propuesta() {
        String id = banco.abrir("ana", 1L).id();
        banco.copiloto.responder(PREGUNTA, HIBRIDA, 1L, id);
        assertThat(banco.memoria.listarTurnosDeConversacion(id, ZONA)).singleElement()
                .satisfies(v -> assertThat(v.propuestaMemoria().esPendiente()).isTrue());
        return id;
    }

    private void decidirDosVeces(DecisionMemoriaService servicio, String id,
                                 DecisionMemoria primera, DecisionMemoria contraria) {
        String turno = banco.memoria.vistasPorTurno(id, ZONA).firstEntry().getKey();
        assertThatThrownBy(() -> servicio.decidir(id, "luz", 1L, turno, primera))
                .isInstanceOf(ExcepcionMemoriaCliente.class);
        assertThatThrownBy(() -> servicio.decidir(id, "ana", 2L, turno, primera))
                .isInstanceOf(ExcepcionMemoriaCliente.class);
        assertThat(servicio.decidir(id, "ana", 1L, turno, primera).yaEstabaDecidida()).isFalse();
        var reenvio = servicio.decidir(id, "ana", 1L, turno, contraria);
        assertThat(reenvio.yaEstabaDecidida()).isTrue();
        assertThat(reenvio.decision()).isEqualTo(primera);
        assertThat(banco.sesiones.getEvents(id, EventFilter.all()))
                .filteredOn(e -> "MEMORY_REVIEWED".equals(e.getType().toString())).hasSize(1);
    }

    private String contextoNuevo(Long cliente) {
        var id = banco.abrir("ana", cliente).id();
        banco.copiloto.responder("¿Cómo puedo devolver un producto?", HIBRIDA, cliente, id);
        var prompt = banco.rondas.getLast().prompt();
        assertThat(prompt.getInstructions().getLast().getText()).isEqualTo("¿Cómo puedo devolver un producto?");
        return prompt.getInstructions().getFirst().getText();
    }
}
