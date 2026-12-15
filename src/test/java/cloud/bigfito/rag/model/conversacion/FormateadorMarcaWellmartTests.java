package cloud.bigfito.rag.model.conversacion;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FormateadorMarcaWellmartTests {

    private static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");

    @Test
    void diaNoLlevaCeroInicial() {
        assertThat(FormateadorMarcaWellmart.formatearFecha(LocalDate.parse("2026-12-04")))
                .isEqualTo("4 dic 2026");
        assertThat(FormateadorMarcaWellmart.formatearInstante(
                OffsetDateTime.parse("2026-12-04T18:15:08Z"), MEXICO
        )).isEqualTo("4 dic 2026, 12:15:08 CST (UTC−06:00)");
    }

    @Test
    void instanteSeConvierteAMexicoYFechaSinHoraNoSeConvierte() {
        assertThat(FormateadorMarcaWellmart.formatearInstante(
                Instant.parse("2026-12-11T01:30:00Z"), MEXICO
        )).isEqualTo("10 dic 2026, 19:30:00 CST (UTC−06:00)");
        assertThat(FormateadorMarcaWellmart.formatearFecha(LocalDate.parse("2026-12-11")))
                .isEqualTo("11 dic 2026");
    }

    @Test
    void fechaAusenteTieneTextoDeMarca() {
        assertThat(FormateadorMarcaWellmart.formatearFecha(null)).isEqualTo("No registrado");
    }
}
