package cloud.bigfito.rag;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;

import cloud.bigfito.rag.config.copiloto.CopilotoProperties;
import cloud.bigfito.rag.model.busqueda.ResultadoFuente;
import cloud.bigfito.rag.model.busqueda.ResultadosBusqueda;
import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import cloud.bigfito.rag.service.busqueda.BusquedaConocimientoService;
import cloud.bigfito.rag.service.copiloto.CopilotoService;
import cloud.bigfito.rag.service.embeddings.EmbeddingsService;
import org.awaitility.Awaitility;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suite de pruebas de integración de la fase 1 contra los servicios reales de Docker
 * ({@code mongod}, {@code mongot} y {@code embeddings}) y un {@link ChatModel} simulado
 * para no consumir llamadas reales a Claude (T7: RF-01, RF-05, RF-08, RF-23, RF-34, RF-43 y RF-46).
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "prueba.it.memoria")
@TestPropertySource(properties = {
        "spring.ai.anthropic.api-key=clave-simulada-integracion"
})
class Fase1IntegracionIT {

    private static final String OPERADOR_PRUEBA = "prueba.it.memoria";
    private static Long conversacionesAlIniciarClase;
    private static MongoTemplate mongoTemplateParaCierre;
    private static final Set<String> conversacionesCreadasEnClase = new LinkedHashSet<>();
    private Set<String> idsDeOperadorAntesDelCaso = Set.of();

    private static final Logger log = LoggerFactory.getLogger(Fase1IntegracionIT.class);

    private record PreguntaEsperada(int numero, String pregunta, List<String> prefijosEsperados) {
    }

    /** Las diez preguntas de {@code knowledge-base/carga/verificar_mongodb.py}. */
    private static final List<PreguntaEsperada> PREGUNTAS_PRUEBA = List.of(
            new PreguntaEsperada(1, "¿cuántos días tengo para regresar algo que ya no quiero?", List.of("FAQ-DEVO-001", "POL-DEVO-001")),
            new PreguntaEsperada(2, "me cobraron el flete, ¿me lo regresan si mando de vuelta el paquete?", List.of("FAQ-DEVO-009")),
            new PreguntaEsperada(3, "quiero pagar una parte con mi monedero de regalo y lo demás con mi plástico", List.of("FAQ-COMP-006", "POL-PAGO-001")),
            new PreguntaEsperada(4, "la mensajería marca que ya me lo dejaron pero yo no tengo nada", List.of("POL-ENVI-004")),
            new PreguntaEsperada(5, "tengo un cupón de bienvenida, ¿en qué artículos me sirve?", List.of("FAQ-DESC-002", "POL-PROM-002")),
            new PreguntaEsperada(6, "¿qué aroma tiene la crema de flor de naranjo?", List.of("FAQ-PROD-003")),
            new PreguntaEsperada(7, "quiero que borren toda mi información personal de sus sistemas", List.of("POL-PRIV-003")),
            new PreguntaEsperada(8, "si compro tres lociones, ¿una me sale gratis?", List.of("POL-PROM-003", "FAQ-DESC")),
            new PreguntaEsperada(9, "the courier lost my parcel, what are my options?", List.of("POL-ENVI-004")),
            new PreguntaEsperada(10, "¿puedo cancelar mi compra si ya la están empacando?", List.of("POL-PEDI-002", "FAQ-COMP"))
    );

    private static final Set<String> PREFIJOS_NO_VIGENTES = Set.of(
            "FAQ-DESC-016", "FAQ-FIDE-016", "POL-DEVO-011", "POL-ENVI-006", "POL-PROM-006"
    );

    @Autowired
    private BusquedaConocimientoService busquedaService;

    @Autowired
    private EmbeddingsService embeddingsService;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CopilotoProperties copilotoProperties;

    @Autowired
    private cloud.bigfito.rag.service.memoria.ConversacionMemoriaService conversaciones;

    @MockitoBean
    private ChatModel chatModel;

    @BeforeEach
    void esperarIndicesConsultables() {
        mongoTemplateParaCierre = mongoTemplate;
        if (conversacionesAlIniciarClase == null) {
            conversacionesAlIniciarClase = mongoTemplate.getCollection("session").countDocuments();
        }
        idsDeOperadorAntesDelCaso = listarIdsConversacionesDeOperador(mongoTemplate, OPERADOR_PRUEBA);
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        Awaitility.await()
                .atMost(Duration.ofSeconds(45))
                .pollInterval(Duration.ofSeconds(1))
                .ignoreExceptions()
                .until(() -> {
                    ResultadosBusqueda txt = busquedaService.buscar("devolución", TipoBusqueda.TEXTO, 1);
                    ResultadosBusqueda sem = busquedaService.buscar("devolución", TipoBusqueda.SEMANTICA, 1);
                    return !txt.faqs().isEmpty()
                            && !txt.politicas().isEmpty()
                            && !sem.faqs().isEmpty()
                            && !sem.politicas().isEmpty();
                });
    }

    @AfterEach
    void borrarConversacionesDelCaso() {
        Set<String> actuales = listarIdsConversacionesDeOperador(mongoTemplate, OPERADOR_PRUEBA);
        for (String id : actuales) {
            if (!idsDeOperadorAntesDelCaso.contains(id)) {
                conversacionesCreadasEnClase.add(id);
            }
        }
        for (String id : conversacionesCreadasEnClase) {
            mongoTemplate.getCollection("session_event").deleteMany(Filters.eq("session_id", id));
            mongoTemplate.getCollection("session").deleteOne(Filters.eq("_id", id));
        }
        conversacionesCreadasEnClase.clear();
    }

    @AfterAll
    static void comprobarQueElNumeroDeConversacionesNoCambio() {
        try {
            if (mongoTemplateParaCierre != null && conversacionesAlIniciarClase != null) {
                long despues = mongoTemplateParaCierre.getCollection("session").countDocuments();
                assertThat(despues)
                        .as("El número de conversaciones en session debe ser el mismo antes y después de Fase1IntegracionIT")
                        .isEqualTo(conversacionesAlIniciarClase);
            }
        } finally {
            conversacionesCreadasEnClase.clear();
            conversacionesAlIniciarClase = null;
            mongoTemplateParaCierre = null;
        }
    }

    private static Set<String> listarIdsConversacionesDeOperador(MongoTemplate template, String operador) {
        Set<String> ids = new HashSet<>();
        for (Document doc : template.getCollection("session")
                .find(Filters.eq("metadata.principal_name", operador))
                .projection(Projections.include("_id"))) {
            String id = doc.getString("_id");
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
    }

    @Test
    void diezPreguntasDePruebaCumplenUmbralEnSemanticaEHibridaYReportanTexto() {
        int aciertosSemantica = evaluarPreguntas(TipoBusqueda.SEMANTICA);
        int aciertosHibrida = evaluarPreguntas(TipoBusqueda.HIBRIDA);
        int aciertosTexto = evaluarPreguntas(TipoBusqueda.TEXTO);

        log.info("Resumen PREGUNTAS_PRUEBA (top-3): Semántica={}/10, Híbrida={}/10, Texto={}/10.",
                aciertosSemantica, aciertosHibrida, aciertosTexto);

        // Ninguna búsqueda llama a Claude (RF-46)
        verify(chatModel, never()).call(any(Prompt.class));

        assertThat(aciertosSemantica)
                .as("La búsqueda semántica debe acertar al menos 9 de las 10 preguntas")
                .isGreaterThanOrEqualTo(9);
        assertThat(aciertosHibrida)
                .as("La búsqueda híbrida debe acertar al menos 9 de las 10 preguntas")
                .isGreaterThanOrEqualTo(9);
    }

    @Test
    void busquedaDeTextoEncuentraElCodigoExactoBienvenida() {
        ResultadosBusqueda resultados = busquedaService.buscar("BIENVENIDA", TipoBusqueda.TEXTO, 3);

        assertThat(resultados.faqs())
                .extracting(ResultadoFuente::id)
                .contains("FAQ-DESC-002");
        assertThat(resultados.politicas())
                .extracting(ResultadoFuente::documentoId)
                .contains("POL-PROM-002");
    }

    @Test
    void cincoDocumentosNoVigentesEstanCargadosPeroNuncaAparecenEnNingunaBusqueda() {
        List<String> sondasExactas = new ArrayList<>();

        for (String faqId : List.of("FAQ-DESC-016", "FAQ-FIDE-016")) {
            Document doc = mongoTemplate.findById(faqId, Document.class, "faq");
            assertThat(doc).as("La FAQ no vigente %s debe existir en MongoDB", faqId).isNotNull();
            sondasExactas.add(faqId);
            sondasExactas.add(doc.getString("content"));
        }

        for (String policyId : List.of("POL-DEVO-011", "POL-ENVI-006", "POL-PROM-006")) {
            List<Document> secciones = mongoTemplate.find(
                    Query.query(Criteria.where("metadata.policy_id").is(policyId)),
                    Document.class,
                    "policy"
            );
            assertThat(secciones).as("Las secciones no vigentes de %s deben existir en MongoDB", policyId).isNotEmpty();
            sondasExactas.add(policyId);
            sondasExactas.add(secciones.getFirst().getString("_id"));
            sondasExactas.add(secciones.getFirst().getString("content"));
        }

        for (String sonda : sondasExactas) {
            for (TipoBusqueda modalidad : TipoBusqueda.values()) {
                ResultadosBusqueda res = busquedaService.buscar(sonda, modalidad, 10);
                List<String> idsDevueltos = new ArrayList<>();
                res.faqs().forEach(f -> idsDevueltos.add(f.id()));
                res.politicas().forEach(p -> idsDevueltos.add(p.id()));

                for (String idDevuelto : idsDevueltos) {
                    for (String prohibido : PREFIJOS_NO_VIGENTES) {
                        assertThat(idDevuelto)
                                .as("El documento no vigente %s no debe aparecer en modalidad %s", idDevuelto, modalidad)
                                .doesNotStartWith(prohibido);
                    }
                }
            }
        }
    }

    @Test
    void vectoresDeDocumentosRealesConAcentosEneYSaltosDeLineaCoincidenConLosGuardados() {
        comprobarSimilitudVectorGuardado("faq", "FAQ-DEVO-009", "faq_embedding");
        comprobarSimilitudVectorGuardado("faq", "FAQ-PROD-003", "faq_embedding");
        comprobarSimilitudVectorGuardado("policy", "POL-DEVO-002#5", "policy_embedding");
    }

    @Test
    void unaConsultaGeneralDeDevolucionesRecibeOrientacionCitadaYUnaPreguntaDeSeguimiento() throws Exception {
        when(chatModel.call(any(Prompt.class))).thenAnswer(invocation -> {
            Prompt prompt = invocation.getArgument(0);
            assertThat(prompt.getContents()).contains("POL-DEVO-001#1");
            String respuesta = """
                    {"informacionSuficiente":true,"respuestaDirecta":[
                      {"tipo":"ENLACE","texto":"¿Qué desea saber el cliente?"}],
                     "detalles":[],"condiciones":[],"explicacion":""}
                    """;
            var meta = ChatGenerationMetadata.builder().finishReason("end_turn")
                    .finishReasonCategory(FinishReasonCategory.COMPLETED).build();
            return new ChatResponse(List.of(new Generation(new AssistantMessage(respuesta), meta)));
        });
        var sesion = sesionConectada();
        String id = (String) sesion.getAttribute(
                cloud.bigfito.rag.service.memoria.ConversacionMemoriaService.CONVERSACION_SESION);
        mockMvc.perform(post("/home").with(csrf()).session(sesion).param("conversacionId", id)
                        .param("consulta", "El cliente tiene preguntas sobre nuestras políticas de devolución de productos.")
                        .param("modo", "hibrida"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("el pedido ya haya sido entregado al cliente")))
                .andExpect(content().string(containsString("data-cite=\"POL-DEVO-001-1\"")))
                .andExpect(content().string(containsString("¿Qué necesita aclarar el cliente")));
        mockMvc.perform(get("/home").session(sesion))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"retrieved-sources\"")))
                .andExpect(content().string(containsString("id=\"fuente-POL-DEVO-001-1\"")))
                .andExpect(content().string(containsString("Solo las citadas (1)")));
        mockMvc.perform(post("/home").with(csrf()).session(sesion).param("conversacionId", id)
                        .param("consulta", "Hey. En qué me puedes ayudar?").param("modo", "hibrida"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Puedo consultar políticas y preguntas frecuentes")));
        String recarga = mockMvc.perform(get("/home").session(sesion))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-cite=\"POL-DEVO-001-1\"")))
                .andExpect(content().string(not(containsString("id=\"retrieved-sources\""))))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(recarga).containsOnlyOnce("Búsqueda de conocimiento");
        assertThat(recarga.substring(recarga.indexOf("Hey. En qué me puedes ayudar?")))
                .contains("Cómo se obtuvo la respuesta").doesNotContain("Búsqueda de conocimiento");
        verify(chatModel).call(any(Prompt.class));
    }

    @Test
    void recorridoCompletoConMockMvcYClaudeSimuladoMuestraPreguntaDosListasRespuestaYCita() throws Exception {
        when(chatModel.call(any(Prompt.class))).thenAnswer(invocation -> {
            Prompt promptRecibido = invocation.getArgument(0);
            String contenido = promptRecibido.getContents();
            assertThat(contenido).contains("FAQ-DEVO-009");
            assertThat(contenido).contains("POL-DEVO-002#3");

            // La frase copiada se toma del contenido real que recibió el modelo (RF-08).
            String citaPolitica = primerasPalabras(contenido, "POL-DEVO-002#3", "Contenido:", 6);
            String citaFaq = primerasPalabras(contenido, "FAQ-DEVO-009", "Respuesta:", 6);
            String jsonRespuesta = """
                    {
                      "informacionSuficiente": true,
                      "respuestaDirecta": [
                        {"texto": "No, el costo de envío original no se reembolsa cuando devuelves un pedido por cambio de opinión.",
                         "tipo": "FUENTE", "fuenteId": "FAQ-DEVO-009", "citaTextual": "%s"}
                      ],
                      "detalles": [
                        {"texto": "Únicamente se reembolsa el importe neto pagado por las unidades devueltas.",
                         "tipo": "FUENTE", "fuenteId": "POL-DEVO-002#3", "citaTextual": "%s"},
                        {"texto": "Revisa con el cliente el motivo de la devolución.", "tipo": "ENLACE"}
                      ],
                      "condiciones": [],
                      "explicacion": ""
                    }
                    """.formatted(citaFaq, citaPolitica);
            ChatGenerationMetadata meta = ChatGenerationMetadata.builder()
                    .finishReason("end_turn")
                    .finishReasonCategory(FinishReasonCategory.COMPLETED)
                    .build();
            return new ChatResponse(List.of(new Generation(new AssistantMessage(jsonRespuesta), meta)));
        });

        String pregunta = "me cobraron el flete, ¿me lo regresan si mando de vuelta el paquete?";
        org.springframework.mock.web.MockHttpSession sesion = sesionConectada();
        String html = mockMvc.perform(post("/home")
                        .with(csrf())
                        .session(sesion)
                        .param("conversacionId", (String) sesion.getAttribute(
                                cloud.bigfito.rag.service.memoria.ConversacionMemoriaService.CONVERSACION_SESION))
                        .param("consulta", pregunta)
                        .param("modo", "hibrida"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(pregunta)))
                .andExpect(content().string(containsString("Fuentes vigentes recuperadas")))
                .andExpect(content().string(containsString("Políticas")))
                .andExpect(content().string(containsString("Preguntas frecuentes")))
                .andExpect(content().string(containsString("No, el costo de envío original no se reembolsa")))
                .andExpect(content().string(containsString("POL-DEVO-002, sección 3")))
                .andExpect(content().string(containsString("FAQ-DEVO-009")))
                .andExpect(content().string(containsString("id=\"fuente-POL-DEVO-002-3\"")))
                .andExpect(content().string(containsString("id=\"fuente-FAQ-DEVO-009\"")))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(html).contains("Respuesta generada con fuentes");
        assertThat(html).contains("data-cita-textual=");
        assertThat(html).contains("Revisa con el cliente el motivo de la devolución.");
    }

    @Test
    void umbralDeRelevanciaDejaPasarLasDiezPreguntasYDetieneLasAjenas() {
        List<String> ajenas = List.of(
                "¿Quién ganó el mundial de futbol de 2022?", "¿Cuál es la capital de Australia?",
                "Dame la receta de los chiles en nogada", "¿Cómo le cambio el aceite a mi coche?",
                "¿Qué clima hará mañana en Monterrey?", "Explícame la teoría de la relatividad",
                "¿A cuánto está el bitcoin hoy?", "Recomiéndame una película de terror",
                "¿Cómo se mueve el caballo en el ajedrez?", "¿A qué hora sale el vuelo a Cancún?");

        for (TipoBusqueda modalidad : List.of(TipoBusqueda.SEMANTICA, TipoBusqueda.HIBRIDA)) {
            double umbral = copilotoProperties.umbralRelevancia().para(modalidad);
            assertThat(umbral).as("El umbral de %s debe estar configurado", modalidad).isPositive();

            int buenasQuePasan = 0;
            for (PreguntaEsperada item : PREGUNTAS_PRUEBA) {
                double mejor = mejorPuntaje(item.pregunta(), modalidad);
                log.info("[umbral {}] buena P{} -> {}", modalidad.codigo(), item.numero(), String.format("%.4f", mejor));
                if (mejor >= umbral) {
                    buenasQuePasan++;
                }
            }
            int ajenasDetenidas = 0;
            for (String ajena : ajenas) {
                double mejor = mejorPuntaje(ajena, modalidad);
                log.info("[umbral {}] ajena «{}» -> {}", modalidad.codigo(), ajena, String.format("%.4f", mejor));
                if (mejor < umbral) {
                    ajenasDetenidas++;
                }
            }
            log.info("Umbral {} = {}: pasan {}/10 buenas y se detienen {}/10 ajenas.",
                    modalidad.codigo(), umbral, buenasQuePasan, ajenasDetenidas);
            assertThat(buenasQuePasan).as("Con %s deben pasar las diez preguntas buenas", modalidad).isEqualTo(10);
            assertThat(ajenasDetenidas).as("Con %s deben detenerse al menos 9 preguntas ajenas", modalidad).isGreaterThanOrEqualTo(9);
        }
    }

    @Test
    void unaPreguntaAjenaNoLlamaAlModeloYRedirigeAWellmartSinContestarLaPregunta() throws Exception {
        org.springframework.mock.web.MockHttpSession sesion = sesionConectada();
        mockMvc.perform(post("/home")
                        .with(csrf())
                        .session(sesion)
                        .param("conversacionId", (String) sesion.getAttribute(
                                cloud.bigfito.rag.service.memoria.ConversacionMemoriaService.CONVERSACION_SESION))
                        .param("consulta", "¿Cuál es la capital de Australia?")
                        .param("modo", "semantica"))
                .andExpect(status().isOk())
                // RF-56: el tema ajeno se redirige a Wellmart; no se contesta la pregunta ajena.
                .andExpect(content().string(containsString("Solo puedo ayudarte con temas de Wellmart Care Stores")))
                .andExpect(content().string(not(containsString("Respuesta del copiloto"))))
                .andExpect(content().string(not(containsString("Canberra"))));
        verify(chatModel, never()).call(any(Prompt.class));
    }

    /** RF-52: precondition de agente conectado con una conversación activa real del operador de prueba. */
    private org.springframework.mock.web.MockHttpSession sesionConectada() {
        org.springframework.ai.session.Session sesion = conversaciones.asegurarConversacionActiva(null, OPERADOR_PRUEBA, null);
        org.springframework.mock.web.MockHttpSession http = new org.springframework.mock.web.MockHttpSession();
        http.setAttribute(cloud.bigfito.rag.service.memoria.ConversacionMemoriaService.CONVERSACION_SESION, sesion.id());
        return http;
    }

    private double mejorPuntaje(String pregunta, TipoBusqueda modalidad) {
        ResultadosBusqueda res = busquedaService.buscar(pregunta, modalidad, copilotoProperties.fuentesPorLista());
        List<ResultadoFuente> fuentes = new ArrayList<>(res.politicas());
        fuentes.addAll(res.faqs());
        return CopilotoService.mejorPuntaje(modalidad, fuentes);
    }

    /** Las primeras palabras del contenido de una fuente tal como aparece en el mensaje al modelo. */
    private static String primerasPalabras(String mensaje, String id, String marcador, int cuantas) {
        int inicioFuente = mensaje.indexOf("[ID: " + id + "]");
        assertThat(inicioFuente).as("La fuente %s debe estar en el mensaje", id).isGreaterThanOrEqualTo(0);
        int inicioTexto = mensaje.indexOf(marcador, inicioFuente) + marcador.length();
        String texto = mensaje.substring(inicioTexto).strip();
        String[] palabras = texto.split("\\s+");
        return String.join(" ", java.util.Arrays.copyOf(palabras, Math.min(cuantas, palabras.length)))
                .replace("\"", "");
    }

    @Test
    void busquedaYPantallaSiguenFuncionandoCuandoClaudeFallaONoResponde() throws Exception {
        when(chatModel.call(any(Prompt.class)))
                .thenThrow(new RuntimeException("401 Unauthorized - invalid x-api-key"));

        String pregunta = "¿cuántos días tengo para regresar algo que ya no quiero?";
        org.springframework.mock.web.MockHttpSession sesion = sesionConectada();
        mockMvc.perform(post("/home")
                        .with(csrf())
                        .session(sesion)
                        .param("conversacionId", (String) sesion.getAttribute(
                                cloud.bigfito.rag.service.memoria.ConversacionMemoriaService.CONVERSACION_SESION))
                        .param("consulta", pregunta)
                        .param("modo", "semantica"))
                .andExpect(status().isOk())
                // Conserva la consulta en el textarea para reintentar
                .andExpect(content().string(containsString(">" + pregunta + "</textarea>")))
                // Muestra aviso claro sin filtrar detalles técnicos ni claves, sin tarjeta vacía
                .andExpect(content().string(containsString("No pudimos generar la respuesta")))
                .andExpect(content().string(not(containsString("Respuesta del copiloto"))))
                .andExpect(content().string(not(containsString("x-api-key"))))
                .andExpect(content().string(not(containsString("401"))))
                // Y aun así muestra las dos listas reales recuperadas de MongoDB
                .andExpect(content().string(containsString("Fuentes vigentes recuperadas")))
                .andExpect(content().string(containsString("POL-DEVO-001")))
                .andExpect(content().string(containsString("FAQ-DEVO-001")));
    }

    private int evaluarPreguntas(TipoBusqueda modalidad) {
        int aciertos = 0;
        for (PreguntaEsperada item : PREGUNTAS_PRUEBA) {
            ResultadosBusqueda res = busquedaService.buscar(item.pregunta(), modalidad, 3);
            List<String> idsTop3 = new ArrayList<>();
            res.faqs().forEach(f -> idsTop3.add(f.id()));
            res.politicas().forEach(p -> idsTop3.add(p.id()));

            // Comprobación adicional de vigencia en cada resultado
            for (String id : idsTop3) {
                for (String prohibido : PREFIJOS_NO_VIGENTES) {
                    assertThat(id).doesNotStartWith(prohibido);
                }
            }

            boolean acierto = idsTop3.stream().anyMatch(
                    id -> item.prefijosEsperados().stream().anyMatch(id::startsWith)
            );
            if (acierto) {
                aciertos++;
            }
            log.info("[{}] P{} -> {} (top3={})",
                    modalidad.codigo(), item.numero(), acierto ? "ACIERTO" : "FALLO", idsTop3);
        }
        return aciertos;
    }

    private void comprobarSimilitudVectorGuardado(String coleccion, String id, String campoVector) {
        Document doc = mongoTemplate.findById(id, Document.class, coleccion);
        assertThat(doc).isNotNull();

        String content = doc.getString("content");
        assertThat(content).contains("\n");

        List<?> guardadoCrudo = doc.get(campoVector, List.class);
        assertThat(guardadoCrudo).hasSize(1024);

        List<Double> calculado = embeddingsService.vectorizarDocumento(content);
        assertThat(calculado).hasSize(1024);

        double productoPunto = 0.0d;
        for (int i = 0; i < 1024; i++) {
            double vGuardado = ((Number) guardadoCrudo.get(i)).doubleValue();
            productoPunto += vGuardado * calculado.get(i);
        }

        assertThat(productoPunto)
                .as("Similitud coseno de %s debe ser al menos 0.9999", id)
                .isGreaterThanOrEqualTo(0.9999d);
    }
}
