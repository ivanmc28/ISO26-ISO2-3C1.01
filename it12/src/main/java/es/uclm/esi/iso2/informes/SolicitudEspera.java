package es.uclm.esi.iso2.informes;

import java.time.LocalDate;

/** Solicitud de una prueba; fechaCita es null mientras no tenga cita. */
public record SolicitudEspera(String id, String tipoPrueba, LocalDate fechaSolicitud, LocalDate fechaCita) {
    public SolicitudEspera {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("El id de la solicitud es obligatorio");
        }
        if (tipoPrueba == null || tipoPrueba.isBlank()) {
            throw new IllegalArgumentException("El tipo de prueba es obligatorio");
        }
        if (fechaSolicitud == null) {
            throw new IllegalArgumentException("La fecha de solicitud es obligatoria");
        }
        if (fechaCita != null && fechaCita.isBefore(fechaSolicitud)) {
            throw new IllegalArgumentException("La cita no puede ser anterior a la solicitud");
        }
    }

    /** Días de espera, o -1 si aún no tiene cita. */
    public long diasEspera() {
        return fechaCita == null ? -1 : java.time.temporal.ChronoUnit.DAYS.between(fechaSolicitud, fechaCita);
    }
}
