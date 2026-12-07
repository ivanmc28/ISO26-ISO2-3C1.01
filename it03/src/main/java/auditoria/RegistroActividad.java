package auditoria;

import java.time.LocalDateTime;
import java.util.Objects;

public record RegistroActividad(String usuario, String accion, LocalDateTime fechaHora) {

    public RegistroActividad {
        if (usuario == null || usuario.isBlank()) {
            throw new IllegalArgumentException("El usuario es obligatorio");
        }
        if (accion == null || accion.isBlank()) {
            throw new IllegalArgumentException("La acción es obligatoria");
        }
        Objects.requireNonNull(fechaHora, "La fecha y hora son obligatorias");
        usuario = usuario.strip();
        accion = accion.strip();
    }
}