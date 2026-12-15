package cloud.bigfito.rag.service.orquestacion.canal;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AristasTests {
    private final Aristas grafo = new Aristas();
    private int secuencia;

    private void paso(String op, String argumento, Map<String, ?> hechos) {
        grafo.comprobar(new Protocolo.Peticion(++secuencia, op, argumento));
        grafo.avanzar(hechos);
    }

    private void contexto(String intencion, boolean cliente) {
        paso("CONTEXT", "", Map.of("customer", cliente, "history", true, "intent", intencion));
    }

    private void buscar(boolean datos, boolean herramientas, boolean vacio, boolean evidencia) {
        paso("SEARCH", "", Map.of("empty", vacio, "refs", vacio ? List.of() : List.of("faq1"),
                "toolsAvailable", herramientas, "dataAllowed", datos, "evidence", evidencia, "exact", false));
    }

    private void prepararModelo() {
        contexto("QUERY", true);
        paso("MEMORY", "", Map.of("memory", "EMPTY"));
        buscar(true, true, false, false);
    }

    private void modelo(int ronda, int llamadas, String tipo, List<?> lote) {
        paso("CALL_MODEL", "DATA", Map.of("kind", tipo, "round", ronda, "calls", llamadas, "pending", lote));
    }

    private void fin(String resultado) {
        grafo.comprobar(new Protocolo.Peticion(++secuencia, "FINISH", resultado));
    }

    @ParameterizedTest
    @CsvSource({
            "OUTSIDE,USEFUL,true,true,false,true,LOCAL_REPLY",
            "QUERY,USEFUL,true,true,false,true,DATA",
            "QUERY,USEFUL,false,false,false,true,MEMORY",
            "QUERY,UNAVAILABLE,false,false,false,true,KNOWLEDGE",
            "RECALL,EMPTY,false,false,false,false,KNOWLEDGE",
            "QUERY,EMPTY,false,true,true,false,KNOWLEDGE",
            "QUERY,EMPTY,false,true,false,false,LOCAL_REPLY",
            "QUERY,EMPTY,false,false,true,false,LOCAL_REPLY"
    })
    void precedencia(String intencion, String memoria, boolean datos, boolean herramientas,
                     boolean vacio, boolean evidencia, String esperado) {
        contexto(intencion, true);
        paso("MEMORY", "", Map.of("memory", memoria));
        buscar(datos, herramientas, vacio, evidencia);
        if ("LOCAL_REPLY".equals(esperado)) assertEquals(esperado, grafo.siguiente());
        else grafo.comprobar(new Protocolo.Peticion(4, "CALL_MODEL", esperado));
    }

    @Test
    void localSinClienteNoAdmiteMemoria() {
        contexto("LOCAL", false);
        assertThrows(FalloCanal.class, () -> grafo.comprobar(new Protocolo.Peticion(2, "MEMORY", "")));
        paso("LOCAL_REPLY", "", Map.of("kind", "LOCAL"));
        fin("LOCAL");
    }

    @Test
    void recorridoMaximo() {
        prepararModelo();
        for (int i = 1; i <= 3; i++) {
            String ref = "p" + i;
            modelo(i, i - 1, "TOOLS", List.of(Map.of("ref", ref, "category", "PRODUCT")));
            paso("VALIDATE_TOOL", ref, Map.of("ref", ref, "category", "PRODUCT", "allowed", true));
            paso("EXECUTE_PRODUCT", ref, Map.of("ref", ref, "result", "EMPTY", "calls", i));
        }
        modelo(4, 3, "FINAL", List.of());
        paso("VERIFY", "", Map.of("supported", true, "citedRefs", List.of()));
        paso("REVIEW", "", Map.of("proposal", true, "escalation", false));
        fin("ANSWER");
        assertEquals(16, secuencia);
    }

    @Test
    void loteEnOrdenConDenegacion() {
        prepararModelo();
        modelo(1, 0, "TOOLS", List.of(Map.of("ref", "x", "category", "ORDER"),
                Map.of("ref", "y", "category", "OTHER")));
        assertThrows(FalloCanal.class, () -> grafo.comprobar(new Protocolo.Peticion(5, "VALIDATE_TOOL", "y")));
        paso("VALIDATE_TOOL", "x", Map.of("ref", "x", "category", "ORDER", "allowed", true));
        paso("EXECUTE_ORDER", "x", Map.of("ref", "x", "result", "OK", "calls", 1));
        paso("VALIDATE_TOOL", "y", Map.of("ref", "y", "category", "OTHER", "allowed", false));
        fin("ABSTAIN");
    }

    @Test
    void loteExcesivoORepetidoNoAutoriza() {
        prepararModelo();
        var ref = Map.of("ref", "reqA", "category", "ORDER");
        assertEquals("LIMIT", assertThrows(FalloCanal.class,
                () -> modelo(1, 0, "TOOLS", List.of(ref, ref, ref, ref))).codigo());
    }

    @Test
    void duplicadaNoAutoriza() {
        prepararModelo();
        var ref = Map.of("ref", "reqA", "category", "ORDER");
        assertThrows(FalloCanal.class, () -> modelo(1, 0, "TOOLS", List.of(ref, ref)));
    }

    @Test
    void citaExternaNoAutorizaRevision() {
        prepararModelo();
        modelo(1, 0, "FINAL", List.of());
        assertThrows(FalloCanal.class, () -> paso("VERIFY", "",
                Map.of("supported", true, "citedRefs", List.of("faq2"))));
    }

    @Test
    void soloValidarSinRespaldoNoAutorizaRespuesta() {
        prepararModelo();
        modelo(1, 0, "FINAL", List.of());
        paso("VERIFY", "", Map.of("supported", false, "citedRefs", List.of()));
        assertThrows(FalloCanal.class, () -> fin("ANSWER"));
        fin("ABSTAIN");
    }
}
