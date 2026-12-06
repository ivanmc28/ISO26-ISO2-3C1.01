package es.uclm.esi.iso2.informes;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class InformeOcupacionTest {
    private static Franja f(int dia, int hora, boolean ocupada) {
        return new Franja(LocalDateTime.of(2026, 11, dia, hora, 0), ocupada);
    }

    private static InformeOcupacion con(DatosAgenda... agendas) {
        return new InformeOcupacion(() -> List.of(agendas));
    }

    private static final LocalDate D1 = LocalDate.of(2026, 11, 1);
    private static final LocalDate D30 = LocalDate.of(2026, 11, 30);

    @Test
    void calculaPorcentajePorAgenda() {
        var a = new DatosAgenda("A1", "TAC", List.of(f(2, 9, true), f(2, 10, false), f(3, 9, true), f(3, 10, true)));
        var b = new DatosAgenda("A2", "RM", List.of(f(2, 9, false), f(2, 10, false)));
        var r = con(a, b).generar(D1, D30);
        assertEquals(2, r.size());
        assertEquals(75.0, r.get(0).porcentaje(), 0.001);
        assertEquals(4, r.get(0).franjasTotales());
        assertEquals(3, r.get(0).franjasOcupadas());
        assertEquals("RM", r.get(1).nombre());
        assertEquals(0.0, r.get(1).porcentaje());
    }

    @Test
    void soloCuentaFranjasDelPeriodoLimitesIncluidos() {
        var a = new DatosAgenda("A1", "TAC", List.of(f(1, 9, true), f(5, 9, false), f(10, 9, true), f(11, 9, true)));
        var r = con(a).generar(LocalDate.of(2026, 11, 5), LocalDate.of(2026, 11, 10));
        assertEquals(2, r.get(0).franjasTotales());
        assertEquals(50.0, r.get(0).porcentaje(), 0.001);
    }

    @Test
    void periodoDeUnSoloDia() {
        var a = new DatosAgenda("A1", "TAC", List.of(f(5, 9, true), f(5, 23, true), f(6, 9, false)));
        var r = con(a).generar(LocalDate.of(2026, 11, 5), LocalDate.of(2026, 11, 5));
        assertEquals(100.0, r.get(0).porcentaje());
    }

    @Test
    void agendaSinFranjasDaCero() {
        var r = con(new DatosAgenda("A1", "Vacía", List.of())).generar(D1, D30);
        assertEquals(0, r.get(0).franjasTotales());
        assertEquals(0.0, r.get(0).porcentaje());
    }

    @Test
    void agendaSinFranjasEnElPeriodoDaCero() {
        var r = con(new DatosAgenda("A1", "TAC", List.of(f(2, 9, true)))).generar(LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 2));
        assertEquals(0.0, r.get(0).porcentaje());
    }

    @Test
    void sinAgendasDevuelveListaVacia() {
        assertTrue(con().generar(D1, D30).isEmpty());
        assertTrue(new InformeOcupacion(() -> null).generar(D1, D30).isEmpty());
    }

    @Test
    void periodoObligatorio() {
        var i = con();
        assertThrows(IllegalArgumentException.class, () -> i.generar(null, D30));
        assertThrows(IllegalArgumentException.class, () -> i.generar(D1, null));
        assertThrows(IllegalArgumentException.class, () -> i.generar(null, null));
    }

    @Test
    void desdePosteriorAHastaEsError() {
        assertThrows(IllegalArgumentException.class, () -> con().generar(D30, D1));
    }

    @Test
    void fuenteObligatoria() {
        assertThrows(IllegalArgumentException.class, () -> new InformeOcupacion(null));
    }

    @Test
    void exportaCsv() {
        var a = new DatosAgenda("A1", "TAC", List.of(f(2, 9, true), f(2, 10, false), f(2, 11, false)));
        var i = con(a);
        String csv = i.exportarCsv(i.generar(D1, D30));
        assertEquals("id;nombre;franjas;ocupadas;porcentaje\nA1;TAC;3;1;33.33\n", csv);
    }

    @Test
    void csvEscapaCamposConSeparadorOComillas() {
        var a = new DatosAgenda("A;1", "Sala \"B\"", List.of());
        var i = con(a);
        String csv = i.exportarCsv(i.generar(D1, D30));
        assertTrue(csv.contains("\"A;1\";\"Sala \"\"B\"\"\";0;0;0.00"));
    }

    @Test
    void csvDeInformeVacioSoloTieneCabecera() {
        assertEquals("id;nombre;franjas;ocupadas;porcentaje\n", con().exportarCsv(List.of()));
    }

    @Test
    void csvConInformeNuloEsError() {
        assertThrows(IllegalArgumentException.class, () -> con().exportarCsv(null));
    }

    @Test
    void validacionesDeDatos() {
        assertThrows(IllegalArgumentException.class, () -> new Franja(null, true));
        assertThrows(IllegalArgumentException.class, () -> new DatosAgenda(" ", "n", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DatosAgenda(null, "n", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DatosAgenda("i", "", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DatosAgenda("i", null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DatosAgenda("i", "n", null));
    }
}
