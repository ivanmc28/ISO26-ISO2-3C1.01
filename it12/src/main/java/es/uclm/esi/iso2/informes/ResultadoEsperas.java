package es.uclm.esi.iso2.informes;

import java.time.LocalDate;

/** Resultado del informe: tiempos en días de las solicitudes con cita. */
public record ResultadoEsperas(LocalDate desde, LocalDate hasta, String tipoPrueba,
        int solicitudes, int conCita, double medioDias, long maximoDias) {
}
