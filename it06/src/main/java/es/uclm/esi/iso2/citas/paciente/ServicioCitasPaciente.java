package es.uclm.esi.iso2.citas.paciente;

import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.util.List;

/** Contrato de las operaciones del paciente sobre sus citas (CU01 a CU04). */
public interface ServicioCitasPaciente {
    /** CU01: citas futuras del paciente, ordenadas por fecha. */
    List<CitaPaciente> consultar(UsuarioAutenticado paciente);

    /** CU02. */
    void confirmar(UsuarioAutenticado paciente, long idSolicitud);

    /** CU03. */
    void solicitarCambio(UsuarioAutenticado paciente, long idSolicitud, String motivo);

    /** CU04. */
    void solicitarCancelacion(UsuarioAutenticado paciente, long idSolicitud, String motivo);
}
