package es.uclm.esi.iso2.paciente;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import java.util.Objects;
import java.util.function.Function;

/** Resuelve el DNI desde la sesión SSO con la asociación de identidades del servidor. */
public record IdentidadPaciente(ServicioSso sso, Function<String, String> dniPorIdentidad) {
    public IdentidadPaciente {
        Objects.requireNonNull(sso);
        Objects.requireNonNull(dniPorIdentidad);
    }

    public String dniAutenticado(String token) {
        var usuario = sso.autenticar(token);
        if (usuario.rol() != Rol.PACIENTE) {
            throw new AccesoDenegadoException("Solo el paciente puede consultar sus propios datos");
        }
        String dni = dniPorIdentidad.apply(usuario.id());
        if (dni == null || dni.isBlank()) {
            throw new AccesoDenegadoException("El usuario no está asociado a un paciente");
        }
        return dni;
    }
}
