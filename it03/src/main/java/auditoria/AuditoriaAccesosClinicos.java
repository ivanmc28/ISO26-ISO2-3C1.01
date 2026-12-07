package auditoria;

import java.time.Instant;
import java.util.List;

/**
 * Contrato de auditoría de solo inserción para registrar y consultar accesos a datos clínicos.
 */
public interface AuditoriaAccesosClinicos {

    RegistroAccesoClinico registrarAcceso(
            String idUsuario,
            String idPaciente,
            String tipoDatoClinico,
            String motivoAcceso,
            boolean autorizado);

    List<RegistroAccesoClinico> obtenerTodos();

    List<RegistroAccesoClinico> consultarPorPaciente(String idPaciente);

    List<RegistroAccesoClinico> consultarPorUsuario(String idUsuario);

    List<RegistroAccesoClinico> consultar(
            String idPaciente,
            String idUsuario,
            Instant desde,
            Instant hasta);
}
