package es.uclm.esi.iso2.informes.incidencias;

/**
 * CU18: incidencia ocurrida durante la realización de una prueba. Pertenece a la prueba
 * {@code idSolicitud} y guarda la descripción y el médico que la registró.
 */
public record IncidenciaPrueba(long idSolicitud, String descripcion, String idAutor) {
}
