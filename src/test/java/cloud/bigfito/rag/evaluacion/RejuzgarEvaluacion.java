package cloud.bigfito.rag.evaluacion;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import cloud.bigfito.rag.model.copiloto.EstadoRespuestaCopiloto;
import tools.jackson.databind.json.JsonMapper;

/** Vuelve a juzgar entradas guardadas sin iniciar el copiloto ni acceder a MongoDB. */
final class RejuzgarEvaluacion {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private RejuzgarEvaluacion() {
    }

    record Entrada(
            String id,
            Map<String, Object> datos,
            String estado,
            Set<String> citas,
            Set<String> citasNoVigentes,
            Set<String> herramientas,
            boolean abstencion,
            String motivoEscalamiento,
            String respuesta,
            List<InformeEvaluacion.PosicionFuente> posiciones
    ) {
        Entrada {
            datos = datos == null ? Map.of() : datos;
            citas = citas == null ? Set.of() : citas;
            citasNoVigentes = citasNoVigentes == null ? Set.of() : citasNoVigentes;
            herramientas = herramientas == null ? Set.of() : herramientas;
            posiciones = posiciones == null ? List.of() : posiciones;
        }
    }

    private record Contenedor(List<Entrada> entradas, Corrida10G origen10G) {
    }

    static Path archivoReal() {
        return Path.of("target", "evaluacion", "real-entradas-juez.json");
    }

    static void guardar(List<Entrada> entradas) throws IOException {
        guardar(archivoReal(), entradas);
    }

    static void guardar(Path archivo, List<Entrada> entradas) throws IOException {
        Files.createDirectories(archivo.getParent());
        Files.writeString(archivo, JSON.writerWithDefaultPrettyPrinter()
                .writeValueAsString(new Contenedor(entradas, Corrida10G.actual("real"))), StandardCharsets.UTF_8);
    }

    static InformeEvaluacion ejecutar(
            Path archivo,
            ConjuntoPreguntas conjunto,
            List<ConjuntoPreguntas.Pregunta> seleccion,
            ConfiguracionEvaluacion configuracion,
            JuezEvaluacion juez,
            ChatModelMedidor medidor,
            BigDecimal limite,
            boolean completa,
            boolean simulado
    ) throws IOException {
        if (!Files.isRegularFile(archivo)) {
            throw new IllegalStateException("Falta " + archivo + "; ejecuta primero el modo real.");
        }
        Map<String, Entrada> guardadas = new LinkedHashMap<>();
        for (Entrada entrada : JSON.readValue(Files.readString(archivo), Contenedor.class).entradas()) {
            guardadas.put(entrada.id(), entrada);
        }
        List<EvaluadorRespuesta.Resultado> evaluaciones = new ArrayList<>();
        List<InformeEvaluacion.ResultadoPregunta> detalles = new ArrayList<>();
        List<InformeEvaluacion.MuestraJuez> muestras = new ArrayList<>();
        long tokensEntrada = 0;
        long tokensSalida = 0;
        BigDecimal costoTotal = BigDecimal.ZERO;
        for (ConjuntoPreguntas.Pregunta pregunta : seleccion) {
            Entrada entrada = guardadas.get(pregunta.id());
            if (entrada == null) {
                throw new IllegalStateException("El archivo no contiene " + pregunta.id() + "; repite el modo real.");
            }
            long inicio = System.nanoTime();
            ChatModelMedidor.Tokens antes = medidor.snapshot();
            boolean sinFrases = entrada.datos().get("frases") instanceof List<?> frases && frases.isEmpty();
            boolean sinPrueba = "Q30".equals(pregunta.id()) && (!entrada.abstencion() || !sinFrases
                    || !EvaluacionAplicacion.acreditaAislamiento(
                            entrada.datos().get("eventosHerramientas"), entrada.estado()));
            boolean fallo = EstadoRespuestaCopiloto.FALLO_MODELO.name().equals(entrada.estado());
            JuezEvaluacion.Resultado veredicto = sinPrueba || fallo || sinFrases
                    ? new JuezEvaluacion.Resultado(List.of(), false)
                    : juez.juzgarDatos(entrada.datos());
            if (!simulado) Presupuesto10G.verificar(medidor);
            ChatModelMedidor.Tokens tokens = medidor.entre(antes);
            BigDecimal costo = simulado ? BigDecimal.ZERO : configuracion.costo(tokens.entrada(), tokens.salida());
            EvaluadorRespuesta.Resultado evaluacion = sinPrueba
                    ? new EvaluadorRespuesta.Resultado(pregunta.id(), pregunta.grupo(), false, true,
                            List.of("Q30 sin prueba de aislamiento del folio esperado"))
                    : EvaluadorRespuesta.evaluar(new EvaluadorRespuesta.Entrada(
                            pregunta, entrada.citas(), entrada.citasNoVigentes(), entrada.herramientas(), entrada.abstencion(),
                            false, veredicto.sinJuzgar(), veredicto.veredictos(), fallo, entrada.motivoEscalamiento()));
            evaluaciones.add(evaluacion);
            List<String> motivos = new ArrayList<>(evaluacion.motivos());
            motivos.addAll(evaluacion.avisos());
            detalles.add(new InformeEvaluacion.ResultadoPregunta(
                    pregunta.id(), pregunta.grupo(), evaluacion.acierto(), evaluacion.incompleta(), motivos,
                    entrada.estado(), entrada.respuesta(), entrada.posiciones(), List.copyOf(entrada.citas()),
                    List.copyOf(entrada.herramientas()), (System.nanoTime() - inicio) / 1_000_000,
                    tokens.entrada(), tokens.salida(), costo, veredicto.veredictos()));
            if (!veredicto.sinJuzgar()) {
                Map<String, String> fuentes = fuentesPorFrase(entrada);
                for (EvaluadorRespuesta.Veredicto v : veredicto.veredictos()) {
                    muestras.add(new InformeEvaluacion.MuestraJuez(
                            pregunta.id(), v, fuentes.getOrDefault(v.frase(), "No indicada")));
                }
            }
            tokensEntrada += tokens.entrada();
            tokensSalida += tokens.salida();
            costoTotal = costoTotal.add(costo);
            if (!simulado && costoTotal.compareTo(limite) > 0) {
                throw new IllegalStateException("límite de costo alcanzado");
            }
        }
        String resultado = EvaluadorRespuesta.resultadoConjunto(evaluaciones, completa);
        int aciertos = (int) evaluaciones.stream().filter(EvaluadorRespuesta.Resultado::acierto).count();
        InformeEvaluacion informe = new InformeEvaluacion(
                "rejuzgar", resultado, conjunto.preguntas().size(), seleccion.size(), 0, aciertos,
                Map.of(), detalles, InformeEvaluacion.ResumenFrases.de(detalles), EvaluacionAplicacion.muestrasDistintas(muestras),
                tokensEntrada, tokensSalida, costoTotal,
                Presupuesto10G.costoBancoCompleto(conjunto, configuracion));
        informe.escribir(archivo.toAbsolutePath().getParent(), null);
        System.out.printf(java.util.Locale.ROOT,
                "Resultado rejuzgar: %s; aciertos=%d; omitidas=0; tokens=%d/%d; costo=$%s USD.%n",
                resultado, aciertos, tokensEntrada, tokensSalida, costoTotal);
        return informe;
    }

    private static Map<String, String> fuentesPorFrase(Entrada entrada) {
        Map<String, String> fuentes = new LinkedHashMap<>();
        for (Object valor : (List<?>) entrada.datos().getOrDefault("frases", List.of())) {
            Map<?, ?> frase = (Map<?, ?>) valor;
            fuentes.put(String.valueOf(frase.get("texto")), String.valueOf(frase.get("fuente")));
        }
        return fuentes;
    }
}
