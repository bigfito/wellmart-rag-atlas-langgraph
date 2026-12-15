package cloud.bigfito.rag.repository.memoriacliente;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import cloud.bigfito.rag.model.memoriacliente.ClaveMemoria;
import cloud.bigfito.rag.model.memoriacliente.ExcepcionMemoriaCliente;
import cloud.bigfito.rag.model.memoriacliente.NuevaMemoria;
import cloud.bigfito.rag.model.memoriacliente.TipoMemoria;
import com.mongodb.MongoWriteException;
import com.mongodb.ServerAddress;
import com.mongodb.WriteError;
import org.bson.BsonDocument;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Pruebas sin base de datos del almacén de {@code customer_memory} (RF-04 y RF-44).
 */
class MongoMemoriaClienteRepositoryTests {

    private static final Instant AHORA = Instant.parse("2026-12-11T18:00:00Z");
    private static final List<Double> VECTOR = Collections.nCopies(1024, 0.03125d);

    @Test
    void clienteVacioCeroONegativoSeRechazaAntesDeConsultar() {
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        MongoMemoriaClienteRepository repositorio = new MongoMemoriaClienteRepository(mongoTemplate, 12);

        for (Long invalido : new Long[] {null, 0L, -1L, -910001L}) {
            assertThatThrownBy(() -> repositorio.buscarRelevantes(invalido, VECTOR, 5, AHORA))
                    .isInstanceOf(ExcepcionMemoriaCliente.class)
                    .extracting(ex -> ((ExcepcionMemoriaCliente) ex).codigo())
                    .isEqualTo(ExcepcionMemoriaCliente.Codigo.CLIENTE_INVALIDO);
            assertThatThrownBy(() -> repositorio.listarVigentes(invalido, AHORA))
                    .isInstanceOf(ExcepcionMemoriaCliente.class);
            assertThatThrownBy(() -> repositorio.renovarUso(invalido, List.of("mem2-a"), AHORA))
                    .isInstanceOf(ExcepcionMemoriaCliente.class);
            assertThatThrownBy(() -> repositorio.guardar(dato(invalido, "Prefiere devolver sus compras en la tienda física de su país."), AHORA))
                    .isInstanceOf(ExcepcionMemoriaCliente.class);
        }
        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void dosOperadoresALaVezElQueChocaConLaLlaveUnicaReintentaUnaVez() {
        AtomicInteger intentos = new AtomicInteger();
        MongoMemoriaClienteRepository repositorio = new MongoMemoriaClienteRepository(mock(MongoTemplate.class), 12) {
            @Override
            protected String ejecutarReemplazo(Bson filtro, Bson cambio) {
                if (intentos.incrementAndGet() == 1) {
                    throw llaveDuplicada();
                }
                return "mem2-existente";
            }
        };

        String id = repositorio.guardar(dato(910001L, "Prefiere devolver sus compras en la tienda física de su país."), AHORA);

        assertThat(id).isEqualTo("mem2-existente");
        assertThat(intentos).hasValue(2);
    }

    @Test
    void unaSegundaLlaveDuplicadaSeguidaNoSeOcultaYSePropaga() {
        MongoMemoriaClienteRepository repositorio = new MongoMemoriaClienteRepository(mock(MongoTemplate.class), 12) {
            @Override
            protected String ejecutarReemplazo(Bson filtro, Bson cambio) {
                throw llaveDuplicada();
            }
        };

        assertThatThrownBy(() -> repositorio.guardar(dato(910001L, "Prefiere devolver sus compras en la tienda física de su país."), AHORA))
                .isInstanceOf(MongoWriteException.class);
    }

    @Test
    void laCaducidadEsDoceMesesDespuesEnUtcComoCaducidadDeMemoria() {
        MongoMemoriaClienteRepository repositorio = new MongoMemoriaClienteRepository(mock(MongoTemplate.class), 12);

        assertThat(repositorio.caducidad(Instant.parse("2026-12-11T18:00:00.123456Z")))
                .isEqualTo(Instant.parse("2027-12-11T18:00:00.123Z"));
        assertThat(repositorio.caducidad(Instant.parse("2028-02-29T10:00:00Z")))
                .isEqualTo(Instant.parse("2029-02-28T10:00:00Z"));
    }

    @Test
    void unDatoSinClaveOUnResumenConClaveNoSePuedenConstruir() {
        assertThatThrownBy(() -> new NuevaMemoria("mem2-x", 910001L, TipoMemoria.DATO, null,
                "Prefiere devolver sus compras en la tienda física de su país.", VECTOR, "mem2-s", "prueba.it.mem"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NuevaMemoria("mem2-x", 910001L, TipoMemoria.RESUMEN,
                ClaveMemoria.PREFERENCIA_DEVOLUCION, "Resumen.", VECTOR, "mem2-s", "prueba.it.mem"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static NuevaMemoria dato(Long clienteId, String contenido) {
        return new NuevaMemoria("mem2-nuevo", clienteId, TipoMemoria.DATO, ClaveMemoria.PREFERENCIA_DEVOLUCION,
                contenido, VECTOR, "mem2-sesion", "prueba.it.mem");
    }

    private static MongoWriteException llaveDuplicada() {
        return new MongoWriteException(
                new WriteError(11000, "E11000 duplicate key error", new BsonDocument()),
                new ServerAddress(),
                List.of());
    }
}
