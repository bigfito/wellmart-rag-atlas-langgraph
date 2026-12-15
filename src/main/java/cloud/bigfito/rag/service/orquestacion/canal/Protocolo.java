package cloud.bigfito.rag.service.orquestacion.canal;

import static cloud.bigfito.rag.service.orquestacion.canal.FalloCanal.exigir;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Una vez validados run, versión y campos exactos, el registro identifica todo el contenido. */
final class Protocolo {
    static final int MAX_BYTES = 16 * 1024;
    private static final Pattern REF = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    record Peticion(int seq, String op, String argumento) {}

    static Peticion leer(String texto, String run, int actual) {
        Map<?, ?> m = objeto(texto);
        exigir(Integer.valueOf(2).equals(m.get("v")) && run.equals(m.get("run")));
        exigir(m.get("seq") instanceof Integer);
        int seq = (int) m.get("seq");
        if (seq > 16) throw new FalloCanal("LIMIT");
        String tipo = cadena(m.get("type"));
        if ("ERROR".equals(tipo)) {
            exigir(seq == actual && m.size() == 5);
            throw new FalloCanal(literal(m.get("code"), "GRAPH", "LIMIT", "PROTOCOL"));
        }
        exigir(seq > 0 && (seq == actual || seq == actual + 1));
        if ("FINISH".equals(tipo)) {
            exigir(m.size() == 5);
            return new Peticion(seq, tipo, literal(m.get("outcome"), "LOCAL", "ANSWER", "ABSTAIN"));
        }
        exigir("STEP".equals(tipo));
        String op = cadena(m.get("op"));
        String arg = switch (op) {
            case "CALL_MODEL" -> literal(m.get("route"), "KNOWLEDGE", "MEMORY", "DATA");
            case "VALIDATE_TOOL", "EXECUTE_ORDER", "EXECUTE_PRODUCT" -> referencia(m.get("ref"));
            case "CONTEXT", "MEMORY", "SEARCH", "LOCAL_REPLY", "VERIFY", "REVIEW" -> "";
            default -> throw new FalloCanal("PROTOCOL");
        };
        exigir(m.size() == (arg.isEmpty() ? 5 : 6));
        return new Peticion(seq, op, arg);
    }

    static String mensaje(String run, int seq, String tipo, Map<String, ?> campos) {
        var m = new LinkedHashMap<String, Object>();
        m.put("v", 2);
        m.put("run", run);
        m.put("seq", seq);
        m.put("type", tipo);
        m.putAll(campos);
        return escribir(m);
    }

    // Congelar listas y mapas de negocio antes de validar, enviar o reproducir un RESULT.
    static Map<?, ?> copiar(Map<String, Object> datos) {
        return objeto(escribir(datos));
    }

    private static String escribir(Object datos) {
        try {
            byte[] bytes = JSON.writeValueAsBytes(datos);
            if (bytes.length > MAX_BYTES) throw new FalloCanal("LIMIT");
            return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        } catch (JacksonException e) {
            throw new FalloCanal("PROTOCOL");
        }
    }

    private static Map<?, ?> objeto(String texto) {
        try {
            if (JSON.readValue(texto, Object.class) instanceof Map<?, ?> m) return m;
        } catch (JacksonException e) {
            throw new FalloCanal("PROTOCOL");
        }
        throw new FalloCanal("PROTOCOL");
    }

    static String cadena(Object valor) {
        if (valor instanceof String s) return s;
        throw new FalloCanal("PROTOCOL");
    }

    static String literal(Object valor, String... opciones) {
        String s = cadena(valor);
        exigir(Set.of(opciones).contains(s));
        return s;
    }

    static String referencia(Object valor) {
        String s = cadena(valor);
        exigir(REF.matcher(s).matches());
        return s;
    }
}
