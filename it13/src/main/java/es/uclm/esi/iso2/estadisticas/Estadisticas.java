package es.uclm.esi.iso2.estadisticas;

import java.util.Map;

/** DTO con las métricas de un periodo. La espera media es nula si no hay solicitudes citadas. */
public record Estadisticas(int solicitudes, Map<String, Long> porEstado, Map<String, Long> porPrioridad,
        Map<String, Long> porTipo, int citadas, Double esperaMediaDias, int medicos, int pacientes) {
}
