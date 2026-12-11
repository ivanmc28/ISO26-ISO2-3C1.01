package es.uclm.esi.iso2.agendas.comun;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class HuecoTest {
    private static final LocalDate DIA = LocalDate.of(2026, 12, 1);
    private static final LocalTime A = LocalTime.of(9, 0);
    private static final LocalTime B = LocalTime.of(9, 30);

    @Test
    void huecoValido() {
        Hueco h = new Hueco("h1", "m1", DIA, A, B);
        assertEquals("h1", h.id());
        assertEquals(B, h.fin());
    }

    @Test
    void inicioNoAnteriorAlFinFalla() {
        assertThrows(IllegalArgumentException.class, () -> new Hueco("h1", "m1", DIA, B, A));
        assertThrows(IllegalArgumentException.class, () -> new Hueco("h1", "m1", DIA, A, A));
    }

    @Test
    void noAdmiteNulos() {
        assertThrows(NullPointerException.class, () -> new Hueco(null, "m1", DIA, A, B));
        assertThrows(NullPointerException.class, () -> new Hueco("h1", null, DIA, A, B));
        assertThrows(NullPointerException.class, () -> new Hueco("h1", "m1", null, A, B));
        assertThrows(NullPointerException.class, () -> new Hueco("h1", "m1", DIA, null, B));
        assertThrows(NullPointerException.class, () -> new Hueco("h1", "m1", DIA, A, null));
    }
}