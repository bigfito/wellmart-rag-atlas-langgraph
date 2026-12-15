package cloud.bigfito.rag.repository.memoria;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import cloud.bigfito.rag.model.memoria.ExcepcionConversacionAjena;
import cloud.bigfito.rag.model.memoria.ExcepcionTurnoEnCurso;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository.Contadores;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository.Titular;
import cloud.bigfito.rag.service.ejecucion.AdmisionDurable;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.EventType;
import org.springframework.ai.session.Session;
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
    private final Clock reloj = mock(Clock.class);
    private final AtomicReference<Instant> instante = new AtomicReference<>(AHORA);
    private MongoSessionRepository historial;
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
        when(reloj.instant()).thenAnswer(i -> instante.get());
        historial = new MongoSessionRepository(factory, Duration.ofDays(30), reloj);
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
        when(ejecuciones.updateOne(same(tx), any(Bson.class), any(Bson.class))).thenAnswer(i -> {
            // Se cruza el TTL entre la autorización de la ejecución y el anexo al historial.
            instante.set(TTL.toInstant().plusMillis(1));
            return UpdateResult.acknowledged(1, 1L, null);
        });
        when(sesiones.findOneAndUpdate(same(tx), any(Bson.class), any(Bson.class),
                any(FindOneAndUpdateOptions.class))).thenReturn(new Document("last_seq", 6L));
        repo.cerrar(TITULAR, RESERVA, pedido(), "ANSWER", null, new Contadores(2, 1));

        verify(reloj).instant();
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

    @ParameterizedTest
    @ValueSource(strings = {"save", "appendEvent", "appendEvents"})
    void cruzarElTtlDuranteLaRenovacionConservaLaClaveTrasPerderElIndice(String operacion) {
        var documento = sesion.first().append("created_at", Date.from(AHORA));
        when(evento.projection(any(Bson.class))).thenReturn(evento);
        FindIterable<Document> resultado = mock(FindIterable.class);
        when(ejecuciones.find(same(tx), any(Bson.class))).thenReturn(resultado);
        var original = new AdmisionDurable(repo, reloj).admitir("ana", 4L, "hilo", "envio", "java");
        var insertada = ArgumentCaptor.forClass(Document.class);
        verify(ejecuciones).insertOne(same(tx), insertada.capture());
        var terminal = new Document(insertada.getValue()).append("active", false).append("status", "FAILED")
                .append("version", 3L).append("outcome", "FAILED").append("reason", "INTERRUPTED");

        Instant antes = TTL.toInstant().minusMillis(1);
        instante.set(antes);
        Date esperada = Date.from(antes.plus(Duration.ofDays(30)));
        when(sesiones.findOneAndUpdate(same(tx), any(Bson.class), any(Bson.class),
                any(FindOneAndUpdateOptions.class))).thenAnswer(i -> {
            instante.set(TTL.toInstant().plusMillis(1));
            return documento.append("expires_at", caducidad(i.getArgument(2))).append("last_seq", 7L);
        });
        switch (operacion) {
            case "save" -> historial.save(Session.builder().id("hilo").createdAt(AHORA)
                    .expiresAt(esperada.toInstant()).metadata("principal_name", "ana").metadata("customer_id", 4L).build());
            case "appendEvent" -> historial.appendEvent(pedido().getFirst());
            case "appendEvents" -> assertThat(historial.appendEvents("hilo", pedido(), 3L)).isTrue();
            default -> throw new AssertionError(operacion);
        }
        var filtro = ArgumentCaptor.forClass(Bson.class);
        var cambioEventos = ArgumentCaptor.forClass(Bson.class);
        var cambioEjecuciones = ArgumentCaptor.forClass(Bson.class);
        verify(eventos).updateMany(same(tx), any(Bson.class), cambioEventos.capture());
        verify(ejecuciones).updateMany(same(tx), filtro.capture(), cambioEjecuciones.capture());
        assertThat(documento.getDate("expires_at")).isEqualTo(esperada);
        assertThat(caducidad(cambioEventos.getValue())).isEqualTo(esperada);
        assertThat(caducidad(cambioEjecuciones.getValue())).isEqualTo(esperada);
        var condiciones = Document.parse(filtro.getValue().toBsonDocument().toJson()).getList("$and", Document.class);
        // Aplicar el filtro de vigencia y simular la limpieza TTL antes de una admisión en frío.
        Date corte = condiciones.stream().map(c -> c.get("expires_at", Document.class))
                .filter(c -> c != null && c.containsKey("$gt")).findFirst().orElseThrow().getDate("$gt");
        assertThat(corte).isEqualTo(Date.from(antes));
        if (terminal.getDate("expires_at").after(corte)) {
            terminal.put("expires_at", caducidad(cambioEjecuciones.getValue()));
        }
        when(ejecuciones.find(same(tx), any(Bson.class))).thenAnswer(i -> {
            var lectura = Document.parse(i.<Bson>getArgument(1).toBsonDocument().toJson());
            assertThat(lectura.getList("$and", Document.class)).contains(
                    new Document("idempotency_key", terminal.getString("idempotency_key")),
                    new Document("session_id", "hilo"), new Document("expires_at", new Document("$gt", Date.from(instante.get()))));
            return resultado;
        });
        when(resultado.first()).thenReturn(terminal.getDate("expires_at").after(Date.from(instante.get())) ? terminal : null);
        var repetida = new AdmisionDurable(repo, reloj).admitir("ana", 4L, "hilo", "envio", "java");
        assertThat(repetida.executionId()).isEqualTo(original.executionId());
        assertThat(repetida.nueva()).isFalse();
        verify(ejecuciones).insertOne(same(tx), any(Document.class));
    }

    private static Date caducidad(Bson cambio) {
        return Document.parse(cambio.toBsonDocument().toJson()).get("$set", Document.class).getDate("expires_at");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void reservaActivaImpideLaDespedidaDentroDeLaTransaccion(boolean lote) {
        FindIterable<Document> activa = mock(FindIterable.class);
        when(ejecuciones.find(same(tx), any(Bson.class))).thenReturn(activa);
        when(activa.first()).thenReturn(new Document("active", true));
        when(evento.projection(any(Bson.class))).thenReturn(evento);
        var despedida = SessionEvent.builder().id("fin").sessionId("hilo").timestamp(AHORA)
                .type(EventType.of("AGENT_DISCONNECTED")).payload("texto", "Hasta pronto.").build();
        assertThatThrownBy(() -> {
            if (lote) {
                historial.appendEvents("hilo", List.of(despedida), 3L);
            } else {
                historial.appendEvent(despedida);
            }
        }).isInstanceOf(ExcepcionTurnoEnCurso.class);
        verify(sesiones, never()).findOneAndUpdate(any(ClientSession.class), any(Bson.class),
                any(Bson.class), any(FindOneAndUpdateOptions.class));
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
