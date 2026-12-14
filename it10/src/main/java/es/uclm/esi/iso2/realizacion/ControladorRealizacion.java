package es.uclm.esi.iso2.realizacion;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import java.util.Objects;

public final class ControladorRealizacion {
    private final ServicioSso sso;
    private final RegistroRealizacion realizaciones;

    public ControladorRealizacion(ServicioSso sso, RegistroRealizacion realizaciones) {
        this.sso = Objects.requireNonNull(sso);
        this.realizaciones = Objects.requireNonNull(realizaciones);
    }

    public SolicitudPrueba registrarRealizacion(String token, long idSolicitud) {
        if (sso.autenticar(token).rol() != Rol.MEDICO) {
            throw new AccesoDenegadoException("Solo un médico puede registrar la realización de una prueba");
        }
        return realizaciones.registrarRealizacion(idSolicitud);
    }
}
