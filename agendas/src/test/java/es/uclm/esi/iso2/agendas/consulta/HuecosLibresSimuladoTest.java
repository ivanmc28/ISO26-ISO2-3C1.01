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

    @Test
    void cp86_14TipoDeHuecoObligatorio() {
        HuecosLibresSimulado sim = new HuecosLibresSimulado();
        Hueco h = new Hueco("h1", "m1", DIA, LocalTime.of(9, 0), LocalTime.of(9, 30));

        assertThrows(IllegalArgumentException.class, () -> sim.agregar(h, " "));
        assertThrows(IllegalArgumentException.class, () -> sim.agregar(h, null));
        assertThrows(NullPointerException.class, () -> sim.agregar(null, "TAC"));
        assertTrue(sim.huecosLibres("m1", DIA).isEmpty());
    }

    @Test
    void cp86_10UnHuecoSinTipoNoApareceEnLaConsultaPorTipo() {
        HuecosLibresSimulado sim = new HuecosLibresSimulado();
        Hueco sinTipo = new Hueco("h1", "m1", DIA, LocalTime.of(9, 0), LocalTime.of(9, 30));
        Hueco tac = new Hueco("h2", "m1", DIA, LocalTime.of(10, 0), LocalTime.of(10, 30));
        sim.agregar(sinTipo);
        sim.agregar(tac, " TAC ");

        assertEquals(java.util.List.of(tac), sim.huecosLibresPorTipo("TAC", DIA));
        assertEquals(java.util.List.of(sinTipo, tac), sim.huecosLibres("m1", DIA));
    }
}
