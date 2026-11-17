package es.uclm.esi.iso2.agendas.listaespera;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class EntradaEsperaTest {
    private static final LocalDate DIA = LocalDate.of(2026, 12, 1);

    @Test
    void entradaValida() {
        assertEquals(Prioridad.URGENTE, new EntradaEspera("p1", "t1", Prioridad.URGENTE, DIA).prioridad());
    }

    @Test
    void noAdmiteNulos() {
        assertThrows(NullPointerException.class, () -> new EntradaEspera(null, "t1", Prioridad.URGENTE, DIA));
        assertThrows(NullPointerException.class, () -> new EntradaEspera("p1", null, Prioridad.URGENTE, DIA));
        assertThrows(NullPointerException.class, () -> new EntradaEspera("p1", "t1", null, DIA));
        assertThrows(NullPointerException.class, () -> new EntradaEspera("p1", "t1", Prioridad.URGENTE, null));
    }
}