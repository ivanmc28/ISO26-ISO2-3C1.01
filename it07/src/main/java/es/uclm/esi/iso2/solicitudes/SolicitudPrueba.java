package es.uclm.esi.iso2.solicitudes;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Objects;

public class SolicitudPrueba {
    private final long id;
    private final String dniPaciente;
    private final String tipoPrueba;
    private final String indicacionClinica;
    private final String justificacion;
    private final Prioridad prioridad;
    private final EstadoSolicitud estado;
    private final LocalDateTime fecha;
    private final Instant fechaRealizacion;

    public SolicitudPrueba(long id, String dniPaciente, String tipoPrueba, String indicacionClinica,
            String justificacion, Prioridad prioridad, EstadoSolicitud estado, LocalDateTime fecha) {
        this(id, dniPaciente, tipoPrueba, indicacionClinica, justificacion, prioridad, estado, fecha, null);
    }

    SolicitudPrueba(long id, String dniPaciente, String tipoPrueba, String indicacionClinica,
            String justificacion, Prioridad prioridad, EstadoSolicitud estado, LocalDateTime fecha,
            Instant fechaRealizacion) {
        this.id = id;
        this.dniPaciente = dniPaciente;
        this.tipoPrueba = tipoPrueba;
        this.indicacionClinica = indicacionClinica;
        this.justificacion = justificacion;
        this.prioridad = prioridad;
        this.estado = estado;
        this.fecha = fecha;
        this.fechaRealizacion = fechaRealizacion;
    }

    SolicitudPrueba registrarRealizacion(Instant instante) {
        if (estado == EstadoSolicitud.PENDIENTE) {
            throw new IllegalStateException("La prueba carece de cita vigente");
        }
        if (estado != EstadoSolicitud.CITADA) {
            throw new IllegalStateException("La prueba ya está realizada");
        }
        return new SolicitudPrueba(id, dniPaciente, tipoPrueba, indicacionClinica, justificacion,
                prioridad, EstadoSolicitud.REALIZADA, fecha, Objects.requireNonNull(instante));
    }

    SolicitudPrueba marcarConInforme() {
        if (estado != EstadoSolicitud.REALIZADA) {
            throw new IllegalStateException("Solo una prueba realizada puede pasar a CON_INFORME");
        }
        return new SolicitudPrueba(id, dniPaciente, tipoPrueba, indicacionClinica, justificacion,
                prioridad, EstadoSolicitud.CON_INFORME, fecha, fechaRealizacion);
    }

    public long getId() {
        return id;
    }

    public String getDniPaciente() {
        return dniPaciente;
    }

    public String getTipoPrueba() {
        return tipoPrueba;
    }

    public String getIndicacionClinica() {
        return indicacionClinica;
    }

    public String getJustificacion() {
        return justificacion;
    }

    public Prioridad getPrioridad() {
        return prioridad;
    }

    public EstadoSolicitud getEstado() {
        return estado;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }

    public Instant getFechaRealizacion() {
        return fechaRealizacion;
    }
}
