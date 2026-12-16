package cloud.bigfito.rag.evaluacion;

import java.time.Clock;
import java.util.List;

import cloud.bigfito.rag.config.memoria.MemoriaProperties;
import cloud.bigfito.rag.config.memoriacliente.MemoriaClienteProperties;
import cloud.bigfito.rag.repository.memoria.MongoSessionRepository;
import com.mongodb.client.ClientSession;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SuppressWarnings("unchecked")
class BancoEvaluacionTests {
    private final MongoSessionRepository sesiones = mock(MongoSessionRepository.class);
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final ConjuntoPreguntas.Pregunta p = ConjuntoPreguntas.cargar().preguntas().stream()
            .filter(caso -> "Q20".equals(caso.id())).findFirst().orElseThrow();

    private BancoEvaluacion banco(boolean durable) {
        return new BancoEvaluacion(sesiones, mongo, Clock.systemUTC(), MemoriaProperties.porOmision(),
                MemoriaClienteProperties.conPuntaje(0.66), durable);
    }

    @Test
    void reservaEnConflictoNoAdoptaNiEliminaUnaSesionExistente() {
        when(sesiones.saveIfAbsent(any())).thenReturn(false);
        assertThatIllegalStateException().isThrownBy(() -> banco(false).abrir(p));
        verify(sesiones).saveIfAbsent(any());
        verifyNoMoreInteractions(sesiones, mongo);
    }

    @Test
    void d3InsertaSinReemplazarYRetiraSoloSemillasPropiasSinHuerfanosDeEjecucion() {
        MongoCollection<Document> memorias = mock(MongoCollection.class);
        when(mongo.getCollection("customer_memory")).thenReturn(memorias);
        when(sesiones.saveIfAbsent(any())).thenReturn(true);
        var banco = banco(true);
        String id = banco.abrir(p);
        var semilla = p.memorias().getFirst();
        banco.sembrar(p, id, semilla);
        banco.limpiar(p, id);
        var documento = ArgumentCaptor.forClass(Document.class);
        verify(memorias).insertOne(documento.capture());
        assertThat(documento.getValue()).doesNotContainKey("memory_embedding");
        assertThat(documento.getValue().get("metadata", Document.class))
                .containsEntry("session_id", id).containsEntry("approved_by", TurnosEvaluacion.OPERADOR)
                .containsEntry("customer_id", p.clienteId()).containsEntry("key", semilla.clave());
        var filtro = ArgumentCaptor.forClass(Bson.class);
        verify(memorias).deleteMany(filtro.capture());
        assertThat(filtro.getValue().toBsonDocument().toJson()).contains(semilla.id(), id, "metadata.session_id",
                "metadata.approved_by", TurnosEvaluacion.OPERADOR, "metadata.customer_id", p.clienteId().toString());
        verify(sesiones).saveIfAbsent(any());
        verify(mongo, times(2)).getCollection("customer_memory");
        verifyNoMoreInteractions(sesiones, mongo, memorias);
    }

    @Test
    void javaAnteriorVerificaTitularYClienteEnLaMismaTransaccionAntesDeBorrarEventos() {
        var tx = mock(ClientSession.class);
        var db = mock(MongoDatabase.class);
        MongoCollection<Document> coleccion = mock(MongoCollection.class);
        MongoCollection<Document> eventos = mock(MongoCollection.class);
        FindIterable<Document> encontrados = mock(FindIterable.class);
        when(db.getCollection("session")).thenReturn(coleccion);
        when(db.getCollection("session_event")).thenReturn(eventos);
        when(coleccion.find(eq(tx), any(Bson.class))).thenReturn(encontrados);
        when(sesiones.enTransaccion(any())).thenAnswer(inv ->
                inv.<MongoSessionRepository.OperacionTransaccional<Void>>getArgument(0).ejecutar(tx, db));
        var sinSemillas = ConjuntoPreguntas.cargar().preguntas().getFirst();
        var banco = banco(false);
        banco.limpiar(sinSemillas, "eval-test");
        verifyNoInteractions(eventos);
        verify(coleccion, never()).deleteOne(any(ClientSession.class), any(Bson.class));
        when(encontrados.first()).thenReturn(new Document());
        banco.limpiar(sinSemillas, "eval-test");
        var filtro = ArgumentCaptor.forClass(Bson.class);
        verify(coleccion).deleteOne(eq(tx), filtro.capture());
        assertThat(filtro.getValue().toBsonDocument().toJson()).contains("eval-test", "metadata.principal_name",
                TurnosEvaluacion.OPERADOR, "metadata.customer_id");
        verify(eventos).deleteMany(eq(tx), any(Bson.class));
    }
}
