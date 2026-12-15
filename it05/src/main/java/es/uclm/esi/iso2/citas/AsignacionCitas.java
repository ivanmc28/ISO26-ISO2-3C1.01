package es.uclm.esi.iso2.citas;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.comun.Permisos;
import es.uclm.esi.iso2.agendas.consulta.HuecosLibres;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.agendas.jornadas.ServicioJornadas;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import pacientes.RegistroPacientes;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;

public class AsignacionCitas {

    private final RegistroPacientes pacientes;
    private final SolicitudPruebas solicitudes;
    private final ServicioJornadas jornadas;
    private final HuecosLibres huecosLibres;
    private final RegistroCitasEnMemoria citas;
    private final VinculosEspera vinculosEspera;
    private final BiConsumer<Hueco, String> comprobarTipo;

    public AsignacionCitas(
            RegistroPacientes pacientes,
            SolicitudPruebas solicitudes,
            ServicioJornadas jornadas,
            HuecosLibres huecosLibres,
            RegistroCitasEnMemoria citas) {
        this(pacientes, solicitudes, jornadas, huecosLibres, citas, null);
    }

    public AsignacionCitas(
            RegistroPacientes pacientes,
            SolicitudPruebas solicitudes,
            ServicioJornadas jornadas,
            HuecosLibres huecosLibres,
            RegistroCitasEnMemoria citas,
            VinculosEspera vinculosEspera) {
        this(pacientes, solicitudes, jornadas, huecosLibres, citas, vinculosEspera, (hueco, tipo) -> {});
    }

    AsignacionCitas(RegistroPacientes pacientes, SolicitudPruebas solicitudes, ServicioJornadas jornadas,
            HuecosLibres huecosLibres, RegistroCitasEnMemoria citas, VinculosEspera vinculosEspera,
            BiConsumer<Hueco, String> comprobarTipo) {
        this.comprobarTipo = comprobarTipo;
        this.pacientes = Objects.requireNonNull(pacientes);
        this.solicitudes = Objects.requireNonNull(solicitudes);
        this.jornadas = Objects.requireNonNull(jornadas);
        this.huecosLibres = new HuecosLibresConCitas(Objects.requireNonNull(huecosLibres), Objects.requireNonNull(citas));
        this.citas = Objects.requireNonNull(citas);
        this.vinculosEspera = vinculosEspera;
    }

    public Cita asignarDesdeEspera(
            UsuarioAutenticado solicitante,
            long idSolicitud,
            Hueco hueco,
            VinculosEspera vinculos) {

        Objects.requireNonNull(vinculos, "vinculos");

        return vinculos.ejecutarRetirando(
                solicitante,
                idSolicitud,
                () -> asignarSinEspera(solicitante, idSolicitud, hueco));
    }
    public Cita asignar(
            UsuarioAutenticado solicitante,
            long idSolicitud,
            Hueco hueco) {

        if (vinculosEspera != null) {
            return vinculosEspera.ejecutarAsignacion(
                    solicitante, idSolicitud,
                    () -> asignarSinEspera(
                            solicitante, idSolicitud, hueco));
        }

        return asignarSinEspera(solicitante, idSolicitud, hueco);
    }

    private Cita asignarSinEspera(
            UsuarioAutenticado solicitante,
            long idSolicitud,
            Hueco hueco) {

        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        Objects.requireNonNull(hueco, "hueco");

        SolicitudPrueba solicitud = solicitudes.buscarPorId(idSolicitud);

        if (solicitud == null) {
            throw new IllegalArgumentException("Solicitud inexistente");
        }

        return pacientes.conPacienteAptoParaCita(
                solicitud.getDniPaciente(),
                () -> {
                    synchronized (citas) {
                        // La jornada se lee bajo el bloqueo del registro: CU26 no puede cambiarla
                        // entre esta lectura y el registro de la cita.
                        Jornada jornada = jornadas.consultar(
                                solicitante, hueco.idMedico(), hueco.fecha()
                        ).orElseThrow(() ->
                                new IllegalStateException("Jornada inexistente"));
                        comprobarTipo.accept(hueco, solicitud.getTipoPrueba());
                        List<Hueco> disponibles = huecosLibres.huecosLibres(
                                hueco.idMedico(), hueco.fecha());
                        return citas.asignarDesdeSolicitud(
                                solicitudes, idSolicitud, hueco, jornada, disponibles);
                    }
                }
        );
    }
}
