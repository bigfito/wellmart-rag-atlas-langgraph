package cloud.bigfito.rag.evaluacion;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.StringJoiner;

/** Genera el documento público de RF-41 exclusivamente desde preguntas.json. */
public final class DocumentoPreguntas {

    private DocumentoPreguntas() {
    }

    public static void main(String[] args) throws IOException {
        Files.writeString(
                Path.of("docs", "preguntas-de-prueba.md"),
                generar(ConjuntoPreguntas.cargar()),
                StandardCharsets.UTF_8
        );
    }

    public static String generar(ConjuntoPreguntas conjunto) {
        StringBuilder md = new StringBuilder("""
                # Preguntas de prueba del copiloto — RF-41

                Este documento se genera de `src/test/resources/evaluacion/preguntas.json`; no se edita por separado.
                Ninguna dependencia queda omitida; Q22 y Q23 también comprueban su motivo de escalamiento.
                Una corrida con omisiones o respuestas sin juzgar se informa como **incompleta**, nunca como aprobada.

                | ID | Grupo | Pregunta | Fuentes esperadas | Dependencia |
                |---|---|---|---|---|
                """);
        for (ConjuntoPreguntas.Pregunta p : conjunto.preguntas()) {
            md.append("| ").append(p.id())
                    .append(" | ").append(celda(p.grupo()))
                    .append(" | ").append(celda(p.texto()))
                    .append(" | ").append(celda(unirGrupos(p.fuentesEsperadas())))
                    .append(" | ").append(celda(unir(p.dependencias())))
                    .append(" |\n");
        }

        md.append("\n## Detalle de las preguntas\n");
        for (ConjuntoPreguntas.Pregunta p : conjunto.preguntas()) {
            md.append("\n### ").append(p.id()).append(" — ").append(p.grupo()).append("\n\n");
            md.append("- **Pregunta:** ").append(p.texto()).append('\n');
            md.append("- **Cliente:** ").append(p.clienteId() == null ? "No aplica" : p.clienteId()).append('\n');
            md.append("- **Respuesta esperada:** ").append(p.respuestaEsperada()).append('\n');
            md.append("- **Fuentes que debe citar:** ").append(unirGrupos(p.fuentesEsperadas())).append('\n');
            md.append("- **Fuentes que no debe citar:** ").append(unir(p.fuentesNoPermitidas())).append('\n');
            md.append("- **Herramientas esperadas:** ").append(unir(p.herramientasEsperadas())).append('\n');
            md.append("- **Debe abstenerse:** ").append(p.debeAbstenerse() ? "Sí" : "No").append('\n');
            md.append("- **Dependencias:** ").append(unir(p.dependencias())).append('\n');
            if (p.motivoEscalamiento() != null) {
                md.append("- **Motivo de escalamiento:** ").append(p.motivoEscalamiento()).append('\n');
            }
            if (!p.turnosPrevios().isEmpty()) {
                md.append("- **Turnos previos:**\n");
                for (ConjuntoPreguntas.TurnoPrevio turno : p.turnosPrevios()) {
                    md.append("  - ").append(turno.rol()).append(": ").append(turno.texto()).append('\n');
                }
            }
            if (!p.memorias().isEmpty()) {
                md.append("- **Memorias de prueba:**\n");
                for (ConjuntoPreguntas.MemoriaSemilla memoria : p.memorias()) {
                    md.append("  - `").append(memoria.id()).append("` (").append(memoria.tipo())
                            .append("): ").append(memoria.contenido()).append('\n');
                }
            }
        }
        return md.toString();
    }

    private static String unirGrupos(List<List<String>> grupos) {
        if (grupos == null || grupos.isEmpty()) {
            return "Ninguna";
        }
        return grupos.stream().map(grupo -> "(" + unir(grupo).replace(", ", " o ") + ")")
                .collect(java.util.stream.Collectors.joining(" y "));
    }

    private static String unir(List<String> valores) {
        if (valores == null || valores.isEmpty()) {
            return "Ninguna";
        }
        StringJoiner joiner = new StringJoiner(", ");
        valores.forEach(joiner::add);
        return joiner.toString();
    }

    private static String celda(String texto) {
        return texto.replace("|", "\\|").replace('\n', ' ');
    }
}
