package es.uclm.esi.iso2.informes;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

public final class ServicioInformes {
    private final ServicioSso sso;
    private final AccesoAsistencial accesoAsistencial;
    private final SolicitudPruebas solicitudes;
    private final Clock reloj;
    private final Map<Long, InformePrueba> informes = new HashMap<>();

    public ServicioInformes(ServicioSso sso, AccesoAsistencial accesoAsistencial,
            SolicitudPruebas solicitudes) {
        this(sso, accesoAsistencial, solicitudes, Clock.systemUTC());
    }

    public ServicioInformes(ServicioSso sso, AccesoAsistencial accesoAsistencial,
            SolicitudPruebas solicitudes, Clock reloj) {
        this.sso = Objects.requireNonNull(sso);
        this.accesoAsistencial = Objects.requireNonNull(accesoAsistencial);
        this.solicitudes = Objects.requireNonNull(solicitudes);
        this.reloj = Objects.requireNonNull(reloj);
    }

    public synchronized InformePrueba guardarBorrador(String token, long idSolicitud, String contenido) {
        UsuarioAutenticado medico = autenticarMedico(token);
        SolicitudPrueba solicitud = obtenerSolicitudAutorizada(medico, idSolicitud);
        if (solicitud.getEstado() != EstadoSolicitud.REALIZADA) {
            throw new IllegalStateException("Solo se puede guardar un borrador de una prueba realizada");
        }

        Objects.requireNonNull(contenido, "El contenido del borrador es obligatorio");
        return informes.compute(idSolicitud, (id, anterior) ->
                new InformePrueba(id, contenido, anterior == null ? medico.id() : anterior.idAutor()));
    }

    public synchronized Optional<InformePrueba> buscarBorrador(String token, long idSolicitud) {
        return buscarInforme(token, idSolicitud, InformePrueba.Estado.BORRADOR);
    }

    public synchronized Optional<InformePrueba> buscarInformeFinalizado(String token, long idSolicitud) {
        return buscarInforme(token, idSolicitud, InformePrueba.Estado.FINALIZADO);
    }

    public synchronized InformePrueba finalizarInforme(String token, long idSolicitud) {
        UsuarioAutenticado medico = autenticarMedico(token);
        obtenerSolicitudAutorizada(medico, idSolicitud);
        InformePrueba borrador = informes.get(idSolicitud);
        if (borrador == null) {
            throw new IllegalStateException("La prueba no tiene un borrador de informe");
        }

        InformePrueba finalizado = borrador.finalizar(medico.id(), reloj.instant());
        // Las consultas de solicitudes deben esperar hasta que el informe también esté actualizado.
        synchronized (solicitudes) {
            solicitudes.marcarConInforme(idSolicitud);
            informes.put(idSolicitud, finalizado);
        }
        return finalizado;
    }

    private Optional<InformePrueba> buscarInforme(String token, long idSolicitud, InformePrueba.Estado estado) {
        UsuarioAutenticado medico = autenticarMedico(token);
        obtenerSolicitudAutorizada(medico, idSolicitud);
        return Optional.ofNullable(informes.get(idSolicitud))
                .filter(informe -> informe.estado() == estado);
    }

    private UsuarioAutenticado autenticarMedico(String token) {
        UsuarioAutenticado usuario = sso.autenticar(token);
        if (usuario.rol() != Rol.MEDICO) {
            throw new AccesoDenegadoException("Solo un médico puede acceder a los informes");
        }
        return usuario;
    }

    private SolicitudPrueba obtenerSolicitudAutorizada(UsuarioAutenticado medico, long idSolicitud) {
        if (idSolicitud <= 0) {
            throw new IllegalArgumentException("El identificador de la solicitud debe ser positivo");
        }
        SolicitudPrueba solicitud = solicitudes.buscarPorId(idSolicitud);
        if (solicitud == null) {
            throw new NoSuchElementException("Solicitud inexistente");
        }
        if (!accesoAsistencial.tieneAcceso(medico.id(), solicitud.getDniPaciente())) {
            throw new AccesoDenegadoException("El médico no tiene acceso asistencial al paciente");
        }
        return solicitud;
    }
}
