package es.uclm.esi.iso2.agendas.jornadas;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class JornadaTest {
    private static final LocalDate DIA = LocalDate.of(2026, 12, 1);
    private static final LocalTime A = LocalTime.of(9, 0);
    private static final LocalTime B = LocalTime.of(14, 0);

    @Test
    void jornadaValida() {
        assertEquals("m1", new Jornada("m1", DIA, A, B).idMedico());
    }

    @Test
    void inicioNoAnteriorAlFinFalla() {
        assertThrows(IllegalArgumentException.class, () -> new Jornada("m1", DIA, B, A));
        assertThrows(IllegalArgumentException.class, () -> new Jornada("m1", DIA, A, A));
    }

    @Test
    void noAdmiteNulos() {
        assertThrows(NullPointerException.class, () -> new Jornada(null, DIA, A, B));
        assertThrows(NullPointerException.class, () -> new Jornada("m1", null, A, B));
        assertThrows(NullPointerException.class, () -> new Jornada("m1", DIA, null, B));
        assertThrows(NullPointerException.class, () -> new Jornada("m1", DIA, A, null));
    }
}