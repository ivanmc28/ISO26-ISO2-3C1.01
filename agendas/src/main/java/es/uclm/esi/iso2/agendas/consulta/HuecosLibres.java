package es.uclm.esi.iso2.agendas.consulta;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import java.time.LocalDate;
import java.util.List;

/** Puerto hacia la gestión de huecos (CU29, iteración 5). Hasta entonces, simulado. */
public interface HuecosLibres {
    List<Hueco> huecosLibres(String idMedico, LocalDate fecha);

    /** Los proveedores sin información de tipos devuelven una lista vacía. */
    default List<Hueco> huecosLibresPorTipo(String tipoPrueba, LocalDate fecha) {
        return List.of();
    }
}
