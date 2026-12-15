package cloud.bigfito.rag.evaluacion;

import java.io.OutputStream;
import java.io.PrintStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.regex.Pattern;

import cloud.bigfito.rag.WellmartRagApplication;
import cloud.bigfito.rag.config.memoriacliente.MemoriaClienteProperties;
import cloud.bigfito.rag.model.memoriacliente.ExcepcionMemoriaCliente;
import cloud.bigfito.rag.model.memoriacliente.NuevaMemoria;
import cloud.bigfito.rag.model.memoriacliente.TipoMemoria;
import cloud.bigfito.rag.repository.memoriacliente.MongoMemoriaClienteRepository;
import cloud.bigfito.rag.service.orquestacion.InteropGrafoTests;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import cloud.bigfito.rag.service.orquestacion.canal.CanalGrafo;
import com.mongodb.MongoException;
import com.mongodb.client.model.Filters;
import org.bson.conversions.Bson;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Aplicación de demostración local. La identidad mTLS llega por una tubería privada. */
public final class AplicacionLocal {
    private AplicacionLocal() {}

    /** Solo se registra como fuente explícita de esta aplicación. */
    @Primary
    static class MemoriasLocales extends MongoMemoriaClienteRepository {
        private static final Pattern EFIMERO = Pattern.compile("prueba10f-[a-f0-9]{10}");
        private final MongoMemoriaClienteRepository soloCrear;

        MemoriasLocales(MongoTemplate mongo, MemoriaClienteProperties propiedades) {
            super(mongo, propiedades);
            soloCrear = new MongoMemoriaClienteRepository(mongo, propiedades) {
                @Override
                protected String ejecutarReemplazo(Bson filtro, Bson cambio) {
                    // Todo documento existente tiene _id. El upsert solo puede insertar con el
                    // _id de $setOnInsert y memoria_dato_unico arbitra la carrera por cliente y clave.
                    try {
                        return super.ejecutarReemplazo(Filters.and(filtro, Filters.exists("_id", false)), cambio);
                    } catch (MongoException ex) {
                        if (ex.getCode() != 11000) throw ex;
                        // Rechazar antes de que guardar reintente la clave duplicada.
                        throw new ExcepcionMemoriaCliente(ExcepcionMemoriaCliente.Codigo.PROPUESTA_NO_PERMITIDA,
                                "La demostración no puede reemplazar una preferencia existente.", ex);
                    }
                }
            };
        }

        @Override
        public String guardar(NuevaMemoria memoria, Instant ahora) {
            if (memoria.tipo() == TipoMemoria.DATO && EFIMERO.matcher(memoria.aprobadaPor()).matches()) {
                return soloCrear.guardar(memoria, ahora);
            }
            return super.guardar(memoria, ahora);
        }
    }

    public static void main(String[] args) {
        PrintStream estado = System.out;
        var silencio = new PrintStream(OutputStream.nullOutputStream());
        System.setOut(silencio);
        System.setErr(silencio);
        String etapa = "SPRING";
        try (var ctx = new SpringApplicationBuilder(WellmartRagApplication.class)
                .web(WebApplicationType.SERVLET)
                .initializers(EvaluacionSpringConfig::aislarPruebas)
                .sources(MemoriasLocales.class)
                .run("--spring.profiles.active=atlas,ola10", "--evaluacion.identidad=stdin",
                        "--spring.ai.model.chat=anthropic", "--spring.ai.anthropic.max-retries=0",
                        "--server.address=127.0.0.1", "--server.port=8081", "--spring.main.banner-mode=off",
                        "--logging.file.name=", "--logging.file.path=", "--logging.level.root=OFF")) {
            etapa = "MOTOR";
            if (!"langgraph".equals(ctx.getBean(MotorTurno.class).nombre())
                    || !(ctx.getBean(ChatModel.class) instanceof AnthropicChatModel)) {
                throw new IllegalStateException();
            }
            etapa = "POSTGRES";
            if (!EvaluacionAplicacion.pedidoAjeno(ctx.getBean(JdbcClient.class), 1L)) {
                throw new IllegalStateException();
            }
            etapa = "CANAL";
            var ssl = ctx.getBean(SslBundles.class).getBundle("orquestacion").createSslContext();
            var canal = new CanalGrafo(URI.create("wss://localhost:8765/v2/turnos"), ssl);
            if (!"ANSWER".equals(InteropGrafoTests.pedido(canal))) throw new IllegalStateException();
            estado.println("READY");
            estado.flush();
            // Cierre al terminar el supervisor. No se aceptan órdenes por HTTP.
            System.in.read();
        } catch (Throwable error) {
            estado.println("ERROR " + etapa + " " + error.getClass().getSimpleName());
            estado.flush();
            System.exit(1);
        }
    }
}
