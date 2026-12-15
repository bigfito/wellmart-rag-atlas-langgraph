package cloud.bigfito.rag.evaluacion;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static cloud.bigfito.rag.evaluacion.EvaluacionAplicacion.LimiteCostoException;

class Presupuesto10GTests {
    private final ConfiguracionEvaluacion c = ConfiguracionEvaluacion.cargar();
    private final List<ConjuntoPreguntas.Pregunta> banco = ConjuntoPreguntas.cargar().preguntas();

    @Test void elPermisoSoloCubreLaSeleccion() {
        var q01 = banco.getFirst();
        assertThat(q01.id()).isEqualTo("Q01");
        var parcial = Presupuesto10G.estimar(List.of(q01), c, false);
        assertThat(parcial.usd()).isEqualByComparingTo("0.186");
        Presupuesto10G.validar(parcial, c.limiteCostoUsd(), 2);
    }

    @Test void recalculaElBancoConPrevioYJuezSinElevarElLimite() {
        var plan = Presupuesto10G.estimar(banco, c, false);
        assertThat(plan.modelo()).isEqualTo(43);
        assertThat(plan.juez()).isEqualTo(30);
        assertThat(plan.usd()).isEqualByComparingTo("6.724");
        assertThat(c.limiteCostoUsd()).isEqualByComparingTo("0.50");
        assertThatThrownBy(() -> Presupuesto10G.validar(plan,c.limiteCostoUsd(),100))
                .isInstanceOf(LimiteCostoException.class);
        assertThatThrownBy(() -> Presupuesto10G.validar(plan,BigDecimal.TEN,72))
                .isInstanceOf(LimiteCostoException.class);
        Presupuesto10G.validar(plan,BigDecimal.TEN,73);
        assertThat(Presupuesto10G.estimar(banco,c,true).usd()).isEqualByComparingTo("2.94");
    }

    @Test void elLimitePorOmisionRechazaElBancoAntesDeCrearSpring() {
        var originales = (java.util.Properties) System.getProperties().clone();
        try (var arranques=mockConstruction(org.springframework.boot.builder.SpringApplicationBuilder.class)) {
            System.clearProperty("evaluacion.limiteCosto");
            System.clearProperty("evaluacion.maxLlamadas");
            System.clearProperty("evaluacion.rejuzgar");
            for (String modo : List.of("real","rejuzgar")) {
                String[] args={"--evaluacion.modo="+modo,"--evaluacion.completa=true"};
                assertThatThrownBy(() -> EvaluacionAplicacion.main(args)).isInstanceOf(LimiteCostoException.class);
            }
            assertThat(arranques.constructed()).isEmpty();
        } finally {
            System.setProperties(originales);
        }
    }

    @Test void unaReservaSimultaneaNoSePuedeVolverAGastar() {
        var control = new Presupuesto10G(c,new BigDecimal("0.098"),2);
        control.reservar();
        assertThatThrownBy(control::reservar).isInstanceOf(LimiteCostoException.class);
    }

    @Test void liquidaPorTokensYDetieneSiElNuevoSaldoEsInsuficiente() {
        var control = new Presupuesto10G(c,new BigDecimal("0.185"),2);
        control.reservar();
        control.liquidar(new ChatModelMedidor.Llamada(true,true,12000,2000,1,0));
        assertThatThrownBy(control::reservar).isInstanceOf(LimiteCostoException.class);
    }

    @Test void unaRespuestaCaraDetieneInclusoConLlamadasDisponibles() {
        var control = new Presupuesto10G(c,new BigDecimal("0.10"),10);
        control.reservar();
        assertThatThrownBy(() -> control.liquidar(new ChatModelMedidor.Llamada(true,true,12000,3000,2,0)))
                .isInstanceOf(LimiteCostoException.class);
        assertThatThrownBy(control::reservar).isInstanceOf(LimiteCostoException.class);
    }

    @Test void limitaSolicitudesAunqueSeInformenCeroTokens() {
        var control = new Presupuesto10G(c,BigDecimal.TEN,1);
        control.reservar();
        control.liquidar(new ChatModelMedidor.Llamada(true,true,0,0,1,0));
        assertThatThrownBy(control::reservar).isInstanceOf(LimiteCostoException.class);
    }

    @Test void comparteElSaldoConElModeloDeUnaRondaAunqueEsteFueraDeSpring() {
        var proveedor = mock(ChatModel.class);
        var grafo = mock(ChatModel.class);
        var medidor = new ChatModelMedidor(proveedor);
        Presupuesto10G.proteger(medidor,c,new BigDecimal("0.09"));
        cloud.bigfito.rag.service.copiloto.DecoradorModeloRonda decorador=medidor;
        var ronda=decorador.envolver(grafo);
        assertThatThrownBy(() -> ronda.call(new Prompt("turno"))).isInstanceOf(LimiteCostoException.class);
        assertThatThrownBy(() -> medidor.call(new Prompt("juez"))).isInstanceOf(LimiteCostoException.class);
        verify(grafo,never()).call(any(Prompt.class));
        verify(proveedor,never()).call(any(Prompt.class));
    }

    @Test void niUnFalloDelProveedorNiUnUsoAusentePermitenMasLlamadas() {
        for (boolean fallo : List.of(false,true)) {
            var modelo = mock(ChatModel.class);
            var prompt = new Prompt("consulta de control");
            var llamada = when(modelo.call(prompt));
            if (fallo) llamada.thenThrow(new IllegalStateException("fallo simulado"));
            else llamada.thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("fin")))));
            var medidor = new ChatModelMedidor(modelo);
            Presupuesto10G.proteger(medidor,c,BigDecimal.TEN);
            assertThatThrownBy(() -> medidor.call(prompt)).isInstanceOf(RuntimeException.class);
            assertThatThrownBy(() -> Presupuesto10G.verificar(medidor)).isInstanceOf(LimiteCostoException.class);
            assertThatThrownBy(() -> medidor.call(prompt)).isInstanceOf(LimiteCostoException.class);
            assertThatThrownBy(() -> Presupuesto10G.proteger(medidor,c,BigDecimal.TEN))
                    .isInstanceOf(IllegalStateException.class);
            verify(modelo,times(1)).call(prompt);
        }
    }
}
