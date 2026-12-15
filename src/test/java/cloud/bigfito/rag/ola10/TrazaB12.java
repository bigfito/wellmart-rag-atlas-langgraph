package cloud.bigfito.rag.ola10;

import com.mongodb.event.*;
import java.time.Instant;
import java.util.*;
import java.util.function.*;

import static java.util.concurrent.TimeUnit.NANOSECONDS;

/** Una muestra síncrona. Nunca conserva mensajes, argumentos, sesiones ni respuestas del driver. */
final class TrazaB12 {
    enum Fase {
        PREPARAR, ADMISION, TLS, ESPERA, CANAL, BUSQUEDA, FAQ, POLICY, MODELO, HERRAMIENTA, JDBC,
        PREGUNTA, CIERRE, LEER_SESION, TERMINAL, CONTAR, INSERTAR, SESION, TTL_EVENTOS,
        TTL_EJECUCIONES, ACK, VERIFICAR, CONCILIAR
    }
    private static final ThreadLocal<TrazaB12> ACTUAL = new ThreadLocal<>();
    static final Observador DRIVER = new Observador();
    final long[] tiempos = new long[Fase.values().length];
    private final LongSupplier reloj;
    private final Consumer<Fase> registro;
    private long inicio;
    private boolean iniciado, terminado;
    String utc = "", estado = "OK";
    Atlas10B.Conciliacion conciliacion=Atlas10B.Conciliacion.NO_APLICA;
    Fase fase = Fase.PREPARAR, fallo;
    long total, maxima, pool, commit, commitPregunta;
    int seq, renovados, intentos, commits, comandos, rondas, llamadas;
    long eventosCoinciden, eventosModificados, ejecCoinciden, ejecModificadas;
    long ttlPregunta, previosCoinciden, previosModificados;

    TrazaB12(LongSupplier reloj, Consumer<Fase> registro) {
        this.reloj = reloj;
        this.registro = registro;
    }

    static TrazaB12 actual() {
        var t = ACTUAL.get();
        return t == null ? new TrazaB12(System::nanoTime, f -> {}) : t;
    }

    void ejecutar(Runnable tarea) {
        if (ACTUAL.get()!=null) throw new IllegalStateException("Muestra anidada");
        ACTUAL.set(this);
        try { tarea.run(); } finally { ACTUAL.remove(); }
    }

    void iniciar() {
        utc = Instant.now().toString();
        inicio = reloj.getAsLong();
        iniciado = true;
    }

    void marcar(Fase nueva) {
        fase = nueva;
        registro.accept(nueva);
    }

    long restantesMs() {
        return iniciado ? 90_000 - NANOSECONDS.toMillis(reloj.getAsLong()-inicio) : 90_000;
    }

    void finalizar() {
        if (iniciado && !terminado) {
            total = reloj.getAsLong()-inicio;
            terminado = true;
        }
    }

    long tiempo(Fase f) { return tiempos[f.ordinal()]; }

    interface Accion<T,E extends Exception> { T ejecutar() throws E; }

    <T,E extends Exception> T medir(Fase f, Accion<T,E> operacion) throws E {
        Fase anterior = fase;
        marcar(f);
        if (iniciado && !terminado) {
            long restante=restantesMs();
            if (f==Fase.CIERRE && restante<=0) throw new IllegalStateException("Plazo agotado");
            if (restante<=5000 && switch (f) {
                case TLS, BUSQUEDA, FAQ, POLICY, MODELO, PREGUNTA, HERRAMIENTA, JDBC -> true;
                default -> false;
            }) throw new IllegalStateException("Plazo reservado al cierre");
        }
        long desde = reloj.getAsLong();
        boolean completo = false;
        try {
            T valor = operacion.ejecutar();
            completo = true;
            return valor;
        } finally {
            long ns = reloj.getAsLong()-desde;
            tiempos[f.ordinal()] += ns;
            if (f==Fase.ESPERA) maxima = Math.max(maxima,ns);
            if (completo) fase = anterior;
        }
    }

    void error(Exception e) {
        finalizar();
        if (fallo == null) {
            fallo = fase;
            estado = e.getClass().getSimpleName().replaceAll("[^A-Za-z0-9_]", "_");
            if (estado.isEmpty()) estado = "ERROR";
        }
    }

    void intento() {
        fase = Fase.CIERRE;
        intentos++;
        // Conservar tiempos de todos los intentos y conteos solo del último cuerpo.
        eventosCoinciden = eventosModificados = ejecCoinciden = ejecModificadas = 0;
    }

    static String columnas() {
        return "total,tls,espera,admision,cierre,seq,maxima,renovados,utc,fase,preparar,verificar,"
                +"busqueda,faq,policy,modelo,herramienta,pregunta,ttl_pregunta,commit_pregunta,"
                +"leer_sesion,terminal,contar,insertar,sesion,ttl_eventos,ttl_ejecuciones,commit,ack,"
                +"pool,comandos,intentos,commits,previos_match,previos_mod,eventos_match,eventos_mod,"
                +"ejec_match,ejec_mod,rondas,llamadas,jdbc,conciliacion";
    }

    String valores() {
        return String.join(",", List.of(total,tiempo(Fase.TLS),tiempo(Fase.ESPERA),tiempo(Fase.ADMISION),
                tiempo(Fase.CIERRE),seq,maxima,renovados,utc,fallo==null?"OK":fallo.name(),
                tiempo(Fase.PREPARAR),tiempo(Fase.VERIFICAR),tiempo(Fase.BUSQUEDA),tiempo(Fase.FAQ),
                tiempo(Fase.POLICY),tiempo(Fase.MODELO),tiempo(Fase.HERRAMIENTA),tiempo(Fase.PREGUNTA),
                ttlPregunta,commitPregunta,tiempo(Fase.LEER_SESION),tiempo(Fase.TERMINAL),tiempo(Fase.CONTAR),
                tiempo(Fase.INSERTAR),tiempo(Fase.SESION),tiempo(Fase.TTL_EVENTOS),tiempo(Fase.TTL_EJECUCIONES),
                commit,tiempo(Fase.ACK),pool,comandos,intentos,commits,previosCoinciden,previosModificados,
                eventosCoinciden,eventosModificados,ejecCoinciden,ejecModificadas,rondas,llamadas,tiempo(Fase.JDBC),conciliacion.name())
                .stream().map(Object::toString).toList());
    }

    static final class Observador implements CommandListener, ConnectionPoolListener {
        @Override public void connectionCheckedOut(ConnectionCheckedOutEvent e) {
            var t=ACTUAL.get();
            if (t!=null) t.pool+=e.getElapsedTime(NANOSECONDS);
        }
        @Override public void connectionCheckOutFailed(ConnectionCheckOutFailedEvent e) {
            var t=ACTUAL.get();
            if (t!=null) t.pool+=e.getElapsedTime(NANOSECONDS);
        }
        @Override public void commandStarted(CommandStartedEvent e) {
            var t=ACTUAL.get();
            if (t!=null) t.comandos++;
        }
        private void confirmar(String comando,long ns) {
            var t=ACTUAL.get();
            if (t==null || !"commitTransaction".equals(comando)) return;
            if (t.fase==Fase.PREGUNTA) t.commitPregunta+=ns;
            if (t.fase==Fase.CIERRE) { t.commit+=ns; t.commits++; }
        }
        @Override public void commandFailed(CommandFailedEvent e) {
            confirmar(e.getCommandName(),e.getElapsedTime(NANOSECONDS));
        }
        @Override public void commandSucceeded(CommandSucceededEvent e) {
            confirmar(e.getCommandName(),e.getElapsedTime(NANOSECONDS));
            var t=ACTUAL.get();
            if (t!=null && t.fase==Fase.PREGUNTA && "update".equals(e.getCommandName())) {
                var respuesta=e.getResponse();
                t.ttlPregunta+=e.getElapsedTime(NANOSECONDS);
                if (respuesta.isNumber("n")) t.previosCoinciden+=respuesta.getNumber("n").longValue();
                if (respuesta.isNumber("nModified")) t.previosModificados+=respuesta.getNumber("nModified").longValue();
            }
        }
    }
}
