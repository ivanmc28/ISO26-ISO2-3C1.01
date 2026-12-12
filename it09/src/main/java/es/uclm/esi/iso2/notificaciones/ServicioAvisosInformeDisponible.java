package es.uclm.esi.iso2.notificaciones;

import es.uclm.esi.iso2.informes.InformePrueba;
import es.uclm.esi.iso2.informes.ServicioInformes;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

public final class ServicioAvisosInformeDisponible {

    private final ServicioSso sso;
    private final ServicioInformes informes;
    private final SolicitudPruebas solicitudes;
    private final RegistroAvisosInformeDisponible registro;
    private final Function<String, String> dniPorIdentidad;

    public ServicioAvisosInformeDisponible(
            ServicioSso sso,
            ServicioInformes informes,
            SolicitudPruebas solicitudes,
            RegistroAvisosInformeDisponible registro,
            Function<String, String> dniPorIdentidad) {
        this.sso = Objects.requireNonNull(sso, "sso");
        this.informes = Objects.requireNonNull(informes, "informes");
        this.solicitudes = Objects.requireNonNull(solicitudes, "solicitudes");
        this.registro = Objects.requireNonNull(registro, "registro");
        this.dniPorIdentidad = Objects.requireNonNull(dniPorIdentidad, "dniPorIdentidad");
    }

    public synchronized AvisoInformeDisponible finalizarYNotificar(String token, long idSolicitud) {
        InformePrueba informe = informes.buscarInformeFinalizado(token, idSolicitud)
                .orElseGet(() -> informes.finalizarInforme(token, idSolicitud));
        if (informe.estado() != InformePrueba.Estado.FINALIZADO) {
            throw new IllegalStateException("Solo se puede notificar un informe finalizado");
        }

        SolicitudPrueba solicitud = solicitudes.buscarPorId(idSolicitud);
        if (solicitud == null || solicitud.getEstado() != EstadoSolicitud.CON_INFORME) {
            throw new IllegalStateException("La solicitud no está vinculada a un informe finalizado");
        }

        AvisoInformeDisponible aviso = new AvisoInformeDisponible(
                idSolicitud, informe.fechaFinalizacion());
        return registro.registrarSiNuevo(solicitud.getDniPaciente(), aviso);
    }

    public List<AvisoInformeDisponible> avisosDelPaciente(String token) {
        UsuarioAutenticado usuario = sso.autenticar(token);
        if (usuario.rol() != Rol.PACIENTE) {
            throw new AccesoDenegadoException("Solo un paciente puede consultar sus avisos");
        }

        String dni = dniPorIdentidad.apply(usuario.id());
        if (dni == null || dni.isBlank()) {
            throw new AccesoDenegadoException("El usuario no está asociado a un paciente");
        }
        return registro.dePaciente(dni);
    }
}
