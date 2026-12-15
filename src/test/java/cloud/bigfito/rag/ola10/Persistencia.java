package cloud.bigfito.rag.ola10;

import com.mongodb.MongoException;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.bson.Document;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;
import static cloud.bigfito.rag.ola10.Rondas.check;
import cloud.bigfito.rag.ola10.Atlas10B.Turno;
import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import cloud.bigfito.rag.service.actividad.ServicioEjecucionAgente;

/** B8 a B11. Ningún identificador sintético forma parte del informe. */
public final class Persistencia {
    private final Atlas10B db;
    Persistencia(Atlas10B db) { this.db=db; }

    private static String uuid() { return UUID.randomUUID().toString(); }

    private static void denegar(int code, Runnable operacion) {
        try { operacion.run(); }
        catch (MongoException e) { check(e.getCode()==code); return; }
        throw new IllegalStateException("Se admitió una operación prohibida");
    }

    private Document registro(Turno t) {
        return db.runs.find(eq("_id",t.id())).first();
    }

    void comprobar(Turno t,String outcome,int total) {
        var doc=registro(t);
        check(!doc.getBoolean("active") && doc.getString("outcome").equals(outcome));
        var s=db.sessions.find(eq("_id",t.hilo())).first();
        var ev=db.events.find(eq("session_id",t.hilo())).sort(new Document("seq",1)).into(new ArrayList<>());
        if (s==null || s.getLong("last_seq")!=total || ev.size()!=total) {
            var diagnostic = new ArrayList<String>();
            diagnostic.add("Expected="+total+" seq="+(s==null?-1:s.getLong("last_seq"))+" events="+ev.size());
            for (var e:ev) diagnostic.add("seq="+e.getLong("seq")+" type="+
                    (Set.of("USER","ASSISTANT","TOOL","SYSTEM").contains(e.getOrDefault("message_type",""))?
                    e.getString("message_type"):"CONTROL")+" sameTurn="+
                    t.turn().equals(e.get("metadata",Document.class).get("turn_id")));
            try {
                java.nio.file.Files.write(java.nio.file.Path.of("target/ola10-events.txt"),diagnostic);
            } catch (IOException error) { throw new UncheckedIOException(error); }
            throw new IllegalStateException("Eventos inconsistentes");
        }
        if (total>0) {
            check(ev.getFirst().getString("message_type").equals("USER"));
            check(ev.getLast().get("metadata",Document.class).getString("turn_id").equals(t.turn()));
            if (Set.of("ANSWER","ABSTAIN","LOCAL").contains(outcome)) check("ASSISTANT".equals(ev.getLast().get("message_type")));
            else check(("TURN_"+outcome).equals(ev.getLast().get("event_type")));
            check(doc.getDate("expires_at").equals(s.getDate("expires_at")));
            for (var event:ev) check(doc.getDate("expires_at").equals(event.getDate("expires_at")));
        }
    }

    private void carreras() throws Exception {
        try (var pool=Executors.newFixedThreadPool(4)) {
            var form=db.nuevo();
            var s=db.sessions.find(eq("_id",form.hilo())).first();
            var stream=db.identificar(form.hilo(),form.envio());
            var otro=db.nuevo();
            var barrera=new CyclicBarrier(3);
            var resultados=pool.invokeAll(List.<Callable<String>>of(
                ()->{barrera.await();return db.admitir(form,false);},
                ()->{barrera.await();return db.admitir(stream,true);},
                ()->{barrera.await();return db.admitir(otro);}));
            var t=resultados.get(0).get().equals("NEW")?form:stream;
            check(Set.of(resultados.get(0).get(),resultados.get(1).get()).equals(Set.of("NEW","RUNNING")));
            check(resultados.get(2).get().equals("NEW") && db.cerrar(otro,"ANSWER",1,0,false));
            check(s.equals(db.sessions.find(eq("_id",form.hilo())).first()));
            check(db.admitir(db.identificar(form.hilo(),uuid())).equals("BUSY"));
            check(db.cerrar(t,"ANSWER",1,0,false));
            comprobar(t,"ANSWER",2);
            try (var cold=new Atlas10B()) {
                var repetido=cold.identificar(t.hilo(),t.envio());
                check(cold.admitir(repetido,t==form).equals("COMPLETED"));
                var previo=cold.runs.find(eq("idempotency_key",repetido.key())).first();
                check(t.id().equals(previo.get("_id")) && t.turn().equals(previo.get("turn_id")));
            }
            var key=ServicioEjecucionAgente.claveEnvio(t.hilo(),t.envio(),"A",TipoBusqueda.HIBRIDA);
            check(!key.equals(ServicioEjecucionAgente.claveEnvio(t.hilo(),t.envio(),"B",TipoBusqueda.HIBRIDA)));
            check(!key.equals(ServicioEjecucionAgente.claveEnvio(t.hilo(),t.envio(),"A",TipoBusqueda.SEMANTICA)));
            var nuevo=db.identificar(t.hilo(),uuid());
            check(db.admitir(nuevo).equals("NEW"));
            check(!db.cerrar(t,"CANCELLED",0,0,false));
            check(db.cerrar(nuevo,"ANSWER",1,0,false));
            check(registro(t).getDate("expires_at").equals(registro(nuevo).getDate("expires_at")));
            var x=db.nuevo();
            check(db.admitir(x).equals("NEW"));
            try (var scope=db.memory.abrirAmbitoTurno(x.hilo(),x.turn(),"hybrid")) {
                db.memory.appendEvent(org.springframework.ai.session.SessionEvent.builder().id(uuid())
                    .sessionId(x.hilo()).timestamp(java.time.Instant.now())
                    .message(new org.springframework.ai.chat.messages.UserMessage("Ensayo")).build());
                check(scope.seGuardoPregunta());
            }
            List<Callable<String>> jobs=new ArrayList<>();
            for (var out:List.of("CANCELLED","FAILED","ANSWER")) jobs.add(()->{
                barrera.await();
                return db.cerrar(x,out,1,0,false)?out:"";
            });
            var finales=new ArrayList<String>();
            for (var f:pool.invokeAll(jobs)) if (!f.get().isEmpty()) finales.add(f.get());
            check(finales.size()==1);
            comprobar(x,finales.getFirst(),2);
        }
    }

    private void restricciones() throws Exception {
        var t=db.nuevo();
        check(db.admitir(t).equals("NEW"));
        var doc=registro(t);
        for (String key:List.of("_id","turn_id","idempotency_key","session_id")) {
            var copia=new Document(doc);
            copia.put("_id",uuid());
            copia.put("turn_id",uuid());
            copia.put("idempotency_key",uuid().replace("-","").repeat(2));
            copia.put("session_id",uuid());
            copia.put(key,doc.get(key));
            denegar(11000,()->db.runs.insertOne(copia));
        }
        denegar(121,()->db.runs.updateOne(eq("_id",t.id()),set("prompt","control")));
        denegar(13,()->db.runs.listIndexes().first());
        denegar(13,()->db.runs.deleteOne(eq("_id",uuid())));
        check(db.cerrar(t,"CANCELLED",0,0,false));
        comprobar(t,"CANCELLED",2);
        var vencido=new Date(0);
        db.sessions.updateOne(eq("_id",t.hilo()),set("expires_at",vencido));
        db.runs.updateOne(eq("_id",t.id()),set("expires_at",vencido));
        db.events.updateMany(eq("session_id",t.hilo()),set("expires_at",vencido));
        try { db.admitir(t); throw new AssertionError(); } catch (IllegalStateException esperado) {}
        for(int i=0;i<90;i++){
            if (registro(t)==null && db.events.countDocuments(eq("session_id",t.hilo()))==0
                    && db.sessions.find(eq("_id",t.hilo())).first()==null) return;
            Thread.sleep(1000);
        }
        throw new IllegalStateException("TTL pendiente");
    }

    private void reinicios(boolean documental) throws Exception {
        for(int corte=0;corte<4;corte++) {
            if (documental && corte==2) continue; // Solo hay herramienta en el ensayo con PostgreSQL.
            var t=db.nuevo();
            var child=new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(),"-cp",
                    System.getProperty("java.class.path"),Persistencia.class.getName(),String.valueOf(corte),
                    documental?"documental":"pedido")
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.INHERIT).start();
            try(var w=new PrintWriter(child.getOutputStream())) {
                w.println(String.join(" ",t.hilo(),t.envio(),t.id(),t.turn(),t.key()));
            }
            if (!child.waitFor(55,TimeUnit.SECONDS)) child.destroyForcibly();
            check(child.exitValue()==41+corte);
            if(corte==3) {
                comprobar(t,"ANSWER",2);
                check(db.admitir(db.identificar(t.hilo(),t.envio())).equals("COMPLETED"));
                continue;
            }
            check(db.runs.updateOne(and(eq("_id",t.id()),eq("version",1L),eq("active",true)),
                    combine(set("status","RECONCILING"),inc("version",1L))).getModifiedCount()==1);
            check(db.admitir(db.identificar(t.hilo(),uuid())).equals("BUSY"));
            check(!db.cerrar(t,"ANSWER",1,0,false));
            check(db.cerrar(t,"FAILED",corte>0?1:0,corte>1?1:0,false,true,true));
            comprobar(t,"FAILED",corte==0?0:2);
        }
    }

    /** Recupera solo las cuatro reservas del banco que se interrumpió durante SEARCH.
     * La JVM propietaria ya terminó. La ventana y el corpus se comprueban antes de escribir.
     */
    void conciliarBanco() throws Exception {
        var inicio=Date.from(java.time.Instant.parse("2026-12-15T06:09:35Z"));
        var fin=Date.from(java.time.Instant.parse("2026-12-15T06:10:05Z"));
        var scope=and(gte("created_at",inicio),lt("created_at",fin),eq("active",true),
                eq("version",1L),eq("status","RUNNING"),lt("deadline_at",new Date()));
        var docs=db.runs.find(scope).into(new ArrayList<>());
        check(docs.size()==4);
        for(var d:docs) {
            var hilo=d.getString("session_id");
            check(db.sessions.find(and(eq("_id",hilo),eq("metadata.principal_name","ensayo-ola10"))).first()!=null);
            check(db.events.countDocuments(and(eq("session_id",hilo),eq("metadata.turn_id",d.getString("turn_id"))))==0);
        }
        for(var d:docs) {
            var t=new Turno(d.getString("session_id"),"",d.getString("_id"),d.getString("turn_id"),
                    d.getString("idempotency_key"));
            var previo=db.sessions.find(eq("_id",t.hilo())).first();
            check(db.runs.updateOne(and(scope,eq("_id",t.id())),combine(set("status","RECONCILING"),
                    set("reason","INTERRUPTED"),inc("version",1L))).getModifiedCount()==1);
            check(db.cerrar(t,"FAILED",0,0,false,true,true));
            check(!registro(t).getBoolean("active") && "FAILED".equals(registro(t).getString("outcome")));
            check(previo.equals(db.sessions.find(eq("_id",t.hilo())).first()));
            check(db.events.countDocuments(and(eq("session_id",t.hilo()),eq("metadata.turn_id",t.turn())))==0);
        }
    }

    /** Simula la respuesta ambigua del controlador en el límite de la aplicación.
     * El cuerpo y el commit usan Atlas. No se corta la red ni se modifica el servidor.
     */
    private void confirmacionIncierta() throws Exception {
        for (boolean confirmado : List.of(false,true)) {
            var t=db.nuevo();
            check(db.admitir(t).equals("NEW"));
            var trace=new TrazaB12(System::nanoTime, f -> {});
            trace.ejecutar(() -> {
                trace.iniciar();
                trace.marcar(TrazaB12.Fase.CIERRE);
                try {
                    if (confirmado) check(db.cerrar(t,"ANSWER",1,0,false));
                    else {
                        try {
                            db.cerrar(t,"ANSWER",1,0,true);
                            throw new AssertionError("Se esperaba aborto");
                        } catch (Atlas10B.AbortoControlado esperado) {
                            // El banco conoce el resultado. El conciliador solo recibe la señal ambigua.
                        }
                    }
                    var fallo=new MongoException("Control de confirmación de 10B");
                    fallo.addLabel(MongoException.UNKNOWN_TRANSACTION_COMMIT_RESULT_LABEL);
                    throw fallo;
                } catch (MongoException signal) {
                    if (!signal.hasErrorLabel(MongoException.UNKNOWN_TRANSACTION_COMMIT_RESULT_LABEL)) throw signal;
                    trace.error(signal);
                }
            });
            check(trace.intentos==1 && trace.comandos>0 && trace.fallo==TrazaB12.Fase.CIERRE);
            var previo=registro(t);
            var resultado=db.comprobarCierre(t,trace.fallo);
            check(previo.equals(registro(t)));
            if (confirmado) {
                check(trace.commits==1 && trace.commit>0);
                check(resultado==Atlas10B.Conciliacion.CONFIRMADO);
                check(db.admitir(db.identificar(t.hilo(),t.envio())).equals("COMPLETED"));
                comprobar(t,"ANSWER",2);
            } else {
                check(trace.commits==0 && resultado==Atlas10B.Conciliacion.INCIERTO);
                check(db.admitir(db.identificar(t.hilo(),uuid())).equals("BUSY"));
                check(db.events.countDocuments(eq("session_id",t.hilo()))==0);
                // Solo el banco, al comprobar el aborto controlado, libera su propia reserva.
                check(db.cerrar(t,"FAILED",0,0,false));
                comprobar(t,"FAILED",0);
            }
        }
    }

    void soloAtlas() throws Exception {
        db.comprobarTransaccion();
        confirmacionIncierta();
        reinicios(true);
        new Entradas(db).probar();
        carreras();
        restricciones();
        java.nio.file.Files.writeString(java.nio.file.Path.of("target/ola10-controles-atlas.txt"),
                "UTC="+java.time.Instant.now()+"\n"+
                "COMMIT=CONFIRMADO ABORTO=INCIERTO COMMIT_OBSERVADO=1 EVENTOS=2 DUPLICADOS=0\n"+
                "ENTRADAS=OK CARRERAS=OK RESTRICCIONES=OK TTL=OK REINICIOS_DOCUMENTALES=3\n");
    }

    void ejecutar() throws Exception {
        new Entradas(db).probar();
        try(var pool=Executors.newVirtualThreadPerTaskExecutor()) {
            var ttl=pool.submit(()->{restricciones();return true;});
            carreras();
            reinicios(false);
            check(ttl.get());
        }
    }

    /** Proceso sacrificial. El padre conoce el envío y solo acepta un corte esperado. */
    public static void main(String[] args) throws Exception {
        int corte=Integer.parseInt(args[0]);
        boolean documental=args.length>1 && args[1].equals("documental");
        check(!documental || corte!=2);
        String[] v=new BufferedReader(new InputStreamReader(System.in)).readLine().split(" ");
        var t=new Turno(v[0],v[1],v[2],v[3],v[4]);
        var db=new Atlas10B();
        check(db.admitir(t).equals("NEW"));
        if (corte>0) {
            try(var scope=db.memory.abrirAmbitoTurno(t.hilo(),t.turn(),"hybrid")) {
                var modelo=documental?new Rondas(null,"faq"):new Rondas(new ClonPostgres(),"pedido","O");
                var lote=(List<?>)modelo.generate(db,t).get("pending");
                check(scope.seGuardoPregunta());
                if (!documental && corte>1) {
                    var ref=(String)((Map<?,?>)lote.getFirst()).get("ref");
                    modelo.validate(ref);
                    check(modelo.execute(6,"EXECUTE_ORDER",ref).get("result").equals("OK"));
                }
                if (corte>2) {
                    if (!documental) modelo.generate(db,t);
                    check(db.cerrar(t,"ANSWER",documental?1:2,documental?0:1,false));
                }
            }
        }
        Runtime.getRuntime().halt(41+corte);
    }
}
