package es.uclm.esi.iso2.informes;

import java.time.LocalDate;

/** Cita cancelada: identificador, fecha de la cancelación, motivo y quién la cancela. */
public record Cancelacion(String id, LocalDate fecha, String motivo, String canceladaPor) {
    public Cancelacion {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("El id de la cancelación es obligatorio");
        }
        if (fecha == null) {
            throw new IllegalArgumentException("La fecha es obligatoria");
        }
        if (motivo == null || motivo.isBlank()) {
            throw new IllegalArgumentException("El motivo es obligatorio");
        }
        if (canceladaPor == null || canceladaPor.isBlank()) {
            throw new IllegalArgumentException("Quién cancela es obligatorio");
        }
    }
}
