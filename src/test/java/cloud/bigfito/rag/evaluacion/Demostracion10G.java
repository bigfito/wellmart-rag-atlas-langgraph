package cloud.bigfito.rag.evaluacion;

import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.function.Function;

import cloud.bigfito.rag.WellmartRagApplication;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/** JVM web de la demostración. El supervisor envía primero la identidad y espera READY antes de EXIT. */
public final class Demostracion10G {
    private Demostracion10G() { }

    public static void main(String[] args) {
        // Solo el protocolo conserva la salida original, incluso ante errores de arranque o apagado.
        PrintStream protocolo = System.out;
        var silencio = new PrintStream(OutputStream.nullOutputStream());
        System.setOut(silencio);
        System.setErr(silencio);
        System.exit(ejecutar(System.in, protocolo, Demostracion10G::arrancar));
    }

    private static ConfigurableApplicationContext arrancar(Control control) {
        return new SpringApplicationBuilder(WellmartRagApplication.class)
                .web(WebApplicationType.SERVLET)
                .initializers(EvaluacionSpringConfig::aislarPruebas, control::instalar)
                .run("--spring.config.location=classpath:/application.yml",
                        "--spring.profiles.active=atlas,ola10", "--evaluacion.identidad=stdin",
                        "--spring.ai.model.chat=anthropic", "--spring.ai.anthropic.max-retries=0",
                        "--server.address=127.0.0.1", "--server.port=0", "--spring.main.banner-mode=off",
                        "--logging.file.name=", "--logging.file.path=", "--logging.level.root=OFF",
                        "--logging.level.cloud.bigfito.rag=OFF");
    }

    static int ejecutar(InputStream entrada, PrintStream salida,
                        Function<Control, ConfigurableApplicationContext> arrancar) {
        Control control;
        try {
            control = new Control();
        } catch (RuntimeException | LinkageError fallo) {
            salida.println("G10 USO 0 0 0 0.000000");
            salida.flush();
            return 1;
        }
        boolean fin;
        try (var contexto = arrancar.apply(control)) {
            if (!"langgraph".equals(contexto.getBean(MotorTurno.class).nombre())
                    || contexto.getBean(ChatModel.class) != control.medidor) {
                throw new IllegalStateException();
            }
            int puerto = Integer.parseInt(contexto.getEnvironment().getRequiredProperty("local.server.port"));
            if (puerto < 1 || puerto > 65535) throw new IllegalStateException();
            salida.println("G10 READY " + puerto);
            salida.flush();
            fin = !salida.checkError() && recibirSalida(entrada);
        } catch (Exception | LinkageError fallo) {
            fin = false;
        }
        return control.informar(salida) && fin && !salida.checkError() ? 0 : 1;
    }

    private static boolean recibirSalida(InputStream entrada) throws java.io.IOException {
        for (byte esperado : "EXIT\n".getBytes(StandardCharsets.US_ASCII)) {
            if (entrada.read() != esperado) return false;
        }
        return true;
    }

    /** Un único presupuesto desde la creación del ChatModel, también para las rondas fuera de Spring. */
    static final class Control implements BeanPostProcessor {
        private final ConfiguracionEvaluacion tarifa = ConfiguracionEvaluacion.cargar();
        private final Presupuesto10G presupuesto = new Presupuesto10G(tarifa,
                new BigDecimal("0.90".equals(System.getenv("OLA10_DEMO_USD")) ? "0.90" : "1.00"), 10);
        private ChatModelMedidor medidor;
        private int intentos;
        private int pendientes;
        private boolean cerrado;

        void instalar(ConfigurableApplicationContext contexto) {
            contexto.getBeanFactory().registerSingleton("controlDemostracion10G", this);
        }

        @Override
        public synchronized Object postProcessAfterInitialization(Object bean, String nombre) {
            if (bean instanceof MotorTurno motor) return motor.conRegistroEnModelo();
            if (!(bean instanceof ChatModel)) return bean;
            if (medidor != null || !(bean instanceof AnthropicChatModel modelo)
                    || !tarifa.modelo().equals(modelo.getOptions().getModel())) {
                throw new IllegalStateException("Proveedor inesperado en la demostración");
            }
            medidor = new ChatModelMedidor(modelo);
            medidor.setAntesDeLlamada(this::reservar);
            medidor.setDespuesDeLlamada(this::liquidar);
            return medidor;
        }

        private synchronized void reservar() {
            if (cerrado) throw new IllegalStateException("Demostración terminada");
            presupuesto.reservar();
            intentos++;
            pendientes++;
        }

        private synchronized void liquidar(ChatModelMedidor.Llamada llamada) {
            pendientes--;
            presupuesto.liquidar(llamada);
        }

        synchronized boolean informar(PrintStream salida) {
            cerrado = true;
            var tokens = medidor == null ? new ChatModelMedidor.Tokens(0, 0) : medidor.snapshot();
            var costo = tarifa.costo(tokens.entrada(), tokens.salida());
            salida.println("G10 USO " + intentos + " " + tokens.entrada() + " " + tokens.salida()
                    + " " + costo.setScale(6).toPlainString());
            salida.flush();
            try {
                presupuesto.comprobar();
                return intentos > 0 && pendientes == 0 && medidor.cantidadLlamadas() == intentos
                        && tokens.entrada() > 0 && tokens.salida() > 0;
            } catch (EvaluacionAplicacion.LimiteCostoException parada) {
                return false;
            }
        }
    }
}
