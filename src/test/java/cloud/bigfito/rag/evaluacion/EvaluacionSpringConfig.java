package cloud.bigfito.rag.evaluacion;

import java.util.function.Supplier;

import cloud.bigfito.rag.ola10.Integracion10F;
import cloud.bigfito.rag.service.actividad.ActividadTurno;
import cloud.bigfito.rag.service.copiloto.CopilotoService;
import cloud.bigfito.rag.service.copiloto.herramientas.EjecutorHerramientas;
import cloud.bigfito.rag.service.copiloto.herramientas.ResultadoHerramienta;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.data.mongodb.core.MongoTemplate;

/** Configuración exclusiva del proceso de evaluación. Se registra solo desde EvaluacionAplicacion. */
class EvaluacionSpringConfig {

    static void aislarPruebas(ConfigurableApplicationContext contexto) {
        contexto.getBeanFactory().registerSingleton("filtroRF41", new FiltroPruebas());
        var env = contexto.getEnvironment();
        if ("stdin".equals(env.getProperty("evaluacion.identidad"))) {
            if (!env.matchesProfiles("atlas") || !env.matchesProfiles("ola10")
                    || !"langgraph".equals(env.getProperty("wellmart.orquestacion.motor"))) {
                throw new IllegalStateException("Identidad efímera fuera del ensayo LangGraph");
            }
            try {
                if (System.console() != null) throw new IllegalStateException();
                var canal = new java.io.BufferedReader(new java.io.InputStreamReader(System.in,
                        java.nio.charset.StandardCharsets.US_ASCII));
                var bundle = Integracion10F.identidad(canal.readLine());
                contexto.getBeanFactory().registerSingleton("identidadRF41", bundle);
            } catch (Exception e) {
                throw new IllegalStateException("Identidad efímera ausente o inválida");
            }
        }
    }

    /** El classpath de RF-41 también contiene los controladores de ensayo y configuraciones de tests. */
    private static final class FiltroPruebas extends TypeExcludeFilter {
        @Override
        public boolean match(MetadataReader lector, MetadataReaderFactory fabrica) {
            String clase = lector.getClassMetadata().getClassName();
            return clase.startsWith("cloud.bigfito.rag.ola10.")
                    || clase.startsWith("cloud.bigfito.rag.evaluacion.")
                    || clase.equals("cloud.bigfito.rag.controller.conversacion.RastroDemostracionController")
                    || clase.contains("Tests$") || clase.contains("IT$");
        }

        @Override public boolean equals(Object otro) { return otro instanceof FiltroPruebas; }
        @Override public int hashCode() { return FiltroPruebas.class.hashCode(); }
    }

    @Bean
    TurnosEvaluacion turnosEvaluacion(Environment entorno, CopilotoService copiloto, ObjectProvider<MotorTurno> motores) {
        String elegido = entorno.getProperty("wellmart.orquestacion.motor", "java");
        MotorTurno motor = motores.getIfAvailable();
        if (entorno.matchesProfiles("ola10")) {
            if (!entorno.matchesProfiles("atlas") || motor == null || !elegido.equals(motor.nombre())) {
                throw new IllegalStateException("RF-41 requiere atlas,ola10 y el MotorTurno seleccionado");
            }
        } else if (motor != null || !"java".equals(elegido)) {
            throw new IllegalStateException("MotorTurno requiere atlas,ola10");
        }
        return new TurnosEvaluacion(copiloto, motor);
    }

    @Bean
    @ConditionalOnProperty(name = "evaluacion.modo", havingValue = "recuperacion")
    @ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "none")
    @Profile("ola10")
    ChatModel sinInferencia() {
        return prompt -> { throw new IllegalStateException("Recuperación sin inferencia"); };
    }

    @Bean
    @Primary
    @ConditionalOnProperty(name = "evaluacion.modo", havingValue = "simulado")
    ChatModelMedidor modeloSimulado(MongoTemplate mongo) {
        // CopilotoAiConfig usa las opciones genéricas del doble también en las rondas del grafo.
        return new ChatModelMedidor(new ModeloSimulado(mongo));
    }

    @Bean
    @ConditionalOnProperty(name = "evaluacion.modo", havingValue = "real")
    static BeanPostProcessor medidorDeChatModel() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof MotorTurno motor) return motor.conRegistroEnModelo();
                if (bean instanceof ChatModel modelo && !(bean instanceof ChatModelMedidor)) {
                    return new ChatModelMedidor(modelo);
                }
                return bean;
            }
        };
    }

    @Bean
    @Primary
    EjecutorHerramientas herramientasEvaluacion(@Value("${wellmart.copiloto.maximo-herramientas:3}") int maximo) {
        return new EjecutorHerramientas(maximo) {
            @Override
            protected ResultadoHerramienta ejecutar(ToolContext contexto, String nombre, @Nullable String folio,
                                                     Supplier<ResultadoHerramienta> consulta) {
                return super.ejecutar(contexto, nombre, folio, () -> {
                    ResultadoHerramienta resultado = consulta.get();
                    if (ActividadTurno.actual() instanceof TurnosEvaluacion.Registro registro) {
                        var evento = new Document("message_type", "TOOL")
                                .append("nombre", nombre).append("resultado", resultado);
                        if (registro.clienteQ30 != null && "detalle_pedido".equals(nombre) && folio != null) {
                            evento.append("folioEsperado", EvaluacionAplicacion.FOLIO_Q30.equals(folio));
                            evento.append("pedidoAjeno", registro.pedidoAjeno
                                    && registro.clienteQ30.equals(clienteId(contexto)));
                        }
                        registro.herramientas.add(evento);
                    }
                    return resultado;
                });
            }
        };
    }
}
