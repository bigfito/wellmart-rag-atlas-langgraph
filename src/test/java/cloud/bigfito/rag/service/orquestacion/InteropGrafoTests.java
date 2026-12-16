package cloud.bigfito.rag.service.orquestacion;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.net.ssl.SSLContext;

import cloud.bigfito.rag.model.copiloto.RespuestaCopiloto;
import cloud.bigfito.rag.service.orquestacion.canal.CanalGrafo;
import cloud.bigfito.rag.service.orquestacion.canal.TlsGrafo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import tools.jackson.databind.json.JsonMapper;

/** Ambos extremos reales. Solo se sustituyen las operaciones de negocio por el intercambio del contrato. */
@EnabledIfSystemProperty(named="ola10.canal", matches="true")
public class InteropGrafoTests {
    @FunctionalInterface
    public interface Prueba { void verificar(CanalGrafo canal) throws Exception; }

    @Test void dosTurnosConIdentidadEfimera() throws Exception {
        conCanal(canal -> {
            try (var pool=Executors.newVirtualThreadPerTaskExecutor()) {
                var a=pool.submit(() -> pedido(canal));
                var b=pool.submit(() -> pedido(canal));
                assertEquals("ANSWER", a.get(20,TimeUnit.SECONDS));
                assertEquals("ANSWER", b.get(20,TimeUnit.SECONDS));
                new cloud.bigfito.rag.aceptacion.EntradasDurablesTests().pedidoConGrafo(canal);
            }
        });
    }

    public static void conCanal(Prueba prueba) throws Exception {
        var pb = new ProcessBuilder("wsl.exe","-d","Ubuntu","-e","bash","-lc",
                "exec env -i HOME=$HOME PATH=$HOME/.local/bin:/usr/local/bin:/usr/bin:/bin OLA10_PIPE=1 LANGSMITH_TRACING=false "
                + "LANGCHAIN_TRACING_V2=false uv run --offline --no-project --with-requirements "
                + "langgraph/servicio/requirements.txt python -B langgraph/servicio/pipe.py");
        pb.environment().keySet().removeIf(k -> !Set.of("SYSTEMROOT","WINDIR","PATH","USERPROFILE","LOCALAPPDATA",
                "TEMP","TMP","PATHEXT","SYSTEMDRIVE").contains(k.toUpperCase(Locale.ROOT)));
        var proceso=pb.redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try (var pool=Executors.newVirtualThreadPerTaskExecutor()) {
            try {
                var contexto = pool.submit(() -> identidad(proceso)).get(30, TimeUnit.SECONDS);
                // WSL puede tardar en exponer el puerto de loopback al host Windows.
                esperarPuerto();
                prueba.verificar(new CanalGrafo(URI.create("wss://localhost:8765/v2/turnos"),contexto));
            } finally {
                proceso.getOutputStream().close();
                if (!proceso.waitFor(8,TimeUnit.SECONDS)) proceso.destroyForcibly();
            }
        }
        assertEquals(0,proceso.exitValue());
    }

    private static void esperarPuerto() throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (true) {
            try (var s = new java.net.Socket()) {
                s.connect(new java.net.InetSocketAddress("localhost", 8765), 500);
                return;
            } catch (IOException ex) {
                if (System.nanoTime() >= limite) throw ex;
                Thread.sleep(100);
            }
        }
    }

    private static SSLContext identidad(Process proceso) throws Exception {
        String linea=proceso.inputReader().readLine();
        if (linea==null) throw new IOException("El servidor de prueba no presentó una identidad");
        byte[] datos=Base64.getDecoder().decode(linea);
        char[] clave=new char[48];
        try {
            for (int i=0;i<clave.length;i++) clave[i]=(char)datos[i];
            var llaves=KeyStore.getInstance("PKCS12");
            llaves.load(new ByteArrayInputStream(datos,48,datos.length-48),clave);
            var ca=(X509Certificate)llaves.getCertificateChain(llaves.aliases().nextElement())[1];
            return TlsGrafo.crear(llaves,clave,ca);
        } finally {
            Arrays.fill(clave,'\0');
            Arrays.fill(datos,(byte)0);
        }
    }

    @SuppressWarnings("unchecked")
    public static String pedido(CanalGrafo canal) {
        var mapper=JsonMapper.builder().build();
        var ruta = Path.of(System.getProperty("wellmart.ensayo.pedido", "langgraph/servicio/pedido.json"));
        var ejemplo = mapper.readTree(ruta.toFile());
        var propietario=Thread.currentThread();
        AtomicInteger secuencia=new AtomicInteger(), finales=new AtomicInteger();
        var pasos=new OperacionesTurno() {
            public Map<String,Object> ejecutar(String op,String argumento) {
                assertSame(propietario,Thread.currentThread());
                int i=secuencia.incrementAndGet();
                var paso=ejemplo.get(2*i-1);
                assertEquals(paso.get("op").asString(),op);
                assertEquals(paso.path("route").asString(paso.path("ref").asString("")),argumento);
                return mapper.convertValue(ejemplo.get(2*i).get("facts"),Map.class);
            }
            public RespuestaCopiloto respuesta(String outcome) { throw new AssertionError(); }
            public void close() {}
        };
        return canal.ejecutar(pasos,()->true,outcome->{
            assertEquals(9,secuencia.get());
            assertSame(propietario,Thread.currentThread());
            assertEquals(1,finales.incrementAndGet());
            assertEquals("ANSWER",outcome);
        });
    }
}
