package estacionamiento.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProgramadorTareasListenerTest {

    private static final ZoneId ZONA_AR = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final LocalTime HORA_OBJETIVO = LocalTime.of(0, 5);

    @Test
    @DisplayName("12. Antes de las 00:05 AR programa la ejecución para el mismo día")
    void calcularDelayInicial_antesDe0005MismoDia() {
        ZonedDateTime ahora = ZonedDateTime.of(2026, 5, 20, 0, 2, 0, 0, ZONA_AR);

        long delay = ProgramadorTareasListener.calcularDelayInicialSegundos(ahora, HORA_OBJETIVO);

        assertEquals(180L, delay);
    }

    @Test
    @DisplayName("13. Después de las 00:05 AR (ej. 23:00) programa para las 00:05 del día siguiente")
    void calcularDelayInicial_despuesDe0005ProgramaDiaSiguiente() {
        ZonedDateTime ahora = ZonedDateTime.of(2026, 5, 20, 23, 0, 0, 0, ZONA_AR);

        long delay = ProgramadorTareasListener.calcularDelayInicialSegundos(ahora, HORA_OBJETIVO);

        assertEquals(3900L, delay);
    }

    @Test
    @DisplayName("14. Exactamente a las 00:05:00 AR programa para las 00:05 del día siguiente (24h)")
    void calcularDelayInicial_exactamente0005ProgramaDiaSiguiente() {
        ZonedDateTime ahora = ZonedDateTime.of(2026, 5, 20, 0, 5, 0, 0, ZONA_AR);

        long delay = ProgramadorTareasListener.calcularDelayInicialSegundos(ahora, HORA_OBJETIVO);

        assertEquals(86400L, delay);
    }
}
