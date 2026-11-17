package es.uclm.esi.iso2.integracion.admision;

import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.util.Optional;

public interface ServicioAdmision {
    /** Solo personal administrativo o administradores. */
    Optional<DatosPaciente> buscar(UsuarioAutenticado solicitante, String idPaciente);

    void registrar(UsuarioAutenticado solicitante, DatosPaciente paciente);
}