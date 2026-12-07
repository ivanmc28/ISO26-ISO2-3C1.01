package auditoria;

import es.uclm.esi.iso2.integracion.hce.EntradaHistorial;
import es.uclm.esi.iso2.integracion.hce.ServicioHce;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.util.List;
import java.util.Objects;

/**
 * Decorador de {@link ServicioHce} que garantiza el registro automático de cada acceso
 * (autorizado o denegado) a la Historia Clínica Electrónica de un paciente.
 */
public class HceAuditada implements ServicioHce {

    private static final String TIPO_DATO_HCE = "HISTORIAL_HCE";

    private final ServicioHce delegado;
    private final AuditoriaAccesosClinicos auditoria;

    public HceAuditada(ServicioHce delegado, AuditoriaAccesosClinicos auditoria) {
        this.delegado = Objects.requireNonNull(delegado, "El servicio HCE delegado es obligatorio");
        this.auditoria = Objects.requireNonNull(auditoria, "El servicio de auditoría es obligatorio");
    }

    @Override
    public List<EntradaHistorial> consultarHistorial(UsuarioAutenticado solicitante, String idPaciente) {
        try {
            List<EntradaHistorial> historial = delegado.consultarHistorial(solicitante, idPaciente);
            auditoria.registrarAcceso(
                    solicitante.id(),
                    idPaciente,
                    TIPO_DATO_HCE,
                    "Consulta de historia clínica",
                    true);
            return historial;
        } catch (AccesoDenegadoException error) {
            if (solicitante != null && idPaciente != null && !idPaciente.isBlank()) {
                auditoria.registrarAcceso(
                        solicitante.id(),
                        idPaciente,
                        TIPO_DATO_HCE,
                        "Acceso denegado: " + error.getMessage(),
                        false);
            }
            throw error;
        }
    }
}
