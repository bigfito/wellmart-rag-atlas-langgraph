package cloud.bigfito.rag.repository.historial;

import java.util.Date;
import java.util.List;

import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MongoHistorialRepositoryTests {

    private static final Date AHORA = Date.from(java.time.Instant.parse("2026-12-11T18:00:00Z"));
    private static final long CLIENTE = 920001L;

    @Test
    @DisplayName("la búsqueda de texto filtra al cliente dentro y otra vez después, y no devuelve el vector")
    void laBusquedaDeTextoFiltraAlClienteYNoDevuelveElVector() {
        List<Document> etapas = MongoHistorialRepository.pipelineTexto(CLIENTE, "devolución", 100, AHORA);
        String todo = etapas.toString();

        assertThat(etapas.getFirst().containsKey("$search")).isTrue();
        assertThat(todo).contains("session_text_index");
        assertThat(todo).contains("metadata.title");
        assertThat(cantidad(etapas, "$match")).isEqualTo(1);
        assertThat(filtroPosterior(etapas).toString()).contains("customer_id").contains("expires_at");
        assertThat(etapas.getLast().toString()).contains("title_embedding");
    }

    @Test
    @DisplayName("la búsqueda semántica es exacta, filtra al cliente y vuelve a comprobar la vigencia")
    void laBusquedaSemanticaFiltraAlClienteYLaVigencia() {
        List<Document> etapas = MongoHistorialRepository.pipelineSemantica(CLIENTE, List.of(0.1d, 0.2d), 100, AHORA);
        String vector = etapas.getFirst().toString();

        assertThat(vector).contains("session_autoembed_index").contains("exact").contains("title_embedding");
        assertThat(vector).contains(String.valueOf(CLIENTE));
        assertThat(cantidad(etapas, "$match")).isEqualTo(1);
        assertThat(filtroPosterior(etapas).toString()).contains("expires_at");
        assertThat(etapas.getLast().toString()).contains("title_embedding=0");
    }

    @Test
    void atlasFusionaConTextoEnElIndiceVectorialYConservaLosFiltros() {
        List<Document> etapas = MongoHistorialRepository.pipelineHibrida(
                CLIENTE, "devolución", null, 10, 20, 0.69d, AHORA);
        assertThat(etapas.getFirst().toString()).contains("session_autoembed_index", "metadata.title",
                "text=devolución", "metadata.customer_id", "expires_at").doesNotContain("queryVector");
        assertThat(filtroPosterior(etapas).toString()).contains("customer_id", "expires_at");
    }

    @Test
    @DisplayName("la híbrida fusiona texto y semántica y conserva el puntaje de la parte semántica")
    void laHibridaFusionaYConservaElPuntajeSemantico() {
        List<Document> etapas = MongoHistorialRepository.pipelineHibrida(
                CLIENTE, "envío", List.of(0.3d), 100, 100, 0.69d, AHORA);
        String todo = etapas.toString();

        assertThat(etapas.getFirst().containsKey("$rankFusion")).isTrue();
        assertThat(todo).contains("semantica").contains("texto").contains("scoreDetails");
        assertThat(cantidad(etapas, "$match")).isEqualTo(2);
        assertThat(todo).contains("puntajeSemantico").contains("origen.texto").contains("$limit");
        assertThat(etapas.indexOf(etapas.stream().filter(e -> e.containsKey("$limit")).findFirst().orElseThrow()))
                .isGreaterThan(etapas.indexOf(etapas.stream()
                        .filter(e -> e.containsKey("$match") && e.toString().contains("origen.texto"))
                        .findFirst().orElseThrow()));
        assertThat(todo).contains("title_embedding");
    }

    @Test
    @DisplayName("una fila híbrida solo de texto no se marca como coincidencia semántica")
    void unaFilaHibridaSoloDeTextoNoSeMarcaComoSemantica() {
        Document doc = new Document("_id", "hist-1")
                .append("created_at", AHORA)
                .append("score", 0.4d)
                .append("puntajeSemantico", 0.1d)
                .append("origen", new Document("texto", 1))
                .append("metadata", new Document("title", "Devolución del pedido").append("principal_name", "ana.operadora"));

        var fila = MongoHistorialRepository.mapear(doc, MongoHistorialRepository.ModoPuntaje.HIBRIDA);

        assertThat(fila.coincidioPorTexto()).isTrue();
        assertThat(fila.puntajeSemantico()).isEqualTo(0.1d);
        assertThat(fila.titulo()).isEqualTo("Devolución del pedido");
    }

    private static long cantidad(List<Document> etapas, String clave) {
        return etapas.stream().filter(etapa -> etapa.containsKey(clave)).count();
    }

    private static Document filtroPosterior(List<Document> etapas) {
        return etapas.stream()
                .filter(etapa -> etapa.containsKey("$match"))
                .findFirst()
                .orElseThrow()
                .get("$match", Document.class);
    }
}
