package es.uclm.esi.iso2.informes.incidencias;

import es.uclm.esi.iso2.informes.AccesoAsistencial;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * CU18: el médico registra las incidencias ocurridas durante la realización de una prueba y las
 * consulta después desde ella. Solo accede a pruebas de pacientes con los que tiene relación
 * asistencial. Si una operación se rechaza, el registro de incidencias no cambia.
 */
public final class ServicioIncidencias {
    private final ServicioSso sso;
    private final AccesoAsistencial accesoAsistencial;
    private final SolicitudPruebas solicitudes;
    private final IncidenciasEnMemoria incidencias;

    public ServicioIncidencias(ServicioSso sso, AccesoAsistencial accesoAsistencial,
            SolicitudPruebas solicitudes, IncidenciasEnMemoria incidencias) {
        this.sso = Objects.requireNonNull(sso);
        this.accesoAsistencial = Objects.requireNonNull(accesoAsistencial);
        this.solicitudes = Objects.requireNonNull(solicitudes);
        this.incidencias = Objects.requireNonNull(incidencias);
    }

    /**
     * Añade una incidencia a la prueba y la devuelve. El autor es el médico de la sesión. Se
     * admite en {@code CITADA}, {@code REALIZADA} y {@code CON_INFORME}, y la prueba conserva su
     * estado. La descripción se guarda tal cual.
     */
    public synchronized IncidenciaPrueba registrar(String token, long idSolicitud, String descripcion) {
        UsuarioAutenticado medico = autenticarMedico(token);
        exigirIdPositivo(idSolicitud);
        if (descripcion == null || descripcion.isBlank()) {
            throw new IllegalArgumentException("La descripción de la incidencia es obligatoria");
        }
        SolicitudPrueba solicitud = obtenerSolicitudAutorizada(medico, idSolicitud);
        if (solicitud.getEstado() == EstadoSolicitud.PENDIENTE) {
            throw new IllegalStateException("No se pueden registrar incidencias de una prueba pendiente");
        }

        IncidenciaPrueba incidencia = new IncidenciaPrueba(idSolicitud, descripcion, medico.id());
        incidencias.guardar(incidencia);
        return incidencia;
    }

    /** Lista inmutable con las incidencias de la prueba en orden de registro; vacía si no hay. */
    public synchronized List<IncidenciaPrueba> consultar(String token, long idSolicitud) {
        UsuarioAutenticado medico = autenticarMedico(token);
        exigirIdPositivo(idSolicitud);
        obtenerSolicitudAutorizada(medico, idSolicitud);
        return incidencias.listarPorSolicitud(idSolicitud);
    }

    private UsuarioAutenticado autenticarMedico(String token) {
        UsuarioAutenticado usuario = sso.autenticar(token);
        if (usuario.rol() != Rol.MEDICO) {
            throw new AccesoDenegadoException("Solo un médico puede gestionar las incidencias de una prueba");
        }
        return usuario;
    }

    private static void exigirIdPositivo(long idSolicitud) {
        if (idSolicitud <= 0) {
            throw new IllegalArgumentException("El identificador de la solicitud debe ser positivo");
        }
    }

    private SolicitudPrueba obtenerSolicitudAutorizada(UsuarioAutenticado medico, long idSolicitud) {
        SolicitudPrueba solicitud = solicitudes.buscarPorId(idSolicitud);
        if (solicitud == null) {
            throw new NoSuchElementException("Solicitud inexistente");
        }
        if (!accesoAsistencial.tieneAcceso(medico.id(), solicitud.getDniPaciente())) {
            throw new AccesoDenegadoException("El médico no tiene relación asistencial con el paciente");
        }
        return solicitud;
    }
}
