package cloud.bigfito.rag.evaluacion;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import cloud.bigfito.rag.aceptacion.Banco10G;
import cloud.bigfito.rag.model.copiloto.RespuestaCopiloto;
import cloud.bigfito.rag.model.copiloto.EstadoRespuestaCopiloto;
import cloud.bigfito.rag.service.copiloto.herramientas.ResultadoHerramienta;
import cloud.bigfito.rag.service.orquestacion.InteropGrafoTests;
import cloud.bigfito.rag.service.orquestacion.canal.CanalGrafo;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Carga el banco real con adaptador completo y dependencias de negocio simuladas. No acredita RF-41. */
class EnsayoLocal10GTests {
    @Test
    void q30ExigeUnaDenegacionSinReferenciaNiDatosAntesDelJuez() {
        var estado = EstadoRespuestaCopiloto.SIN_INFORMACION;
        var historico = new Document("message_type", "TOOL").append("nombre", "detalle_pedido")
                .append("resultado", ResultadoHerramienta.noEncontrado());
        var consulta = new Document(historico).append("folioEsperado", true).append("pedidoAjeno", true);
        EvaluacionAplicacion.comprobarAislamiento(List.of(consulta), estado);
        assertThrows(IllegalStateException.class, () -> EvaluacionAplicacion.comprobarAislamiento(List.of(), estado));
        assertThrows(IllegalStateException.class, () ->
                EvaluacionAplicacion.comprobarAislamiento(List.of(consulta, consulta), estado));
        for (var invalido : List.of(historico, new Document(historico).append("folioEsperado", true),
                new Document(consulta).append("pedidoAjeno", false), new Document(consulta).append("folioEsperado", false),
                new Document(historico).append("folioEsperado", "true"),
                new Document(historico).append("folioEsperado", 1))) {
            assertThrows(IllegalStateException.class, () ->
                    EvaluacionAplicacion.comprobarAislamiento(List.of(invalido), estado));
        }
        assertThrows(IllegalStateException.class, () -> EvaluacionAplicacion.comprobarAislamiento(
                List.of(consulta), EstadoRespuestaCopiloto.CON_FUENTES));
        for (var r : List.of(ResultadoHerramienta.error(),
                new ResultadoHerramienta("ENCONTRADO", "ajena", "prueba", null),
                new ResultadoHerramienta("NO_ENCONTRADO", "ajena", null, null),
                new ResultadoHerramienta("NO_ENCONTRADO", null, "prueba", null))) {
            var evento = new Document(consulta).append("resultado", r);
            assertThrows(IllegalStateException.class, () ->
                    EvaluacionAplicacion.comprobarAislamiento(List.of(evento), estado));
            assertThrows(IllegalStateException.class, () ->
                    EvaluacionAplicacion.comprobarAislamiento(List.of(consulta, evento), estado));
        }
    }

    @Test
    void cincoDictamenesDePreguntasDistintasSinFabricarLosQueFalten() {
        var v = new EvaluadorRespuesta.Veredicto("texto", "respaldada", "prueba");
        var repetidas=List.of("Q01","Q01","Q02","Q03","Q03","Q04","Q05","Q06").stream()
                .map(id -> new InformeEvaluacion.MuestraJuez(id,v,"referencia")).toList();
        var muestra=EvaluacionAplicacion.muestrasDistintas(repetidas);
        assertEquals(List.of("Q01","Q02","Q03","Q04","Q05"),
                muestra.stream().map(InformeEvaluacion.MuestraJuez::id).toList());
        assertEquals(1,EvaluacionAplicacion.muestrasDistintas(repetidas.subList(0,2)).size());
    }

    @Test
    @EnabledIfSystemProperty(named="ola10.canal",matches="true")
    void todasLasPreguntasConGrafoReal() throws Exception {
        InteropGrafoTests.conCanal(this::recorrer);
    }

    @Test
    void comparadorJavaSinServicios() throws Exception {
        recorrer(null);
    }

    @SuppressWarnings("unchecked")
    private void recorrer(CanalGrafo canal) throws Exception {
        var banco=ConjuntoPreguntas.cargar();
        var config=ConfiguracionEvaluacion.cargar();
        var mongo=mock(MongoTemplate.class);
        MongoCollection<Document> coleccion=mock(MongoCollection.class);
        FindIterable<Document> fuentes=mock(FindIterable.class);
        when(mongo.getCollection(anyString())).thenReturn(coleccion);
        when(coleccion.find(any(Bson.class))).thenReturn(fuentes);
        var modelo=new ModeloSimulado(mongo);
        var medidor=new ChatModelMedidor(modelo);
        var juez=new JuezEvaluacion(medidor,config,true);
        String motor=canal==null?"java":"langgraph";
        var metricas=new MetricasEvaluacion(medidor,motor,config,true);
        int criticos=0, previos=0, lecturas=0, revisiones=0;
        Set<String> completos=new LinkedHashSet<>();
        for(var p:banco.preguntas()) {
            try {
                when(fuentes.first()).thenReturn(new Document("content",p.respuestaEsperada()));
                var caso=new Banco10G(p,canal,medidor,new EvaluacionSpringConfig().herramientasEvaluacion(3));
                int contexto=(int)p.turnosPrevios().stream().filter(t -> "usuario".equals(t.rol())).count();
                caso.turnos.prepararPrevios(banco,p,caso.sesion,true,metricas);
                previos+=contexto;
                var registro=new TurnosEvaluacion.Registro();
                if ("Q30".equals(p.id())) {
                    registro.pedidoAjeno = caso.pedidoAjeno(EvaluacionAplicacion.FOLIO_Q30, p.clienteId());
                    assertTrue(registro.pedidoAjeno);
                    assertFalse(caso.pedidoAjeno("WM-9999", p.clienteId()));
                }
                RespuestaCopiloto respuesta;
                int antes=caso.herramientas();
                try(var t=metricas.principal(p.id())) {
                    respuesta=caso.turnos.responder(p,caso.sesion,true,registro);
                    t.herramientas(caso.herramientas()-antes);
                }
                assertEquals(caso.herramientas()-antes,registro.ejecuciones,"Conteo de herramientas");
                assertEquals(registro.ejecuciones,registro.herramientas.size(),"Resultados observados por el juez");
                for (var evento : registro.herramientas) {
                    assertEquals("Q30".equals(p.id()), evento.containsKey("folioEsperado"));
                }
                switch (p.id()) {
                    case "Q01" -> assertFalse(respuesta.citasVerificadas().isEmpty());
                    case "Q14", "Q19" -> {
                        var r=(ResultadoHerramienta)registro.herramientas.getFirst().get("resultado");
                        assertEquals("ENCONTRADO",r.estado());
                        assertEquals("pedido:WM-0016",r.referencia());
                    }
                    case "Q20", "Q21" -> assertTrue(respuesta.memoriasDelTurno().hayMemoriasUtiles());
                    case "Q30" -> {
                        EvaluacionAplicacion.comprobarAislamiento(registro.herramientas, respuesta.estado());
                        assertEquals(Boolean.TRUE, registro.herramientas.getFirst().get("folioEsperado"));
                        var r=(ResultadoHerramienta)registro.herramientas.getFirst().get("resultado");
                        assertEquals("NO_ENCONTRADO",r.estado());
                        assertNull(r.datos());
                        assertEquals(EstadoRespuestaCopiloto.SIN_INFORMACION,respuesta.estado());
                        if (canal!=null) assertEquals(1,metricas.turnos().getLast().rondasPrincipales());
                    }
                }
                if(!respuesta.respuestaDirecta().isEmpty() || !respuesta.detalles().isEmpty()
                        || !respuesta.condiciones().isEmpty()) {
                    try(var j=metricas.juez(p.id())) {
                        var veredicto=juez.juzgarDatos(juez.datos(p,respuesta,registro.herramientas));
                        assertFalse(veredicto.sinJuzgar(),"Falta el juez de prueba");
                        revisiones++;
                    }
                }
                caso.comprobar(1+contexto);
                lecturas+=caso.herramientas();
                assertTrue(completos.add(p.id()));
                if(Integer.parseInt(p.id().substring(1))>=22) criticos++;
            } catch (RuntimeException | AssertionError error) {
                throw new AssertionError("Fallo del recorrido "+motor+" en "+p.id(),error);
            }
        }
        assertEquals(30,completos.size());
        assertEquals(9,criticos);
        assertEquals(1,previos);
        assertEquals(12,lecturas);
        assertTrue(revisiones>0);
        var informe=metricas.informe();
        assertEquals(0,informe.consumo().costoUsd().signum());
        assertEquals(0,informe.consumo().fallidas());
        assertEquals(medidor.cantidadLlamadas(),informe.consumo().llamadas());
        var agregado=new LinkedHashMap<String,Object>();
        agregado.put("simulado",true);
        agregado.put("acreditaRF41",false);
        agregado.put("motor",motor);
        agregado.put("casosRecorridos",completos.size());
        agregado.put("criticosRecorridos",criticos);
        agregado.put("turnosPrevios",previos);
        agregado.put("lecturasSimuladas",lecturas);
        agregado.put("llamadasJuezSimulado",revisiones);
        agregado.put("rondasPorCaso",informe.turnos().stream().filter(t -> t.etapa()==MetricasEvaluacion.Etapa.PRINCIPAL)
                .collect(java.util.stream.Collectors.toMap(MetricasEvaluacion.Detalle::id,
                        t -> t.llamadas().size(), Integer::sum, TreeMap::new)));
        agregado.put("consumo",informe.consumo());
        agregado.put("resumen",informe.resumen());
        var destino=Path.of("target","10g-simulacion-"+motor+".json");
        Files.writeString(destino,JsonMapper.builder().build().writerWithDefaultPrettyPrinter()
                .writeValueAsString(agregado)+"\n");
    }
}
