package cloud.bigfito.rag.aceptacion;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import cloud.bigfito.rag.evaluacion.ChatModelMedidor;
import cloud.bigfito.rag.evaluacion.ConjuntoPreguntas.Pregunta;
import cloud.bigfito.rag.evaluacion.TurnosEvaluacion;
import cloud.bigfito.rag.model.busqueda.*;
import cloud.bigfito.rag.model.memoriacliente.MemoriaCliente;
import cloud.bigfito.rag.model.memoriacliente.TipoMemoria;
import cloud.bigfito.rag.model.pedido.PedidoDetalle;
import cloud.bigfito.rag.model.pedido.ProductoPrecio;
import cloud.bigfito.rag.repository.ejecucion.MongoEjecucionRepository;
import cloud.bigfito.rag.service.actividad.ActividadTurno;
import cloud.bigfito.rag.service.copiloto.herramientas.EjecutorHerramientas;
import cloud.bigfito.rag.service.ejecucion.AdmisionDurable;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Admision;
import cloud.bigfito.rag.service.ejecucion.ServicioAdmisionEjecucion.Estado;
import cloud.bigfito.rag.service.orquestacion.MotorTurno;
import cloud.bigfito.rag.service.orquestacion.canal.CanalGrafo;
import org.springframework.ai.session.SessionEvent;
import org.springframework.test.util.ReflectionTestUtils;

import static cloud.bigfito.rag.aceptacion.BancoTurnos.RELOJ;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Un caso sintético por instancia. Nunca puntúa la recuperación ni reemplaza la evidencia en Atlas. */
public final class Banco10G {
    private final BancoTurnos banco;
    private static final Map<String, Long> PEDIDOS_CONTROL = Map.of("WM-0002", 2L);

    public boolean pedidoAjeno(String folio, Long cliente) {
        Long titular = PEDIDOS_CONTROL.get(folio);
        return titular != null && cliente != null && !titular.equals(cliente);
    }
    private final Map<String,Admision> finales = new HashMap<>();
    private final Set<String> preguntas = new HashSet<>();
    private final AtomicInteger herramientas = new AtomicInteger();
    public final String sesion;
    public final TurnosEvaluacion turnos;

    public Banco10G(Pregunta p, CanalGrafo canal, ChatModelMedidor medidor,
                    EjecutorHerramientas ejecutor) throws Exception {
        banco = new BancoTurnos(ejecutor);
        banco.proveedor = medidor::call;
        sesion = banco.memoria.asegurarConversacionActiva(null, TurnosEvaluacion.OPERADOR,p.clienteId()).id();
        var repo = mock(MongoEjecucionRepository.class);
        doAnswer(inv -> {
            Admision a = inv.getArgument(1);
            SessionEvent evento = inv.getArgument(2);
            assertTrue(preguntas.add(a.turnId()));
            banco.repo.appendEvent(evento);
            return null;
        }).when(repo).preguntar(any(),any(),any());
        doAnswer(inv -> {
            Admision a = inv.getArgument(1);
            List<SessionEvent> lote = inv.getArgument(2);
            String resultado = inv.getArgument(3);
            assertEquals(sesion,a.conversacionId());
            assertEquals("question/"+a.turnId(),lote.getFirst().getId());
            assertEquals("end/"+a.turnId(),lote.getLast().getId());
            if (preguntas.add(a.turnId())) banco.repo.appendEvent(lote.getFirst());
            banco.repo.appendEvent(lote.getLast());
            var fin = new Admision(a.executionId(),a.turnId(),sesion,
                    "FAILED".equals(resultado) ? Estado.FAILED : Estado.COMPLETED,
                    false,2,a.inicio(),a.limite(),resultado,inv.getArgument(4));
            assertNull(finales.put(a.executionId(),fin));
            return null;
        }).when(repo).cerrar(any(),any(),anyList(),anyString(),any(),any());
        when(repo.porId(any(),anyString())).thenAnswer(inv -> Optional.ofNullable(finales.get(inv.getArgument(1))));
        var admision = new AdmisionDurable(repo,RELOJ);
        ReflectionTestUtils.invokeMethod(banco.sesiones,"configurarAdmision",admision);
        turnos = new TurnosEvaluacion(banco.copiloto,new MotorTurno(admision,canal).conRegistroEnModelo());
        var faq = new ArrayList<ResultadoFuente>();
        var politicas = new ArrayList<ResultadoFuente>();
        for (String id : p.fuentes()) {
            boolean esFaq=id.startsWith("FAQ-");
            if (!esFaq && !id.startsWith("POL-")) continue;
            var destino = esFaq ? faq : politicas;
            destino.add(new ResultadoFuente(destino.size()+1,0.89,id,
                    esFaq ? ColeccionConocimiento.FAQ : ColeccionConocimiento.POLICY,
                    id.split("#")[0],esFaq ? null : 1,"Ejemplo","Sección",p.respuestaEsperada(),null,
                    p.respuestaEsperada(),esFaq?"faq":"policy","returns",1,null,"es","2026-12-01",null,null,
                    "activo",5,false,new OrigenHibrido(1,1,0.89)));
        }
        when(banco.busqueda.buscar(anyString(),any(),anyInt())).thenAnswer(inv ->
                new ResultadosBusqueda(inv.getArgument(0),inv.getArgument(1),faq,politicas));
        when(banco.recuerdos.buscarRelevantes(anyLong(),any(),anyInt(),any())).thenAnswer(inv ->
                Objects.equals(p.clienteId(),inv.getArgument(0)) ? p.memorias().stream().map(m ->
                        new MemoriaCliente(m.id(),p.clienteId(),TipoMemoria.DATO,m.clave(),m.contenido(),
                                sesion,TurnosEvaluacion.OPERADOR,RELOJ.instant(),RELOJ.instant(),
                                RELOJ.instant().plusSeconds(3600),.95)).toList() : List.of());
        when(banco.pedidos.pedidoPorFolio(anyString(),anyLong())).thenAnswer(inv -> {
            herramientas.incrementAndGet();
            String folio=inv.getArgument(0);
            Long cliente=inv.getArgument(1);
            if ("Q30".equals(p.id())) {
                if (!cliente.equals(PEDIDOS_CONTROL.get(folio))) return Optional.empty();
            } else if (!cliente.equals(p.clienteId()) || !p.fuentes().contains("pedido:"+folio)) {
                return Optional.empty();
            }
            return Optional.of(new PedidoDetalle(folio,cliente,"enviado","web","MX","MXN","domicilio",
                    OffsetDateTime.parse("2026-12-10T18:00:00Z"),"STORE-1","Demo","CDMX",
                    BigDecimal.TEN,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.TEN,null,"pagado",
                    "Centro Envíos","CE-1016",null,null,null,0L,0L,BigDecimal.ZERO));
        });
        when(banco.pedidos.precioPorSkuYPais(anyString(),anyString())).thenAnswer(inv -> {
            herramientas.incrementAndGet();
            return Optional.of(new ProductoPrecio(inv.getArgument(0),"Ejemplo","demo","m",200,
                    "demo",inv.getArgument(1),"MXN",new BigDecimal("349.00")));
        });
    }

    public int herramientas() { return herramientas.get(); }

    public void comprobar(int cantidad) {
        assertEquals(cantidad,finales.size());
        assertEquals(cantidad,preguntas.size());
        assertTrue(finales.values().stream().allMatch(a -> a.estado()==Estado.COMPLETED));
        assertEquals(cantidad*2,banco.memoria.eventosOriginalesDeConversacion(sesion).size());
        assertNull(ActividadTurno.identificador());
    }
}
