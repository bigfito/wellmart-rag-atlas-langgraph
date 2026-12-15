package cloud.bigfito.rag.evaluacion;

import java.net.URI;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;
import cloud.bigfito.rag.service.orquestacion.InteropGrafoTests;
import cloud.bigfito.rag.service.orquestacion.canal.CanalGrafo;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.ssl.SslBundles;

/** Comprueba el inicializador real sin escanear la aplicación ni crear clientes de datos. */
public final class PruebaCanal10G {
    public static void main(String[] args) {
        System.setProperty("evaluacion.modo", "recuperacion");
        try (var contexto = new SpringApplicationBuilder(PruebaCanal10G.class)
                .web(WebApplicationType.NONE)
                .initializers(EvaluacionSpringConfig::aislarPruebas)
                .run(args)) {
            var tls = contexto.getBean(SslBundles.class).getBundle("orquestacion").createSslContext();
            var canal = new CanalGrafo(URI.create("wss://localhost:8765/v2/turnos"), tls);
            if (!"ANSWER".equals(InteropGrafoTests.pedido(canal))) throw new IllegalStateException();
            var json = JsonMapper.builder().build();
            var informe = new InformeEvaluacion("recuperacion", "prueba", 0, 0, 0, 0,
                    Map.of(), List.of(), null, List.of(), 0, 0, BigDecimal.ZERO, BigDecimal.ZERO);
            json.writeValue(Path.of("prueba.json").toFile(), informe);
        }
    }
}
