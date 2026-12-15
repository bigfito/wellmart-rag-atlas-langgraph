package cloud.bigfito.rag.evaluacion;

import com.anthropic.models.messages.Model;
import com.anthropic.models.messages.OutputConfig;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.observation.DefaultAdvisorObservationConvention;
import org.springframework.ai.chat.client.observation.DefaultChatClientObservationConvention;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.tool.DefaultToolCallingManager;
import org.springframework.ai.model.tool.ToolCallLimitBehavior;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.data.mongodb.core.MongoTemplate;

/** Configuración exclusiva del proceso de evaluación; se registra solo desde EvaluacionAplicacion. */
class EvaluacionSpringConfig {

    @Bean
    @Primary
    @ConditionalOnProperty(name = "evaluacion.modo", havingValue = "simulado")
    ChatClient evaluacionChatClient(ChatModel chatModel) {
        ToolCallingManager administrador = DefaultToolCallingManager.builder()
                .maxCallsPerTool(3)
                .maxTotalToolCalls(3)
                .onLimitExceeded(ToolCallLimitBehavior.THROW)
                .build();
        ChatClient.Builder builder = ChatClient.builder(
                        chatModel,
                        ObservationRegistry.NOOP,
                        new DefaultChatClientObservationConvention(),
                        new DefaultAdvisorObservationConvention(),
                        ToolCallingAdvisor.builder().toolCallingManager(administrador)
                )
                .defaultAdvisors(new SimpleLoggerAdvisor());
        builder.defaultOptions(AnthropicChatOptions.builder()
                .model(Model.CLAUDE_OPUS_5_5)
                .effort(OutputConfig.Effort.LOW));
        return builder.build();
    }

    @Bean
    BeanPostProcessor medidorDeChatModel(Environment environment, MongoTemplate mongoTemplate) {
        boolean simulado = "simulado".equals(environment.getProperty("evaluacion.modo", "recuperacion"));
        ChatModelMedidor[] medidor = new ChatModelMedidor[1];
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof ChatModel modelo && !(bean instanceof ChatModelMedidor)) {
                    ChatModel delegado = simulado ? new ModeloSimulado(mongoTemplate) : modelo;
                    medidor[0] = simulado
                            ? new ChatModelMedidor(delegado, ToolCallingChatOptions.builder().build())
                            : new ChatModelMedidor(delegado);
                    return medidor[0];
                }
                return bean;
            }
        };
    }
}
