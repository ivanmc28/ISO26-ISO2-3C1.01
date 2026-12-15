package es.uclm.esi.iso2.agendas.listaespera;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

public record EntradaEspera(String idPaciente, String idPrueba, Prioridad prioridad, LocalDate fechaSolicitud) {
    public EntradaEspera {
        Objects.requireNonNull(idPaciente, "idPaciente");
        Objects.requireNonNull(idPrueba, "idPrueba");
        Objects.requireNonNull(prioridad, "prioridad");
        Objects.requireNonNull(fechaSolicitud, "fechaSolicitud");
    }

    /** Días naturales desde la fecha de solicitud hasta la fecha de consulta (CU27). */
    public long diasEspera(LocalDate fechaConsulta) {
        if (fechaConsulta == null) {
            throw new IllegalArgumentException("Fecha de consulta nula");
        }
        if (fechaConsulta.isBefore(fechaSolicitud)) {
            throw new IllegalArgumentException("La fecha de consulta es anterior a la solicitud");
        }
        return ChronoUnit.DAYS.between(fechaSolicitud, fechaConsulta);
    }
}
