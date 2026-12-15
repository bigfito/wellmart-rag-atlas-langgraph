package cloud.bigfito.rag.evaluacion;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import cloud.bigfito.rag.evaluacion.ConjuntoPreguntas.Pregunta;
import cloud.bigfito.rag.evaluacion.EvaluacionAplicacion.LimiteCostoException;

/** Presupuesto por proceso RF-41. Cuenta también los turnos previos, las herramientas y el juez. */
final class Presupuesto10G {
    record Estimacion(long modelo, long juez, BigDecimal usd) {
        long llamadas() { return modelo + juez; }
    }

    private static final Map<ChatModelMedidor, Presupuesto10G> CONTROLES =
            Collections.synchronizedMap(new WeakHashMap<>());

    private final ConfiguracionEvaluacion tarifa;
    private final BigDecimal limite;
    private final int maximo;
    private final BigDecimal reserva;
    private BigDecimal consumido = BigDecimal.ZERO;
    private int llamadas;
    private int pendientes;
    private String parada;

    Presupuesto10G(ConfiguracionEvaluacion tarifa, BigDecimal limite, int maximo) {
        if (limite.signum() <= 0 || maximo <= 0 || tarifa.precioEntradaUsdPorMillon().signum() <= 0
                || tarifa.precioSalidaUsdPorMillon().signum() <= 0 || tarifa.tokensEntradaEstimadosPorLlamada() <= 0
                || tarifa.tokensSalidaEstimadosPorLlamada() <= 0 || tarifa.maxTokensJuez() <= 0) {
            throw new IllegalArgumentException("Presupuesto o tarifas no válidos");
        }
        this.tarifa = tarifa;
        this.limite = limite;
        this.maximo = maximo;
        this.reserva = tarifa.costo(tarifa.tokensEntradaEstimadosPorLlamada(),
                Math.max(tarifa.tokensSalidaEstimadosPorLlamada(), tarifa.maxTokensJuez()));
    }

    /** Referencia del informe con copiloto y juez, independiente del permiso de gasto de la selección. */
    static BigDecimal costoBancoCompleto(ConjuntoPreguntas banco, ConfiguracionEvaluacion tarifa) {
        return estimar(banco.preguntas(), tarifa, false).usd();
    }

    static Estimacion estimar(List<Pregunta> casos, ConfiguracionEvaluacion tarifa, boolean soloJuez) {
        long modelo = 0;
        long juez = 0;
        for (var caso : casos) {
            if (!soloJuez && caso.omitidaPorDependencia(tarifa.dependenciasOmitidasSet())) continue;
            juez++;
            if (soloJuez) continue;
            modelo += 1L + caso.herramientasEsperadas().size();
            for (var previo : caso.turnosPrevios()) {
                if ("usuario".equals(previo.rol())) {
                    // Q19 reconstruye un pedido que requiere una segunda ronda después de la herramienta.
                    modelo += "Q19".equals(caso.id()) ? 2 : 1;
                }
            }
        }
        BigDecimal generacion = tarifa.costoEstimadoPorLlamada().multiply(BigDecimal.valueOf(modelo));
        BigDecimal revision = tarifa.costo(tarifa.tokensEntradaEstimadosPorLlamada(), tarifa.maxTokensJuez())
                .multiply(BigDecimal.valueOf(juez));
        return new Estimacion(modelo, juez, generacion.add(revision));
    }

    static int maximoConfigurado() {
        int tope = Integer.parseInt(System.getProperty("evaluacion.maxLlamadas", "100"));
        if (tope < 1) throw new IllegalArgumentException("Se requiere un máximo positivo de llamadas");
        return tope;
    }

    static void validar(Estimacion plan, BigDecimal limite, int maximo) {
        if (plan.usd().compareTo(limite)>0 || plan.llamadas()>maximo || limite.signum()<=0) {
            throw new LimiteCostoException("La estimación supera el presupuesto o las llamadas disponibles. No se inició el proveedor.");
        }
    }

    static void proteger(ChatModelMedidor medidor, ConfiguracionEvaluacion tarifa, BigDecimal limite) {
        var control = new Presupuesto10G(tarifa, limite, maximoConfigurado());
        synchronized (CONTROLES) {
            if (CONTROLES.containsKey(medidor) || medidor.cantidadLlamadas()!=0) {
                throw new IllegalStateException("No se puede reiniciar el control de un medidor en uso");
            }
            CONTROLES.put(medidor, control);
            medidor.setAntesDeLlamada(control::reservar);
            medidor.setDespuesDeLlamada(control::liquidar);
        }
    }

    static void verificar(ChatModelMedidor medidor) {
        var control = CONTROLES.get(medidor);
        if (control == null) throw new IllegalStateException("Falta el control de presupuesto");
        control.comprobar();
    }

    synchronized void reservar() {
        comprobar();
        if (llamadas >= maximo) parada = "Máximo de solicitudes alcanzado";
        else if (consumido.add(reserva.multiply(BigDecimal.valueOf(pendientes + 1L))).compareTo(limite) > 0)
            parada = "Saldo insuficiente para reservar otra solicitud";
        comprobar();
        llamadas++;
        pendientes++;
    }

    synchronized void liquidar(ChatModelMedidor.Llamada uso) {
        if (pendientes <= 0) throw new IllegalStateException("Falta la reserva de la llamada");
        pendientes--;
        if (!uso.usoInformado()) {
            parada = "Uso de tokens desconocido. Conciliar antes de continuar";
        } else {
            consumido = consumido.add(tarifa.costo(uso.entrada(), uso.salida()));
            if (consumido.compareTo(limite) > 0) parada = "La última respuesta superó el límite estimado";
        }
        // El proveedor ya pudo cobrar esta petición. Se conserva su medición antes de detener el flujo.
        comprobar();
    }

    synchronized void comprobar() {
        if (parada != null) throw new LimiteCostoException(parada);
    }
}
