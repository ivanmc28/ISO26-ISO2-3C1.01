package es.uclm.esi.iso2.integracion.admision;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class AdmisionSimulada implements ServicioAdmision {
    private final Map<String, DatosPaciente> pacientes = new HashMap<>();

    private void comprobar(UsuarioAutenticado u) {
        if (u == null || (u.rol() != Rol.ADMINISTRATIVO && u.rol() != Rol.ADMINISTRADOR)) {
            throw new AccesoDenegadoException("Sin permiso sobre admisión");
        }
    }

    @Override
    public Optional<DatosPaciente> buscar(UsuarioAutenticado solicitante, String idPaciente) {
        comprobar(solicitante);
        if (idPaciente == null || idPaciente.isBlank()) {
            throw new IllegalArgumentException("Identificador de paciente vacío");
        }
        return Optional.ofNullable(pacientes.get(idPaciente));
    }

    @Override
    public void registrar(UsuarioAutenticado solicitante, DatosPaciente paciente) {
        comprobar(solicitante);
        if (paciente == null) {
            throw new IllegalArgumentException("Paciente nulo");
        }
        pacientes.put(paciente.id(), paciente);
    }
}