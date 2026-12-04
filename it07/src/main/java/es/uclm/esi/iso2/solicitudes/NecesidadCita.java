package es.uclm.esi.iso2.solicitudes;

import java.time.LocalDate;

public record NecesidadCita(long idSeguimiento, LocalDate fechaPrevista, SolicitudPrueba solicitud) {
}
