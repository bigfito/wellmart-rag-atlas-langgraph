package cloud.bigfito.rag.repository.memoria;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;

import cloud.bigfito.rag.model.memoria.ExcepcionConversacionAjena;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository.Contadores;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository.Titular;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Admision;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Estado;
import com.mongodb.ClientSessionOptions;
import com.mongodb.client.ClientSession;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.TransactionBody;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.SessionEvent;
import org.springframework.core.env.Environment;
import org.springframework.data.mongodb.MongoDatabaseFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Ejecuta el repositorio real con un controlador simulado. Sin cliente, red ni credenciales. */
@SuppressWarnings("unchecked")
class CierreEjecucionTests {
    private static final Instant AHORA = Instant.parse("2026-12-15T12:00:00Z");
    private static final Date TTL = Date.from(AHORA.plusSeconds(300));
    private static final Titular TITULAR = new Titular("Ana", 4L, "hilo");
    private static final Admision RESERVA = new Admision("ejecucion", "turno", "hilo", Estado.RUNNING,
            true, 1L, AHORA, AHORA.plusSeconds(90), null, null);
    private final MongoCollection<Document> sesiones = mock(MongoCollection.class);
    private final MongoCollection<Document> eventos = mock(MongoCollection.class);
    private final MongoCollection<Document> ejecuciones = mock(MongoCollection.class);
    private final ClientSession tx = mock(ClientSession.class);
    private final FindIterable<Document> sesion = mock(FindIterable.class);
    private final FindIterable<Document> evento = mock(FindIterable.class);
    private MongoEjecucionRepository repo;

    @BeforeEach
    void preparar() {
        MongoDatabaseFactory factory = mock(MongoDatabaseFactory.class);
        MongoDatabase db = mock(MongoDatabase.class);
        when(factory.getMongoDatabase()).thenReturn(db);
        when(factory.getSession(any(ClientSessionOptions.class))).thenReturn(tx);
        when(db.getCollection("session")).thenReturn(sesiones);
        when(db.getCollection("session_event")).thenReturn(eventos);
        when(db.getCollection("agent_execution")).thenReturn(ejecuciones);
        doAnswer(i -> i.<TransactionBody<?>>getArgument(0).execute()).when(tx).withTransaction(any(TransactionBody.class));
        when(sesiones.find(same(tx), any(Bson.class))).thenReturn(sesion);
        when(eventos.find(same(tx), any(Bson.class))).thenReturn(evento);
        when(sesion.first()).thenReturn(new Document("_id", "hilo").append("event_version", 3L)
                .append("last_seq", 5L).append("expires_at", TTL).append("metadata", new Document()));
        when(ejecuciones.updateOne(same(tx), any(Bson.class), any(Bson.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));
        Clock reloj = Clock.fixed(AHORA, ZoneOffset.UTC);
        var historial = new MongoSessionRepository(factory, Duration.ofDays(30), reloj);
        Environment entorno = mock(Environment.class);
        when(entorno.matchesProfiles("ola10")).thenReturn(true);
        historial.configurarEjecuciones(entorno);
        repo = new MongoEjecucionRepository(historial, reloj);
    }

    @Test
    void admisionHeredaCaducidadSinRenovarNiCopiarIdentidad() {
        repo.insertar(TITULAR, RESERVA, "a".repeat(64), "langgraph");
        var doc = ArgumentCaptor.forClass(Document.class);
        verify(ejecuciones).insertOne(same(tx), doc.capture());
        assertThat(doc.getValue()).containsEntry("expires_at", TTL).containsEntry("protocol", 2)
                .containsEntry("version", 1L).containsEntry("active", true).containsEntry("status", "RUNNING")
                .doesNotContainKeys("principal_name", "customer_id", "consulta", "run", "outcome");
        verify(sesiones, never()).findOneAndUpdate(any(ClientSession.class), any(Bson.class),
                any(Bson.class), any(FindOneAndUpdateOptions.class));
        verify(eventos, never()).insertMany(any(ClientSession.class), anyList());
    }

    @Test
    void faltaDeTitularidadOCaducidadImpideConsultarEjecuciones() {
        when(sesion.first()).thenReturn(null);
        assertThatThrownBy(() -> repo.porId(TITULAR, "ejecucion")).isInstanceOf(ExcepcionConversacionAjena.class);
        var filtro = ArgumentCaptor.forClass(Bson.class);
        verify(sesiones).find(same(tx), filtro.capture());
        var condiciones = Document.parse(filtro.getValue().toBsonDocument().toJson());
        assertThat(condiciones.getList("$and", Document.class)).containsExactlyInAnyOrder(
                new Document("_id", "hilo"), new Document("metadata.principal_name", "ana"),
                new Document("metadata.customer_id", 4), new Document("expires_at", new Document("$gt", Date.from(AHORA))));
        verifyNoInteractions(ejecuciones);
    }

    @Test
    void pedidoConPreguntaPreviaGuardaUnSoloFinYRenuevaLasTresColeccionesEnLaMismaTransaccion() {
        when(evento.first()).thenReturn(null, new Document("_id", "question/turno"));
        when(sesiones.findOneAndUpdate(same(tx), any(Bson.class), any(Bson.class),
                any(FindOneAndUpdateOptions.class))).thenReturn(new Document("last_seq", 6L));
        repo.cerrar(TITULAR, RESERVA, pedido(), "ANSWER", null, new Contadores(2, 1));

        verify(tx).withTransaction(any(TransactionBody.class));
        var cambio = ArgumentCaptor.forClass(Bson.class);
        verify(ejecuciones).updateOne(same(tx), any(Bson.class), cambio.capture());
        Document cambios = Document.parse(cambio.getValue().toBsonDocument().toJson());
        assertThat(cambios.get("$set", Document.class)).containsEntry("active", false)
                .containsEntry("status", "COMPLETED").containsEntry("outcome", "ANSWER")
                .containsEntry("model_rounds", 2).containsEntry("tool_calls", 1);
        ArgumentCaptor<List<Document>> lote = ArgumentCaptor.forClass(List.class);
        verify(eventos).insertMany(same(tx), lote.capture());
        assertThat(lote.getValue()).singleElement().satisfies(fin -> assertThat(fin)
                .containsEntry("_id", "end/turno").containsEntry("message_type", "ASSISTANT")
                .containsEntry("seq", 6L).containsEntry("expires_at", Date.from(AHORA.plus(Duration.ofDays(30)))));
        verify(eventos).updateMany(same(tx), any(Bson.class), any(Bson.class));
        verify(ejecuciones).updateMany(same(tx), any(Bson.class), any(Bson.class));
    }

    @Test
    void noSeConfirmaElCambioDeEstadoSiFallaLaVersionDelHistorial() {
        assertThatThrownBy(() -> repo.cerrar(TITULAR, RESERVA, pedido(), "ANSWER", null, new Contadores(2, 1)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("versión");
        verify(tx).withTransaction(any(TransactionBody.class));
        verify(eventos, never()).insertMany(any(ClientSession.class), anyList());
    }

    @Test
    void unCierreTardioNoEscribeElHistorial() {
        when(ejecuciones.updateOne(same(tx), any(Bson.class), any(Bson.class)))
                .thenReturn(UpdateResult.acknowledged(0, 0L, null));
        assertThatThrownBy(() -> repo.cerrar(TITULAR, RESERVA, pedido(), "ANSWER", null, new Contadores(2, 1)))
                .isInstanceOf(IllegalStateException.class);
        verify(eventos, never()).insertMany(any(ClientSession.class), anyList());
    }

    @Test
    void reservaHuerfanaSinPreguntaNoInventaHistorial() {
        var huerfana = new Admision("ejecucion", "turno", "hilo", Estado.RECONCILING, false, 2L,
                AHORA, AHORA.plusSeconds(90), null, null);
        repo.cerrar(TITULAR, huerfana, List.of(), "FAILED", "INTERRUPTED", null);
        verify(ejecuciones).updateOne(same(tx), any(Bson.class), any(Bson.class));
        verify(eventos, never()).insertMany(any(ClientSession.class), anyList());
        verify(ejecuciones, never()).updateMany(any(ClientSession.class), any(Bson.class), any(Bson.class));
    }

    @Test
    void interrupcionTrasLaPreguntaAgregaSoloElFallo() {
        var huerfana = new Admision("ejecucion", "turno", "hilo", Estado.RECONCILING, false, 2L,
                AHORA, AHORA.plusSeconds(90), null, null);
        when(evento.first()).thenReturn(null, new Document("_id", "question/turno")
                .append("metadata", new Document("search_type", "hybrid")), null);
        when(sesiones.findOneAndUpdate(same(tx), any(Bson.class), any(Bson.class),
                any(FindOneAndUpdateOptions.class))).thenReturn(new Document("last_seq", 6L));
        repo.cerrar(TITULAR, huerfana, List.of(), "FAILED", "INTERRUPTED", null);
        ArgumentCaptor<List<Document>> lote = ArgumentCaptor.forClass(List.class);
        verify(eventos).insertMany(same(tx), lote.capture());
        assertThat(lote.getValue()).singleElement().satisfies(fin -> assertThat(fin)
                .containsEntry("_id", "end/turno").containsEntry("event_type", "TURN_FAILED")
                .doesNotContainKey("message_content"));
    }

    private static List<SessionEvent> pedido() {
        return List.of(SessionEvent.builder().id("question/turno").sessionId("hilo").timestamp(AHORA)
                        .message(new UserMessage("¿Dónde está mi pedido WM-0010 y qué política aplica si llega tarde?")).metadata("turn_id", "turno").build(),
                SessionEvent.builder().id("end/turno").sessionId("hilo").timestamp(AHORA)
                        .message(new AssistantMessage("Pedido entregado")).metadata("turn_id", "turno").build());
    }
}
