package cloud.bigfito.rag.evaluacion;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import cloud.bigfito.rag.WellmartRagApplication;
import cloud.bigfito.rag.config.copiloto.CopilotoAiConfig;
import cloud.bigfito.rag.config.copiloto.CopilotoProperties;
import cloud.bigfito.rag.evaluacion.Demostracion10G.Control;
import cloud.bigfito.rag.evaluacion.EvaluacionAplicacion.LimiteCostoException;
import cloud.bigfito.rag.service.actividad.FallosModeloGrafoTests;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import cloud.bigfito.rag.service.orquestacion.canal.CanalGrafo;
import org.junit.jupiter.api.Test;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mock.env.MockEnvironment;

import static cloud.bigfito.rag.evaluacion.ChatModelMedidorTests.respuesta;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class Demostracion10GTests {
    private static final Prompt PETICION = new Prompt("texto privado");

    private static AnthropicChatModel proveedor() {
        var modelo = mock(AnthropicChatModel.class);
        when(modelo.getOptions()).thenReturn(AnthropicChatOptions.builder()
                .model(ConfiguracionEvaluacion.cargar().modelo()).maxRetries(0).build());
        when(modelo.call(any(Prompt.class))).thenReturn(respuesta(100, 20));
        return modelo;
    }

    private static ChatModelMedidor instalar(Control control, AnthropicChatModel modelo) {
        return (ChatModelMedidor) control.postProcessAfterInitialization(modelo, "modelo");
    }

    /** Contexto mínimo en memoria, sin servidor, almacenes, certificados ni cliente del proveedor. */
    private static int proceso(String orden, boolean grafo, ByteArrayOutputStream salida,
                               Consumer<AnnotationConfigApplicationContext> preparar) {
        var entrada = new ByteArrayInputStream(orden.getBytes(StandardCharsets.US_ASCII)) {
            @Override public int read() {
                assertThat(salida.toString(StandardCharsets.US_ASCII).lines()).containsExactly("G10 READY 4321");
                return super.read();
            }
        };
        var contexto = new AnnotationConfigApplicationContext();
        try (contexto) {
            int codigo = Demostracion10G.ejecutar(entrada, new PrintStream(salida), control -> {
                contexto.setEnvironment(new MockEnvironment().withProperty("local.server.port", "4321"));
                control.instalar(contexto);
                contexto.registerBean(AnthropicChatModel.class, Demostracion10GTests::proveedor);
                contexto.registerBean(MotorTurno.class, () -> new MotorTurno(
                        mock(ServicioAdmisionEjecucion.class), grafo ? mock(CanalGrafo.class) : null));
                contexto.registerBean(CopilotoProperties.class,
                        () -> CopilotoProperties.basicas(5, Duration.ofSeconds(30)));
                contexto.register(CopilotoAiConfig.class);
                contexto.refresh();
                preparar.accept(contexto);
                return contexto;
            });
            assertThat(contexto.isActive()).isFalse();
            return codigo;
        }
    }

    @Test void elEscaneoConservaLasHerramientasDeProduccionSinIniciarServicios() {
        try (var contexto = new AnnotationConfigApplicationContext()) {
            var entorno = new MockEnvironment().withProperty("wellmart.orquestacion.motor", "langgraph");
            entorno.setActiveProfiles("atlas", "ola10");
            contexto.setEnvironment(entorno);
            EvaluacionSpringConfig.aislarPruebas(contexto);
            new Control().instalar(contexto);
            contexto.register(WellmartRagApplication.class);
            contexto.addBeanFactoryPostProcessor(fabrica -> {
                assertThat(fabrica.getBeanDefinitionNames())
                        .contains("copilotoService", "ejecutorHerramientas", "resumenConversacionService")
                        .doesNotContain("herramientasEvaluacion", "turnosEvaluacion", "modeloSimulado",
                                "medidorDeChatModel", "rastroDemostracionController", "entradas");
                throw new IllegalStateException("Fin del escaneo");
            });
            assertThatIllegalStateException().isThrownBy(contexto::refresh).withMessage("Fin del escaneo");
        }
    }

    @Test void elClienteDeSaludosYMemoriaComparteUsoConLaRondaDelGrafo() {
        var salida = new ByteArrayOutputStream();
        int codigo = proceso("EXIT\n", true, salida, contexto -> {
            var cliente = contexto.getBean(ChatClient.class);
            cliente.prompt().user("saludo").call().content();
            cliente.prompt().user("resumen").call().content();
            var medidor = (ChatModelMedidor) contexto.getBean(ChatModel.class);
            medidor.envolver(p -> respuesta(50, 10)).call(PETICION);
        });
        assertThat(codigo).isZero();
        assertThat(salida.toString().lines()).containsExactly("G10 READY 4321", "G10 USO 3 250 50 0.002000");
    }

    @Test void deniegaLaUndecimaAntesDeInvocarAlProveedorAunqueSeCaptureElError() {
        var control = new Control();
        var proveedor = proveedor();
        var medidor = instalar(control, proveedor);
        var ronda = medidor.envolver(proveedor);
        for (int i = 0; i < 10; i++) (i % 2 == 0 ? medidor : ronda).call(PETICION);
        assertThatThrownBy(() -> medidor.call(PETICION)).isInstanceOf(LimiteCostoException.class);
        verify(proveedor, times(10)).call(PETICION);
        var salida = new ByteArrayOutputStream();
        assertThat(control.informar(new PrintStream(salida))).isFalse();
        assertThat(salida.toString().strip()).isEqualTo("G10 USO 10 1000 200 0.008000");
    }

    @Test void laUndecimaSolicitudNoSumaOtraRondaDurableTrasLaHerramienta() {
        var control = new Control();
        var medidor = instalar(control, proveedor());
        for (int i = 0; i < 9; i++) medidor.call(PETICION);

        new FallosModeloGrafoTests().comprobarConMedidor(1, 1,
                motor -> (MotorTurno) control.postProcessAfterInitialization(motor, "motor"), medidor::envolver);

        assertThat(medidor.cantidadLlamadas()).isEqualTo(10);
        var salida = new ByteArrayOutputStream();
        assertThat(control.informar(new PrintStream(salida))).isFalse();
        assertThat(salida.toString().strip()).isEqualTo("G10 USO 10 1000 200 0.008000");
    }

    @Test void aceptaElDolarExactoYRechazaExcesoOConsumoDesconocido() {
        for (Integer salida : new Integer[] { 25_000, 25_001, null }) {
            var control = new Control();
            var proveedor = proveedor();
            when(proveedor.call(PETICION)).thenReturn(respuesta(125_000, salida));
            var medidor = instalar(control, proveedor);
            boolean exacto = Integer.valueOf(25_000).equals(salida);
            if (exacto) medidor.call(PETICION);
            else assertThatThrownBy(() -> medidor.call(PETICION)).isInstanceOf(LimiteCostoException.class);
            var agregado = new ByteArrayOutputStream();
            assertThat(control.informar(new PrintStream(agregado))).isEqualTo(exacto);
            assertThat(agregado.toString()).startsWith("G10 USO 1 125000 ").doesNotContain("privado");
            if (exacto) assertThat(agregado.toString().strip()).endsWith(" 1.000000");
        }
    }

    @Test void diezIntentosConAmbosContadoresPositivosSonValidos() {
        var salida = new ByteArrayOutputStream();
        int codigo = proceso("EXIT\n", true, salida, ctx -> {
            for (int i = 0; i < 10; i++) ctx.getBean(ChatModel.class).call(PETICION);
        });
        assertThat(codigo).isZero();
        assertThat(salida.toString().lines()).containsExactly("G10 READY 4321", "G10 USO 10 1000 200 0.008000");
    }

    @Test void elSupervisorNoAceptaUnTotalDeTokensNulo() {
        for (int entrada : List.of(0, 10)) {
            var control = new Control();
            var medidor = instalar(control, proveedor());
            medidor.envolver(p -> respuesta(entrada, 10 - entrada)).call(PETICION);
            assertThat(control.informar(new PrintStream(new ByteArrayOutputStream()))).isFalse();
        }
    }

    @Test void elFalloDeArranqueNoExponeLaCausaNiAnunciaPuerto() {
        var salida = new ByteArrayOutputStream();
        int codigo = Demostracion10G.ejecutar(new ByteArrayInputStream(new byte[0]),
                new PrintStream(salida), control -> { throw new IllegalStateException("dato privado"); });
        assertThat(codigo).isNotZero();
        assertThat(salida.toString().lines()).containsExactly("G10 USO 0 0 0 0.000000");
    }

    @Test void sinUsoConfirmadoNoHaySalidaExitosaNiSeRevelaElError() {
        var salida = new ByteArrayOutputStream();
        int codigo = proceso("EXIT\n", true, salida, contexto -> {
            var medidor = (ChatModelMedidor) contexto.getBean(ChatModel.class);
            var ronda = medidor.envolver(p -> { throw new IllegalStateException("dato privado"); });
            assertThatThrownBy(() -> ronda.call(PETICION)).isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> medidor.call(PETICION)).isInstanceOf(LimiteCostoException.class);
        });
        assertThat(codigo).isNotZero();
        assertThat(salida.toString().lines()).containsExactly("G10 READY 4321", "G10 USO 1 0 0 0.000000");
    }

    @Test void exigeMotorGrafoYOrdenCompletaInclusoConUsoValido() {
        for (var orden : List.of("", "EXIT", "OTRA\n", "EXIT\n")) {
            var salida = new ByteArrayOutputStream();
            boolean grafo = !orden.equals("EXIT\n");
            int codigo = proceso(orden, grafo, salida, ctx -> ctx.getBean(ChatModel.class).call(PETICION));
            assertThat(codigo).isNotZero();
            assertThat(salida.toString().contains("G10 READY")).isEqualTo(grafo);
            assertThat(salida.toString().strip()).endsWith("G10 USO 1 100 20 0.000800");
        }
    }

    @Test void rechazaOtrosModelosYUnSegundoMedidor() {
        var control = new Control();
        assertThatIllegalStateException().isThrownBy(() ->
                control.postProcessAfterInitialization(mock(ChatModel.class), "otro"));
        instalar(control, proveedor());
        assertThatIllegalStateException().isThrownBy(() -> instalar(control, proveedor()));
    }

    @Test void elCierreConUnaLlamadaEnVueloEsIncompletoYBloqueaNuevosIntentos() throws Exception {
        var control = new Control();
        var medidor = instalar(control, proveedor());
        medidor.call(PETICION);
        var dentro = new CountDownLatch(1);
        var soltar = new CountDownLatch(1);
        var ronda = medidor.envolver(p -> {
            dentro.countDown();
            try {
                assertThat(soltar.await(5, TimeUnit.SECONDS)).isTrue();
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
            return respuesta(1, 1);
        });
        var tarea = new FutureTask<>(() -> ronda.call(PETICION));
        Thread.startVirtualThread(tarea);
        try {
            assertThat(dentro.await(5, TimeUnit.SECONDS)).isTrue();
            var salida = new ByteArrayOutputStream();
            assertThat(control.informar(new PrintStream(salida))).isFalse();
            assertThat(salida.toString().strip()).isEqualTo("G10 USO 2 100 20 0.000800");
            assertThatIllegalStateException().isThrownBy(() -> medidor.call(PETICION));
        } finally {
            soltar.countDown();
        }
        tarea.get(5, TimeUnit.SECONDS);
    }
}
