package es.uclm.esi.iso2.opiniones;

import java.time.LocalDateTime;

/** Incidencia o respuesta de encuesta enviada por un paciente. La puntuación solo existe en las encuestas. */
public record Envio(long id, String dniPaciente, Tipo tipo, Integer puntuacion, String texto, LocalDateTime fecha) {
    public enum Tipo { INCIDENCIA, ENCUESTA }
}
