package cloud.bigfito.rag.repository.memoriacliente;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import cloud.bigfito.rag.config.memoriacliente.MemoriaClienteProperties;
import cloud.bigfito.rag.model.memoriacliente.IdentificadorCliente;
import cloud.bigfito.rag.model.memoriacliente.MemoriaCliente;
import cloud.bigfito.rag.model.memoriacliente.NuevaMemoria;
import cloud.bigfito.rag.model.memoriacliente.TipoMemoria;
import com.mongodb.ErrorCategory;
import com.mongodb.MongoCommandException;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

/**
 * Implementación de {@link MemoriaClienteRepository} sobre {@code customer_memory}, con
 * documentos del driver para respetar el validador cerrado: sin {@code _class}, con
 * {@code customer_id} de 64 bits y vectores de tipo {@code double}.
 */
@Repository
public class MongoMemoriaClienteRepository implements MemoriaClienteRepository {

    public static final String COLECCION = "customer_memory";
    static final String INDICE_VECTORIAL = "memory_autoembed_index";
    static final int MAXIMO_LISTA = 50;
    private static final int CODIGO_LLAVE_DUPLICADA = 11000;

    private static final Logger log = LoggerFactory.getLogger(MongoMemoriaClienteRepository.class);

    private final MongoTemplate mongoTemplate;
    private final int mesesCaducidad;

    @Autowired
    public MongoMemoriaClienteRepository(MongoTemplate mongoTemplate, MemoriaClienteProperties properties) {
        this(mongoTemplate, properties.mesesCaducidad());
    }

    public MongoMemoriaClienteRepository(MongoTemplate mongoTemplate, int mesesCaducidad) {
        this.mongoTemplate = mongoTemplate;
        this.mesesCaducidad = mesesCaducidad;
    }

    @Override
    public String guardar(NuevaMemoria memoria, Instant ahora) {
        Long clienteId = IdentificadorCliente.validar(memoria.clienteId());
        Date momento = Date.from(ahora.truncatedTo(ChronoUnit.MILLIS));
        Document metadata = new Document("customer_id", clienteId)
                .append("kind", memoria.tipo().codigo())
                .append("session_id", memoria.sesionId())
                .append("approved_by", memoria.aprobadaPor())
                .append("approved_at", momento)
                .append("last_used_at", momento)
                .append("expires_at", Date.from(caducidad(ahora)));
        List<Double> vector = List.copyOf(memoria.vector());

        if (memoria.tipo() == TipoMemoria.RESUMEN) {
            Document resumen = new Document("_id", memoria.id())
                    .append("content", memoria.contenido())
                    .append("metadata", metadata);
            if (!vector.isEmpty()) {
                resumen.append("memory_embedding", vector);
            }
            coleccion().insertOne(resumen);
            log.info("Resumen de conversación guardado en la memoria del cliente (memoria={}).", memoria.id());
            return memoria.id();
        }

        metadata.append("key", memoria.clave().codigo());
        Bson filtro = Filters.and(
                Filters.eq("metadata.customer_id", clienteId),
                Filters.eq("metadata.kind", TipoMemoria.DATO.codigo()),
                Filters.eq("metadata.key", memoria.clave().codigo()));
        Bson cambio = Updates.combine(
                Updates.set("content", memoria.contenido()),
                vector.isEmpty() ? Updates.unset("memory_embedding") : Updates.set("memory_embedding", vector),
                Updates.set("metadata", metadata),
                Updates.setOnInsert("_id", memoria.id()));

        for (int intento = 0; ; intento++) {
            try {
                String id = ejecutarReemplazo(filtro, cambio);
                log.info("Dato del cliente guardado (clave={}, memoria={}).", memoria.clave().codigo(), id);
                return id;
            } catch (MongoWriteException | MongoCommandException ex) {
                if (!esLlaveDuplicada(ex) || intento > 0) {
                    throw ex;
                }
                log.info("Otro operador guardó la misma clave al mismo tiempo (11000); se reintenta y se reemplaza.");
            }
        }
    }

    /** Un solo {@code findOneAndUpdate} con upsert: reemplaza el dato existente o lo crea. */
    protected String ejecutarReemplazo(Bson filtro, Bson cambio) {
        Document guardado = coleccion().findOneAndUpdate(filtro, cambio, new FindOneAndUpdateOptions()
                .upsert(true)
                .returnDocument(ReturnDocument.AFTER)
                .projection(Projections.include("_id")));
        if (guardado == null) {
            throw new IllegalStateException("MongoDB no devolvió el dato guardado.");
        }
        return guardado.getString("_id");
    }

    @Override
    public List<MemoriaCliente> buscarRelevantes(Long clienteId, List<Double> vectorPregunta, int limite, Instant ahora) {
        return buscar(clienteId, new Document("path", "memory_embedding")
                .append("queryVector", vectorPregunta), limite, ahora);
    }

    @Override
    public List<MemoriaCliente> buscarPorTextoAtlas(Long clienteId, String pregunta, int limite, Instant ahora) {
        String texto = java.text.Normalizer.normalize(pregunta.strip(), java.text.Normalizer.Form.NFC);
        return buscar(clienteId, new Document("path", "content")
                .append("query", new Document("text", texto)), limite, ahora);
    }

    private List<MemoriaCliente> buscar(Long clienteId, Document consulta, int limite, Instant ahora) {
        Long id = IdentificadorCliente.validar(clienteId);
        Date momento = Date.from(ahora);
        Document filtroVigente = new Document("$and", List.of(
                new Document("metadata.customer_id", id),
                new Document("metadata.expires_at", new Document("$gt", momento))));
        List<Document> etapas = List.of(
                new Document("$vectorSearch", consulta.append("index", INDICE_VECTORIAL)
                        .append("exact", true)
                        .append("limit", limite)
                        .append("filter", filtroVigente)),
                new Document("$match", new Document("metadata.customer_id", id)
                        .append("metadata.expires_at", new Document("$gt", momento))),
                new Document("$set", new Document("score", new Document("$meta", "vectorSearchScore"))),
                new Document("$project", new Document("memory_embedding", 0)));

        List<MemoriaCliente> memorias = new ArrayList<>();
        for (Document doc : coleccion().aggregate(etapas)) {
            memorias.add(aMemoria(doc));
        }
        return List.copyOf(memorias);
    }

    @Override
    public long renovarUso(Long clienteId, List<String> ids, Instant ahora) {
        Long id = IdentificadorCliente.validar(clienteId);
        if (ids == null || ids.isEmpty()) {
            return 0L;
        }
        Date momento = Date.from(ahora.truncatedTo(ChronoUnit.MILLIS));
        return coleccion().updateMany(
                Filters.and(
                        Filters.in("_id", ids),
                        Filters.eq("metadata.customer_id", id),
                        Filters.gt("metadata.expires_at", Date.from(ahora))),
                Updates.combine(
                        Updates.set("metadata.last_used_at", momento),
                        Updates.set("metadata.expires_at", Date.from(caducidad(ahora))))
        ).getModifiedCount();
    }

    @Override
    public List<MemoriaCliente> listarVigentes(Long clienteId, Instant ahora) {
        Long id = IdentificadorCliente.validar(clienteId);
        List<MemoriaCliente> memorias = new ArrayList<>();
        // El orden coincide con el índice memoria_cliente: customer_id + kind + approved_at descendente.
        for (Document doc : coleccion()
                .find(Filters.and(
                        Filters.eq("metadata.customer_id", id),
                        Filters.gt("metadata.expires_at", Date.from(ahora))))
                .projection(Projections.exclude("memory_embedding"))
                .sort(Sorts.orderBy(Sorts.ascending("metadata.kind"), Sorts.descending("metadata.approved_at")))
                .limit(MAXIMO_LISTA)) {
            memorias.add(aMemoria(doc));
        }
        return List.copyOf(memorias);
    }

    /** 12 meses después de {@code desde}, en UTC, igual que {@code caducidadDeMemoria}. */
    Instant caducidad(Instant desde) {
        return desde.truncatedTo(ChronoUnit.MILLIS).atOffset(ZoneOffset.UTC).plusMonths(mesesCaducidad).toInstant();
    }

    private MongoCollection<Document> coleccion() {
        return mongoTemplate.getCollection(COLECCION);
    }

    private static boolean esLlaveDuplicada(RuntimeException ex) {
        if (ex instanceof MongoWriteException escritura) {
            return escritura.getError().getCode() == CODIGO_LLAVE_DUPLICADA
                    || escritura.getError().getCategory() == ErrorCategory.DUPLICATE_KEY;
        }
        return ex instanceof MongoCommandException comando && comando.getErrorCode() == CODIGO_LLAVE_DUPLICADA;
    }

    private static MemoriaCliente aMemoria(Document doc) {
        Document meta = doc.get("metadata", Document.class);
        Number puntaje = doc.get("score", Number.class);
        return new MemoriaCliente(
                doc.getString("_id"),
                ((Number) meta.get("customer_id")).longValue(),
                TipoMemoria.desdeCodigo(meta.getString("kind")),
                meta.getString("key"),
                doc.getString("content"),
                meta.getString("session_id"),
                meta.getString("approved_by"),
                instante(meta.getDate("approved_at")),
                instante(meta.getDate("last_used_at")),
                instante(meta.getDate("expires_at")),
                puntaje != null ? puntaje.doubleValue() : 0.0d
        );
    }

    private static Instant instante(@Nullable Date fecha) {
        return fecha != null ? fecha.toInstant() : Instant.EPOCH;
    }
}
