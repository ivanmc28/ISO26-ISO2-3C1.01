package es.uclm.esi.iso2.citas.paciente;

/** Solicitud del paciente pendiente de que Admisión la tramite (CU03 y CU04). */
public record Peticion(long idSolicitud, String dniPaciente, Tipo tipo, String motivo) {
    public enum Tipo { CAMBIO, CANCELACION }
}
