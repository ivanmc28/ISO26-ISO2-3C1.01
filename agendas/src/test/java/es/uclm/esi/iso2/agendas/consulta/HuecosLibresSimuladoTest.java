package es.uclm.esi.iso2.agendas.consulta;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class HuecosLibresSimuladoTest {
    private static final LocalDate DIA = LocalDate.of(2026, 12, 1);

    @Test
    void filtraPorMedicoYFecha() {
        HuecosLibresSimulado sim = new HuecosLibresSimulado();
        sim.agregar(new Hueco("h1", "m1", DIA, LocalTime.of(9, 0), LocalTime.of(9, 30)));
        sim.agregar(new Hueco("h2", "m2", DIA, LocalTime.of(9, 0), LocalTime.of(9, 30)));
        sim.agregar(new Hueco("h3", "m1", DIA.plusDays(1), LocalTime.of(9, 0), LocalTime.of(9, 30)));
        assertEquals(1, sim.huecosLibres("m1", DIA).size());
        assertEquals("h1", sim.huecosLibres("m1", DIA).get(0).id());
        assertTrue(sim.huecosLibres("m9", DIA).isEmpty());
    }

    @Test
    void noAdmiteHuecoNulo() {
        assertThrows(NullPointerException.class, () -> new HuecosLibresSimulado().agregar(null));
    }
}