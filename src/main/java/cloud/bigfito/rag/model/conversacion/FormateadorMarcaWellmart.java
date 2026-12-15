package cloud.bigfito.rag.model.conversacion;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/**
 * Formatea fechas, horas y valores ausentes conforme a {@code branding/BRANDING.md}, sección 14.
 */
public final class FormateadorMarcaWellmart {

    private static final String[] MESES = {
            "ene", "feb", "mar", "abr", "may", "jun",
            "jul", "ago", "sep", "oct", "nov", "dic"
    };

    private FormateadorMarcaWellmart() {
    }

    /**
     * Convierte un instante UTC a la zona oficial y lo presenta como
     * {@code 10 dic 2026, 14:35:08 CST (UTC−06:00)}.
     */
    public static String formatearInstante(Instant instante, ZoneId zonaHoraria) {
        ZonedDateTime zdt = instante.atZone(zonaHoraria);
        return String.format(
                Locale.ROOT,
                "%d %s %04d, %02d:%02d:%02d CST (UTC\u221206:00)",
                zdt.getDayOfMonth(),
                MESES[zdt.getMonthValue() - 1],
                zdt.getYear(),
                zdt.getHour(),
                zdt.getMinute(),
                zdt.getSecond()
        );
    }

    /** Sobrecarga para los instantes transaccionales de PostgreSQL. */
    public static String formatearInstante(OffsetDateTime instante, ZoneId zonaHoraria) {
        return instante == null ? "No registrado" : formatearInstante(instante.toInstant(), zonaHoraria);
    }

    /** Fecha de negocio sin conversión de zona y con día sin cero inicial. */
    public static String formatearFecha(LocalDate fecha) {
        if (fecha == null) {
            return "No registrado";
        }
        return fecha.getDayOfMonth() + " " + MESES[fecha.getMonthValue() - 1] + " " + fecha.getYear();
    }

    /**
     * Formatea una fecha {@code AAAA-MM-DD} sin conversión de zona horaria, por ejemplo
     * {@code 10 dic 2026 (2026-12-10)}. Si está ausente, devuelve {@code No registrado}.
     */
    public static String formatearFechaIso(String fechaIso) {
        if (fechaIso == null || fechaIso.isBlank()) {
            return "No registrado";
        }
        String limpia = fechaIso.trim();
        try {
            LocalDate fecha = LocalDate.parse(limpia);
            return fecha.getDayOfMonth() + " " + MESES[fecha.getMonthValue() - 1]
                    + " " + fecha.getYear() + " (" + limpia + ")";
        } catch (DateTimeParseException ex) {
            return limpia;
        }
    }

    public static String valorONoRegistrado(Object valor) {
        if (valor == null) {
            return "No registrado";
        }
        String texto = String.valueOf(valor).trim();
        return texto.isEmpty() ? "No registrado" : texto;
    }
}
