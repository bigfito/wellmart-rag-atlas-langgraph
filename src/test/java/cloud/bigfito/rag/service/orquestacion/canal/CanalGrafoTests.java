package cloud.bigfito.rag.service.orquestacion.canal;

import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import cloud.bigfito.rag.model.memoria.MotivoFalloTurno;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.CierreIncierto;
import cloud.bigfito.rag.service.orquestacion.OperacionesTurno;
import java.net.URI;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.net.ssl.SSLHandshakeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** I8, sin red. El run sintético del contrato se sustituye por el de START en cada conexión. */
class CanalGrafoTests {
    private static final String RUN = "bee9c555-5566-4be4-8260-a97c170dabe4";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final JsonNode EJEMPLO = JSON.readTree(Path.of("langgraph/servicio/pedido.json").toFile());
    private static final List<String> PEDIDO = java.util.stream.IntStream.rangeClosed(1, 10)
            .mapToObj(i -> JSON.writeValueAsString(EJEMPLO.get(2 * i - 1))).toList();

    private final List<String> entradas = new ArrayList<>(PEDIDO);
    private final List<Map<?, ?>> salidas = new ArrayList<>();
    private final List<String> efectos = new ArrayList<>();
    private final Thread propietario = Thread.currentThread();
    private final WebSocket ws = mock(WebSocket.class);
    private final OperacionesTurno pasos = mock(OperacionesTurno.class);
    private WebSocket.Listener receptor;
    private String run;
    private boolean vigente = true;
    private long nanos;
    private int aperturas;
    private int rondas;
    private Consumer<String> alOperar = op -> {};
    private Consumer<String> alConfirmar = resultado -> {};
    private Consumer<String> alEnviar = tipo -> {};
    private final CanalGrafo canal = new CanalGrafo(listener -> {
        aperturas++;
        receptor = listener;
        return completedFuture(ws);
    }, () -> nanos);

    @BeforeEach
    void preparar() {
        when(ws.getSubprotocol()).thenReturn("wellmart.turn.v2");
        when(ws.sendClose(1000, "")).thenReturn(completedFuture(ws));
        when(ws.sendText(any(), eq(true))).thenAnswer(invocacion -> {
            String texto = invocacion.getArgument(0);
            Map<?, ?> m = (Map<?, ?>) JSON.readValue(texto, Object.class);
            salidas.add(m);
            String tipo = (String) m.get("type");
            if ("START".equals(tipo)) run = (String) m.get("run");
            assertEquals(run, m.get("run"));
            assertEquals(2, m.get("v"));
            alEnviar.accept(tipo);
            if ("START".equals(tipo) || "RESULT".equals(tipo)) {
                nanos += TimeUnit.MILLISECONDS.toNanos(10);
                entregar(entradas.removeFirst());
            }
            if ("ACK".equals(tipo)) assertEquals("FINISH " + m.get("outcome"), efectos.getLast());
            return completedFuture(ws);
        });
        when(pasos.ejecutar(anyString(), anyString())).thenAnswer(i -> {
            assertSame(propietario, Thread.currentThread());
            String op = i.getArgument(0);
            String arg = i.getArgument(1);
            efectos.add((op + " " + arg).strip());
            alOperar.accept(op);
            return hechos(op);
        });
    }

    private void entregar(String texto) {
        String m = texto.replace(RUN, run);
        receptor.onText(ws, m.substring(0, m.length() / 2), false);
        receptor.onText(ws, m.substring(m.length() / 2), true);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> hechos(String op) {
        if ("CALL_MODEL".equals(op)) rondas++;
        JsonNode resultado = EJEMPLO.get(2 * efectos.size());
        assertEquals(op, resultado.get("op").asString());
        return JSON.convertValue(resultado.get("facts"), Map.class);
    }

    private String ejecutar() {
        return canal.ejecutar(pasos, () -> vigente, outcome -> {
            assertSame(propietario, Thread.currentThread());
            efectos.add("FINISH " + outcome);
            alConfirmar.accept(outcome);
        });
    }

    private void rechazar(String codigo, int permitidos) {
        var fallo = assertThrows(FalloCanal.class, this::ejecutar);
        assertEquals(codigo, fallo.codigo());
        assertEquals(permitidos, efectos.size());
        assertFalse(salidas.stream().anyMatch(m -> "ACK".equals(m.get("type"))));
        assertEquals(1, aperturas);
        verify(ws, atLeastOnce()).abort();
    }

    @Test
    void pedidoComunYConfirmacionAntesDelAcuse() {
        assertEquals("ANSWER", ejecutar());
        assertEquals(4, UUID.fromString(run).version());
        assertEquals(List.of("CONTEXT", "MEMORY", "SEARCH", "CALL_MODEL DATA", "VALIDATE_TOOL reqA",
                "EXECUTE_ORDER reqA", "CALL_MODEL DATA", "VERIFY", "REVIEW", "FINISH ANSWER"), efectos);
        assertEquals(11, salidas.size());
        for (int i = 0; i <= 10; i++) {
            var m = salidas.get(i);
            assertEquals(i, m.get("seq"));
            assertEquals(i == 0 ? "START" : i == 10 ? "ACK" : "RESULT", m.get("type"));
            assertEquals(i == 0 || i == 10 ? 5 : 7, m.size());
            if (i < 10) assertEquals(90000 - 10 * i, m.get("remainingMs"));
        }
        assertEquals(Map.of("ref", "reqA", "result", "OK", "calls", 1), salidas.get(6).get("facts"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"version", "otroRun", "salto", "identidad", "duplicada", "decimal",
            "cadena", "extra", "otroObjeto", "ordenInvalido", "sinVerificar", "direccion"})
    void i8SinEfectos(String caso) {
        String m = entradas.getFirst();
        entradas.set(0, switch (caso) {
            case "version" -> m.replace("\"v\":2", "\"v\":1");
            case "otroRun" -> m.replace(RUN, UUID.randomUUID().toString());
            case "salto" -> paso(2, "CONTEXT");
            case "identidad" -> m.replace("}", ",\"customerId\":\"privado\"}");
            case "duplicada" -> m.replace("}", ",\"seq\":1}");
            case "decimal" -> m.replace("\"seq\":1", "\"seq\":1.0");
            case "cadena" -> m.replace("\"v\":2", "\"v\":\"2\"");
            case "extra" -> m.replace("}", ",\"ref\":null}");
            case "otroObjeto" -> m + "{}";
            case "ordenInvalido" -> paso(1, "REVIEW");
            case "sinVerificar" -> fin(1, "ANSWER");
            default -> m.replace("STEP", "RESULT");
        });
        rechazar("PROTOCOL", 0);
        assertFalse(salidas.toString().contains("privado"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ruta", "nuevaRuta", "cambiaRef", "sinValidar", "categoria", "reuso",
            "previa", "sinRevision", "sinRespaldo", "opDistinta", "otraRef"})
    void i8RechazaAntesDelEfectoProhibido(String caso) {
        int permitidos = switch (caso) {
            case "ruta" -> cambiar(3, modelo(4, "MEMORY"));
            case "nuevaRuta" -> cambiar(6, modelo(7, "KNOWLEDGE"));
            case "cambiaRef" -> cambiar(5, herramienta(5, "VALIDATE_TOOL", "reqB"));
            case "sinValidar" -> cambiar(4, herramienta(5, "EXECUTE_ORDER", "reqA"));
            case "categoria" -> cambiar(5, herramienta(6, "EXECUTE_PRODUCT", "reqA"));
            case "reuso" -> cambiar(6, herramienta(7, "EXECUTE_ORDER", "reqA"));
            case "previa" -> cambiar(6, PEDIDO.get(4));
            case "sinRevision" -> cambiar(8, fin(9, "ANSWER"));
            case "sinRespaldo" -> cambiar(7, fin(8, "ANSWER"));
            case "opDistinta" -> cambiar(1, paso(1, "MEMORY"));
            default -> cambiar(5, herramienta(6, "EXECUTE_ORDER", "reqB"));
        };
        rechazar("PROTOCOL", permitidos);
    }

    private int cambiar(int indice, String mensaje) {
        entradas.set(indice, mensaje);
        return indice;
    }

    @Test
    void reenvioPendienteSeAgrupaYResueltoActualizaSoloElSaldo() {
        alOperar = op -> {
            if ("EXECUTE_ORDER".equals(op)) entregar(PEDIDO.get(5));
        };
        entradas.add(6, PEDIDO.get(5));
        assertEquals("ANSWER", ejecutar());
        assertEquals(10, efectos.size());
        assertEquals(12, salidas.size());
        assertEquals(salidas.get(6).get("facts"), salidas.get(7).get("facts"));
        assertNotEquals(salidas.get(6).get("remainingMs"), salidas.get(7).get("remainingMs"));
    }

    @Test
    void camposPrivadosEnHechosNuncaSalenDelProceso() {
        doReturn(Map.of("customer", true, "history", false, "intent", "QUERY", "id", "privado"))
                .when(pasos).ejecutar("CONTEXT", "");
        rechazar("PROTOCOL", 0);
        verify(pasos).ejecutar("CONTEXT", "");
        assertFalse(salidas.toString().contains("privado"));
    }

    @Test
    void excesoEnBytesUtf8AunqueQuepaEnCaracteres() {
        cambiar(0, "á".repeat(8193));
        rechazar("LIMIT", 0);
    }

    @Test
    void binario() {
        alEnviar = tipo -> receptor.onBinary(ws, ByteBuffer.allocate(1), true);
        rechazar("PROTOCOL", 0);
    }

    @Test
    void supervisorDetectaElCorteDentroDelServicioAntesDeOtroEfecto() {
        var supervisor = new java.util.concurrent.atomic.AtomicReference<Runnable>();
        alOperar = op -> {
            receptor.onClose(ws, 1000, "");
            supervisor.get().run();
            fail("El paso perdió el permiso");
        };
        var error = assertThrows(FalloCanal.class, () ->
                canal.ejecutar(pasos, () -> true, fin -> fail(), nanos, supervisor::set));
        assertEquals("TRANSPORT", error.codigo());
        assertEquals(List.of("CONTEXT"), efectos);
    }

    @Test
    void cierreConColaLlenaImpideDespachar() {
        alEnviar = tipo -> {
            if ("START".equals(tipo)) {
                entregar(PEDIDO.getFirst());
                receptor.onClose(ws, 1000, "privado");
            }
        };
        rechazar("TRANSPORT", 0);
    }

    @Test
    void errorRemotoInterrumpeSinEjecutarMasPasos() {
        cambiar(1, Protocolo.mensaje(RUN, 1, "ERROR", Map.of("code", "GRAPH")));
        rechazar("GRAPH", 1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abierto", "cierre", "duplicado", "otroRun", "otraSeq", "codigoInvalido"})
    void errorDuranteElPasoRetiraElPermisoAntesDeLaLlamadaExterna(String caso) {
        var supervisor = new java.util.concurrent.atomic.AtomicReference<Runnable>();
        var llamadas = new ArrayList<String>();
        alOperar = op -> {
            if (!"CALL_MODEL".equals(op)) return;
            if ("duplicado".equals(caso)) entregar(PEDIDO.get(3));
            entregar(Protocolo.mensaje("otroRun".equals(caso) ? UUID.randomUUID().toString() : RUN,
                    "otraSeq".equals(caso) ? 3 : 4, "ERROR",
                    Map.of("code", "codigoInvalido".equals(caso) ? "MODEL" : "GRAPH")));
            if ("cierre".equals(caso)) receptor.onClose(ws, 1008, "privado");
            supervisor.get().run();
            llamadas.add(op);
        };
        var error = assertThrows(FalloCanal.class, () ->
                canal.ejecutar(pasos, () -> true, fin -> fail(), nanos, supervisor::set));
        assertEquals(switch (caso) {
            case "abierto", "cierre", "duplicado" -> "GRAPH";
            default -> "PROTOCOL";
        }, error.codigo());
        assertTrue(llamadas.isEmpty());
        assertEquals(4, salidas.size());
        assertEquals(0, rondas);
    }

    @Test
    void errorTrasPasoAunNoRetiradoConservaLaSecuenciaYElPrimerMotivo() {
        alEnviar = tipo -> {
            entregar(PEDIDO.getFirst());
            entregar(Protocolo.mensaje(RUN, 1, "ERROR", Map.of("code", "GRAPH")));
            receptor.onError(ws, new IllegalStateException());
            receptor.onClose(ws, 1008, "");
        };
        rechazar("GRAPH", 0);
    }

    @Test
    void falloDelServicioTrasElErrorRemotoNoLoReclasifica() {
        alOperar = op -> {
            entregar(Protocolo.mensaje(RUN, 1, "ERROR", Map.of("code", "GRAPH")));
            receptor.onClose(ws, 1008, "");
            throw new IllegalStateException();
        };
        rechazar("GRAPH", 1);
    }

    @Test
    void rechazoConservaCausaEnJavaYEnviaSoloModel() {
        alOperar = op -> {
            if ("CALL_MODEL".equals(op)) throw FalloCanal.modelo(MotivoFalloTurno.REFUSAL);
        };
        var error = assertThrows(FalloCanal.class, this::ejecutar);
        assertEquals(MotivoFalloTurno.REFUSAL, error.motivoModelo());
        assertEquals(Map.of("v", 2, "run", run, "seq", 4, "type", "ERROR", "code", "MODEL"),
                salidas.getLast());
    }

    @Test
    void cancelacionTrasModeloNoEnviaHechosTardios() {
        alOperar = op -> { if ("CALL_MODEL".equals(op)) vigente = false; };
        rechazar("CANCELLED", 4);
        assertEquals("CANCEL", salidas.getLast().get("type"));
        assertEquals(4, salidas.getLast().get("seq"));
    }

    @Test
    void margenDeCierreImpideNuevaRonda() {
        alOperar = op -> { if ("SEARCH".equals(op)) nanos = TimeUnit.SECONDS.toNanos(85); };
        rechazar("TIMEOUT", 3);
    }

    @Test
    void decisionFueraDePlazo() {
        alEnviar = tipo -> nanos += TimeUnit.SECONDS.toNanos(2);
        rechazar("TIMEOUT", 0);
    }

    @Test
    void caidaDuranteModeloNoReintenta() {
        alOperar = op -> { if ("CALL_MODEL".equals(op)) receptor.onClose(ws, 1001, ""); };
        rechazar("TRANSPORT", 4);
        assertEquals(1, rondas);
    }

    @Test
    void caidaTrasAceptarFinishConservaConfirmacion() {
        alConfirmar = outcome -> receptor.onClose(ws, 1001, "");
        assertEquals("ANSWER", ejecutar());
        assertEquals("RESULT", salidas.getLast().get("type"));
        assertEquals(1, aperturas);
    }

    @Test
    void conservaLaSenalDeConciliacionSinAcusarNiReintentar() {
        var incierto = new CierreIncierto(null);
        alConfirmar = outcome -> { throw incierto; };
        assertSame(incierto, assertThrows(CierreIncierto.class, this::ejecutar));
        assertEquals("RESULT", salidas.getLast().get("type"));
        assertEquals(1, aperturas);
    }

    @Test
    void cierreInciertoNuncaConfirma() {
        alConfirmar = outcome -> { throw new IllegalStateException("privado"); };
        rechazar("STORE", 10);
        assertFalse(salidas.toString().contains("privado"));
    }

    @Test
    void subprotocoloObligatorioAntesDeStart() {
        when(ws.getSubprotocol()).thenReturn("");
        rechazar("PROTOCOL", 0);
        assertTrue(salidas.isEmpty());
    }

    @Test
    void autenticacionFallidaSinStart() {
        var cliente = new CanalGrafo(r -> CompletableFuture.failedFuture(new SSLHandshakeException("privado")),
                System::nanoTime);
        var fallo = assertThrows(FalloCanal.class, () -> cliente.ejecutar(pasos, () -> true, s -> fail()));
        assertEquals("AUTH", fallo.codigo());
        assertNull(fallo.getCause());
        verifyNoInteractions(pasos);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ws://localhost/v2/turnos", "wss://localhost/v2/turnos?",
            "wss://localhost/v2/turnos#x", "wss://localhost/v2/turnos/", "wss://x@localhost/v2/turnos",
            "wss://example.org/v2/turnos", "wss://127.0.0.1:0/v2/turnos"})
    void destinosProhibidos(String uri) {
        assertEquals("PROTOCOL", assertThrows(FalloCanal.class,
                () -> new CanalGrafo(URI.create(uri), null)).codigo());
    }

    private static String paso(int seq, String op) {
        return Protocolo.mensaje(RUN, seq, "STEP", Map.of("op", op));
    }

    private static String modelo(int seq, String ruta) {
        return Protocolo.mensaje(RUN, seq, "STEP", Map.of("op", "CALL_MODEL", "route", ruta));
    }

    private static String herramienta(int seq, String op, String ref) {
        return Protocolo.mensaje(RUN, seq, "STEP", Map.of("op", op, "ref", ref));
    }

    private static String fin(int seq, String resultado) {
        return Protocolo.mensaje(RUN, seq, "FINISH", Map.of("outcome", resultado));
    }
}
