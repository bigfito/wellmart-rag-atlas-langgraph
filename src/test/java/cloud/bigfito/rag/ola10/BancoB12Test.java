package cloud.bigfito.rag.ola10;

import cloud.bigfito.rag.service.actividad.ActividadTurno;
import cloud.bigfito.rag.service.actividad.NotificadorActividad;
import com.mongodb.client.*;
import com.mongodb.client.result.UpdateResult;
import com.mongodb.event.CommandSucceededEvent;
import com.mongodb.event.ConnectionCheckedOutEvent;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.StringWriter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static cloud.bigfito.rag.ola10.TrazaB12.Fase.*;
import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Pruebas unitarias. Ninguna crea clientes de red, contenedores ni servicios. */
class BancoB12Test {
    @Test void cuatroPreguntasPuedenCoincidirYElHiloRecuperaSuContexto() throws Exception {
        var barrera=new CyclicBarrier(4);
        var monitores=ConcurrentHashMap.newKeySet();
        try(var pool=Executors.newFixedThreadPool(4)) {
            List<Callable<Void>> trabajos=new ArrayList<>();
            for (int n=0;n<4;n++) {
                String id="prueba-"+n;
                trabajos.add(() -> {
                    assertSame(NotificadorActividad.NULO,ActividadTurno.actual());
                    Mediciones.enTurno(id, () -> {
                        var notificador=ActividadTurno.actual();
                        assertEquals(id,ActividadTurno.identificador());
                        assertNotSame(NotificadorActividad.NULO,notificador);
                        assertTrue(monitores.add(notificador));
                        notificador.enExclusiva(() -> {
                            assertTrue(Thread.holdsLock(notificador));
                            try { barrera.await(5,TimeUnit.SECONDS); }
                            catch (Exception e) { throw new AssertionError(e); }
                        });
                    });
                    assertSame(NotificadorActividad.NULO,ActividadTurno.actual());
                    assertNull(ActividadTurno.identificador());
                    return null;
                });
            }
            for (var f:pool.invokeAll(trabajos)) f.get();
        }
        assertEquals(4,monitores.size());
    }

    @Test void restaurarActividadAlFallarElTurno() {
        var externo=new NotificadorActividad() {};
        ActividadTurno.ejecutar(externo,"externo", () -> {
            assertThrows(IllegalStateException.class, () ->
                    Mediciones.enTurno("interno", () -> { throw new IllegalStateException(); }));
            assertSame(externo,ActividadTurno.actual());
            assertEquals("externo",ActividadTurno.identificador());
        });
    }

    @Test void rechazaOrigenAntesDeAbrirJdbc() {
        for (String puerto:new String[]{null,"","5432","55433"})
            assertThrows(IllegalArgumentException.class,()->ClonPostgres.url(puerto,"wellmart_ola10","wellmart_copilot"));
        assertThrows(IllegalArgumentException.class,()->ClonPostgres.url("55432","wellmart","wellmart_copilot"));
        assertThrows(IllegalArgumentException.class,()->ClonPostgres.url("55432","wellmart_ola10","wellmart"));
        assertEquals("jdbc:postgresql://127.0.0.1:55432/wellmart_ola10",
                ClonPostgres.url("55432","wellmart_ola10","wellmart_copilot"));
    }

    @Test void documentalSinJdbcRechazaLosLotesSql() {
        var modelo = new Rondas(null,"faq");
        assertEquals("FINAL",modelo.generate(null,null).get("kind"));
        assertEquals(1,modelo.rounds);
        assertEquals(0,modelo.calls);
        for (String lote:List.of("O","P","OP"))
            assertThrows(IllegalStateException.class,()->new Rondas(null,"pedido",lote));
    }

    @Test void ordenCompletoYBarreras() throws Exception {
        for (int trabajadores : List.of(1,4)) {
            try (var pool=Executors.newFixedThreadPool(trabajadores)) {
                for (int i=-6;i<30;i++) {
                    var orden=Arrays.stream(Mediciones.orden(i)).boxed().toList();
                    assertEquals(16,new HashSet<>(orden).size());
                    assertTrue(orden.stream().allMatch(n -> n>=0 && n<16));
                    AtomicInteger preparados=new AtomicInteger(), medidos=new AtomicInteger(), vistos=new AtomicInteger();
                    Mediciones.vuelta(pool,orden,
                            n -> { assertEquals(0,medidos.get()); preparados.incrementAndGet(); },
                            n -> { assertEquals(16,preparados.get()); assertEquals(0,vistos.get()); medidos.incrementAndGet(); },
                            n -> { assertEquals(16,medidos.get()); vistos.incrementAndGet(); });
                    assertEquals(16,vistos.get());
                }
            }
        }
    }

    @Test void conservaFaseYDuracionEnFalloSinExponerMensajes() {
        var reloj=new AtomicLong(10);
        var fases=new ArrayList<TrazaB12.Fase>();
        var t=new TrazaB12(reloj::get,fases::add);
        t.iniciar();
        var error=assertThrows(IllegalStateException.class,() ->
                t.medir(BUSQUEDA, () -> {
                    reloj.addAndGet(5);
                    return t.medir(POLICY, () -> {
                        reloj.addAndGet(70);
                        throw new IllegalStateException("detalle-privado");
                    });
                }));
        t.error(error);
        assertEquals(List.of(BUSQUEDA,POLICY),fases);
        assertEquals(POLICY,t.fallo);
        assertEquals(75,t.total);
        assertEquals(70,t.tiempo(POLICY));
        assertFalse(t.valores().contains("detalle-privado"));
        assertEquals(TrazaB12.columnas().split(",").length,t.valores().split(",",-1).length);
    }

    @Test void elAcuseYLaComprobacionNoAlarganElTurno() {
        var reloj=new AtomicLong();
        var t=new TrazaB12(reloj::get,f -> {});
        t.iniciar();
        t.medir(CIERRE, () -> reloj.addAndGet(45));
        t.finalizar();
        t.medir(ACK, () -> reloj.addAndGet(12));
        t.medir(VERIFICAR, () -> reloj.addAndGet(110));
        t.error(new IllegalStateException());
        assertEquals(45,t.total);
        assertEquals(12,t.tiempo(ACK));
        assertEquals(110,t.tiempo(VERIFICAR));
    }

    @Test void reservaCincoSegundosParaCerrar() {
        var reloj=new AtomicLong();
        var t=new TrazaB12(reloj::get,f -> {});
        t.iniciar();
        reloj.set(TimeUnit.SECONDS.toNanos(85));
        assertEquals(5000,t.restantesMs());
        assertThrows(IllegalStateException.class, () -> t.medir(POLICY, () -> fail("consulta tardía")));
        assertThrows(IllegalStateException.class, () -> t.medir(MODELO, () -> fail("ronda tardía")));
        assertTrue(t.medir(CIERRE, () -> true));
        reloj.set(TimeUnit.SECONDS.toNanos(90));
        assertThrows(IllegalStateException.class, () -> t.medir(CIERRE, () -> fail("cierre fuera de plazo")));
    }

    @Test void trazaPorHiloYPorIntento() {
        var t=new TrazaB12(System::nanoTime,f -> {});
        var confirmacion=mock(CommandSucceededEvent.class);
        when(confirmacion.getCommandName()).thenReturn("commitTransaction");
        when(confirmacion.getElapsedTime(NANOSECONDS)).thenReturn(57L);
        var pool=mock(ConnectionCheckedOutEvent.class);
        when(pool.getElapsedTime(NANOSECONDS)).thenReturn(12L);
        t.ejecutar(() -> {
            assertSame(t,TrazaB12.actual());
            t.medir(PREGUNTA, () -> { TrazaB12.DRIVER.commandSucceeded(confirmacion); return null; });
            t.medir(CIERRE, () -> {
                t.intento();
                t.ejecModificadas=100;
                t.intento();
                TrazaB12.DRIVER.connectionCheckedOut(pool);
                TrazaB12.DRIVER.commandSucceeded(confirmacion);
                return null;
            });
        });
        assertNotSame(t,TrazaB12.actual());
        assertEquals(57,t.commitPregunta);
        assertEquals(57,t.commit);
        assertEquals(12,t.pool);
        assertEquals(1,t.commits);
        assertEquals(2,t.intentos);
        assertEquals(0,t.ejecModificadas);
    }

    @Test void sondaDistingueFalloVacioYDatos() throws Exception {
        var buffer=new StringWriter();
        assertTrue(Atlas10B.sondear(buffer,"FAQ","ID",()->1));
        assertFalse(Atlas10B.sondear(buffer,"FAQ","TEXTO",()->0));
        assertFalse(Atlas10B.sondear(buffer,"POLICY","VECTOR",()->{throw new IllegalStateException("privado");}));
        assertEquals(3,buffer.toString().lines().count());
        assertFalse(buffer.toString().contains("privado"));
        assertTrue(buffer.toString().contains("VACIO"));
    }

    private static final Atlas10B.Turno TURNO=new Atlas10B.Turno("h","e","i","t","k");

    @SuppressWarnings("unchecked")
    static final class Doble {
        final MongoClient cliente=mock(MongoClient.class);
        final MongoDatabase db=mock(MongoDatabase.class);
        final ClientSession tx=mock(ClientSession.class);
        final MongoCollection<Document> sesiones=mock(MongoCollection.class);
        final MongoCollection<Document> eventos=mock(MongoCollection.class);
        final MongoCollection<Document> reservas=mock(MongoCollection.class);
        final Atlas10B atlas;

        Doble(long preguntas,long seq) {
            when(cliente.getDatabase("wellmart")).thenReturn(db);
            when(db.getCollection("session")).thenReturn(sesiones);
            when(db.getCollection("session_event")).thenReturn(eventos);
            when(db.getCollection("agent_execution")).thenReturn(reservas);
            when(cliente.startSession()).thenReturn(tx);
            when(tx.withTransaction(any())).thenAnswer(i -> ((TransactionBody<?>)i.getArgument(0)).execute());
            FindIterable<Document> find=mock(FindIterable.class);
            when(sesiones.find(eq(tx),any(Bson.class))).thenReturn(find);
            when(find.first()).thenReturn(new Document("last_seq",seq).append("event_version",3L));
            when(eventos.countDocuments(eq(tx),any(Bson.class))).thenReturn(preguntas);
            var uno=UpdateResult.acknowledged(1,1L,null);
            when(sesiones.updateOne(eq(tx),any(Bson.class),any(Bson.class))).thenReturn(uno);
            when(reservas.updateOne(eq(tx),any(Bson.class),any(Bson.class))).thenReturn(uno);
            when(eventos.updateMany(eq(tx),any(Bson.class),any(Bson.class)))
                    .thenReturn(UpdateResult.acknowledged(seq,seq,null));
            when(reservas.updateMany(eq(tx),any(Bson.class),any(Bson.class)))
                    .thenReturn(UpdateResult.acknowledged(100,99L,null));
            atlas=new Atlas10B(cliente);
        }
    }

    @Test void preguntaExistenteUnConteoYRenovacionSelectiva() {
        var d=new Doble(1,201);
        var t=new TrazaB12(System::nanoTime,f -> {});
        t.ejecutar(() -> assertTrue(d.atlas.cerrar(TURNO,"ANSWER",1,0,false)));
        verify(d.eventos).countDocuments(eq(d.tx),any(Bson.class));
        verify(d.eventos).insertOne(eq(d.tx),any(Document.class));
        var filtro=ArgumentCaptor.forClass(Bson.class);
        verify(d.eventos).updateMany(eq(d.tx),filtro.capture(),any(Bson.class));
        var doc=filtro.getValue().toBsonDocument();
        assertTrue(doc.toJson().contains("$ne"));
        assertTrue(doc.toJson().contains("expires_at"));
        verify(d.reservas).updateMany(eq(d.tx),same(filtro.getValue()),any(Bson.class));
        assertEquals(201,t.eventosModificados);
        assertEquals(100,t.ejecCoinciden);
        assertEquals(99,t.ejecModificadas);
    }

    @Test void preguntaAusenteSeInsertaUnaVezSinRenovarEventosNuevos() {
        var d=new Doble(0,0);
        assertTrue(d.atlas.cerrar(TURNO,"CANCELLED",0,0,false));
        verify(d.eventos).countDocuments(eq(d.tx),any(Bson.class));
        var filas=ArgumentCaptor.forClass(Document.class);
        verify(d.eventos,times(2)).insertOne(eq(d.tx),filas.capture());
        assertEquals("USER",filas.getAllValues().getFirst().get("message_type"));
        assertEquals("TURN_CANCELLED",filas.getAllValues().getLast().get("event_type"));
        verify(d.eventos,never()).updateMany(eq(d.tx),any(Bson.class),any(Bson.class));
    }

    @Test void reservaHuerfanaNoRenuevaNiInventaPregunta() {
        var d=new Doble(0,200);
        assertTrue(d.atlas.cerrar(TURNO,"FAILED",0,0,false));
        verify(d.eventos,never()).insertOne(eq(d.tx),any(Document.class));
        verify(d.sesiones,never()).updateOne(eq(d.tx),any(Bson.class),any(Bson.class));
        verify(d.reservas,never()).updateMany(eq(d.tx),any(Bson.class),any(Bson.class));
    }

    @Test void diarioRecuerdaElUltimoPasoAunqueNoHayaFilaFinal() throws Exception {
        var texto=new StringWriter();
        try (var diario=new Mediciones.Diario(texto)) {
            diario.anotar("7,3,100,1","BUSQUEDA");
            diario.anotar("7,3,100,1","POLICY");
            diario.comprobar();
            assertTrue(texto.toString().strip().endsWith(",POLICY"));
            assertEquals(3,texto.toString().lines().count());
        }
    }

    @Test @SuppressWarnings("unchecked")
    void confirmacionInciertaReleeSinReejecutar() {
        var d=new Doble(1,1);
        var fallo=new com.mongodb.MongoException("simulado");
        fallo.addLabel("UnknownTransactionCommitResult");
        doAnswer(i -> {
            ((TransactionBody<?>)i.getArgument(0)).execute();
            throw fallo;
        }).when(d.tx).withTransaction(any());
        assertThrows(com.mongodb.MongoException.class,() -> d.atlas.cerrar(TURNO,"ANSWER",1,0,false));
        FindIterable<Document> lectura=mock(FindIterable.class);
        when(d.reservas.find(any(Bson.class))).thenReturn(lectura);
        var confirmado=new Document("active",false).append("status","COMPLETED").append("outcome","ANSWER");
        when(lectura.first()).thenReturn(null,new Document("active",true),confirmado,confirmado);
        when(d.eventos.countDocuments(any(Bson.class))).thenReturn(1L,2L,1L,1L);
        for (int i=0;i<3;i++)
            assertEquals(Atlas10B.Conciliacion.INCIERTO,d.atlas.comprobarCierre(TURNO,CIERRE));
        assertEquals(Atlas10B.Conciliacion.CONFIRMADO,d.atlas.comprobarCierre(TURNO,CIERRE));
        verify(d.tx).withTransaction(any());
        verify(d.reservas).updateOne(eq(d.tx),any(Bson.class),any(Bson.class));
        verify(d.eventos).insertOne(eq(d.tx),any(Document.class));
    }

    @Test void noAdmiteDosPreguntasNiUnEscritorAntiguo() {
        var d=new Doble(2,2);
        assertThrows(IllegalStateException.class,() -> d.atlas.cerrar(TURNO,"ANSWER",1,0,false));
        when(d.reservas.updateOne(eq(d.tx),any(Bson.class),any(Bson.class)))
                .thenReturn(UpdateResult.acknowledged(0,0L,null));
        assertFalse(d.atlas.cerrar(TURNO,"ANSWER",1,0,false));
        verify(d.eventos,never()).insertOne(eq(d.tx),any(Document.class));
    }
}
