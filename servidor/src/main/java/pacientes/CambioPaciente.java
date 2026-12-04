package pacientes;

import java.time.Instant;

public record CambioPaciente(String dniAnterior, String dniNuevo, String idUsuario, Instant fechaHora) {
}
