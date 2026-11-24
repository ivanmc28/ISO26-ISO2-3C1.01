package es.uclm.esi.iso2.informes;

/** Resultado de ocupación de una agenda en un periodo. */
public record OcupacionAgenda(String id, String nombre, int franjasTotales, int franjasOcupadas, double porcentaje) {
}
