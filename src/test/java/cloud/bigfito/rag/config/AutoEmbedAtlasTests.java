package cloud.bigfito.rag.config;

import java.time.Clock;
import java.time.ZoneId;

import cloud.bigfito.rag.config.busqueda.BusquedaProperties;
import cloud.bigfito.rag.config.embeddings.EmbeddingsClientConfig;
import cloud.bigfito.rag.config.historial.HistorialProperties;
import cloud.bigfito.rag.config.memoria.MemoriaProperties;
import cloud.bigfito.rag.config.memoriacliente.MemoriaClienteProperties;
import cloud.bigfito.rag.model.busqueda.TipoBusqueda;
import cloud.bigfito.rag.model.memoriacliente.TipoMemoria;
import cloud.bigfito.rag.repository.busqueda.ConocimientoBusquedaRepository;
import cloud.bigfito.rag.repository.historial.HistorialRepository;
import cloud.bigfito.rag.repository.memoriacliente.MemoriaClienteRepository;
import cloud.bigfito.rag.service.busqueda.BusquedaConocimientoService;
import cloud.bigfito.rag.service.embeddings.EmbeddingsService;
import cloud.bigfito.rag.service.embeddings.VoyageLocalEmbeddingsService;
import cloud.bigfito.rag.service.historial.HistorialService;
import cloud.bigfito.rag.service.memoria.ConversacionMemoriaService;
import cloud.bigfito.rag.service.memoria.TurnoMemoriaSessionService;
import cloud.bigfito.rag.service.memoriacliente.MemoriaClienteService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.session.SessionRepository;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AutoEmbedAtlasTests {
    @Test
    void serviciosAtlasFuncionanSinClienteLocal() {
        try (var ctx = new AnnotationConfigApplicationContext()) {
            ctx.getEnvironment().setActiveProfiles("atlas", "ola10");
            ctx.register(EmbeddingsClientConfig.class, VoyageLocalEmbeddingsService.class,
                    ConversacionMemoriaService.class, MemoriaClienteService.class,
                    HistorialService.class, BusquedaConocimientoService.class);
            var historial = mock(HistorialRepository.class);
            var memoria = mock(MemoriaClienteRepository.class);
            ctx.registerBean(HistorialRepository.class, () -> historial);
            ctx.registerBean(MemoriaClienteRepository.class, () -> memoria);
            ctx.registerBean(ConocimientoBusquedaRepository.class, () -> mock(ConocimientoBusquedaRepository.class));
            ctx.registerBean(BusquedaProperties.class, () -> mock(BusquedaProperties.class));
            ctx.registerBean(SessionRepository.class, () -> mock(SessionRepository.class));
            ctx.registerBean(TurnoMemoriaSessionService.class, () -> mock(TurnoMemoriaSessionService.class));
            ctx.registerBean(Clock.class, Clock::systemUTC);
            ctx.registerBean(ZoneId.class, () -> ZoneId.of("UTC"));
            ctx.registerBean(HistorialProperties.class, () -> new HistorialProperties(50, 50, 50, 0.69));
            ctx.registerBean(MemoriaProperties.class, MemoriaProperties::porOmision);
            ctx.registerBean(MemoriaClienteProperties.class, () -> MemoriaClienteProperties.conPuntaje(0.66));
            ctx.refresh();
            assertThat(ctx.getBeansOfType(EmbeddingsService.class)).isEmpty();
            assertThat(ctx.containsBean("embeddingsRestClient")).isFalse();
            var servicio = ctx.getBean(MemoriaClienteService.class);
            servicio.guardarAprobada(2L, TipoMemoria.RESUMEN, null, "Resumen", "sesion", "operador");
            verify(memoria).guardar(argThat(m -> m.vector().isEmpty()), any());
            servicio.recuperarParaTurno(2L, "devolución");
            verify(memoria).buscarPorTextoAtlas(eq(2L), eq("devolución"), eq(5), any());
            ctx.getBean(HistorialService.class).buscar(2L, "compra", TipoBusqueda.SEMANTICA, 1, 50);
            verify(historial).buscarSemanticaAtlas(eq(2L), eq("compra"), eq(50), any());
        }
    }
}
