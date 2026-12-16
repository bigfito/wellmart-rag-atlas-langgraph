package cloud.bigfito.rag.evaluacion;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import cloud.bigfito.rag.config.memoriacliente.MemoriaClienteProperties;
import cloud.bigfito.rag.model.memoriacliente.ClaveMemoria;
import cloud.bigfito.rag.model.memoriacliente.TipoMemoria;
import cloud.bigfito.rag.repository.historial.MongoHistorialRepository;
import cloud.bigfito.rag.repository.memoria.MongoSessionRepository;
import cloud.bigfito.rag.repository.memoriacliente.MongoMemoriaClienteRepository;
import cloud.bigfito.rag.service.memoriacliente.MemoriaClienteService;
import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.MongoCredential;
import com.mongodb.client.MongoClients;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

/** Sonda exclusiva del M20. No requiere un modelo de chat ni una JVM web. */
public final class PruebaAutoEmbed {
    private static final String TITULO = "¿Cómo puedo devolver una compra por paquetería?";
    private static final String PREGUNTA = "¿En qué estado está mi pedido WM-0011 y cómo prefiero hacer mis devoluciones?";

    private static void exigir(boolean ok) {
        if (!ok) throw new IllegalStateException("Control de autoEmbed");
    }

    public static void main(String[] args) throws Exception {
        String host = System.getenv("OLA10_HOST");
        exigir("6b20c24a75683a4de610899e".equals(System.getenv("OLA10_PROJECT_ID"))
                && host.matches("bigcluster-langgraph\\.[a-z0-9]+\\.mongodb\\.net"));
        var cred = MongoCredential.createCredential("wellmart_app", "admin",
                System.getenv("TF_VAR_app_password").toCharArray());
        var cfg = MongoClientSettings.builder().applyConnectionString(new ConnectionString("mongodb+srv://" + host))
                .credential(cred).applyToSslSettings(s -> s.enabled(true)).build();
        try (var client = MongoClients.create(cfg)) {
            var db = new MongoTemplate(client, "wellmart");
            var sesiones = db.getCollection("session");
            var memorias = db.getCollection("customer_memory");
            var historial = new MongoHistorialRepository(db);
            var repo = new MongoMemoriaClienteRepository(db, 12);
            var servicio = new MemoriaClienteService(repo, null, null,
                    MemoriaClienteProperties.conPuntaje(0.66), Clock.systemUTC());
            long cliente = ThreadLocalRandom.current().nextLong(1L << 40, 1L << 48);
            var id = "autoembed-" + UUID.randomUUID();
            var propio = new Document("_id", id).append("metadata.customer_id", cliente);
            var aprobada = new Document("metadata.session_id", id).append("metadata.customer_id", cliente)
                    .append("metadata.approved_by", id);
            var ahora = Instant.now();
            var futuro = ahora.plus(Duration.ofDays(400));
            var filtro = new Document("metadata.customer_id", cliente);
            exigir(sesiones.countDocuments(filtro) == 0 && memorias.countDocuments(filtro) == 0);
            Document resultado = new Document();
            try {
                sesiones.insertOne(new Document("_id", id).append("created_at", Date.from(ahora))
                        .append("expires_at", Date.from(ahora.plusSeconds(900)))
                        .append("last_seq", 0L).append("event_version", 0L)
                        .append("metadata", new Document("customer_id", cliente).append("principal_name", id)));
                var repoSesiones = new MongoSessionRepository(db.getMongoDatabaseFactory(),
                        Duration.ofMinutes(15), Clock.systemUTC());
                exigir(repoSesiones.ponerTitulo(id, TITULO, null));
                var mid = servicio.guardarAprobada(cliente, TipoMemoria.DATO, ClaveMemoria.PREFERENCIA_DEVOLUCION,
                        "Prefiere devolver sus compras por paquetería.", id, id);
                exigir(!sesiones.find(propio).first().containsKey("title_embedding")
                        && !memorias.find(aprobada).first().containsKey("memory_embedding"));
                long inicio = System.nanoTime();
                while (true) {
                    var titulos = historial.buscarSemanticaAtlas(cliente, "Devolver una compra por paquetería", 5, ahora);
                    var datos = repo.buscarPorTextoAtlas(cliente, PREGUNTA, 5, ahora);
                    if (!titulos.isEmpty() && !datos.isEmpty()) {
                        exigir(titulos.getFirst().id().equals(id) && datos.getFirst().id().equals(mid));
                        resultado.append("historial", titulos.getFirst().puntajeSemantico())
                                .append("memoria", datos.getFirst().puntaje())
                                .append("esperaMs", (System.nanoTime() - inicio) / 1_000_000);
                        break;
                    }
                    exigir(System.nanoTime() - inicio < Duration.ofSeconds(90).toNanos());
                    Thread.sleep(1000);
                }
                var mezcla = historial.buscarHibrida(cliente, "devolver compra", null, 5, 10, 0.69, ahora);
                exigir(mezcla.size() == 1 && mezcla.getFirst().id().equals(id));
                exigir(historial.buscarSemanticaAtlas(cliente + 1, TITULO, 5, ahora).isEmpty());
                exigir(historial.buscarSemanticaAtlas(cliente, TITULO, 5, futuro).isEmpty());
                exigir(repo.buscarPorTextoAtlas(cliente + 1, PREGUNTA, 5, ahora).isEmpty());
                exigir(repo.buscarPorTextoAtlas(cliente, PREGUNTA, 5, futuro).isEmpty());
                resultado.append("hibrida", true).append("aislamiento", true).append("caducidad", true);
                resultado.append("recuperada", servicio.recuperarParaTurno(cliente, PREGUNTA).memorias().size() == 1);
            } finally {
                try {
                    memorias.deleteOne(aprobada);
                } finally {
                    sesiones.deleteOne(propio);
                }
                exigir(sesiones.countDocuments(propio) == 0 && memorias.countDocuments(aprobada) == 0);
            }
            Files.writeString(Path.of("../../target/atlas-autoembed-prueba.json"), resultado.toJson());
            exigir(resultado.getBoolean("recuperada") && resultado.getDouble("historial") >= 0.69);
        }
    }
}
