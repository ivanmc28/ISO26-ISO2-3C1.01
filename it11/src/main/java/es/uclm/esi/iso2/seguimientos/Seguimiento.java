
package es.uclm.esi.iso2.seguimientos;

import java.time.LocalDate;
import java.util.List;

public record Seguimiento(
        String dniPaciente,
        String tipoPrueba,
        int periodicidadMeses,
        LocalDate proximaFecha,
        List<LocalDate> revisiones
) {
}
