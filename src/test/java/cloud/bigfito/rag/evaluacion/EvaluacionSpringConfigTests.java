package cloud.bigfito.rag.evaluacion;

import cloud.bigfito.rag.WellmartRagApplication;
import cloud.bigfito.rag.config.copiloto.CopilotoAiConfig;
import cloud.bigfito.rag.config.copiloto.CopilotoProperties;
import cloud.bigfito.rag.service.copiloto.CopilotoService;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.stereotype.Component;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;

/** La configuración de evaluación solo se registra explícitamente, nunca por exploración. */
class EvaluacionSpringConfigTests {

    @Test
    void identidadEfimeraSoloParaLaCopiaAislada() {
        try (var ctx = new AnnotationConfigApplicationContext()) {
            ctx.setEnvironment(new MockEnvironment().withProperty("evaluacion.identidad", "stdin"));
            assertThatIllegalStateException().isThrownBy(() -> EvaluacionSpringConfig.aislarPruebas(ctx))
                    .withMessageContaining("fuera del ensayo");
        }
    }

    @Test
    void noPuedeGenerarRespuestasDuranteLaMedicionDeRecuperacion() {
        ChatModel bloqueado = new EvaluacionSpringConfig().sinInferencia();
        assertThatIllegalStateException().isThrownBy(() -> bloqueado.call(new Prompt("control")))
                .withMessageContaining("sin inferencia");
    }

    @Test
    void noEsDescubiertaComoComponenteDeLaAplicacion() {
        assertThat(EvaluacionSpringConfig.class.isAnnotationPresent(Configuration.class)).isFalse();
        assertThat(EvaluacionSpringConfig.class.isAnnotationPresent(Component.class)).isFalse();
    }

    @Test
    void elEscaneoRealExcluyeControladoresYConfiguracionesDePruebasAntesDeInstanciarServicios() {
        try (var ctx = new AnnotationConfigApplicationContext()) {
            ctx.setEnvironment(new MockEnvironment());
            EvaluacionSpringConfig.aislarPruebas(ctx);
            ctx.register(WellmartRagApplication.class, EvaluacionSpringConfig.class);
            ctx.addBeanFactoryPostProcessor(fabrica -> {
                assertThat(fabrica.getBeanDefinitionNames()).contains("copilotoService", "turnosEvaluacion")
                        .doesNotContain("entradas", "rastroDemostracionController", "medidorRejuzgar");
                throw new IllegalStateException("Escaneo verificado");
            });
            assertThatIllegalStateException().isThrownBy(ctx::refresh).withMessage("Escaneo verificado");
        }
    }

    @Test
    void simuladoDisponeDeMedidorYClienteSinAutoconfigurarProveedor() {
        try (var ctx = new AnnotationConfigApplicationContext()) {
            ctx.setEnvironment(new MockEnvironment().withProperty("evaluacion.modo", "simulado")
                    .withProperty("spring.ai.model.chat", "none"));
            ctx.registerBean(MongoTemplate.class, () -> mock(MongoTemplate.class));
            ctx.registerBean(CopilotoService.class, () -> mock(CopilotoService.class));
            ctx.registerBean(CopilotoProperties.class, () -> mock(CopilotoProperties.class));
            ctx.register(EvaluacionSpringConfig.class, CopilotoAiConfig.class);
            ctx.refresh();
            assertThat(ctx.getBean(ChatModel.class)).isSameAs(ctx.getBean(ChatModelMedidor.class));
            assertThat(ctx.getBean(ChatModel.class).getOptions()).isInstanceOf(ToolCallingChatOptions.class);
            assertThat(ctx.getBean(TurnosEvaluacion.class).durable()).isFalse();
            var p = ConjuntoPreguntas.cargar().preguntas().stream()
                    .filter(caso -> "Q10".equals(caso.id())).findFirst().orElseThrow();
            ModeloSimulado.usar(p);
            try {
                ChatClient cliente = ctx.getBean(ChatClient.class);
                var primera = cliente.prompt().user(p.texto()).advisors(AdvisorParams.toolCallingAdvisorAutoRegister(false))
                        .call().chatResponse();
                assertThat(primera.getResult().getOutput().getToolCalls()).singleElement()
                        .satisfies(llamada -> assertThat(llamada.name()).isEqualTo("detalle_pedido"));
                var segunda = cliente.prompt().user(p.texto()).advisors(AdvisorParams.toolCallingAdvisorAutoRegister(false))
                        .call().chatResponse();
                assertThat(segunda.getResult().getOutput().getText()).contains("pedido:WM-0001");
                assertThat(ctx.getBean(ChatModelMedidor.class).cantidadLlamadas()).isEqualTo(2);
            } finally {
                ModeloSimulado.limpiar();
            }
        }
    }

    @Test
    void elModeloDeRondaComparteElMedidorInstaladoPorSpring() {
        try (var ctx = new AnnotationConfigApplicationContext()) {
            ctx.setEnvironment(new MockEnvironment().withProperty("evaluacion.modo", "real"));
            ctx.registerBean(CopilotoService.class, () -> mock(CopilotoService.class));
            ctx.registerBean(ChatModel.class, () -> mock(ChatModel.class));
            ctx.register(EvaluacionSpringConfig.class);
            ctx.refresh();
            var medidor = (ChatModelMedidor) ctx.getBean(ChatModel.class);
            var ronda = medidor.envolver(mock(ChatModel.class));
            medidor.setAntesDeLlamada(() -> { throw new IllegalStateException("control activo"); });
            assertThatIllegalStateException().isThrownBy(() -> ronda.call(new Prompt("prueba")))
                    .withMessage("control activo");
            assertThat(medidor.cantidadLlamadas()).isZero();
        }
    }

    @Test
    void seleccionObligatoriaEnAmbosMotoresYProhibidaFueraDelEnsayo() {
        var env = new MockEnvironment();
        var fabrica = new DefaultListableBeanFactory();
        var config = new EvaluacionSpringConfig();
        var servicio = mock(CopilotoService.class);
        var motores = fabrica.getBeanProvider(MotorTurno.class);
        env.setActiveProfiles("atlas");
        assertThat(config.turnosEvaluacion(env, servicio, motores).durable()).isFalse();
        env.setProperty("wellmart.orquestacion.motor", "langgraph");
        assertThatIllegalStateException().isThrownBy(() -> config.turnosEvaluacion(env, servicio, motores));
        env.setActiveProfiles("atlas", "ola10");
        assertThatIllegalStateException().isThrownBy(() -> config.turnosEvaluacion(env, servicio, motores));
        env.setProperty("wellmart.orquestacion.motor", "java");
        assertThatIllegalStateException().isThrownBy(() -> config.turnosEvaluacion(env, servicio, motores));
        fabrica.registerSingleton("motor", new MotorTurno(mock(ServicioAdmisionEjecucion.class), null));
        assertThat(config.turnosEvaluacion(env, servicio, motores).durable()).isTrue();
        env.setProperty("wellmart.orquestacion.motor", "langgraph");
        assertThatIllegalStateException().isThrownBy(() -> config.turnosEvaluacion(env, servicio, motores));
        env.setActiveProfiles("ola10");
        assertThatIllegalStateException().isThrownBy(() -> config.turnosEvaluacion(env, servicio, motores));
    }

    @Test
    void simuladoConservaSeleccionDeMotorYDesactivaElProveedor() {
        String motor = "--wellmart.orquestacion.motor=langgraph";
        String[] args = {motor, "--spring.ai.model.chat=anthropic"};
        assertThat(EvaluacionAplicacion.argumentosSpring(args, "simulado"))
                .containsExactly(motor, "--spring.ai.model.chat=none", "--spring.ai.anthropic.api-key=simulacion");
        assertThat(EvaluacionAplicacion.argumentosSpring(args, "real")).isSameAs(args);
    }
}
