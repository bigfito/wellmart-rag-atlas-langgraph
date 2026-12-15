package cloud.bigfito.rag.service.orquestacion.canal;

import static cloud.bigfito.rag.service.orquestacion.canal.FalloCanal.exigir;

import java.net.ProtocolException;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

/** Un único mensaje en espera. El cierre se señala independientemente, incluso con cola llena. */
final class Buzon implements WebSocket.Listener {
    private final StringBuilder fragmentos = new StringBuilder();
    private Protocolo.Peticion mensaje;
    private String run;
    private int seq;
    private FalloCanal fallo;
    private boolean terminado;

    @Override
    public CompletionStage<?> onText(WebSocket socket, CharSequence texto, boolean ultimo) {
        if (texto.length() > Protocolo.MAX_BYTES - fragmentos.length()) {
            cerrar("LIMIT");
        } else {
            fragmentos.append(texto);
            if (ultimo) {
                String completo = fragmentos.toString();
                fragmentos.setLength(0);
                if (completo.getBytes(StandardCharsets.UTF_8).length > Protocolo.MAX_BYTES) cerrar("LIMIT");
                else ofrecer(completo);
            }
        }
        if (abierto()) socket.request(1);
        else socket.abort();
        return null;
    }

    private synchronized void ofrecer(String texto) {
        if (terminado || fallo != null) return;
        try {
            exigir(run != null);
            // ERROR usa la última secuencia emitida, incluso si el dueño aún no retiró el paso.
            var peticion = Protocolo.leer(texto, run, seq);
            exigir(mensaje == null);
            mensaje = peticion;
            seq = peticion.seq();
            notifyAll();
        } catch (FalloCanal e) {
            cerrar(e.codigo());
        }
    }

    @Override
    public CompletionStage<?> onBinary(WebSocket socket, ByteBuffer datos, boolean ultimo) {
        cerrar("PROTOCOL");
        socket.abort();
        return null;
    }

    @Override
    public void onError(WebSocket socket, Throwable error) {
        cerrar(error instanceof ProtocolException ? "PROTOCOL" : "TRANSPORT");
    }

    @Override
    public CompletionStage<?> onClose(WebSocket socket, int estado, String razon) {
        cerrar("TRANSPORT");
        return null;
    }

    private synchronized void cerrar(String codigo) {
        if (fallo == null) fallo = new FalloCanal(codigo);
        notifyAll();
    }

    synchronized boolean abierto() {
        return fallo == null;
    }

    synchronized void comprobar() {
        if (fallo != null) throw fallo;
    }

    // Al abortar el socket puede fallar también el envío o la operación que estaba en curso.
    synchronized FalloCanal primerFallo(FalloCanal local) {
        return fallo == null || terminado ? local : fallo;
    }

    synchronized Protocolo.Peticion recibir(long nanos) {
        comprobar();
        if (mensaje == null) {
            try {
                TimeUnit.NANOSECONDS.timedWait(this, nanos);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new FalloCanal("TRANSPORT");
            }
        }
        comprobar();
        var recibido = mensaje;
        mensaje = null;
        return recibido;
    }

    // El dueño agrupa un duplicado recibido durante el servicio. No se acepta adelantar pasos.
    synchronized void validarPendiente(Protocolo.Peticion p) {
        comprobar();
        if (mensaje != null) {
            exigir(p.equals(mensaje));
            mensaje = null;
        }
        if ("FINISH".equals(p.op())) terminado = true;
    }

    synchronized CompletableFuture<WebSocket> enviar(WebSocket socket, String texto, String run,
                                                     Protocolo.Peticion paso) {
        comprobar();
        if (paso == null) this.run = run;
        else validarPendiente(paso);
        // Solo iniciar el envío aquí. La espera de red se hace fuera del monitor.
        return socket.sendText(texto, true);
    }
}
