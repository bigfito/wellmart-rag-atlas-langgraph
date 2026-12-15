package cloud.bigfito.rag.evaluacion;

import java.time.Instant;
import java.util.List;

import cloud.bigfito.rag.config.memoriacliente.MemoriaClienteProperties;
import cloud.bigfito.rag.model.memoriacliente.ClaveMemoria;
import cloud.bigfito.rag.model.memoriacliente.ExcepcionMemoriaCliente;
import cloud.bigfito.rag.model.memoriacliente.NuevaMemoria;
import cloud.bigfito.rag.model.memoriacliente.TipoMemoria;
import cloud.bigfito.rag.repository.memoriacliente.MemoriaClienteRepository;
import cloud.bigfito.rag.repository.memoriacliente.MongoMemoriaClienteRepository;
import cloud.bigfito.rag.service.copiloto.CopilotoService;
import com.mongodb.MongoWriteException;
import com.mongodb.ServerAddress;
import com.mongodb.WriteError;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import org.bson.BsonDocument;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class AplicacionLocalTests {
    private static final String EFIMERO = "prueba10f-0123abcdef";
    private static final Instant AHORA = Instant.parse("2026-12-15T12:00:00Z");
    private static final Bson PREFERENCIA = Filters.and(Filters.eq("metadata.customer_id", 1L),
            Filters.eq("metadata.kind", "fact"), Filters.eq("metadata.key", "delivery_preference"));
    private final MemoriaClienteProperties propiedades = MemoriaClienteProperties.conPuntaje(0.66);
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    @SuppressWarnings("unchecked")
    private final MongoCollection<Document> coleccion = mock(MongoCollection.class);

    private MemoriaClienteRepository local() {
        when(mongo.getCollection("customer_memory")).thenReturn(coleccion);
        return new AplicacionLocal.MemoriasLocales(mongo, propiedades);
    }

    @ParameterizedTest
    @ValueSource(strings = {"otro", "nuevo"})
    void efimeroSoloPuedeCrearInclusoSiSeRepiteElId(String segundoId) {
        var repo = local();
        var choque = duplicada();
        when(coleccion.findOneAndUpdate(any(Bson.class), any(Bson.class), any(FindOneAndUpdateOptions.class)))
                .thenReturn(new Document("_id", "nuevo")).thenThrow(choque);

        assertThat(repo.guardar(dato("nuevo", EFIMERO), AHORA)).isEqualTo("nuevo");
        assertThatThrownBy(() -> repo.guardar(dato(segundoId, EFIMERO), AHORA))
                .hasCause(choque).isInstanceOfSatisfying(ExcepcionMemoriaCliente.class,
                        ex -> assertThat(ex.codigo()).isEqualTo(ExcepcionMemoriaCliente.Codigo.PROPUESTA_NO_PERMITIDA));

        // Una sola escritura por petición, sin lectura previa ni reintento al perder la carrera.
        var filtros = ArgumentCaptor.forClass(Bson.class);
        var cambios = ArgumentCaptor.forClass(Bson.class);
        var opciones = ArgumentCaptor.forClass(FindOneAndUpdateOptions.class);
        verify(coleccion, times(2)).findOneAndUpdate(filtros.capture(), cambios.capture(), opciones.capture());
        verifyNoMoreInteractions(coleccion);
        var soloCrear = Filters.and(PREFERENCIA, Filters.exists("_id", false)).toBsonDocument();
        assertThat(filtros.getAllValues()).allSatisfy(f -> assertThat(f.toBsonDocument()).isEqualTo(soloCrear));
        assertThat(opciones.getAllValues()).allMatch(FindOneAndUpdateOptions::isUpsert);
        assertThat(cambios.getAllValues())
                .extracting(c -> c.toBsonDocument().getDocument("$setOnInsert").getString("_id").getValue())
                .containsExactly("nuevo", segundoId);
        assertThat(cambios.getAllValues()).allSatisfy(c -> {
            var metadata = c.toBsonDocument().getDocument("$set").getDocument("metadata");
            assertThat(metadata.getString("approved_by").getValue()).isEqualTo(EFIMERO);
            assertThat(metadata.getString("kind").getValue()).isEqualTo("fact");
            assertThat(metadata.getString("key").getValue()).isEqualTo("delivery_preference");
            assertThat(metadata.getInt64("customer_id").getValue()).isEqualTo(1L);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {TurnosEvaluacion.OPERADOR, "prueba10f-0123abcde", "prueba10f-0123abcdef0",
            "prueba10f-0123abcdeF", "otro-prueba10f-0123abcdef"})
    void operadorNormalConservaElUpsertYElReintento(String operador) {
        var repo = local();
        when(coleccion.findOneAndUpdate(any(Bson.class), any(Bson.class), any(FindOneAndUpdateOptions.class)))
                .thenThrow(duplicada()).thenReturn(new Document("_id", "anterior"));

        assertThat(repo.guardar(dato("nuevo", operador), AHORA)).isEqualTo("anterior");
        var filtros = ArgumentCaptor.forClass(Bson.class);
        verify(coleccion, times(2)).findOneAndUpdate(filtros.capture(), any(Bson.class),
                argThat(FindOneAndUpdateOptions::isUpsert));
        assertThat(filtros.getAllValues()).allSatisfy(f ->
                assertThat(f.toBsonDocument()).isEqualTo(PREFERENCIA.toBsonDocument()));
        verifyNoMoreInteractions(coleccion);
    }

    @Test
    void resumenDeEfimeroConservaLaInsercionHabitual() {
        var resumen = new NuevaMemoria("resumen", 1L, TipoMemoria.RESUMEN, null,
                "Resumen.", List.of(0.1), "sesion", EFIMERO);
        assertThat(local().guardar(resumen, AHORA)).isEqualTo("resumen");
        verify(coleccion).insertOne(any(Document.class));
        verifyNoMoreInteractions(coleccion);
    }

    @Test
    void soloLaFuenteLocalCambiaElRepositorioPrincipal() {
        assertThat(repositorioDe(AplicacionLocal.MemoriasLocales.class))
                .isExactlyInstanceOf(AplicacionLocal.MemoriasLocales.class);
        assertThat(repositorioDe(EvaluacionSpringConfig.class)).isExactlyInstanceOf(MongoMemoriaClienteRepository.class);
    }

    private MemoriaClienteRepository repositorioDe(Class<?> fuente) {
        try (var ctx = new AnnotationConfigApplicationContext()) {
            ctx.setEnvironment(new MockEnvironment());
            EvaluacionSpringConfig.aislarPruebas(ctx);
            ctx.registerBean(MongoTemplate.class, () -> mongo);
            ctx.registerBean(MemoriaClienteProperties.class, () -> propiedades);
            ctx.registerBean(CopilotoService.class, () -> mock(CopilotoService.class));
            ctx.register(MongoMemoriaClienteRepository.class, fuente);
            ctx.refresh();
            return ctx.getBean(MemoriaClienteRepository.class);
        }
    }

    private static NuevaMemoria dato(String id, String operador) {
        return new NuevaMemoria(id, 1L, TipoMemoria.DATO, ClaveMemoria.PREFERENCIA_ENTREGA,
                "Prefiere recoger sus compras en línea en la tienda.", List.of(0.1), "sesion", operador);
    }

    private static MongoWriteException duplicada() {
        return new MongoWriteException(new WriteError(11000, "memoria_dato_unico", new BsonDocument()),
                new ServerAddress(), List.of());
    }
}
