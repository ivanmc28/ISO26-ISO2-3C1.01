package es.uclm.esi.iso2.informes;

import java.time.LocalDateTime;

/** Franja horaria de una agenda y si está ocupada. */
public record Franja(LocalDateTime inicio, boolean ocupada) {
    public Franja {
        if (inicio == null) {
            throw new IllegalArgumentException("El inicio de la franja es obligatorio");
        }
    }
}
