package cloud.bigfito.rag.ola10;

import java.security.Principal;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;

import static cloud.bigfito.rag.ola10.Rondas.check;
import static com.mongodb.client.model.Filters.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** B8. Dos entradas mínimas del ensayo. No monta las rutas públicas de la aplicación. */
@org.springframework.boot.test.context.TestComponent
@RestController
public final class Entradas {
    private final Atlas10B db;
    private final AtomicInteger owners = new AtomicInteger();
    private volatile CyclicBarrier gate;
    private volatile Atlas10B.Turno winner;

    Entradas(Atlas10B db) { this.db = db; }

    @PostMapping({"/form","/sse"})
    public ResponseEntity<String> entrada(@RequestParam("hilo") String hilo,
            @RequestParam("envio") String envio, Principal principal,
            jakarta.servlet.http.HttpServletRequest request) throws Exception {
        if (principal==null || !"ensayo-ola10".equals(principal.getName())) {
            return ResponseEntity.status(403).build();
        }
        var t = db.identificar(hilo,envio);
        if (gate!=null) gate.await(5,TimeUnit.SECONDS);
        var estado = db.admitir(t, request.getRequestURI().equals("/sse"));
        if ("BUSY".equals(estado)) return ResponseEntity.status(409).build();
        if ("NEW".equals(estado)) {
            winner=t;
            owners.incrementAndGet();
        }
        var row=db.runs.find(and(eq("session_id",t.hilo()),eq("idempotency_key",t.key()))).first();
        check(row!=null);
        String ref=row.getString("_id")+"/"+row.getString("turn_id");
        if (row.getBoolean("active")) return ResponseEntity.accepted().body(ref);
        var saved=db.events.find(and(eq("session_id",t.hilo()),eq("metadata.turn_id",row.getString("turn_id")),
                eq("message_type","ASSISTANT"))).first();
        check(saved!=null);
        return ResponseEntity.ok(ref+"/"+row.getString("outcome"));
    }

    private static String enviar(MockMvc mvc,String via,String hilo,String envio,boolean auth,int expected)
            throws Exception {
        var request=post(via).param("hilo",hilo).param("envio",envio);
        if (auth) request.principal(()->"ensayo-ola10");
        var result=mvc.perform(request).andReturn().getResponse();
        check(result.getStatus()==expected);
        return result.getContentAsString();
    }

    void probar() throws Exception {
        var t=db.nuevo();
        var mvc=MockMvcBuilders.standaloneSetup(this).build();
        gate=new CyclicBarrier(2);
        String id;
        try(var pool=Executors.newFixedThreadPool(2)) {
            var form=pool.submit(()->enviar(mvc,"/form",t.hilo(),t.envio(),true,202));
            var sse=pool.submit(()->enviar(mvc,"/sse",t.hilo(),t.envio(),true,202));
            id=form.get();
            check(!id.isBlank() && id.equals(sse.get()) && owners.get()==1);
        }
        gate=null;
        enviar(mvc,"/sse",t.hilo(),UUID.randomUUID().toString(),true,409);
        check(db.cerrar(winner,"ANSWER",1,0,false));
        check(enviar(mvc,"/form",t.hilo(),t.envio(),true,200).equals(id+"/ANSWER"));
        check(owners.get()==1);
        try(var cold=new Atlas10B()) {
            var adapter=new Entradas(cold);
            var nuevo=MockMvcBuilders.standaloneSetup(adapter).build();
            enviar(nuevo,"/sse",t.hilo(),t.envio(),false,403);
            check(enviar(nuevo,"/sse",t.hilo(),t.envio(),true,200).equals(id+"/ANSWER"));
            check(adapter.owners.get()==0);
            new Persistencia(cold).comprobar(winner,"ANSWER",2);
        }
    }
}
