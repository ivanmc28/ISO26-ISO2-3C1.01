package es.uclm.esi.iso2.informes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class InformeCancelacionesTest {
    private static final LocalDate D1 = LocalDate.of(2026, 11, 1);
    private static final LocalDate D2 = LocalDate.of(2026, 11, 15);
    private static final LocalDate D3 = LocalDate.of(2026, 11, 30);

    private static Cancelacion c(String id, LocalDate f, String motivo) {
        return new Cancelacion(id, f, motivo, "paciente");
    }

    private static InformeCancelaciones informe(Cancelacion... cs) {
        List<Cancelacion> lista = List.of(cs);
        return new InformeCancelaciones(() -> lista);
    }

    @Test
    void cuentaTotalYMotivosEnElPeriodoConLimitesIncluidos() {
        ResumenCancelaciones r = informe(c("1", D1, "Enfermedad"), c("2", D2, "Enfermedad"), c("3", D3, "Trabajo"),
                c("4", D3.plusDays(1), "Trabajo"), c("5", D1.minusDays(1), "Otro")).generar(D1, D3);
        assertEquals(3, r.total());
        assertEquals(2, r.porMotivo().get("Enfermedad"));
        assertEquals(1, r.porMotivo().get("Trabajo"));
        assertEquals(200.0 / 3, r.porcentajes().get("Enfermedad"), 1e-9);
    }

    @Test
    void unSoloDia() {
        ResumenCancelaciones r = informe(c("1", D2, "A"), c("2", D1, "A")).generar(D2, D2);
        assertEquals(1, r.total());
    }

    @Test
    void sinCancelacionesEnElPeriodo() {
        ResumenCancelaciones r = informe(c("1", D1, "A")).generar(D2, D3);
        assertEquals(0, r.total());
        assertTrue(r.porMotivo().isEmpty());
    }

    @Test
    void fuenteSinListaDevuelveInformeVacio() {
        assertEquals(0, new InformeCancelaciones(() -> null).generar(D1, D3).total());
    }

    @Test
    void periodoInvalido() {
        InformeCancelaciones i = informe();
        assertThrows(IllegalArgumentException.class, () -> i.generar(null, D3));
        assertThrows(IllegalArgumentException.class, () -> i.generar(D1, null));
        assertThrows(IllegalArgumentException.class, () -> i.generar(D3, D1));
    }

    @Test
    void fuenteNula() {
        assertThrows(IllegalArgumentException.class, () -> new InformeCancelaciones(null));
    }

    @Test
    void motivosConEspaciosSeAgrupan() {
        ResumenCancelaciones r = informe(c("1", D1, "Trabajo"), c("2", D1, " Trabajo ")).generar(D1, D3);
        assertEquals(2, r.porMotivo().get("Trabajo"));
    }

    @Test
    void exportaCsv() {
        InformeCancelaciones i = informe(c("1", D1, "Enfermedad"), c("2", D1, "Enfermedad"), c("3", D1, "Trabajo"),
                c("4", D1, "Otro; \"raro\""));
        String csv = i.exportarCsv(i.generar(D1, D3));
        assertEquals("motivo;cancelaciones;porcentaje\n"
                + "Enfermedad;2;50.00\n"
                + "\"Otro; \"\"raro\"\"\";1;25.00\n"
                + "Trabajo;1;25.00\n"
                + "TOTAL;4;100.00\n", csv);
    }

    @Test
    void exportaCsvVacio() {
        InformeCancelaciones i = informe();
        assertEquals("motivo;cancelaciones;porcentaje\nTOTAL;0;0.00\n", i.exportarCsv(i.generar(D1, D3)));
    }

    @Test
    void exportarInformeNulo() {
        assertThrows(IllegalArgumentException.class, () -> informe().exportarCsv(null));
    }

    @Test
    void cancelacionInvalida() {
        assertThrows(IllegalArgumentException.class, () -> new Cancelacion(" ", D1, "m", "p"));
        assertThrows(IllegalArgumentException.class, () -> new Cancelacion(null, D1, "m", "p"));
        assertThrows(IllegalArgumentException.class, () -> new Cancelacion("i", null, "m", "p"));
        assertThrows(IllegalArgumentException.class, () -> new Cancelacion("i", D1, null, "p"));
        assertThrows(IllegalArgumentException.class, () -> new Cancelacion("i", D1, "m", " "));
    }
}
