package es.uclm.esi.iso2.solicitudes;

import java.time.LocalDate;
import java.time.Period;

public record Seguimiento(long id, String dniPaciente, String tipoPrueba, String indicacionClinica,
        String justificacion, Prioridad prioridad, LocalDate primeraRevision, Period periodicidad,
        int totalRevisiones) {

    /** Fecha de la revisión número {@code indice}, empezando en cero. */
    public LocalDate fechaRevision(int indice) {
        // Se calcula siempre desde la primera fecha para no desplazar los finales de mes.
        return primeraRevision.plus(periodicidad.multipliedBy(indice));
    }
}
