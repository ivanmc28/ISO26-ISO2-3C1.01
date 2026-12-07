package es.uclm.esi.iso2.agendas.comun;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

public record Hueco(String id, String idMedico, LocalDate fecha, LocalTime inicio, LocalTime fin) {
    public Hueco {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(idMedico, "idMedico");
        Objects.requireNonNull(fecha, "fecha");
        Objects.requireNonNull(inicio, "inicio");
        Objects.requireNonNull(fin, "fin");
        if (!inicio.isBefore(fin)) {
            throw new IllegalArgumentException("El inicio debe ser anterior al fin");
        }
    }
}