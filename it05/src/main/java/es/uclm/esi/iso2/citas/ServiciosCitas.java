package es.uclm.esi.iso2.citas;

import es.uclm.esi.iso2.agendas.consulta.ConsultaAgendasImpl;
import es.uclm.esi.iso2.agendas.consulta.HuecosLibres;
import es.uclm.esi.iso2.agendas.consulta.ServicioConsultaAgendas;
import es.uclm.esi.iso2.agendas.jornadas.ServicioJornadas;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import pacientes.RegistroPacientes;
import java.util.Objects;

public final class ServiciosCitas {

    private final RegistroCitasEnMemoria registro;
    private final AsignacionCitas asignacion;
    private final ServicioConsultaAgendas consulta;
    private final VinculosEspera vinculosEspera;

    public ServiciosCitas(
            RegistroPacientes pacientes,
            SolicitudPruebas solicitudes,
            ServicioJornadas jornadas,
            HuecosLibres huecosBase) {
        this(pacientes, solicitudes, jornadas, huecosBase, null);
    }

    private ServiciosCitas(
            RegistroPacientes pacientes,
            SolicitudPruebas solicitudes,
            ServicioJornadas jornadas,
            HuecosLibres huecosBase,
            VinculosEspera vinculosEspera) {

        Objects.requireNonNull(pacientes);
        Objects.requireNonNull(solicitudes);
        Objects.requireNonNull(jornadas);
        Objects.requireNonNull(huecosBase);

        this.registro = new RegistroCitasEnMemoria();
        this.vinculosEspera = vinculosEspera;

        HuecosLibres huecosDisponibles =
                new HuecosLibresConCitas(huecosBase, registro);

        this.asignacion = new AsignacionCitas(
                pacientes, solicitudes, jornadas,
                huecosBase, registro, vinculosEspera);

        this.consulta = new ConsultaAgendasImpl(
                jornadas, huecosDisponibles);
    }

    public static ServiciosCitas conListaEspera(
            RegistroPacientes pacientes,
            SolicitudPruebas solicitudes,
            ServicioJornadas jornadas,
            HuecosLibres huecosBase,
            es.uclm.esi.iso2.integracion.admision.ServicioAdmision admision,
            es.uclm.esi.iso2.agendas.listaespera.ServicioListaEspera lista) {

        VinculosEspera vinculos =
                new VinculosEspera(solicitudes, admision, lista);

        return new ServiciosCitas(
                pacientes, solicitudes, jornadas, huecosBase, vinculos);
    }

    public VinculosEspera vinculosEspera() {
        if (vinculosEspera == null) {
            throw new IllegalStateException(
                    "El servicio no tiene lista de espera configurada");
        }
        return vinculosEspera;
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