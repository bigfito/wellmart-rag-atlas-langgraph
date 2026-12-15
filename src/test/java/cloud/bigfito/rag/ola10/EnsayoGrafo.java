package cloud.bigfito.rag.ola10;

import java.net.http.HttpClient;
import static cloud.bigfito.rag.ola10.TrazaB12.Fase.*;
import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import java.util.*;
import static cloud.bigfito.rag.ola10.Rondas.check;

/** Ensayo controlado o integrado en los dos clones, sin proveedor de conversación externo. */
public final class EnsayoGrafo {
    private final Atlas10B atlas;
    boolean medicion;
    boolean fija;

    EnsayoGrafo(Atlas10B atlas) {
        this.atlas = atlas;
    }

    private void ensayo(HttpClient http, ClonPostgres pg, String caso, int rondas,
                               int lecturas, String desenlace, String... lotes) throws Exception {
        medir(http,pg,caso,rondas,lecturas,desenlace,atlas==null?null:atlas.nuevo(),3,lotes);
    }

    void medir(HttpClient http, ClonPostgres pg, String caso, int rondas, int lecturas,
                 String desenlace, Atlas10B.Turno turno, int rutaId, String... lotes) throws Exception {
        boolean grafo = rutaId%2==1, d3 = rutaId>=2;
        var traza=TrazaB12.actual();
        var modelo = new Rondas(pg, caso, lotes);
        var run = UUID.randomUUID().toString();
        var trace = new ArrayList<String>();
        traza.iniciar();
        boolean cliente = !Set.of("anonimo","faq","debil","invalida","vacia","ausente","proveedor").contains(caso);
        boolean documental = lotes.length == 0;
        double puntajeControl = caso.equals("debil") ? 0.666 : 0.667;
        boolean respaldo = !caso.equals("vacia") && puntajeControl >= 0.667;
        String ruta = documental ? "KNOWLEDGE" : "DATA";
        boolean revisada = false;
        boolean abstencion = false;
        if (atlas != null && d3) {
            check(traza.medir(ADMISION, () -> atlas.admitir(turno,grafo)).equals("NEW"));
        }
        traza.marcar(CANAL);
        try (var scope = atlas == null ? null : atlas.memory.abrirAmbitoTurno(turno.hilo(),turno.turn(),"hybrid");
             var ws = grafo ? traza.medir(TLS, () -> new Canal(http)) : null) {
            if (!grafo) {
                if (!fija) traza.medir(BUSQUEDA, () -> atlas.recuperar(TipoBusqueda.HIBRIDA));
                traza.medir(MODELO, () -> { modelo.automatico(atlas,turno); return null; });
                check(scope.seGuardoPregunta() && modelo.rounds==rondas && modelo.calls==lecturas);
                cerrar(traza,turno,desenlace,rondas,lecturas,d3);
                return;
            }
            long disponible=traza.restantesMs();
            check(disponible>5000);
            ws.enviar(Map.of("v",2,"run",run,"type","START","seq",0,"remainingMs",disponible));
            for (int i=1; i<=16; i++) {
                var step = traza.medir(ESPERA, ws::siguiente);
                traza.seq=i;
                check(step.get("v").asInt()==2 && step.get("seq").asInt()==i && run.equals(step.get("run").asString()));
                if (step.get("type").asString().equals("FINISH")) {
                    check(step.size()==5 && step.get("outcome").asString().equals(desenlace));
                    check(desenlace.equals("ANSWER") ? revisada : abstencion);
                    check(modelo.rounds==rondas && modelo.calls==lecturas);
                    check(!caso.equals("tres") || i==16);
                    if (atlas!=null) {
                        check(scope.seGuardoPregunta()==(rondas>0));
                        cerrar(traza,turno,desenlace,modelo.rounds,modelo.calls,d3);
                    }
                    if (caso.equals("corte-despues")) {
                        check(ws.interrumpido());
                    } else {
                        int secuencia=i;
                        traza.medir(ACK, () -> {
                            ws.enviar(Map.of("v",2,"type","ACK","run",run,"seq",secuencia,"outcome",desenlace));
                            return null;
                        });
                    }
                    if (atlas!=null && rutaId==3 && !caso.startsWith("corte-") && !medicion)
                        new Persistencia(atlas).comprobar(turno,desenlace,2);
                    if (!medicion) System.out.printf("%s %s rondas=%d lecturas=%d seq=%d %s%n",
                            caso,desenlace,rondas,lecturas,i,String.join(">",trace));
                    return;
                }
                check(step.get("type").asString().equals("STEP"));
                String op = step.get("op").asString();
                String ref = step.path("ref").asString("");
                check(step.size() == (Set.of("CALL_MODEL","VALIDATE_TOOL","EXECUTE_ORDER","EXECUTE_PRODUCT")
                        .contains(op) ? 6 : 5));
                trace.add(op);
                Map<String,Object> facts = switch (op) {
                    case "CONTEXT" -> {
                        check(i==1);
                        yield Map.of("customer",cliente,"intent","QUERY","history",false);
                    }
                    case "MEMORY" -> {
                        check(cliente && i==2);
                        yield Map.of("memory","EMPTY");
                    }
                    case "SEARCH" -> {
                        check(i==(cliente ? 3 : 2));
                        boolean sinFuentes = caso.equals("vacia");
                        if (atlas!=null && !fija) traza.medir(BUSQUEDA, () -> atlas.recuperar(TipoBusqueda.HIBRIDA));
                        yield Map.of("evidence",respaldo,"exact",false,"empty",sinFuentes,
                                "dataAllowed",!documental,"toolsAvailable",!documental,
                                "refs",sinFuentes ? List.of() : List.of("FAQ-DEVO-001"));
                    }
                    case "CALL_MODEL" -> {
                        check(trace.contains("SEARCH") && respaldo && ruta.equals(step.get("route").asString()));
                        var salida = traza.medir(MODELO, () -> modelo.generate(atlas,turno));
                        abstencion = salida.get("kind").equals("TOOL_LIMIT");
                        yield salida;
                    }
                    case "VALIDATE_TOOL" -> {
                        if (caso.equals("pedido")) check(modelo.rounds==1 && modelo.calls==0);
                        var permiso = modelo.validate(ref);
                        abstencion = Boolean.FALSE.equals(permiso.get("allowed"));
                        yield permiso;
                    }
                    case "EXECUTE_ORDER","EXECUTE_PRODUCT" -> {
                        check(trace.get(trace.size()-2).equals("VALIDATE_TOOL"));
                        int secuencia=i;
                        var datos = traza.medir(HERRAMIENTA, () -> modelo.execute(secuencia,op,ref));
                        if (!medicion && caso.equals("pedido")) {
                            check(datos.equals(modelo.execute(i,op,ref)));
                            check(modelo.calls==1);
                        }
                        abstencion = datos.get("result").equals("DENIED");
                        yield datos;
                    }
                    case "VERIFY" -> {
                        check(modelo.rounds==rondas && modelo.calls==lecturas);
                        abstencion = !modelo.verificar();
                        yield Map.of("supported",!abstencion,"citedRefs",abstencion ? List.of() : List.of("FAQ-DEVO-001"));
                    }
                    case "REVIEW" -> {
                        check(trace.contains("VERIFY") && !abstencion);
                        revisada = true;
                        yield Map.of("proposal",false,"escalation",false);
                    }
                    case "LOCAL_REPLY" -> {
                        check(!respaldo);
                        abstencion = true;
                        yield Map.of("kind","ABSTAIN");
                    }
                    default -> throw new IllegalStateException("Operación no prevista");
                };
                long ms = traza.restantesMs();
                check(ms>5000);
                ws.enviar(Map.of("v",2,"run",run,"type","RESULT","op",op,"seq",i,"facts",facts,"remainingMs",ms));
            }
        } catch (Rondas.FalloSimulado fallo) {
            check(desenlace.equals("FAILED") && modelo.rounds==rondas && modelo.calls==lecturas);
            if (atlas!=null) {
                check(atlas.cerrar(turno,"FAILED",rondas,lecturas,false));
                new Persistencia(atlas).comprobar(turno,"FAILED",2);
            }
            return;
        } finally {
            traza.rondas=modelo.rounds;
            traza.llamadas=modelo.calls;
        }
        throw new IllegalStateException("Se agotaron los pasos");
    }

    private void cerrar(TrazaB12 traza, Atlas10B.Turno turno, String desenlace,
                        int rondas, int lecturas, boolean d3) {
        traza.medir(CIERRE, () -> {
            check(atlas.cerrar(turno,desenlace,rondas,lecturas,false,d3,false));
            return null;
        });
        traza.finalizar();
    }

    /** Se controla el umbral después de recuperar el corpus con el servicio real. */
    public static void main(String[] args) throws Exception {
        try (var atlas = args.length>0 && "--atlas".equals(args[0]) ? new Atlas10B() : null) {
            if (atlas!=null && args.length==2 && Set.of("sonda","sonda-serie").contains(args[1])) {
                atlas.sonda(args[1].equals("sonda-serie"));
                return;
            }
            if (atlas!=null && args.length==2 && "controles-atlas".equals(args[1])) {
                new Persistencia(atlas).soloAtlas();
                return;
            }
            if (atlas!=null && args.length==2 && args[1].equals("documental")) {
                try (var http=Canal.cliente()) {
                    new EnsayoGrafo(atlas).documental(http,null);
                }
                return;
            }
            if (atlas!=null && args.length==2 && args[1].startsWith("corte-")) {
                var t=atlas.nuevo();
                boolean antes=args[1].equals("corte-antes");
                try (var http=Canal.cliente()) {
                    new EnsayoGrafo(atlas).medir(http,null,args[1],1,0,"ANSWER",t,3);
                    check(!antes);
                } catch (IllegalStateException e) {
                    if (!antes || !"Canal cerrado o decisión tardía".equals(e.getMessage())) throw e;
                    check(atlas.cerrar(t,"FAILED",1,0,false));
                }
                new Persistencia(atlas).comprobar(t,antes?"FAILED":"ANSWER",2);
                return;
            }
            var pg = new ClonPostgres();
            if (atlas!=null && args.length==2 && Set.of("coste","coste-aislado","coste-4","coste-aislado-4").contains(args[1])) {
                try (var http=Canal.cliente()) {
                    var banco = new Mediciones(atlas,pg,http);
                    banco.ejecutar(args[1].startsWith("coste-aislado"),args[1].endsWith("-4")?4:1);
                }
                return;
            }
            if (atlas!=null && args.length==2 && args[1].equals("historial")) {
                try(var http=Canal.cliente()) {
                    var ensayo=new EnsayoGrafo(atlas);
                    ensayo.fija=true;
                    ensayo.historial(http,pg);
                }
                return;
            }
            if (atlas!=null && args.length==2 && args[1].equals("conciliar")) {
                new Persistencia(atlas).conciliarBanco();
                return;
            }
            if (atlas!=null && args.length==2 && args[1].equals("persistencia")) {
                new Persistencia(atlas).ejecutar();
                return;
            }
            if (atlas!=null) {
                atlas.comprobarBusqueda();
                atlas.comprobarTransaccion();
            }
            controles(pg);
            new EnsayoGrafo(atlas).casos(pg);
        }
    }

    private static void rechazar(Runnable paso) {
        try {
            paso.run();
        } catch (IllegalStateException denegado) {
            return;
        }
        throw new IllegalStateException("Paso prohibido aceptado");
    }

    private static void controles(ClonPostgres pg) {
        var modelo = new Rondas(pg,"pedido","O");
        var lote = (List<?>) modelo.generate(null,null).get("pending");
        String ref = (String)((Map<?,?>)lote.getFirst()).get("ref");
        rechazar(() -> modelo.execute(6,"EXECUTE_ORDER",ref));
        rechazar(() -> modelo.validate("referencia-ajena"));
        check(Boolean.TRUE.equals(modelo.validate(ref).get("allowed")));
        rechazar(() -> modelo.execute(6,"EXECUTE_PRODUCT",ref));
        modelo.cancelar();
        rechazar(() -> modelo.execute(6,"EXECUTE_ORDER",ref));
        check(modelo.calls==0 && modelo.rounds==1);
        var tardio = new Rondas(pg,"tardio","O");
        var peticiones = (List<?>)tardio.generate(null,null).get("pending");
        var id = (String)((Map<?,?>)peticiones.getFirst()).get("ref");
        tardio.validate(id);
        tardio.duranteLectura = tardio::cancelar;
        rechazar(() -> tardio.execute(6,"EXECUTE_ORDER",id));
        rechazar(() -> tardio.generate(null,null));
        check(tardio.calls==1 && tardio.rounds==1);
        System.out.println("B7 previo: sin validar, referencia ajena, cambio de categoría y cancelación rechazados");
    }

    private void documental(HttpClient http, ClonPostgres pg) throws Exception {
        ensayo(http, pg, "faq",1,0,"ANSWER");
        ensayo(http, pg, "debil",0,0,"ABSTAIN");
        ensayo(http, pg, "vacia",0,0,"ABSTAIN");
        ensayo(http, pg, "invalida",1,0,"ABSTAIN");
        ensayo(http, pg, "ausente",1,0,"ABSTAIN");
        ensayo(http, pg, "proveedor",1,0,"FAILED");
    }

    private void casos(ClonPostgres pg) throws Exception {
        try (var http = Canal.cliente()) {
            documental(http,pg);
            ensayo(http, pg, "identidad",1,0,"ABSTAIN","O");
            ensayo(http, pg, "fallo",1,1,"FAILED","O");
            ensayo(http, pg, "pedido",2,1,"ANSWER","O");
            ensayo(http, pg, "producto",2,1,"ANSWER","P");
            ensayo(http, pg, "tres",4,3,"ANSWER","O","P","O");
            ensayo(http, pg, "lote",3,3,"ANSWER","OP","P");
            ensayo(http, pg, "exceso",2,2,"ABSTAIN","OP","OP");
            ensayo(http, pg, "cuarta",4,3,"ABSTAIN","O","P","O","P");
            ensayo(http, pg, "ajeno",1,1,"ABSTAIN","O");
            ensayo(http, pg, "anonimo",1,0,"ABSTAIN","O");
            if (atlas!=null) historial(http,pg);
        }
    }

    private void historial(HttpClient http,ClonPostgres pg) throws Exception {
        var t=atlas.nuevo();
        new Mediciones(atlas,pg,http).historial(t,true);
        var extended=new EnsayoGrafo(atlas);
        extended.medicion=true;
        extended.fija=fija;
        extended.medir(http,pg,"historial",2,1,"ANSWER",t,3,"O");
        check(atlas.events.countDocuments(com.mongodb.client.model.Filters.eq("session_id",t.hilo()))==202);
    }
}
