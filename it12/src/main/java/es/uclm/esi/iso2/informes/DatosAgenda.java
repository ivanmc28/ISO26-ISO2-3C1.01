package es.uclm.esi.iso2.informes;

import java.util.List;

/** Datos de una agenda: identificador, nombre y sus franjas. */
public record DatosAgenda(String id, String nombre, List<Franja> franjas) {
    public DatosAgenda {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("El id de la agenda es obligatorio");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre de la agenda es obligatorio");
        }
        if (franjas == null) {
            throw new IllegalArgumentException("Las franjas son obligatorias");
        }
        franjas = List.copyOf(franjas);
    }
}
