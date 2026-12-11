package es.uclm.esi.iso2.notificaciones;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

public record RecordatorioCita(
        long idSolicitud,
        String dniPaciente,
        LocalDate fecha,
        LocalTime hora,
        String prueba) {

    public RecordatorioCita {
        if (dniPaciente == null || dniPaciente.isBlank()) {
            throw new IllegalArgumentException("El DNI del paciente es obligatorio");
        }
        Objects.requireNonNull(fecha, "fecha");
        Objects.requireNonNull(hora, "hora");
        if (prueba == null || prueba.isBlank()) {
            throw new IllegalArgumentException("La prueba es obligatoria");
        }
    }
}
