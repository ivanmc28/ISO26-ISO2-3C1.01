package es.uclm.esi.iso2.integracion.hce;

import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.util.List;

public interface ServicioHce {
    /** Médicos: cualquier paciente. Pacientes: solo el suyo. Resto: acceso denegado. */
    List<EntradaHistorial> consultarHistorial(UsuarioAutenticado solicitante, String idPaciente);
}