
package es.uclm.esi.iso2.seguimientos;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;

public record Seguimiento(
        String dniPaciente,
        String tipoPrueba,
        Period periodicidad,
        LocalDate proximaFecha,
        List<LocalDate> revisiones
) {
    public Seguimiento {
        revisiones = List.copyOf(revisiones);
    }
}
