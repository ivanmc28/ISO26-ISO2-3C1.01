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

    public ServiciosCitas(
            RegistroPacientes pacientes,
            SolicitudPruebas solicitudes,
            ServicioJornadas jornadas,
            HuecosLibres huecosBase) {

        Objects.requireNonNull(pacientes);
        Objects.requireNonNull(solicitudes);
        Objects.requireNonNull(jornadas);
        Objects.requireNonNull(huecosBase);

        this.registro = new RegistroCitasEnMemoria();

        HuecosLibres huecosDisponibles =
                new HuecosLibresConCitas(huecosBase, registro);

        this.asignacion = new AsignacionCitas(
                pacientes, solicitudes, jornadas,
                huecosBase, registro);

        this.consulta = new ConsultaAgendasImpl(
                jornadas, huecosDisponibles);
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