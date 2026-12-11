package es.uclm.esi.iso2.solicitudes;

import java.time.LocalDate;
import java.util.Objects;

/** Seguimiento que sigue activo junto con la fecha de su próxima revisión, obtenidos en una sola consulta. */
public record SeguimientoActivo(Seguimiento seguimiento, LocalDate proximaRevision) {
    public SeguimientoActivo {
        Objects.requireNonNull(seguimiento);
        Objects.requireNonNull(proximaRevision);
    }
}
