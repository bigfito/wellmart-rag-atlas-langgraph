package cloud.bigfito.rag.service.orquestacion.canal;

import static cloud.bigfito.rag.service.orquestacion.canal.FalloCanal.exigir;
import static cloud.bigfito.rag.service.orquestacion.canal.Protocolo.literal;
import static cloud.bigfito.rag.service.orquestacion.canal.Protocolo.referencia;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Estado de autorización por conexión. Solo avanza con hechos locales ya comprobados. */
final class Aristas {
    private record Solicitud(String ref, String categoria) {}

    private final ArrayDeque<Solicitud> pendientes = new ArrayDeque<>();
    private final Set<String> usadas = new HashSet<>();
    private Set<String> fuentes = Set.of();
    private String intencion;
    private boolean memoria;
    private String ruta;
    private int rondas;
    private int intentos;
    private String siguiente = "CONTEXT";
    private String argumento = "";
    private String motivo = "START";

    String siguiente() { return siguiente; }
    String motivo() { return motivo; }

    void comprobar(Protocolo.Peticion p) {
        exigir(siguiente.equals(p.op()) && argumento.equals(p.argumento()));
        if ("CALL_MODEL".equals(siguiente) && rondas >= 4) throw new FalloCanal("LIMIT");
        if (siguiente.startsWith("EXECUTE_") && intentos >= 3) throw new FalloCanal("LIMIT");
    }

    void avanzar(Map<?, ?> f) {
        switch (siguiente) {
            case "CONTEXT" -> {
                exigir(f.size() == 3);
                intencion = literal(f.get("intent"), "LOCAL", "OUTSIDE", "RECALL", "QUERY");
                boolean historia = bandera(f, "history");
                exigir(!"RECALL".equals(intencion) || historia);
                if (bandera(f, "customer")) ir("MEMORY", "", "CUSTOMER");
                else clasificar();
            }
            case "MEMORY" -> {
                exigir(f.size() == 1);
                memoria = "USEFUL".equals(literal(f.get("memory"), "USEFUL", "EMPTY", "UNAVAILABLE"));
                clasificar();
            }
            case "SEARCH" -> buscar(f);
            case "LOCAL_REPLY" -> {
                exigir(f.size() == 1);
                terminar(literal(f.get("kind"), "LOCAL", "ABSTAIN"), "LOCAL_REPLY");
            }
            case "CALL_MODEL" -> modelo(f);
            case "VALIDATE_TOOL" -> validar(f);
            case "EXECUTE_ORDER", "EXECUTE_PRODUCT" -> ejecutar(f);
            case "VERIFY" -> {
                exigir(f.size() == 2 && fuentes.containsAll(referencias(f.get("citedRefs"))));
                if (bandera(f, "supported")) ir("REVIEW", "", "SUPPORTED");
                else terminar("ABSTAIN", "UNSUPPORTED");
            }
            case "REVIEW" -> {
                exigir(f.size() == 2);
                bandera(f, "proposal");
                bandera(f, "escalation");
                terminar("ANSWER", "REVIEWED");
            }
            default -> throw new FalloCanal("PROTOCOL");
        }
    }

    private void clasificar() {
        ir("LOCAL".equals(intencion) ? "LOCAL_REPLY" : "SEARCH", "", intencion);
    }

    private void buscar(Map<?, ?> f) {
        exigir(f.size() == 6);
        fuentes = referencias(f.get("refs"));
        boolean datos = bandera(f, "dataAllowed");
        boolean herramientas = bandera(f, "toolsAvailable");
        boolean vacio = bandera(f, "empty");
        boolean evidencia = bandera(f, "evidence");
        boolean exacta = bandera(f, "exact");
        exigir(!datos || herramientas);
        exigir(vacio == fuentes.isEmpty() && (!vacio || !evidencia && !exacta));
        if ("OUTSIDE".equals(intencion)) {
            ir("LOCAL_REPLY", "", "OUTSIDE");
            return;
        }
        if (datos) ruta = "DATA";
        else if (memoria) ruta = "MEMORY";
        else if (evidencia || exacta || "RECALL".equals(intencion) || vacio && herramientas) ruta = "KNOWLEDGE";
        else {
            ir("LOCAL_REPLY", "", "INSUFFICIENT");
            return;
        }
        ir("CALL_MODEL", ruta, ruta);
    }

    private void modelo(Map<?, ?> f) {
        rondas++;
        exigir(f.size() == 4 && Integer.valueOf(rondas).equals(f.get("round"))
                && Integer.valueOf(intentos).equals(f.get("calls")));
        String tipo = literal(f.get("kind"), "TOOLS", "FINAL", "INSUFFICIENT", "TOOL_LIMIT");
        List<?> lote = lista(f.get("pending"));
        if (!"TOOLS".equals(tipo)) {
            exigir(lote.isEmpty());
            if ("FINAL".equals(tipo)) ir("VERIFY", "", tipo);
            else terminar("ABSTAIN", tipo);
            return;
        }
        exigir(!lote.isEmpty());
        if (lote.size() > 3 - intentos) throw new FalloCanal("LIMIT");
        for (Object item : lote) {
            if (!(item instanceof Map<?, ?> par) || par.size() != 2) throw new FalloCanal("PROTOCOL");
            String ref = referencia(par.get("ref"));
            exigir(usadas.add(ref));
            pendientes.add(new Solicitud(ref, literal(par.get("category"), "ORDER", "PRODUCT", "OTHER")));
        }
        ir("VALIDATE_TOOL", pendientes.element().ref(), tipo);
    }

    private void validar(Map<?, ?> f) {
        Solicitud cabeza = pendientes.element();
        exigir(f.size() == 3 && cabeza.ref().equals(f.get("ref")) && cabeza.categoria().equals(f.get("category")));
        if (!bandera(f, "allowed")) {
            terminar("ABSTAIN", "NOT_ALLOWED");
            return;
        }
        exigir(!"OTHER".equals(cabeza.categoria()));
        ir("EXECUTE_" + cabeza.categoria(), cabeza.ref(), "ALLOWED");
    }

    private void ejecutar(Map<?, ?> f) {
        intentos++;
        exigir(f.size() == 3 && pendientes.element().ref().equals(f.get("ref"))
                && Integer.valueOf(intentos).equals(f.get("calls")));
        String resultado = literal(f.get("result"), "OK", "EMPTY", "DENIED");
        pendientes.remove();
        if ("DENIED".equals(resultado)) terminar("ABSTAIN", "DENIED");
        else if (pendientes.isEmpty()) ir("CALL_MODEL", ruta, "BATCH_COMPLETE");
        else ir("VALIDATE_TOOL", pendientes.element().ref(), "NEXT_TOOL");
    }

    private void terminar(String desenlace, String causa) {
        pendientes.clear();
        ir("FINISH", desenlace, causa);
    }

    private void ir(String destino, String arg, String causa) {
        siguiente = destino;
        argumento = arg;
        motivo = causa;
    }

    private static Set<String> referencias(Object valor) {
        List<?> lista = lista(valor);
        exigir(lista.size() <= 32);
        var refs = new HashSet<String>();
        for (Object ref : lista) exigir(refs.add(referencia(ref)));
        return refs;
    }

    private static List<?> lista(Object valor) {
        if (valor instanceof List<?> l) return l;
        throw new FalloCanal("PROTOCOL");
    }

    private static boolean bandera(Map<?, ?> f, String campo) {
        if (f.get(campo) instanceof Boolean b) return b;
        throw new FalloCanal("PROTOCOL");
    }
}
