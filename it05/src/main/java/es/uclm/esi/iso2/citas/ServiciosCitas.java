package es.uclm.esi.iso2.citas;

import es.uclm.esi.iso2.agendas.consulta.ConsultaAgendasImpl;
import es.uclm.esi.iso2.agendas.consulta.HuecosLibres;
import es.uclm.esi.iso2.agendas.consulta.ServicioConsultaAgendas;
import es.uclm.esi.iso2.agendas.jornadas.ServicioJornadas;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import pacientes.RegistroPacientes;
import java.util.List;
import java.util.Objects;
import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.comun.Permisos;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;

public final class ServiciosCitas {

    public record SolicitudPendiente(long id, String dniPaciente, String tipoPrueba, Prioridad prioridad) { }

    private final ServicioJornadas jornadas;
    private final GestionHuecos gestionHuecos;
    private final SolicitudPruebas solicitudes;
    private final RegistroCitasEnMemoria registro;
    private final AsignacionCitas asignacion;
    private final ServicioConsultaAgendas consulta;
    private final VinculosEspera vinculosEspera;

    public ServiciosCitas(
            RegistroPacientes pacientes,
            SolicitudPruebas solicitudes,
            ServicioJornadas jornadas,
            HuecosLibres huecosBase) {
        this(pacientes, solicitudes, jornadas, huecosBase, new RegistroCitasEnMemoria(), null);
    }

    /**
     * Usa un registro de citas creado fuera para que las jornadas lo consulten (CU26, D-020):
     * {@code new JornadasEnMemoria(registro)}.
     */
    public ServiciosCitas(
            RegistroPacientes pacientes,
            SolicitudPruebas solicitudes,
            ServicioJornadas jornadas,
            HuecosLibres huecosBase,
            RegistroCitasEnMemoria registro) {
        this(pacientes, solicitudes, jornadas, huecosBase, registro, null);
    }

    private ServiciosCitas(
            RegistroPacientes pacientes,
            SolicitudPruebas solicitudes,
            ServicioJornadas jornadas,
            HuecosLibres huecosBase,
            RegistroCitasEnMemoria registro,
            VinculosEspera vinculosEspera) {

        Objects.requireNonNull(pacientes);
        Objects.requireNonNull(solicitudes);
        Objects.requireNonNull(jornadas);
        Objects.requireNonNull(huecosBase);
        Objects.requireNonNull(registro, "registro");

        this.jornadas = jornadas;

        this.solicitudes = solicitudes;
        this.registro = registro;
        this.gestionHuecos = new GestionHuecos(jornadas, registro, huecosBase);
        this.vinculosEspera = vinculosEspera;

        this.asignacion = new AsignacionCitas(
                pacientes, solicitudes, jornadas,
                gestionHuecos::sinBloqueos, registro, vinculosEspera, gestionHuecos::comprobarTipo);

        this.consulta = new ConsultaAgendasImpl(jornadas, gestionHuecos);
    }

    public static ServiciosCitas conListaEspera(
            RegistroPacientes pacientes,
            SolicitudPruebas solicitudes,
            ServicioJornadas jornadas,
            HuecosLibres huecosBase,
            es.uclm.esi.iso2.integracion.admision.ServicioAdmision admision,
            es.uclm.esi.iso2.agendas.listaespera.ServicioListaEspera lista) {

        return conListaEspera(pacientes, solicitudes, jornadas, huecosBase, admision, lista,
                new RegistroCitasEnMemoria());
    }

    /** Como el anterior, con un registro de citas compartido con las jornadas (CU26, D-020). */
    public static ServiciosCitas conListaEspera(
            RegistroPacientes pacientes,
            SolicitudPruebas solicitudes,
            ServicioJornadas jornadas,
            HuecosLibres huecosBase,
            es.uclm.esi.iso2.integracion.admision.ServicioAdmision admision,
            es.uclm.esi.iso2.agendas.listaespera.ServicioListaEspera lista,
            RegistroCitasEnMemoria registro) {

        VinculosEspera vinculos =
                new VinculosEspera(solicitudes, admision, lista);

        return new ServiciosCitas(
                pacientes, solicitudes, jornadas, huecosBase, registro, vinculos);
    }

    public VinculosEspera vinculosEspera() {
        if (vinculosEspera == null) {
            throw new IllegalStateException(
                    "El servicio no tiene lista de espera configurada");
        }
        return vinculosEspera;
    }

    public void cambiarPrioridad(UsuarioAutenticado usuario, long idSolicitud, Prioridad prioridad) {
        vinculosEspera().cambiarPrioridad(usuario, idSolicitud, prioridad);
    }

    public List<SolicitudPendiente> consultarPrioridades(UsuarioAutenticado usuario) {
        Permisos.exigir(usuario, Rol.ADMINISTRATIVO);
        synchronized (solicitudes) {
            return solicitudes.listar().stream().filter(s -> s.getEstado() == EstadoSolicitud.PENDIENTE)
                    .map(s -> new SolicitudPendiente(s.getId(), s.getDniPaciente(), s.getTipoPrueba(), s.getPrioridad()))
                    .toList();
        }
    }

    public Cita reprogramar(UsuarioAutenticado usuario, long idSolicitud, Hueco destino) {
        Permisos.exigir(usuario, Rol.ADMINISTRATIVO);
        Objects.requireNonNull(destino, "destino");
        synchronized (registro) {
            var jornada = jornadas.consultar(usuario, destino.idMedico(), destino.fecha())
                    .orElseThrow(() -> new IllegalStateException("Jornada inexistente"));
            synchronized (solicitudes) {
                var actual = solicitudes.buscarPorId(idSolicitud);
                if (actual == null || actual.getEstado() != EstadoSolicitud.CITADA) {
                    throw new IllegalStateException("La solicitud no tiene una cita vigente");
                }
                gestionHuecos.comprobarTipo(destino, actual.getTipoPrueba());
                return registro.reprogramar(idSolicitud, destino, jornada,
                        gestionHuecos.sinBloqueos(destino.idMedico(), destino.fecha()));
            }
        }
    }

    public void cancelar(UsuarioAutenticado usuario, long idSolicitud, String motivo) {
        Permisos.exigir(usuario, Rol.ADMINISTRATIVO);
        registro.cancelar(solicitudes, idSolicitud, motivo);
    }

    public GestionHuecos gestionHuecos() {
        return gestionHuecos;
    }

    public AsignacionCitas asignacion() {
        return asignacion;
    }

    public ServicioConsultaAgendas consulta() {
        return consulta;
    }

    public RegistroCitasEnMemoria registro() {
        return registro;
    }
}
