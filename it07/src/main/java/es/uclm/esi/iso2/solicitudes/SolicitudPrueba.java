package es.uclm.esi.iso2.solicitudes;

import java.time.LocalDateTime;

public class SolicitudPrueba {
    private final long id;
    private final String dniPaciente;
    private final String tipoPrueba;
    private final String indicacionClinica;
    private final String justificacion;
    private final Prioridad prioridad;
    private final EstadoSolicitud estado;
    private final LocalDateTime fecha;

    public SolicitudPrueba(long id, String dniPaciente, String tipoPrueba, String indicacionClinica,
            String justificacion, Prioridad prioridad, EstadoSolicitud estado, LocalDateTime fecha) {
        this.id = id;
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
}
