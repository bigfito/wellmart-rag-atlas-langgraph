package cloud.bigfito.rag.ola10;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reúne fragmentos en el receptor y despacha exclusivamente en el hilo del turno. */
final class Canal implements WebSocket.Listener, AutoCloseable {
    static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();
    private final StringBuilder buffer = new StringBuilder();
    private final ArrayBlockingQueue<String> queue = new ArrayBlockingQueue<>(1);
    private final WebSocket ws;
    private volatile boolean closed;

    static HttpClient cliente() throws Exception {
        var bytes = Base64.getDecoder().decode(new java.io.BufferedReader(new java.io.InputStreamReader(System.in)).readLine());
        var keys = KeyStore.getInstance("PKCS12");
        char[] pass = new char[48];
        for (int i=0; i<pass.length; i++) pass[i] = (char)bytes[i];
        keys.load(new ByteArrayInputStream(bytes,48,bytes.length-48), pass);
        java.util.Arrays.fill(bytes, (byte)0);
        var trust = KeyStore.getInstance("PKCS12");
        trust.load(null, null);
        String alias = keys.aliases().nextElement();
        trust.setCertificateEntry("ca", keys.getCertificateChain(alias)[1]);
        var tm = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tm.init(trust);
        var km = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        km.init(keys, pass);
        java.util.Arrays.fill(pass, (char)0);
        var ssl = SSLContext.getInstance("TLS");
        ssl.init(km.getKeyManagers(), tm.getTrustManagers(), new SecureRandom());
        return HttpClient.newBuilder().sslContext(ssl).connectTimeout(Duration.ofSeconds(3)).build();
    }

    Canal(HttpClient client) throws Exception {
        ws = client.newWebSocketBuilder().subprotocols("wellmart.turn.v2")
                .buildAsync(URI.create("wss://127.0.0.1:8765/v2/turnos"),this)
                .get(3, TimeUnit.SECONDS);
        if (!"wellmart.turn.v2".equals(ws.getSubprotocol())) {
            ws.abort();
            throw new IllegalStateException("Subprotocolo inesperado");
        }
    }

    @Override
    public CompletionStage<?> onText(WebSocket socket, CharSequence fragment, boolean last) {
        buffer.append(fragment);
        if (buffer.length() > 16384 || last && (buffer.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 16384
                || !queue.offer(buffer.toString()))) {
            closed = true;
            socket.abort();
        }
        if (last) buffer.setLength(0);
        socket.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onBinary(WebSocket socket, java.nio.ByteBuffer bytes, boolean last) {
        closed = true;
        socket.abort();
        return null;
    }

    @Override
    public void onError(WebSocket socket, Throwable error) { closed = true; }

    @Override
    public CompletionStage<?> onClose(WebSocket socket, int code, String reason) {
        closed = true;
        return null;
    }

    JsonNode siguiente() throws Exception {
        var text = queue.poll(2, TimeUnit.SECONDS);
        if (text == null || closed) throw new IllegalStateException("Canal cerrado o decisión tardía");
        return JSON.readTree(text);
    }

    void enviar(Object message) throws Exception {
        ws.sendText(JSON.writeValueAsString(message), true).get(2, TimeUnit.SECONDS);
    }

    boolean interrumpido() { return closed; }

    @Override
    public void close() {
        if (!closed) ws.sendClose(1000, "fin").join();
    }
}
