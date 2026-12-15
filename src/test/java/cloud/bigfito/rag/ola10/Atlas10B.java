package cloud.bigfito.rag.ola10;

import cloud.bigfito.rag.config.busqueda.BusquedaProperties;
import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import cloud.bigfito.rag.model.busqueda.ColeccionConocimiento;
import cloud.bigfito.rag.model.busqueda.FiltrosBusqueda;
import cloud.bigfito.rag.model.busqueda.ResultadoFuente;
import static cloud.bigfito.rag.ola10.TrazaB12.Fase.*;
import cloud.bigfito.rag.repository.busqueda.MongoConocimientoBusquedaRepository;
import cloud.bigfito.rag.repository.memoria.MongoSessionRepository;
import cloud.bigfito.rag.service.busqueda.BusquedaConocimientoService;
import cloud.bigfito.rag.service.memoria.TurnoMemoriaSessionService;
import com.mongodb.MongoCredential;
import com.mongodb.MongoClientSettings;
import com.mongodb.ConnectionString;
import com.mongodb.client.*;
import org.bson.Document;
import org.springframework.ai.chat.messages.*;
import org.springframework.ai.session.*;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.ai.session.support.SessionEventCodec;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.SimpleMongoClientDatabaseFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;
import static cloud.bigfito.rag.ola10.Rondas.check;

/** Casos instrumentados en un destino nuevo. Las sesiones sintéticas tienen identidad propia. */
final class Atlas10B implements AutoCloseable {
    final MongoClient client;
    final MongoCollection<Document> runs;
    final MongoCollection<Document> sessions;
    final MongoCollection<Document> events;
    private final Clock clock = Clock.system(ZoneId.of("America/Mexico_City"));
    private final BusquedaConocimientoService search;
    private final MongoConocimientoBusquedaRepository consultas;
    final TurnoMemoriaSessionService memory;
    final SessionMemoryAdvisor advisor;
    private static final String PRINCIPAL = "ensayo-ola10";

    Atlas10B() { this(conectar()); }

    private static MongoClient conectar() {
        String host = System.getenv("OLA10_HOST");
        check(host!=null && host.matches("bigcluster-langgraph\\.[a-z0-9]+\\.mongodb\\.net"));
        String url="mongodb+srv://"+host+"/wellmart";
        var settings = MongoClientSettings.builder()
                .applyConnectionString(new ConnectionString(url))
                .applyToSocketSettings(s -> s.readTimeout(18, java.util.concurrent.TimeUnit.SECONDS))
                .retryReads(false)
                .addCommandListener(TrazaB12.DRIVER)
                .applyToConnectionPoolSettings(p -> p.addConnectionPoolListener(TrazaB12.DRIVER))
                .credential(MongoCredential.createCredential("wellmart_app","admin",
                        System.getenv("TF_VAR_app_password").toCharArray()))
                .applicationName("wellmart-10b").build();
        return MongoClients.create(settings);
    }

    Atlas10B(MongoClient client) {
        this.client=client;
        var db = client.getDatabase("wellmart");
        runs = db.getCollection("agent_execution");
        sessions = db.getCollection("session");
        events = db.getCollection("session_event");
        var factory = new SimpleMongoClientDatabaseFactory(client,"wellmart");
        var properties = new BusquedaProperties(200,20,5,20,BusquedaProperties.ModoVector.ATLAS_AUTO_EMBED);
        consultas = new MongoConocimientoBusquedaRepository(new MongoTemplate(factory),properties) {
            @Override
            public List<ResultadoFuente> buscarHibridaTexto(ColeccionConocimiento c,String texto,
                    FiltrosBusqueda filtros,int limite,int porRama) {
                return TrazaB12.actual().medir(c==ColeccionConocimiento.FAQ ? FAQ : POLICY,
                        () -> super.buscarHibridaTexto(c,texto,filtros,limite,porRama));
            }
        };
        search = new BusquedaConocimientoService(consultas,null,properties,clock);
        var repo = new MongoSessionRepository(factory,Duration.ofDays(30),clock);
        memory = new TurnoMemoriaSessionService(DefaultSessionService.builder().sessionRepository(repo)
                .defaultTimeToLive(Duration.ofDays(30)).build()) {
            // El asesor puede registrar una petición de herramienta como ASSISTANT.
            // La única respuesta persistida debe salir del cierre de D3.
            @Override
            public void appendEvent(SessionEvent event) {
                if (event.hasMessage() && event.getMessageType()==MessageType.USER) {
                    TrazaB12.actual().medir(TrazaB12.Fase.PREGUNTA, () -> {
                        super.appendEvent(event);
                        return null;
                    });
                }
            }
        };
        advisor = SessionMemoryAdvisor.builder(memory).messageFilter(MessageFilter.byMessageType(MessageType.USER)).build();
    }

    static final String PREGUNTA = "¿Cuánto tiempo tengo para devolver un producto comprado en Wellmart?";
    double recuperar(TipoBusqueda modo) {
        var hits = search.buscar(PREGUNTA,modo);
        check(hits.buscarPorId("POL-TEST-999#1").isEmpty());
        check(hits.indicePorId().values().stream().allMatch(f -> search.esFuenteVigente(f,LocalDate.now(clock))));
        var faq = hits.buscarPorId("FAQ-DEVO-001").orElseThrow();
        check(faq.etiquetaCita().equals("FAQ-DEVO-001"));
        return faq.puntaje();
    }

    /** Sonda secuencial de solo lectura. Usa la misma consulta y límites que el servicio. */
    void sonda(boolean serie) throws Exception {
        var archivo=java.nio.file.Path.of("target","ola10-sonda-"+System.currentTimeMillis()+".csv");
        try (var salida=java.nio.file.Files.newBufferedWriter(archivo)) {
            salida.write("utc,coleccion,operacion,ns,resultados,estado\n");
            // Un arranque y, en la serie, cinco calentamientos y treinta mediciones.
            for (int i=0;i<(serie?36:1);i++) {
                check(vueltaSonda(salida,i%2!=0));
            }
        }
        if (serie) comprobarBusqueda();
    }

    private boolean vueltaSonda(java.io.Writer salida,boolean inverso) throws java.io.IOException {
        var db=client.getDatabase("wellmart");
        boolean ok=sondear(salida,"BASE","PING",() -> {
            db.runCommand(new Document("ping",1));
            return 1;
        });
        var colecciones=List.of(ColeccionConocimiento.FAQ,ColeccionConocimiento.POLICY);
        for (var c:inverso?colecciones.reversed():colecciones) {
            boolean faq=c==ColeccionConocimiento.FAQ;
            String id=faq?"FAQ-DEVO-001":"POL-TEST-999#1";
            int limite=faq?5:10;
            var filtros=FiltrosBusqueda.VACIO;
            ok &= sondear(salida,c.name(),"ID",() ->
                    db.getCollection(c.nombreColeccion()).find(eq("_id",id)).first()==null?0:1);
            ok &= sondear(salida,c.name(),"TEXTO",() ->
                    consultas.buscarPorTexto(c,PREGUNTA,filtros,limite).size());
            ok &= sondear(salida,c.name(),"VECTOR",() ->
                    consultas.buscarSemanticaTexto(c,PREGUNTA,filtros,limite).size());
            ok &= sondear(salida,c.name(),"HIBRIDA",() ->
                    consultas.buscarHibridaTexto(c,PREGUNTA,filtros,limite,20).size());
        }
        return ok;
    }

    static boolean sondear(java.io.Writer salida,String coleccion,String modo,
                           java.util.function.IntSupplier consulta) throws java.io.IOException {
        var utc=Instant.now();
        int n=0;
        String estado="OK";
        long inicio=System.nanoTime();
        try {
            n=consulta.getAsInt();
            if (n==0) estado="VACIO";
        } catch (RuntimeException e) {
            estado=e.getClass().getSimpleName();
            for (Throwable causa=e;causa!=null;causa=causa.getCause()) {
                if (causa instanceof com.mongodb.MongoException mongo) {
                    estado=mongo.getClass().getSimpleName()+"_"+mongo.getCode();
                    break;
                }
            }
        }
        long ns=System.nanoTime()-inicio;
        salida.write(utc+","+coleccion+","+modo+","+ns+","+n+","+estado+"\n");
        salida.flush();
        return estado.equals("OK");
    }

    void comprobarBusqueda() throws Exception {
        check(client.getDatabase("wellmart").getCollection("policy").find(eq("_id","POL-TEST-999#1")).first()!=null);
        check(search.politicaVigente("POL-TEST-999#1").isEmpty());
        var scores = new ArrayList<String>();
        for (var modo : List.of(TipoBusqueda.SEMANTICA,TipoBusqueda.HIBRIDA)) {
            scores.add(modo.name()+" "+recuperar(modo));
        }
        java.nio.file.Files.write(java.nio.file.Path.of("target/ola10-b3.txt"),scores);
    }

    record Turno(String hilo, String envio, String id, String turn, String key) {}

    Turno nuevo() throws Exception {
        var id = UUID.randomUUID().toString();
        var envio = UUID.randomUUID().toString();
        var now = clock.instant();
        sessions.insertOne(new Document("_id",id).append("created_at", Date.from(now))
                .append("expires_at",Date.from(now.plus(Duration.ofDays(30))))
                .append("metadata",new Document("principal_name",PRINCIPAL))
                .append("event_version",0L).append("last_seq",0L));
        return identificar(id,envio);
    }

    Turno identificar(String hilo, String envio) throws Exception {
        var clave = cloud.bigfito.rag.service.actividad.ServicioEjecucionAgente.claveEnvio(
                hilo,envio,"Consulta sintética de 10B",TipoBusqueda.HIBRIDA);
        var digest = MessageDigest.getInstance("SHA-256").digest(clave.getBytes(StandardCharsets.UTF_8));
        return new Turno(hilo,envio,UUID.randomUUID().toString(),UUID.randomUUID().toString(),
                HexFormat.of().formatHex(digest));
    }

    String admitir(Turno t) {
        return admitir(t,true);
    }

    String admitir(Turno t, boolean grafo) {
        var now = clock.instant();
        var sesion = sessions.find(and(eq("_id",t.hilo),eq("metadata.principal_name",PRINCIPAL),
                gt("expires_at",Date.from(now)))).first();
        check(sesion != null);
        var doc = new Document("_id",t.id).append("session_id",t.hilo).append("turn_id",t.turn)
                .append("idempotency_key",t.key).append("engine","langgraph").append("protocol",2)
                .append("status","RUNNING").append("active",true).append("version",1L)
                .append("created_at",Date.from(now)).append("updated_at",Date.from(now))
                .append("deadline_at",Date.from(now.plusSeconds(90))).append("expires_at",sesion.getDate("expires_at"));
        try {
            if (!grafo) {
                doc.put("engine","java");
                doc.remove("protocol");
            }
            runs.insertOne(doc);
            return "NEW";
        } catch (com.mongodb.MongoWriteException ex) {
            if (ex.getCode()!=11000) throw ex;
            var match = runs.find(and(eq("session_id",t.hilo),eq("idempotency_key",t.key))).first();
            return match == null ? "BUSY" : match.getString("status");
        }
    }

    Document evento(Turno t, Message message, String prefix, long seq, Date expiry) {
        var encoded = new SessionEventCodec();
        var ev = SessionEvent.builder().id(prefix+t.turn).sessionId(t.hilo)
                .timestamp(clock.instant()).message(message).build();
        var payload = encoded.encode(ev);
        return new Document("_id",ev.getId()).append("session_id",t.hilo).append("seq",seq)
                .append("timestamp",Date.from(ev.getTimestamp())).append("event_type",payload.type().name())
                .append("message_type",payload.messageType().name()).append("message_content",payload.text())
                .append("payload",new Document(encoded.fromJsonMap(payload.payload())))
                .append("metadata",new Document("turn_id",t.turn).append("search_type","hybrid"))
                .append("expires_at",expiry);
    }

    /** Actualización condicional y lote conversacional comparten la sesión del controlador. */
    boolean cerrar(Turno t, String outcome, int rounds, int calls, boolean abortar) {
        return cerrar(t,outcome,rounds,calls,abortar,true,false);
    }

    boolean cerrar(Turno t, String outcome, int rounds, int calls, boolean abortar, boolean d3, boolean recuperar) {
        var traza=TrazaB12.actual();
        try (var tx = client.startSession()) {
            return tx.withTransaction(() -> {
                traza.intento();
                var now = Date.from(clock.instant());
                var expiry = Date.from(now.toInstant().plus(Duration.ofDays(30)));
                var session = traza.medir(LEER_SESION, () -> sessions.find(tx,and(eq("_id",t.hilo),
                        eq("metadata.principal_name",PRINCIPAL),gt("expires_at",now))).first());
                check(session!=null);
                boolean cancel = outcome.equals("CANCELLED");
                boolean failed = outcome.equals("FAILED");
                if (d3) {
                    var filter = and(eq("_id",t.id),eq("turn_id",t.turn),eq("session_id",t.hilo),
                            eq("version",recuperar ? 2L : 1L),eq("active",true),
                            eq("status",recuperar ? "RECONCILING" : "RUNNING"),
                            recuperar ? exists("deadline_at") : gt("deadline_at",now));
                    var cambios = combine(set("active",false),inc("version",1L),
                            set("updated_at",now),set("outcome",outcome),set("model_rounds",rounds),
                            set("tool_calls",calls),set("status",cancel || failed ? outcome : "COMPLETED"));
                    // Una reserva fallida sin pregunta no altera la caducidad de la conversación.
                    var actualizacion = failed ? cambios : combine(cambios,set("expires_at",expiry));
                    var result = traza.medir(TERMINAL, () -> runs.updateOne(tx,filter,actualizacion));
                    if (result.getModifiedCount()!=1) return false;
                }
                if (abortar) throw new AbortoControlado();
                long seq = session.getLong("last_seq");
                var question = and(eq("session_id",t.hilo),eq("metadata.turn_id",t.turn),eq("message_type","USER"));
                long preguntas = traza.medir(CONTAR, () -> events.countDocuments(tx,question));
                check(preguntas==0 || preguntas==1);
                if (preguntas==0) {
                    if (failed) return true;
                    var user=evento(t,new UserMessage("Consulta sintética de 10B"),"question/",++seq,expiry);
                    traza.medir(INSERTAR, () -> events.insertOne(tx,user));
                }
                var end = cancel || failed ? new Document("_id","end/"+t.turn).append("session_id",t.hilo)
                        .append("seq",++seq).append("timestamp",now).append("expires_at",expiry)
                        .append("event_type","TURN_"+outcome).append("payload",new Document())
                        .append("metadata",new Document("turn_id",t.turn).append("cancelled",cancel))
                        : evento(t,new AssistantMessage("Ensayo sintético "+outcome),"end/",++seq,expiry);
                traza.medir(INSERTAR, () -> events.insertOne(tx,end));
                long ultima=seq;
                check(traza.medir(SESION, () -> sessions.updateOne(tx,
                        and(eq("_id",t.hilo),eq("event_version",session.getLong("event_version"))),
                        combine(inc("event_version",1L),set("last_seq",ultima),set("expires_at",expiry))))
                        .getModifiedCount()==1);
                var anteriores=and(eq("session_id",t.hilo),ne("expires_at",expiry));
                if (session.getLong("last_seq")>0) {
                    var cambio=traza.medir(TTL_EVENTOS, () -> events.updateMany(tx,anteriores,set("expires_at",expiry)));
                    traza.eventosCoinciden=cambio.getMatchedCount();
                    traza.eventosModificados=cambio.getModifiedCount();
                }
                if (d3) {
                    var cambio=traza.medir(TTL_EJECUCIONES, () -> runs.updateMany(tx,anteriores,set("expires_at",expiry)));
                    traza.ejecCoinciden=cambio.getMatchedCount();
                    traza.ejecModificadas=cambio.getModifiedCount();
                }
                return true;
            });
        }
    }

    enum Conciliacion { NO_APLICA, CONFIRMADO, FALLO_SIN_PREGUNTA, INCIERTO }

    /** Solo B12. Ante un cierre dudoso, releer en lugar de repetir la transacción o el modelo. */
    Conciliacion comprobarCierre(Turno t, TrazaB12.Fase fallo) {
        var run=runs.find(and(eq("_id",t.id),eq("session_id",t.hilo),eq("turn_id",t.turn),
                eq("idempotency_key",t.key))).first();
        if (run==null) return Conciliacion.INCIERTO;
        var turno=and(eq("session_id",t.hilo),eq("metadata.turn_id",t.turn));
        if (!run.getBoolean("active")) {
            boolean respuesta="COMPLETED".equals(run.getString("status")) && "ANSWER".equals(run.getString("outcome"));
            if (respuesta && events.countDocuments(turno)==2
                    && events.countDocuments(and(turno,eq("message_type","USER")))==1
                    && events.countDocuments(and(turno,eq("_id","end/"+t.turn),eq("message_type","ASSISTANT")))==1)
                return Conciliacion.CONFIRMADO;
            return Conciliacion.INCIERTO;
        }
        // Solo una búsqueda sin pregunta y con propietario conocido admite este cierre de fallo.
        boolean antesDelModelo=fallo==FAQ || fallo==POLICY || fallo==BUSQUEDA;
        if (antesDelModelo && events.countDocuments(turno)==0 && cerrar(t,"FAILED",0,0,false))
            return Conciliacion.FALLO_SIN_PREGUNTA;
        return Conciliacion.INCIERTO;
    }

    static final class AbortoControlado extends RuntimeException {}

    void comprobarTransaccion() throws Exception {
        var t = nuevo();
        check(admitir(t).equals("NEW"));
        check(admitir(identificar(t.hilo,t.envio)).equals("RUNNING"));
        check(admitir(identificar(t.hilo,UUID.randomUUID().toString())).equals("BUSY"));
        try {
            cerrar(t,"CANCELLED",0,0,true);
            throw new IllegalStateException("Se esperaba un aborto");
        } catch (AbortoControlado esperado) {
            check(events.countDocuments(eq("session_id",t.hilo))==0);
            check(admitir(t).equals("RUNNING"));
        }
        check(cerrar(t,"CANCELLED",0,0,false));
        check(!cerrar(t,"ANSWER",1,0,false));
        check(admitir(t).equals("CANCELLED"));
        check(events.countDocuments(eq("session_id",t.hilo))==2);
    }

    @Override
    public void close() { client.close(); }
}
