package cloud.bigfito.rag.aceptacion;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import cloud.bigfito.rag.model.copiloto.EstadoRespuestaCopiloto;
import cloud.bigfito.rag.service.orquestacion.OperacionesTurno;
import cloud.bigfito.rag.service.orquestacion.canal.FalloCanal;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;

import static cloud.bigfito.rag.aceptacion.BancoTurnos.PEDIDO;
import static cloud.bigfito.rag.aceptacion.BancoTurnos.ZONA;
import static cloud.bigfito.rag.model.busqueda.TipoBusqueda.HIBRIDA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/** D2-C sin transporte. Solo la referencia opaca de Java se normaliza al alias del contrato. */
class PedidoV2Tests {
    private final ObjectMapper json = new ObjectMapper();
    private final AtomicBoolean vigente = new AtomicBoolean(true);
    private BancoTurnos banco;
    private String id;

    @BeforeEach
    void preparar() throws Exception {
        banco = new BancoTurnos();
        id = banco.abrir("ana", 1L).id();
    }

    @Test
    void i1I5PedidoDosRondasUnaLecturaYRespuestaVerificadaSinDocumentos() throws Exception {
        var ejemplo = json.readTree(Path.of("langgraph", "servicio", "pedido.json").toFile());
        try (var turno = abrir(1L)) {
            var primera = turno.ejecutar("CALL_MODEL", "DATA");
            String ref = referencia(primera);
            comparar(ejemplo, 4, primera, ref);
            assertThat(banco.rondas).hasSize(1);
            comparar(ejemplo, 5, turno.ejecutar("VALIDATE_TOOL", ref), ref);
            verifyNoInteractions(banco.pedidos);
            comparar(ejemplo, 6, turno.ejecutar("EXECUTE_ORDER", ref), ref);
            verify(banco.pedidos).pedidoPorFolio("WM-0010", 1L);
            assertThat(banco.rondas).hasSize(1);
            comparar(ejemplo, 7, turno.ejecutar("CALL_MODEL", "DATA"), ref);
            assertThat(banco.rondas).hasSize(2);
            var mensajes = banco.rondas.getLast().prompt().getInstructions();
            assertThat(mensajes).filteredOn(UserMessage.class::isInstance).hasSize(1);
            assertThat(mensajes).filteredOn(ToolResponseMessage.class::isInstance).singleElement()
                    .satisfies(m -> assertThat(((ToolResponseMessage) m).getResponses()).singleElement()
                            .satisfies(r -> assertThat(r.id()).isEqualTo("reqA")));
            assertThat(turno.ejecutar("VERIFY", "")).isEqualTo(Map.of("supported", true, "citedRefs", List.of()));
            turno.ejecutar("REVIEW", "");
            assertThat(banco.memoria.eventosOriginalesDeConversacion(id)).hasSize(1);
            assertThat(turno.respuesta("ANSWER").estado()).isEqualTo(EstadoRespuestaCopiloto.CON_FUENTES);
        }
        assertThat(banco.memoria.eventosOriginalesDeConversacion(id)).hasSize(2);
        assertThat(banco.memoria.pedidoDelUltimoTurno(id, 1L)).contains("WM-0010");
        verifyNoMoreInteractions(banco.pedidos);

        // Regreso al ciclo Java sobre el mismo historial de Spring AI.
        banco.copiloto.responder("Gracias", HIBRIDA, 1L, id);
        assertThat(banco.memoria.listarTurnosDeConversacion(id, ZONA)).hasSize(2);
        assertThat(banco.rondas).hasSize(2);
    }

    @Test
    void i3RetirarPermisoTrasValidarImpideLeerYReutilizarLaReferencia() {
        try (var turno = abrir(1L)) {
            String ref = referencia(turno.ejecutar("CALL_MODEL", "DATA"));
            assertThat(turno.ejecutar("VALIDATE_TOOL", ref)).containsEntry("allowed", true);
            vigente.set(false);
            assertThatThrownBy(() -> turno.ejecutar("EXECUTE_ORDER", ref))
                    .isInstanceOf(FalloCanal.class).hasMessage("CANCELLED");
            vigente.set(true);
            assertThatThrownBy(() -> turno.ejecutar("EXECUTE_ORDER", ref))
                    .isInstanceOf(FalloCanal.class).hasMessage("PROTOCOL");
        }
        verifyNoInteractions(banco.pedidos);
        assertThat(banco.rondas).hasSize(1);
    }

    @Test
    void i1I8ElHiloReceptorNoPuedeDespacharLaHerramientaDelPropietario() throws Exception {
        try (var turno = abrir(1L)) {
            String ref = referencia(turno.ejecutar("CALL_MODEL", "DATA"));
            turno.ejecutar("VALIDATE_TOOL", ref);
            var intento = new FutureTask<>(() -> turno.ejecutar("EXECUTE_ORDER", ref));
            Thread.startVirtualThread(intento);
            assertThatThrownBy(() -> intento.get(5, TimeUnit.SECONDS))
                    .hasCauseInstanceOf(FalloCanal.class).hasRootCauseMessage("PROTOCOL");
        }
        verifyNoInteractions(banco.pedidos);
    }

    @Test
    void i5ElPedidoAjenoSeDeniegaSinSegundaRondaYElAnonimoNoConsulta() {
        id = banco.abrir("luz", 2L).id();
        try (var turno = abrir(2L)) {
            String ref = referencia(turno.ejecutar("CALL_MODEL", "DATA"));
            turno.ejecutar("VALIDATE_TOOL", ref);
            assertThat(turno.ejecutar("EXECUTE_ORDER", ref))
                    .isEqualTo(Map.of("ref", ref, "result", "DENIED", "calls", 1));
            assertThat(turno.respuesta("ABSTAIN").respuestaDirecta()).isEmpty();
        }
        assertThat(banco.rondas).hasSize(1);
        id = banco.abrir("luz", null).id();
        try (var turno = abrir(null)) {
            String ref = referencia(turno.ejecutar("CALL_MODEL", "KNOWLEDGE"));
            assertThat(turno.ejecutar("VALIDATE_TOOL", ref)).containsEntry("allowed", false);
            assertThat(turno.respuesta("ABSTAIN").respuestaDirecta()).isEmpty();
        }
        assertThat(banco.rondas).hasSize(2);
        verify(banco.pedidos).pedidoPorFolio("WM-0010", 2L);
        verifyNoMoreInteractions(banco.pedidos);
    }

    private OperacionesTurno abrir(Long cliente) {
        var turno = banco.copiloto.abrirTurno(PEDIDO, HIBRIDA, cliente, id, vigente::get);
        try {
            assertThat(turno.ejecutar("CONTEXT", "")).containsEntry("customer", cliente != null);
            if (cliente != null) {
                assertThat(turno.ejecutar("MEMORY", "")).containsEntry("memory", "EMPTY");
            }
            assertThat(turno.ejecutar("SEARCH", "")).containsEntry("evidence", false)
                    .containsEntry("empty", true).containsEntry("dataAllowed", cliente != null);
            return turno;
        } catch (RuntimeException | AssertionError fallo) {
            turno.close();
            throw fallo;
        }
    }

    private String referencia(Map<String, Object> hechos) {
        JsonNode datos = json.valueToTree(hechos);
        String ref = datos.at("/pending/0/ref").asText();
        assertThat(ref).matches("[A-Za-z0-9_-]{1,64}").isNotEqualTo("reqA").doesNotContain("WM-0010");
        return ref;
    }

    private void comparar(JsonNode ejemplo, int secuencia, Map<String, Object> hechos, String ref) throws Exception {
        for (var mensaje : ejemplo) {
            if (mensaje.path("seq").asInt() == secuencia && "RESULT".equals(mensaje.path("type").asText())) {
                String normalizado = json.writeValueAsString(hechos).replace("\"" + ref + "\"", "\"reqA\"");
                assertThat(json.readTree(normalizado)).as("RESULT %s", secuencia).isEqualTo(mensaje.get("facts"));
                return;
            }
        }
        throw new AssertionError("Falta RESULT " + secuencia);
    }
}
