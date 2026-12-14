package es.uclm.esi.iso2.citas.paciente;

import java.time.LocalDate;
import java.time.LocalTime;

/** DTO con lo que el paciente ve de una de sus citas. */
public record CitaPaciente(long idSolicitud, String tipoPrueba, LocalDate fecha, LocalTime inicio,
        boolean confirmada, boolean cambioSolicitado, boolean cancelacionSolicitada) {
}
