package cloud.bigfito.rag.config;

import java.net.URI;
import java.util.Set;

import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import cloud.bigfito.rag.service.orquestacion.canal.CanalGrafo;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

/** La integración solo se habilita en el destino de ensayo, antes de crear los clientes. */
@Configuration(proxyBeanMethods = false)
class ConfiguracionOrquestacion {
    private static final String MOTOR = "wellmart.orquestacion.motor";

    @Bean
    static BeanFactoryPostProcessor validarOrquestacion(Environment env) {
        return factory -> {
            String motor = env.getProperty(MOTOR, "java");
            if (!Set.of("java", "langgraph").contains(motor))
                throw new IllegalStateException("Motor no reconocido");
            if (!env.matchesProfiles("ola10")) {
                if (!"java".equals(motor))
                    throw new IllegalStateException("LangGraph requiere los perfiles atlas y ola10");
                return;
            }
            if (!env.matchesProfiles("atlas") || env.matchesProfiles("local", "seed")
                    || !env.getProperty("WELLMART_ATLAS_HOST", "")
                          .matches("bigcluster-langgraph[.][a-z0-9]+[.]mongodb[.]net")
                    || !"jdbc:postgresql://127.0.0.1:55432/wellmart_ola10".equals(
                          env.getProperty("spring.datasource.url"))
                    || !"wellmart_copilot".equals(env.getProperty("spring.datasource.username"))) {
                throw new IllegalStateException("Revisar el destino de Atlas y el clon PostgreSQL de ola10");
            }
        };
    }

    @Bean
    @Profile("ola10")
    MotorTurno motorTurno(Environment env, ServicioAdmisionEjecucion admision, ObjectProvider<SslBundles> bundles) {
        if ("java".equals(env.getProperty(MOTOR, "java"))) return new MotorTurno(admision, null);
        var bundle = bundles.getObject().getBundle("orquestacion");
        if (bundle.getStores().getKeyStore()==null || bundle.getStores().getTrustStore()==null)
            throw new IllegalStateException("Se requieren identidad y autoridad de orquestación");
        return new MotorTurno(admision, new CanalGrafo(
                URI.create("wss://localhost:8765/v2/turnos"), bundle.createSslContext()));
    }
}
