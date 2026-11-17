package es.uclm.esi.iso2.integracion.hce;

import java.time.LocalDate;
import java.util.Objects;

public record EntradaHistorial(String idPaciente, LocalDate fecha, String descripcion) {
    public EntradaHistorial {
        Objects.requireNonNull(idPaciente, "idPaciente");
        Objects.requireNonNull(fecha, "fecha");
        Objects.requireNonNull(descripcion, "descripcion");
    }
}