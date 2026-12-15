package cloud.bigfito.rag.service.orquestacion.canal;

import static cloud.bigfito.rag.service.orquestacion.canal.Protocolo.mensaje;
import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;

import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.CierreIncierto;
import cloud.bigfito.rag.service.orquestacion.OperacionesTurno;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Cliente reutilizable. Cada ejecución posee su conexión, buzón, secuencia y autorizaciones. */
public final class CanalGrafo {
    private static final Logger log = LoggerFactory.getLogger(CanalGrafo.class);
    private static final String VERSION = "wellmart.turn.v2";
    private static final Set<String> LOCAL = Set.of("localhost", "127.0.0.1", "[::1]");
    private final Conexion conexion;
    private final LongSupplier reloj;

    @FunctionalInterface
    interface Conexion {
        CompletableFuture<WebSocket> abrir(WebSocket.Listener receptor);
    }

    /** Requiere un contexto mTLS exclusivo del entorno, por ejemplo el de {@link TlsGrafo}. */
    public CanalGrafo(URI destino, SSLContext contexto) {
        this(cliente(destino, contexto), System::nanoTime);
    }

    CanalGrafo(Conexion conexion, LongSupplier reloj) {
        this.conexion = conexion;
        this.reloj = reloj;
    }

    private static Conexion cliente(URI uri, SSLContext contexto) {
        if (uri == null || !"wss".equals(uri.getScheme()) || uri.getHost() == null
                || !LOCAL.contains(uri.getHost()) || uri.getRawUserInfo() != null
                || !"/v2/turnos".equals(uri.getRawPath()) || uri.getRawQuery() != null
                || uri.getRawFragment() != null || uri.getPort() == 0 || uri.getPort() > 65535
                || uri.getRawAuthority().endsWith(":")) throw new FalloCanal("PROTOCOL");
        if (contexto == null) throw new FalloCanal("AUTH");
        var parametros = contexto.getDefaultSSLParameters();
        parametros.setEndpointIdentificationAlgorithm("HTTPS");
        var http = HttpClient.newBuilder().sslContext(contexto).sslParameters(parametros)
                .proxy(HttpClient.Builder.NO_PROXY).followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(3)).build();
        return receptor -> http.newWebSocketBuilder().subprotocols(VERSION)
                .connectTimeout(Duration.ofSeconds(3)).buildAsync(uri, receptor);
    }

    /** Ejecuta en el hilo llamador. El dueño cierra pasos y confirma el terminal antes del ACK. */
    public String ejecutar(OperacionesTurno pasos, BooleanSupplier vigente, Consumer<String> confirmar) {
        return ejecutar(pasos, vigente, confirmar, reloj.getAsLong());
    }

    /** Permite descontar el tiempo desde la admisión, expresada con System.nanoTime(). */
    public String ejecutar(OperacionesTurno pasos, BooleanSupplier vigente, Consumer<String> confirmar,
                           long admisionNanos) {
        return ejecutar(pasos, vigente, confirmar, admisionNanos, supervisor -> {});
    }

    /** Enlaza el control del canal a las comprobaciones internas de cada servicio, en el mismo hilo. */
    public String ejecutar(OperacionesTurno pasos, BooleanSupplier vigente, Consumer<String> confirmar,
                           long admisionNanos, Consumer<Runnable> vincular) {
        var turno = new Turno(vigente, admisionNanos);
        vincular.accept(turno::comprobar);
        return turno.ejecutar(pasos, confirmar);
    }

    private final class Turno {
        private final BooleanSupplier vigente;
        private final long inicio;
        private final long limite;
        private final String run = UUID.randomUUID().toString();
        private final String alias = UUID.randomUUID().toString().substring(0, 8);
        private final Buzon buzon = new Buzon();
        private final Aristas aristas = new Aristas();
        private WebSocket socket;
        private int seq;
        private Protocolo.Peticion ultima;
        private Map<?, ?> hechos;
        private boolean iniciado;
        private String desenlace = "FAILED";

        Turno(BooleanSupplier vigente, long inicio) {
            this.vigente = vigente;
            this.inicio = inicio;
            this.limite = inicio + SECONDS.toNanos(90);
        }

        String ejecutar(OperacionesTurno pasos, Consumer<String> confirmar) {
            try {
                comprobar();
                long apertura = ahora();
                long finApertura = hasta(3);
                socket = esperar(conexion.abrir(buzon), finApertura);
                restante(finApertura);
                FalloCanal.exigir(VERSION.equals(socket.getSubprotocol()));
                trazar("OPEN", "START", "CONNECTED", apertura);
                comprobar();
                long decision = enviar("START", Map.of("remainingMs", saldo()));
                iniciado = true;
                while (true) {
                    var p = recibir(decision);
                    if (p.seq() == seq) {
                        FalloCanal.exigir(p.equals(ultima));
                        trazar("REPLAY", p.op(), "DUPLICATE", ahora());
                    } else {
                        seq = p.seq();
                        aristas.comprobar(p);
                        comprobar();
                        buzon.validarPendiente(run, p);
                        if ("FINISH".equals(p.op())) return finalizar(p.argumento(), confirmar);
                        long servicio = ahora();
                        hechos = operar(pasos, p);
                        comprobar();
                        aristas.avanzar(hechos);
                        ultima = p;
                        trazar(p.op(), aristas.siguiente(), aristas.motivo(), servicio);
                    }
                    comprobar();
                    decision = enviar("RESULT", Map.of("op", p.op(), "facts", hechos, "remainingMs", saldo()));
                }
            } catch (CierreIncierto e) {
                desenlace = "STORE";
                throw e;
            } catch (FalloCanal e) {
                desenlace = e.codigo();
                if (iniciado && buzon.abierto()) {
                    if ("CANCELLED".equals(desenlace)) avisar("CANCEL", Map.of());
                    else if (!"TRANSPORT".equals(desenlace)) avisar("ERROR", Map.of("code", desenlace));
                }
                throw e;
            } finally {
                if (socket != null) socket.abort();
                trazar("TOTAL", "END", desenlace, inicio);
            }
        }

        private Map<?, ?> operar(OperacionesTurno pasos, Protocolo.Peticion p) {
            try {
                return Protocolo.copiar(pasos.ejecutar(p.op(), p.argumento()));
            } catch (FalloCanal | CierreIncierto e) {
                throw e;
            } catch (RuntimeException e) {
                throw new FalloCanal("CALL_MODEL".equals(p.op()) ? "MODEL" : "SERVICE");
            }
        }

        private String finalizar(String propuesta, Consumer<String> confirmar) {
            long cierre = ahora();
            try {
                confirmar.accept(propuesta);
            } catch (FalloCanal | CierreIncierto e) {
                throw e;
            } catch (RuntimeException e) {
                throw new FalloCanal("STORE");
            }
            desenlace = propuesta;
            trazar("FINISH", "ACK", propuesta, cierre);
            if (buzon.abierto()) avisar("ACK", Map.of("outcome", propuesta));
            return propuesta;
        }

        private Protocolo.Peticion recibir(long fin) {
            long inicioEspera = ahora();
            while (true) {
                comprobar();
                long espera = Math.min(restante(fin), MILLISECONDS.toNanos(50));
                String texto = buzon.recibir(espera);
                restante(fin);
                if (texto != null) {
                    var p = Protocolo.leer(texto, run, seq);
                    trazar(p.seq(), "WAIT", p.op(), "DECISION", inicioEspera);
                    return p;
                }
            }
        }

        private long enviar(String tipo, Map<String, ?> campos) {
            String texto = mensaje(run, seq, tipo, campos);
            long fin = hasta(2);
            esperar(buzon.enviar(socket, texto, run, ultima), fin);
            return fin;
        }

        // Nunca reabrir ni deshacer la confirmación por pérdida del acuse.
        private void avisar(String tipo, Map<String, ?> campos) {
            long desde = ahora();
            try {
                long fin = desde + Math.min(SECONDS.toNanos(2), restante(limite));
                esperar(socket.sendText(mensaje(run, seq, tipo, campos), true), fin);
                esperar(socket.sendClose(WebSocket.NORMAL_CLOSURE, ""), fin);
            } catch (RuntimeException e) {
                trazar(tipo, "END", "UNDELIVERED", desde);
            }
        }

        private WebSocket esperar(CompletableFuture<WebSocket> futuro, long fin) {
            try {
                return futuro.get(restante(fin), NANOSECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new FalloCanal("TRANSPORT");
            } catch (TimeoutException e) {
                throw new FalloCanal("TIMEOUT");
            } catch (ExecutionException | CancellationException e) {
                for (Throwable causa = e; causa != null; causa = causa.getCause()) {
                    if (causa instanceof SSLException) throw new FalloCanal("AUTH");
                    if (causa instanceof HttpTimeoutException) throw new FalloCanal("TIMEOUT");
                    if (causa instanceof WebSocketHandshakeException) throw new FalloCanal("PROTOCOL");
                }
                throw new FalloCanal("TRANSPORT");
            } finally {
                if (!futuro.isDone()) futuro.cancel(true);
            }
        }

        private void comprobar() {
            if (!vigente.getAsBoolean()) throw new FalloCanal("CANCELLED");
            buzon.comprobar();
            restante(limite - SECONDS.toNanos(5));
        }

        private long ahora() { return reloj.getAsLong(); }

        private long hasta(int segundos) {
            long t = ahora();
            return t + Math.min(SECONDS.toNanos(segundos), limite - SECONDS.toNanos(5) - t);
        }

        private long restante(long fin) {
            long nanos = fin - ahora();
            if (nanos <= 0) throw new FalloCanal("TIMEOUT");
            return nanos;
        }

        private long saldo() {
            return Math.min(90000, NANOSECONDS.toMillis(restante(limite)));
        }

        private void trazar(String nodo, String destino, String motivo, long desde) {
            trazar(seq, nodo, destino, motivo, desde);
        }

        private void trazar(int numero, String nodo, String destino, String motivo, long desde) {
            log.debug("grafo alias={} seq={} nodo={} destino={} motivo={} micros={}",
                    alias, numero, nodo, destino, motivo, NANOSECONDS.toMicros(ahora() - desde));
        }
    }
}
