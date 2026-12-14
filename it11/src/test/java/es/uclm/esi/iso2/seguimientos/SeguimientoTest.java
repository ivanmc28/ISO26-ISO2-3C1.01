
package es.uclm.esi.iso2.seguimientos;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;

import org.junit.jupiter.api.Test;

class SeguimientoTest {

    @Test
    void seguimientoConDosRevisiones() {

        String dni = "12345678Z";

        LocalDate revision1 = LocalDate.of(2026, 6, 15);
        LocalDate revision2 = LocalDate.of(2026, 12, 15);

        Seguimiento seguimiento = new Seguimiento(
                dni,
                "Resonancia",
                Period.ofMonths(6),
                revision1,
                List.of(revision1, revision2)
        );

        assertEquals(dni, seguimiento.dniPaciente());
        assertEquals(2, seguimiento.revisiones().size());
        assertTrue(seguimiento.revisiones().contains(revision1));
        assertTrue(seguimiento.revisiones().contains(revision2));
        assertEquals(Period.ofMonths(6), seguimiento.periodicidad());
        assertEquals(revision1, seguimiento.proximaFecha());
        assertThrows(UnsupportedOperationException.class, () -> seguimiento.revisiones().clear());
    }
}
