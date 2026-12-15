package cloud.bigfito.rag.evaluacion;

import org.junit.jupiter.api.Test;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/** La configuración de evaluación solo se registra explícitamente, nunca por exploración. */
class EvaluacionSpringConfigTests {

    @Test
    void noEsDescubiertaComoComponenteDeLaAplicacion() {
        assertThat(EvaluacionSpringConfig.class.isAnnotationPresent(Configuration.class)).isFalse();
        assertThat(EvaluacionSpringConfig.class.isAnnotationPresent(Component.class)).isFalse();
    }
}
