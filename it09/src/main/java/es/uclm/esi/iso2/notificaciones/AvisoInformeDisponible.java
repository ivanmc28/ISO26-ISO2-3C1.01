package es.uclm.esi.iso2.notificaciones;

import java.time.Instant;
import java.util.Objects;

public record AvisoInformeDisponible(long idSolicitud, Instant fechaDisponible) {

    public AvisoInformeDisponible {
        if (idSolicitud <= 0) {
            throw new IllegalArgumentException("El identificador de solicitud debe ser positivo");
        }
        Objects.requireNonNull(fechaDisponible, "fechaDisponible");
    }
}
