package es.uclm.esi.iso2.integracion.admision;

import java.util.Objects;

public record DatosPaciente(String id, String nombre, String dni) {
    public DatosPaciente {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(nombre, "nombre");
        Objects.requireNonNull(dni, "dni");
    }
}