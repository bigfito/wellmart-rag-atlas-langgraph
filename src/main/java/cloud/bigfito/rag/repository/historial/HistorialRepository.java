package cloud.bigfito.rag.repository.historial;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cloud.bigfito.rag.model.conversacion.rastro.EventoRastro;
import cloud.bigfito.rag.model.historial.FilaHistorial;
import cloud.bigfito.rag.model.historial.PaginaCruda;

/**
 * Lectura de {@code session} para el historial de un cliente (RF-30).
 * No escribe y no devuelve el vector del título.
 */
public interface HistorialRepository {

    PaginaCruda listar(long clienteId, boolean ascendente, int pagina, int tamano, Instant ahora);

    List<FilaHistorial> buscarTexto(long clienteId, String consulta, int limite, Instant ahora);

    List<FilaHistorial> buscarSemantica(long clienteId, List<Double> vector, int limite, Instant ahora);

    List<FilaHistorial> buscarSemanticaAtlas(long clienteId, String consulta, int limite, Instant ahora);

    List<FilaHistorial> buscarHibrida(
            long clienteId,
            String consulta,
            @org.jspecify.annotations.Nullable List<Double> vector,
            int limite,
            int porBusqueda,
            double puntajeMinimoSemantico,
            Instant ahora
    );

    Optional<FilaHistorial> buscarVigente(String conversacionId, long clienteId, Instant ahora);

    List<EventoRastro> eventos(String conversacionId, Instant ahora);
}
