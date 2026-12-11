package es.uclm.esi.iso2.agendas.listaespera;

import java.time.LocalDate;
import java.util.Objects;

public record EntradaEspera(String idPaciente, String idPrueba, Prioridad prioridad, LocalDate fechaSolicitud) {
    public EntradaEspera {
        Objects.requireNonNull(idPaciente, "idPaciente");
        Objects.requireNonNull(idPrueba, "idPrueba");
        Objects.requireNonNull(prioridad, "prioridad");
        Objects.requireNonNull(fechaSolicitud, "fechaSolicitud");
    }
}