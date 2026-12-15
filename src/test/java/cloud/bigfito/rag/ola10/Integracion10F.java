package cloud.bigfito.rag.ola10;

import java.io.*;
import java.security.KeyStore;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import cloud.bigfito.rag.WellmartRagApplication;
import cloud.bigfito.rag.service.actividad.*;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion;
import cloud.bigfito.rag.service.memoria.ConversacionMemoriaService;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import org.springframework.ai.chat.messages.*;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.*;
import org.springframework.ai.chat.prompt.*;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.ssl.*;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.mongodb.core.MongoTemplate;
import static cloud.bigfito.rag.model.busqueda.TipoBusqueda.HIBRIDA;

/** Arranque de pruebas, fuera del artefacto de producción. El supervisor controla ambos motores. */
public final class Integracion10F {
    private static final AtomicInteger rondas = new AtomicInteger();
    private static volatile String folio, cita;
    private static volatile boolean pedido, lento, interrumpir;
    static final String PRINCIPAL = "ensayo-f-" + UUID.randomUUID().toString().substring(0,8);
    private static final String CONSULTA="¿Cuánto tiempo tengo para devolver un producto comprado en Wellmart?";
    private static volatile java.util.concurrent.CountDownLatch espera;
    private static volatile java.util.concurrent.CountDownLatch ingreso;
    private static final ChatModel modelo = new ChatModel() {
        @Override public ChatOptions getOptions() { return ToolCallingChatOptions.builder().build(); }
        @Override public ChatResponse call(Prompt prompt) {
            AssistantMessage m;
            String motivo = "end_turn";
            if (ActividadTurno.identificador() == null) {
                m = new AssistantMessage("Soy el Copiloto ROC, agente de IA de Wellmart. ¿En qué puedo ayudarte?");
            } else {
                rondas.incrementAndGet();
                if (lento) {
                    try { Thread.sleep(2200); }
                    catch (InterruptedException ex) { throw new IllegalStateException(ex); }
                }
                var bloqueo=espera;
                if (bloqueo!=null) {
                    ingreso.countDown();
                    try { exigir(bloqueo.await(80,java.util.concurrent.TimeUnit.SECONDS)); }
                    catch (InterruptedException ex) { throw new IllegalStateException(ex); }
                }
                if (interrumpir && prompt.getInstructions().getLast() instanceof ToolResponseMessage herramienta) {
                    exigir(herramienta.getResponses().size()==1 && "detalle_pedido".equals(herramienta.getResponses().getFirst().name()));
                    // Solo la JVM hija de prueba. Se alcanzó la segunda ronda tras usar la vista SQL.
                    informar("CORTE JDBC");
                    Runtime.getRuntime().halt(52);
                }
                if (pedido && !(prompt.getInstructions().getLast() instanceof ToolResponseMessage)) {
                    var llamada = new AssistantMessage.ToolCall("reqA","function","detalle_pedido",
                            "{\"folio\":\"" + folio + "\"}");
                    m = AssistantMessage.builder().content("").toolCalls(List.of(llamada)).build();
                    motivo = "tool_calls";
                } else if (cita!=null) {
                    m = new AssistantMessage(cita);
                } else {
                    m = new AssistantMessage("""
                            {"informacionSuficiente":false,"respuestaDirecta":[],"detalles":[],
                             "condiciones":[],"explicacion":""}
                            """);
                }
            }
            var meta = ChatGenerationMetadata.builder().finishReason(motivo)
                    .finishReasonCategory(FinishReasonCategory.COMPLETED).build();
            return new ChatResponse(List.of(new Generation(m,meta)));
        }
    };

    public static DefaultSslBundleRegistry identidad(String linea) throws Exception {
        byte[] datos=Base64.getDecoder().decode(linea);
        char[] clave=new char[48];
        try {
            for (int i=0;i<48;i++) clave[i]=(char)datos[i];
            KeyStore llaves=KeyStore.getInstance("PKCS12"), ca=KeyStore.getInstance("PKCS12");
            llaves.load(new ByteArrayInputStream(datos,48,datos.length-48),clave);
            ca.load(null,null);
            ca.setCertificateEntry("ca",llaves.getCertificateChain(llaves.aliases().nextElement())[1]);
            return new DefaultSslBundleRegistry("orquestacion",
                    SslBundle.of(SslStoreBundle.of(llaves,new String(clave),ca)));
        } finally {
            Arrays.fill(clave,'\0');
            Arrays.fill(datos,(byte)0);
        }
    }

    public static void main(String[] args) throws Exception {
        if (!"10F".equals(System.getenv("OLA10_TEST"))) throw new IllegalStateException();
        var entrada=new BufferedReader(new InputStreamReader(System.in));
        boolean grafo="langgraph".equals(System.getenv("WELLMART_ORQUESTACION_MOTOR"));
        var tls=grafo ? identidad(entrada.readLine()) : null;
        var app=new SpringApplication(WellmartRagApplication.class);
        app.addInitializers(ctx -> {
            var factory=ctx.getBeanFactory();
            factory.registerSingleton("modelo10F",modelo);
            if (tls!=null) factory.registerSingleton("identidad10F",tls);
        });
        try (var ctx=app.run("--spring.profiles.active=atlas,ola10","--spring.ai.model.chat=none",
                "--server.address=127.0.0.1","--server.port=0","--logging.file.name=",
                "--wellmart.memoria.compactar-desde-turnos=3","--wellmart.memoria.conservar-turnos=1",
                "--spring.main.banner-mode=off","--spring.ai.anthropic.api-key=simulacion",
                "--spring.config.location=classpath:/application.yml")) {
            exigir(ctx.getBean(ChatModel.class)==modelo);
            exigir(ctx.getBean(MotorTurno.class).nombre().equals(grafo?"langgraph":"java"));
            informar("READY "+ctx.getEnvironment().getRequiredProperty("local.server.port"));
            for(String cmd; (cmd=entrada.readLine())!=null && !"EXIT".equals(cmd); ) {
                if (cmd.equals("PAUSA")) {
                    ingreso=new java.util.concurrent.CountDownLatch(1);
                    espera=new java.util.concurrent.CountDownLatch(1);
                } else if (cmd.equals("BARRERA")) {
                    exigir(ingreso.await(40,java.util.concurrent.TimeUnit.SECONDS));
                } else if (cmd.equals("LIBERAR")) {
                    espera.countDown();
                    espera=null;
                } else if (cmd.equals("JDBC")) comprobarPedido(ctx);
                else if (cmd.equals("ATLAS")) comprobarAtlas(ctx);
                else if (cmd.equals("CORTES")) cortes(ctx);
                else if (cmd.equals("CANCELAR")) cancelar(ctx);
                else if (cmd.equals("RESERVAR")) reservar(ctx);
                else if (cmd.equals("INTERRUMPIR")) interrumpir(ctx);
                else if (cmd.equals("CONCILIAR")) conciliar(ctx);
                else if (cmd.equals("REPLAY")) recuperar(ctx);
                else throw new IllegalArgumentException();
                informar("OK "+cmd);
            }
        }
    }

    private static void comprobarPedido(ConfigurableApplicationContext ctx) throws Exception {
        var pg=new ClonPostgres();
        folio=pg.folio;
        exigir(folio.matches("WM-[0-9]{2,20}"));
        var memoria=ctx.getBean(ConversacionMemoriaService.class);
        var servicio=ctx.getBean(ServicioEjecucionAgente.class);
        var admision=ctx.getBean(ServicioAdmisionEjecucion.class);
        var id=memoria.asegurarConversacionActiva(null,"ensayo-f",pg.cliente).id();
        String solicitud=UUID.fromString(System.getenv("OLA10_ENVIO")).toString();
        String consulta="¿Dónde está mi pedido "+folio+" y qué política aplica si llega tarde?";
        pedido=true;
        int antes=rondas.get();
        try {
            var a=servicio.iniciar("ensayo-f",pg.cliente,id,solicitud,consulta,HIBRIDA);
            var otro=servicio.iniciar("ensayo-f",pg.cliente,id,solicitud,consulta,HIBRIDA);
            exigir(otro.repetido() && a.executionId().equals(otro.executionId()));
            var e=servicio.buscar(a.executionId());
            long fin=System.nanoTime()+Duration.ofSeconds(95).toNanos();
            while (!e.terminal() && System.nanoTime()<fin && servicio.buscar(a.executionId())!=null) Thread.sleep(100);
            var registro=admision.recuperar("ensayo-f",pg.cliente,id,a.executionId()).orElseThrow();
            exigir(e.terminal() && "COMPLETADA".equals(e.estado()));
            exigir(admision.recuperar("intruso",pg.cliente,id,a.executionId()).isEmpty());
            exigir(admision.recuperar("ensayo-f",pg.otroCliente,id,a.executionId()).isEmpty());
            exigir("ABSTAIN".equals(registro.outcome()) && rondas.get()-antes==2);
            exigir(memoria.eventosOriginalesDeConversacion(id).size()==2);
            var repo=ctx.getBean(MongoTemplate.class);
            var doc=repo.getCollection("agent_execution").find(new org.bson.Document("_id",a.executionId())).first();
            exigir(doc!=null && !doc.getBoolean("active") && doc.getInteger("tool_calls")==1
                    && doc.getInteger("model_rounds")==2);
        } finally { pedido=false; }
    }

    private static void recuperar(ConfigurableApplicationContext ctx) {
        var pg=new ClonPostgres();
        var repo=ctx.getBean(MongoTemplate.class);
        var hilo=repo.getCollection("session").find(new org.bson.Document("metadata.principal_name","ensayo-f")
                .append("metadata.customer_id",pg.cliente)).sort(new org.bson.Document("expires_at",-1)).first();
        var id=Objects.requireNonNull(hilo).getString("_id");
        var doc=repo.getCollection("agent_execution").find(new org.bson.Document("session_id",id)
                .append("engine","langgraph").append("outcome","ABSTAIN")).first();
        var servicio=ctx.getBean(ServicioEjecucionAgente.class);
        var previa=servicio.recuperarDurable("ensayo-f",pg.cliente,id,Objects.requireNonNull(doc).getString("_id"));
        exigir(previa!=null && previa.terminal() && previa.turnId().equals(doc.getString("turn_id")));
        String consulta="¿Dónde está mi pedido "+pg.folio+" y qué política aplica si llega tarde?";
        var repetido=servicio.iniciar("ensayo-f",pg.cliente,id,System.getenv("OLA10_ENVIO"),consulta,HIBRIDA);
        exigir(repetido.repetido() && previa.executionId().equals(repetido.executionId()) && rondas.get()==0);
        var clave=ServicioEjecucionAgente.claveEnvio(id,UUID.randomUUID().toString(),"Gracias",HIBRIDA);
        var e=servicio.formulario("ensayo-f",pg.cliente,id,"Gracias",HIBRIDA,clave);
        exigir("COMPLETADA".equals(e.estado()) && !e.turnId().equals(previa.turnId()));
        exigir(ctx.getBean(ConversacionMemoriaService.class).listarTurnosDeConversacion(id,ctx.getBean(ZoneId.class)).size()==2);
    }

    static void cortes(ConfigurableApplicationContext ctx) throws Exception {
        var memoria=ctx.getBean(ConversacionMemoriaService.class);
        var s=ctx.getBean(ServicioEjecucionAgente.class);
        var adm=ctx.getBean(ServicioAdmisionEjecucion.class);
        for (int i=1; i<=10; i++) {
            String id=memoria.asegurarConversacionActiva(null,PRINCIPAL,null).id();
            String texto=i==9 ? CONSULTA : "Gracias";
            String envio=UUID.randomUUID().toString();
            int antes=rondas.get();
            lento=i==9;
            var a=s.iniciar(PRINCIPAL,null,id,envio,texto,HIBRIDA);
            var e=s.buscar(a.executionId());
            long fin=System.nanoTime()+Duration.ofSeconds(60).toNanos();
            while (!e.terminal() && System.nanoTime()<fin && s.buscar(a.executionId())!=null) Thread.sleep(100);
            var guardado=adm.recuperar(PRINCIPAL,null,id,a.executionId()).orElseThrow();
            exigir(e.terminal() && !s.cancelar(e));
            exigir(s.iniciar(PRINCIPAL,null,id,envio,texto,HIBRIDA).repetido());
            exigir(rondas.get()-antes==(i==9?1:0));
            if (i<=7) {
                exigir("FAILED".equals(guardado.outcome()));
                exigir(Set.of("PROTOCOL","LIMIT").contains(guardado.motivo()));
            } else if (i==9) {
                exigir("FAILED".equals(guardado.outcome()) && "TRANSPORT".equals(guardado.motivo()));
            } else {
                exigir("LOCAL".equals(guardado.outcome()) && "COMPLETADA".equals(e.estado()));
            }
            exigir(memoria.eventosOriginalesDeConversacion(id).size()==(i==8||i==10?2:1));
            informar("PASO "+i);
        }
    }

    static void comprobarAtlas(ConfigurableApplicationContext ctx) throws Exception {
        var pg = new ClonPostgres();
        var busqueda = ctx.getBean(cloud.bigfito.rag.service.busqueda.BusquedaConocimientoService.class);
        var encontradas = busqueda.buscar(CONSULTA,HIBRIDA,5);
        exigir(!encontradas.estaVacio() && encontradas.buscarPorId("POL-TEST-999#1").isEmpty());
        exigir(encontradas.indicePorId().values().stream().anyMatch(f -> f.puntaje()>0));
        var memoria=ctx.getBean(ConversacionMemoriaService.class);
        var faq=encontradas.faqs().getFirst();
        String fragmento=faq.fragmento();
        exigir(fragmento!=null && !fragmento.isBlank());
        var enunciado=Map.of("texto",fragmento,"citaTextual",fragmento,"tipo","FUENTE","fuenteId",faq.id());
        var ejecuciones=ctx.getBean(ServicioEjecucionAgente.class);
        String hilo=memoria.asegurarConversacionActiva(null,PRINCIPAL,null).id();
        cita=tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(Map.of(
                "informacionSuficiente",true,"respuestaDirecta",List.of(enunciado),
                "detalles",List.of(),"condiciones",List.of(),"explicacion",""));
        try {
            var clave=ServicioEjecucionAgente.claveEnvio(hilo,UUID.randomUUID().toString(),CONSULTA,HIBRIDA);
            var faqTurno=ejecuciones.formulario(PRINCIPAL,null,hilo,CONSULTA,HIBRIDA,clave);
            exigir(faqTurno.resultado()!=null && faqTurno.resultado().esConFuentes()
                    && !faqTurno.resultado().citas().isEmpty());
            exigir(memoria.obtenerConsultaContextualizada(hilo,"¿Y el plazo?").orElseThrow().contains(CONSULTA));
        } finally { cita=null; }
        var preferencia=ctx.getBean(cloud.bigfito.rag.service.memoriacliente.MemoriaClienteService.class);
        var repo=ctx.getBean(cloud.bigfito.rag.repository.memoriacliente.MemoriaClienteRepository.class);
        String id=memoria.asegurarConversacionActiva(null,PRINCIPAL,pg.cliente).id();
        String texto="Prefiere devolver sus compras por paquetería.";
        String dato=preferencia.guardarAprobada(pg.cliente,
                cloud.bigfito.rag.model.memoriacliente.TipoMemoria.DATO,
                cloud.bigfito.rag.model.memoriacliente.ClaveMemoria.PREFERENCIA_DEVOLUCION,texto,id,PRINCIPAL);
        long fin=System.nanoTime()+Duration.ofSeconds(45).toNanos();
        while (!preferencia.recuperarParaTurno(pg.cliente,texto).hayMemoriasUtiles() && System.nanoTime()<fin)
            Thread.sleep(750);
        exigir(preferencia.recuperarParaTurno(pg.cliente,texto).porFuenteId().values().stream()
                .anyMatch(m -> m.id().equals(dato) && m.contenido().equals(texto)));
        exigir(!preferencia.recuperarParaTurno(pg.otroCliente,texto).hayMemoriasUtiles());
        exigir(!preferencia.recuperarParaTurno(null,texto).hayMemoriasUtiles());
        var futuro=Instant.now().plus(Duration.ofDays(370));
        exigir(repo.listarVigentes(pg.cliente,futuro).isEmpty());
        exigir(preferencia.renovarUsadas(pg.cliente,List.of(dato))==1);
        var mem=repo.listarVigentes(pg.cliente,Instant.now()).getFirst();
        exigir(Duration.between(mem.ultimoUso(),mem.caducaEn()).toDays()>=364);
        var s=ctx.getBean(ServicioEjecucionAgente.class);
        for(int i=0;i<4;i++) {
            var clave=ServicioEjecucionAgente.claveEnvio(id,UUID.randomUUID().toString(),CONSULTA,HIBRIDA);
            var e=s.formulario(PRINCIPAL,pg.cliente,id,CONSULTA,HIBRIDA,clave);
            exigir("COMPLETADA".equals(e.estado()));
        }
        exigir(memoria.listarTurnosDeConversacion(id,ctx.getBean(ZoneId.class)).size()==4);
        exigir(memoria.eventosOriginalesDeConversacion(id).size()==8);
        var base=ctx.getBean(MongoTemplate.class);
        var filtro=new org.bson.Document("session_id",id);
        exigir(base.getCollection("session_event").countDocuments(new org.bson.Document(filtro)
                .append("event_type","COMPACTION"))>=1);
        var fecha=base.getCollection("session").find(new org.bson.Document("_id",id)).first().getDate("expires_at");
        exigir(Duration.between(Instant.now(),fecha.toInstant()).toHours()>=719);
        exigir(base.getCollection("agent_execution").countDocuments(filtro.append("expires_at",fecha))==4);
    }

    static void cancelar(ConfigurableApplicationContext ctx) throws Exception {
        var s=ctx.getBean(ServicioEjecucionAgente.class);
        String id=ctx.getBean(ConversacionMemoriaService.class).asegurarConversacionActiva(null,PRINCIPAL,null).id();
        ingreso=new java.util.concurrent.CountDownLatch(1);
        espera=new java.util.concurrent.CountDownLatch(1);
        try {
            var a=s.iniciar(PRINCIPAL,null,id,UUID.randomUUID().toString(),CONSULTA,HIBRIDA);
            exigir(ingreso.await(50,java.util.concurrent.TimeUnit.SECONDS));
            var e=s.buscar(a.executionId());
            exigir("turno_en_curso".equals(s.iniciar(PRINCIPAL,null,id,UUID.randomUUID().toString(),"Gracias",HIBRIDA).error()));
            exigir(s.cancelar(e) && !s.cancelar(e));
            espera.countDown();
            var adm=ctx.getBean(ServicioAdmisionEjecucion.class);
            exigir("CANCELLED".equals(adm.recuperar(PRINCIPAL,null,id,a.executionId()).orElseThrow().outcome()));
            exigir(ctx.getBean(ConversacionMemoriaService.class).eventosOriginalesDeConversacion(id).size()==1);
        } finally {
            espera.countDown();
            espera=null;
        }
    }

    static void reservar(ConfigurableApplicationContext ctx) {
        var adm=ctx.getBean(ServicioAdmisionEjecucion.class);
        var memoria=ctx.getBean(ConversacionMemoriaService.class);
        for(int i=0;i<2;i++) {
            String id=memoria.asegurarConversacionActiva(null,"reinicio-f",null).id();
            var a=adm.admitir("reinicio-f",null,id,UUID.randomUUID().toString(),"langgraph");
            if(i==1) adm.preguntar(a.turnId(),org.springframework.ai.session.SessionEvent.builder()
                    .id("question/"+a.turnId()).sessionId(id).timestamp(Instant.now()).message(new UserMessage(CONSULTA))
                    .metadata("turn_id",a.turnId()).metadata("search_type","hybrid").build());
        }
    }

    static void interrumpir(ConfigurableApplicationContext ctx) throws Exception {
        var pg=new ClonPostgres();
        var m=ctx.getBean(ConversacionMemoriaService.class);
        var id=m.asegurarConversacionActiva(null,"corte-f",pg.cliente).id();
        folio=pg.folio;
        pedido=true;
        interrumpir=true;
        String consulta="¿Dónde está mi pedido "+pg.folio+" y qué política aplica si llega tarde?";
        var servicio=ctx.getBean(ServicioEjecucionAgente.class);
        var a=servicio.iniciar("corte-f",pg.cliente,id,System.getenv("OLA10_ENVIO"),consulta,HIBRIDA);
        var e=servicio.buscar(a.executionId());
        long fin=System.nanoTime()+Duration.ofSeconds(90).toNanos();
        while(!e.terminal() && System.nanoTime()<fin) Thread.sleep(100);
        throw new IllegalStateException("No se alcanzó la barrera del corte");
    }

    static void conciliar(ConfigurableApplicationContext ctx) {
        var base=ctx.getBean(MongoTemplate.class);
        var adm=ctx.getBean(ServicioAdmisionEjecucion.class);
        int n=0;
        for (var hilo:base.getCollection("session").find(new org.bson.Document("metadata.principal_name","reinicio-f"))) {
            String id=hilo.getString("_id");
            var doc=base.getCollection("agent_execution").find(new org.bson.Document("session_id",id)
                    .append("active",true)).first();
            if(doc==null) continue;
            var a=adm.recuperar("reinicio-f",null,id,doc.getString("_id")).orElseThrow();
            exigir("FAILED".equals(a.outcome()) && "INTERRUPTED".equals(a.motivo()));
            n++;
        }
        exigir(n>=2 && rondas.get()==0);
        var pg=new ClonPostgres();
        int cortes=0;
        for (var hilo:base.getCollection("session").find(new org.bson.Document("metadata.principal_name","corte-f"))) {
            String id=hilo.getString("_id");
            var doc=base.getCollection("agent_execution").find(new org.bson.Document("session_id",id)
                    .append("active",true)).first();
            if(doc==null) continue;
            var a=adm.recuperar("corte-f",pg.cliente,id,doc.getString("_id")).orElseThrow();
            exigir("FAILED".equals(a.outcome()) && "INTERRUPTED".equals(a.motivo()));
            exigir(ctx.getBean(ConversacionMemoriaService.class).eventosOriginalesDeConversacion(id).size()==1);
            exigir(base.getCollection("session_event").countDocuments(new org.bson.Document("session_id",id)
                    .append("event_type","TURN_FAILED"))==1);
            cortes++;
        }
        exigir(cortes>=1 && rondas.get()==0);
    }

    static void informar(String codigo) { System.out.println("F10 "+codigo); System.out.flush(); }
    static void exigir(boolean ok) { if(!ok) throw new IllegalStateException("Control de integración"); }
}
