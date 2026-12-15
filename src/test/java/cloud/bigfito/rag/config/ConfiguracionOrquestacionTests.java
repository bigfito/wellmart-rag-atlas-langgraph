package cloud.bigfito.rag.config;

import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;

class ConfiguracionOrquestacionTests {
    private static final String MOTOR = "wellmart.orquestacion.motor";
    private final DefaultListableBeanFactory fabrica = new DefaultListableBeanFactory();
    private final MockEnvironment env = new MockEnvironment()
            .withProperty("WELLMART_ATLAS_HOST", "bigcluster-langgraph.abc123.mongodb.net")
            .withProperty("spring.datasource.url", "jdbc:postgresql://127.0.0.1:55432/wellmart_ola10")
            .withProperty("spring.datasource.username", "wellmart_copilot");

    private void validar(String... perfiles) {
        env.setActiveProfiles(perfiles);
        ConfiguracionOrquestacion.validarOrquestacion(env).postProcessBeanFactory(fabrica);
    }

    @Test void javaPorOmisionNoExigeCanal() {
        validar("atlas");
        validar("ola10", "atlas");
        var motor = new ConfiguracionOrquestacion().motorTurno(env, mock(ServicioAdmisionEjecucion.class),
                fabrica.getBeanProvider(SslBundles.class));
        assertThat(motor.nombre()).isEqualTo("java");
        assertThat(motor.canal()).isNull();
    }

    @Test void grafoRequiereAislamientoEIdentidad() {
        env.setProperty(MOTOR, "langgraph");
        assertThatIllegalStateException().isThrownBy(() -> validar("atlas"));
        assertThatIllegalStateException().isThrownBy(() -> validar("ola10"));
        assertThatIllegalStateException().isThrownBy(() -> validar("ola10", "atlas", "local"));
        assertThatIllegalStateException().isThrownBy(() -> validar("ola10", "atlas", "seed"));
        validar("ola10", "atlas");
        assertThatThrownBy(() -> new ConfiguracionOrquestacion().motorTurno(env,
                mock(ServicioAdmisionEjecucion.class), fabrica.getBeanProvider(SslBundles.class)))
                .isInstanceOf(org.springframework.beans.factory.NoSuchBeanDefinitionException.class);
    }

    @Test void rechazaDestinoAjenoInclusoEnJava() {
        env.setProperty("WELLMART_ATLAS_HOST", "original.abc123.mongodb.net");
        assertThatIllegalStateException().isThrownBy(() -> validar("ola10", "atlas"));
        env.setProperty("WELLMART_ATLAS_HOST", "bigcluster-langgraph.abc123.mongodb.net");
        env.setProperty("spring.datasource.username", "otro");
        assertThatIllegalStateException().isThrownBy(() -> validar("ola10", "atlas"));
        env.setProperty("spring.datasource.username", "wellmart_copilot");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://127.0.0.1:5432/wellmart");
        assertThatIllegalStateException().isThrownBy(() -> validar("ola10", "atlas"));
    }

    @Test void noDegradaSilenciosamente() {
        env.setProperty(MOTOR, "otro");
        assertThatIllegalStateException().isThrownBy(() -> validar("ola10", "atlas"));
    }
}
