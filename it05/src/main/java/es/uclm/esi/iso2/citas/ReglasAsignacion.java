package es.uclm.esi.iso2.citas;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import java.util.List;
import java.util.Objects;

public final class ReglasAsignacion {

    private ReglasAsignacion() {
    }

    public static void comprobar(
            SolicitudPrueba solicitud,
            Hueco hueco,
            Jornada jornada,
            List<Hueco> huecosDisponibles,
            List<Cita> citasExistentes) {

        Objects.requireNonNull(solicitud, "solicitud");
        Objects.requireNonNull(hueco, "hueco");
        Objects.requireNonNull(jornada, "jornada");
        Objects.requireNonNull(huecosDisponibles, "huecosDisponibles");
        Objects.requireNonNull(citasExistentes, "citasExistentes");

        if (solicitud.getEstado() != EstadoSolicitud.PENDIENTE) {
            throw new IllegalStateException("La solicitud no esta pendiente");
        }

        comprobarDestino(hueco, jornada, huecosDisponibles, citasExistentes);
    }

    static void comprobarDestino(Hueco hueco, Jornada jornada,
            List<Hueco> huecosDisponibles, List<Cita> citasExistentes) {
        if (!ValidadorHuecos.dentroDeJornada(hueco, jornada)) {
            throw new IllegalArgumentException("Hueco fuera de la jornada");
        }

        if (!huecosDisponibles.contains(hueco)) {
            throw new IllegalStateException("El hueco no esta disponible");
        }

        for (Cita cita : citasExistentes) {
            if (cita.hueco().id().equals(hueco.id())
                    || ValidadorHuecos.seSolapan(cita.hueco(), hueco)) {
                throw new IllegalStateException("El hueco esta ocupado o solapado");
            }
        }
    }
}
