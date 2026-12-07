package auditoria;

import java.time.Instant;
import java.util.Locale;

/**
 * Registro inmutable de un acceso (autorizado o denegado) a datos clínicos de un paciente.
 */
public record RegistroAccesoClinico(
        long id,
        String idUsuario,
        String idPaciente,
        String tipoDatoClinico,
        String motivoAcceso,
        boolean autorizado,
        Instant fechaHora) {

    public RegistroAccesoClinico {
        if (id < 1) {
            throw new IllegalArgumentException("El identificador del registro debe ser positivo");
        }
        idUsuario = exigirTexto(idUsuario, "El identificador de usuario es obligatorio");
        idPaciente = exigirTexto(idPaciente, "El identificador del paciente es obligatorio")
                .toUpperCase(Locale.ROOT);
        tipoDatoClinico = exigirTexto(tipoDatoClinico, "El tipo de dato clínico es obligatorio")
                .toUpperCase(Locale.ROOT);
        motivoAcceso = exigirTexto(motivoAcceso, "El motivo del acceso es obligatorio");
        if (fechaHora == null) {
            throw new IllegalArgumentException("La fecha y hora son obligatorias");
        }
    }

    private static String exigirTexto(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(mensaje);
        }
        return valor.strip();
    }
}
