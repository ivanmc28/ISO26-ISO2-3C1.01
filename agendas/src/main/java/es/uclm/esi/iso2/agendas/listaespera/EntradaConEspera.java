package es.uclm.esi.iso2.agendas.listaespera;

import java.util.Objects;

/** Entrada de la lista de espera con los días transcurridos a la fecha de consulta (CU27). */
public record EntradaConEspera(EntradaEspera entrada, long diasEspera) {
    public EntradaConEspera {
        Objects.requireNonNull(entrada, "entrada");
        if (diasEspera < 0) {
            throw new IllegalArgumentException("Días de espera negativos");
        }
    }
}
