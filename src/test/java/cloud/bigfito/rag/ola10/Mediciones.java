package cloud.bigfito.rag.ola10;

import cloud.bigfito.rag.service.actividad.ActividadTurno;
import cloud.bigfito.rag.service.actividad.NotificadorActividad;
import java.io.*;
import java.net.http.HttpClient;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.bson.Document;
import org.springframework.ai.chat.messages.*;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;
import static cloud.bigfito.rag.ola10.Rondas.check;

/** B12. Hilos independientes, datos sintéticos deterministas y conteos separados del tiempo medido. */
final class Mediciones {
    private final Atlas10B db;
    private final EnsayoGrafo ensayo;
    private final ClonPostgres pg;
    private final HttpClient http;

    Mediciones(Atlas10B db, ClonPostgres pg, HttpClient http) {
        this.db=db;
        this.ensayo=new EnsayoGrafo(db);
        this.ensayo.medicion=true;
        this.pg=pg;
        this.http=http;
    }

    void historial(Atlas10B.Turno t, boolean d3) throws Exception {
        var eventos = new ArrayList<Document>();
        var ejecuciones = new ArrayList<Document>();
        var expiry = new Date(System.currentTimeMillis()+86400000L);
        for (int n=0;n<100;n++) {
            var previo=db.identificar(t.hilo(),UUID.randomUUID().toString());
            var now = new Date(System.currentTimeMillis()-(100-n)*1000L);
            eventos.add(db.evento(previo,new UserMessage("Pregunta previa "+n),"q/",2*n+1,expiry));
            eventos.add(db.evento(previo,new AssistantMessage("Respuesta previa "+n),"a/",2*n+2,expiry));
            if (d3) ejecuciones.add(new Document("_id",previo.id()).append("session_id",t.hilo())
                    .append("turn_id",previo.turn()).append("idempotency_key",previo.key())
                    .append("engine","java").append("status","COMPLETED").append("active",false)
                    .append("outcome","ANSWER").append("version",2L).append("created_at",now)
                    .append("updated_at",now).append("expires_at",expiry).append("deadline_at",now));
        }
        db.events.insertMany(eventos);
        if (d3) db.runs.insertMany(ejecuciones);
        db.sessions.updateOne(eq("_id",t.hilo()),combine(set("last_seq",200L),set("event_version",200L),
                set("expires_at",expiry)));
    }

    /** El servicio real instala su ejecución como notificador. El monitor protege
     * solo la pregunta de ese turno frente a cancelación, también en R0 y R1. */
    static void enTurno(String id, Runnable tarea) {
        ActividadTurno.ejecutar(new NotificadorActividad() {},id,tarea);
    }

    /** El orden se alterna igual en las series de uno y cuatro trabajadores. */
    static int[] orden(int vuelta) {
        return java.util.stream.IntStream.range(0,16).map(i -> (5*i+vuelta+6)%16).toArray();
    }

    @FunctionalInterface
    interface Paso<T> { void aplicar(T item) throws Exception; }

    static <T> void vuelta(ExecutorService pool,List<T> casos,Paso<T> preparar,
                           Paso<T> medir,Paso<T> verificar) throws Exception {
        for (Paso<T> paso : List.of(preparar,medir,verificar)) {
            List<Callable<Void>> tareas = new ArrayList<>();
            for (var caso : casos) tareas.add(() -> { paso.aplicar(caso); return null; });
            for (var tarea : pool.invokeAll(tareas)) tarea.get();
        }
    }

    private final class Muestra {
        final int r, h, pedido;
        final String clave;
        final TrazaB12 traza;
        Atlas10B.Turno turno;
        boolean revisar;

        Muestra(int iter, int combo, Diario diario) {
            r=combo%4;
            h=(combo/4)%2*100;
            pedido=combo/8;
            clave=iter+","+r+","+h+","+pedido;
            traza=new TrazaB12(System::nanoTime, fase -> diario.anotar(clave,fase.name()));
        }

        void preparar() {
            try {
                traza.medir(TrazaB12.Fase.PREPARAR, () -> {
                    turno=db.nuevo();
                    if (h>0) historial(turno,r>=2);
                    return null;
                });
            } catch (Exception e) { traza.error(e); }
        }

        void medir() {
            if (traza.fallo!=null) return;
            enTurno(turno.turn(), () -> traza.ejecutar(() -> {
                try {
                    ensayo.medir(http,pg,pedido==1?"pedido":"faq",pedido+1,pedido,"ANSWER",turno,r,
                            pedido==1?new String[]{"O"}:new String[0]);
                    check(traza.total>0 && traza.total<90000000000L
                            && traza.tiempo(TrazaB12.Fase.TLS)<3000000000L && traza.maxima<2000000000L);
                } catch (Exception e) { traza.error(e); }
            }));
        }

        void verificar() {
            try {
                if (traza.fallo!=null) {
                    if (r>=2 && turno!=null && traza.fallo!=TrazaB12.Fase.PREPARAR) comprobarFallo();
                    return;
                }
                traza.medir(TrazaB12.Fase.VERIFICAR, () -> {
                    var s=db.sessions.find(eq("_id",turno.hilo())).first();
                    check(s!=null && s.getLong("last_seq")==2L*h+2);
                    var filtro=and(eq("session_id",turno.hilo()),eq("expires_at",s.getDate("expires_at")));
                    check(db.events.countDocuments(filtro)==2*h+2);
                    if (r>=2) {
                        traza.renovados=(int)db.runs.countDocuments(filtro);
                        check(traza.renovados==h+1);
                        check(db.runs.countDocuments(and(filtro,eq("_id",turno.id()),
                                eq("status","COMPLETED"),eq("active",false)))==1);
                    }
                    return null;
                });
            } catch (Exception e) {
                revisar=true;
                traza.error(e);
            }
        }

        void comprobarFallo() {
            traza.marcar(TrazaB12.Fase.CONCILIAR);
            traza.conciliacion=db.comprobarCierre(turno,traza.fallo);
            revisar=traza.conciliacion==Atlas10B.Conciliacion.INCIERTO;
        }
    }

    /** Un único escritor fuera de los hilos cronometrados. Drenar antes de la siguiente vuelta. */
    static final class Diario implements AutoCloseable {
        private final ExecutorService cola=Executors.newSingleThreadExecutor();
        private final PrintWriter archivo;
        Diario(Writer destino) {
            archivo=new PrintWriter(destino,true);
            archivo.println("iter,r,h,pedido,utc,fase");
        }
        void anotar(String clave,String fase) {
            var hora=java.time.Instant.now();
            cola.execute(() -> archivo.println(clave+","+hora+","+fase));
        }
        void comprobar() throws Exception {
            if (cola.submit(archivo::checkError).get()) throw new IOException("Error de escritura en el diario");
        }
        @Override public void close() {
            cola.close();
            archivo.close();
        }
    }

    void ejecutar(boolean fija,int trabajadores) throws Exception {
        check(trabajadores==1 || trabajadores==4);
        ensayo.fija=fija;
        String base="ola10-b12-"+(fija?"aislado-":"directo-")+trabajadores+"-"+System.currentTimeMillis();
        var ping = new ArrayList<String>();
        for (int n=0;n<31;n++) {
            long start=System.nanoTime();
            db.client.getDatabase("wellmart").runCommand(new Document("ping",1));
            if (n>0) ping.add(Long.toString(System.nanoTime()-start));
        }
        Files.write(Path.of("target",base+".ping.txt"),ping);
        boolean correcto=true;
        try (var writer = new PrintWriter(Files.newBufferedWriter(Path.of("target",base+".csv")));
             var diario = new Diario(Files.newBufferedWriter(Path.of("target",base+".fases")));
             var pool=Executors.newFixedThreadPool(trabajadores)) {
            writer.println("iter,r,h,pedido,estado,"+TrazaB12.columnas());
            writer.flush();
            for (int iter=-6;iter<30;iter++) {
                var casos=new ArrayList<Muestra>();
                for (int combo:orden(iter)) casos.add(new Muestra(iter,combo,diario));
                vuelta(pool,casos,Muestra::preparar,Muestra::medir,Muestra::verificar);
                boolean detener=false;
                for (var m:casos) {
                    var t=m.traza;
                    writer.println(m.clave+","+t.estado+(m.revisar?"_REVISAR":"")+","+t.valores());
                    diario.anotar(m.clave,"FIN_"+t.estado);
                    if (t.fallo!=null) {
                        correcto=false;
                        detener |= iter<0 || m.revisar || t.fallo==TrazaB12.Fase.PREPARAR;
                    }
                }
                diario.comprobar();
                if (writer.checkError()) throw new IOException();
                if (detener) break;
            }
        }
        check(correcto);
    }
}
