package cloud.bigfito.rag.evaluacion;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.LongSupplier;

import cloud.bigfito.rag.evaluacion.ChatModelMedidor.Llamada;

/**
 * Una corrida secuencial de RF-41 por motor. El coordinador abre un bloque por turno
 * o veredicto. Los intentos se leen del medidor, incluso si se ejecutaron en otro hilo.
 */
public final class MetricasEvaluacion {

    public enum Etapa { PREVIO, PRINCIPAL, JUEZ, AUXILIAR }

    /** Los únicos identificadores exportados son los códigos sintéticos de RF-41. */
    public record Detalle(String motor, String id, Etapa etapa, int numero, long duracionMs,
                          int rondasPrincipales, int correctas, int fallidas, int sinUsoInformado,
                          long tokensEntrada, long tokensSalida, BigDecimal costoUsd,
                          int herramientasSolicitadas, Integer herramientas, List<Llamada> llamadas) {
    }

    /** Los percentiles emplean el rango más próximo superior sobre la duración del bloque. */
    public record Resumen(String motor, Etapa etapa, int turnos, long duracionMs, long p50Ms, long p95Ms,
                          int rondasPrincipales, int llamadas, int correctas, int fallidas, int sinUsoInformado,
                          long tokensEntrada, long tokensSalida, BigDecimal costoUsd,
                          int herramientasSolicitadas, int herramientas, int turnosSinConteoHerramientas) {
    }

    /** Consumo de todas las etapas de un motor, incluidas las llamadas auxiliares. */
    public record Consumo(int llamadas, int correctas, int fallidas, int sinUsoInformado,
                          long tokensEntrada, long tokensSalida, BigDecimal costoUsd) {
    }

    public record Informe(String motor, boolean simulado, Consumo consumo, List<Resumen> resumen, List<Detalle> turnos) {
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
        public Corrida10G getOrigen10G() {
            return Corrida10G.actual(simulado ? "simulado" : "real");
        }
    }

    private final ChatModelMedidor medidor;
    private final String motor;
    private final ConfiguracionEvaluacion configuracion;
    private final boolean simulado;
    private final LongSupplier reloj;
    private final List<Detalle> detalles = new ArrayList<>();
    private int siguiente;
    private boolean abierto;

    /** Inicia la medición desde el estado actual del medidor, sin cambiar los controles de costo. */
    public MetricasEvaluacion(ChatModelMedidor medidor, String motor, ConfiguracionEvaluacion configuracion,
                              boolean simulado) {
        this(medidor, motor, configuracion, simulado, System::nanoTime);
    }

    MetricasEvaluacion(ChatModelMedidor medidor, String motor, ConfiguracionEvaluacion configuracion,
                       boolean simulado, LongSupplier reloj) {
        if (!Set.of("java", "langgraph").contains(motor)) {
            throw new IllegalArgumentException("Motor de evaluación desconocido.");
        }
        this.medidor = medidor;
        this.motor = motor;
        this.configuracion = Objects.requireNonNull(configuracion);
        this.simulado = simulado;
        this.reloj = reloj;
        this.siguiente = medidor.cantidadLlamadas();
    }

    /** Abrir una vez por cada turno de contexto que ejecuta el copiloto. */
    public Turno previo(String id) {
        return new Turno(id, Etapa.PREVIO);
    }

    /** Rodea exclusivamente el turno evaluado, incluidas sus rondas de herramientas. */
    public Turno principal(String id) {
        return new Turno(id, Etapa.PRINCIPAL);
    }

    /** Rodea el veredicto, incluidos los reintentos del juez. */
    public Turno juez(String id) {
        return new Turno(id, Etapa.JUEZ);
    }

    /** El cierre con try-with-resources registra también turnos sin respuesta o sin llamadas. */
    public final class Turno implements AutoCloseable {
        private final String id;
        private final Etapa etapa;
        private final long inicio;
        private Integer herramientas;
        private boolean cerrado;

        private Turno(String id, Etapa etapa) {
            registrarAuxiliares();
            this.id = id != null && id.matches("Q[0-9]{2}") ? id : null;
            this.etapa = etapa;
            this.inicio = reloj.getAsLong();
            abierto = true;
        }

        /** Total observado de ejecuciones de este turno. Sin observación queda nulo. */
        public void herramientas(int cantidad) {
            if (cerrado) throw new IllegalStateException("Turno cerrado.");
            if (cantidad < 0) throw new IllegalArgumentException("Cantidad de herramientas negativa.");
            herramientas = cantidad;
        }

        @Override
        public void close() {
            if (cerrado) return;
            long duracion = (reloj.getAsLong() - inicio) / 1_000_000;
            registrar(id, etapa, duracion, herramientas, medidor.llamadasDesde(siguiente));
            cerrado = true;
            abierto = false;
        }
    }

    private void registrarAuxiliares() {
        if (abierto) throw new IllegalStateException("Cierra el turno antes de abrir otro o consultar el informe.");
        for (Llamada llamada : medidor.llamadasDesde(siguiente)) {
            registrar(null, Etapa.AUXILIAR, llamada.duracionMs(), null, List.of(llamada));
        }
    }

    private void registrar(String id, Etapa etapa, long duracion, Integer herramientas, List<Llamada> llamadas) {
        int correctas = 0;
        int sinUso = 0;
        int solicitadas = 0;
        long entrada = 0;
        long salida = 0;
        for (Llamada llamada : llamadas) {
            if (llamada.correcta()) correctas++;
            if (!llamada.usoInformado()) sinUso++;
            solicitadas += llamada.herramientasSolicitadas();
            entrada += llamada.entrada();
            salida += llamada.salida();
        }
        BigDecimal costo = simulado ? BigDecimal.ZERO : configuracion.costo(entrada, salida);
        detalles.add(new Detalle(motor, id, etapa, detalles.size() + 1, duracion,
                etapa == Etapa.PRINCIPAL ? llamadas.size() : 0, correctas, llamadas.size() - correctas, sinUso,
                entrada, salida, costo, solicitadas, herramientas, llamadas));
        siguiente += llamadas.size();
    }

    /** Instantánea de los turnos y de las llamadas fuera de bloque, en orden de ejecución. */
    public List<Detalle> turnos() {
        registrarAuxiliares();
        return List.copyOf(detalles);
    }

    /** Agrupa las etapas observadas en este motor. */
    public List<Resumen> resumen() {
        return resumen(turnos());
    }

    private List<Resumen> resumen(List<Detalle> turnos) {
        return Arrays.stream(Etapa.values())
                .map(etapa -> turnos.stream().filter(d -> d.etapa() == etapa).toList())
                .filter(grupo -> !grupo.isEmpty())
                .map(this::resumir)
                .toList();
    }

    private Resumen resumir(List<Detalle> grupo) {
        Etapa etapa = grupo.getFirst().etapa();
        long[] tiempos = grupo.stream().mapToLong(Detalle::duracionMs).sorted().toArray();
        int observadas = 0;
        int sinConteo = 0;
        for (Detalle d : grupo) {
            if (d.herramientas() != null) observadas += d.herramientas();
            else if (etapa == Etapa.PRINCIPAL || etapa == Etapa.PREVIO) sinConteo++;
        }
        Consumo c = consumo(grupo);
        return new Resumen(motor, etapa, grupo.size(), Arrays.stream(tiempos).sum(),
                percentil(tiempos, 50), percentil(tiempos, 95),
                grupo.stream().mapToInt(Detalle::rondasPrincipales).sum(),
                c.llamadas(), c.correctas(), c.fallidas(), c.sinUsoInformado(),
                c.tokensEntrada(), c.tokensSalida(), c.costoUsd(),
                grupo.stream().mapToInt(Detalle::herramientasSolicitadas).sum(), observadas, sinConteo);
    }

    private static long percentil(long[] tiempos, int porcentaje) {
        return tiempos[(tiempos.length * porcentaje - 1) / 100];
    }

    private static Consumo consumo(List<Detalle> grupo) {
        int correctas = grupo.stream().mapToInt(Detalle::correctas).sum();
        int fallidas = grupo.stream().mapToInt(Detalle::fallidas).sum();
        return new Consumo(correctas + fallidas, correctas, fallidas,
                grupo.stream().mapToInt(Detalle::sinUsoInformado).sum(),
                grupo.stream().mapToLong(Detalle::tokensEntrada).sum(),
                grupo.stream().mapToLong(Detalle::tokensSalida).sum(),
                grupo.stream().map(Detalle::costoUsd).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    /** Consolida el consumo observado. El costo solo incluye los tokens disponibles. */
    public Informe informe() {
        List<Detalle> turnos = turnos();
        return new Informe(motor, simulado, consumo(turnos), resumen(turnos), turnos);
    }
}
