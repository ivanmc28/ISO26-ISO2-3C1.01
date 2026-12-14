package es.uclm.esi.iso2.solicitudes;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Objects;

public class SolicitudPrueba {
    private final long id;
    private final String idMedico;
    private final String dniPaciente;
    private final String tipoPrueba;
    private final String indicacionClinica;
    private final String justificacion;
    private volatile Prioridad prioridad;
    private volatile EstadoSolicitud estado;
    private final LocalDateTime fecha;
    private volatile Instant fechaRealizacion;

    public SolicitudPrueba(long id, String idMedico, String dniPaciente, String tipoPrueba,
            String indicacionClinica, String justificacion, Prioridad prioridad, EstadoSolicitud estado,
            LocalDateTime fecha) {
        this.id = id;
        this.idMedico = idMedico;
        this.dniPaciente = dniPaciente;
        this.tipoPrueba = tipoPrueba;
        this.indicacionClinica = indicacionClinica;
        this.justificacion = justificacion;
        this.prioridad = prioridad;
        this.estado = estado;
        this.fecha = fecha;
    }

    public long getId() {
        return id;
    }

    /** Identificador del médico que la solicitó, o {@code null} si no tiene médico asignado. */
    public String getIdMedico() {
        return idMedico;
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

    void cambiarPrioridad(Prioridad nueva) {
        this.prioridad = nueva;
    }

    public EstadoSolicitud getEstado() {
        return estado;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }

    /** Instante en que se realizó la prueba, o {@code null} si todavía no se ha realizado. */
    public Instant getFechaRealizacion() {
        return fechaRealizacion;
    }

    void cambiarEstado(EstadoSolicitud nuevo) {
        this.estado = nuevo;
    }

    void registrarRealizacion(Instant instante) {
        Objects.requireNonNull(instante);
        if (estado == EstadoSolicitud.PENDIENTE) {
            throw new IllegalStateException("La prueba carece de cita vigente");
        }
        if (estado != EstadoSolicitud.CITADA) {
            throw new IllegalStateException("La prueba ya está realizada");
        }
        // La fecha se fija antes que el estado para que nadie vea REALIZADA sin fecha.
        this.fechaRealizacion = instante;
        this.estado = EstadoSolicitud.REALIZADA;
    }
}
