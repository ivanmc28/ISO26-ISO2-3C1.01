package es.uclm.esi.iso2.agendas.jornadas;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import java.time.LocalDate;
import java.util.List;

/** Puerto hacia las citas activas (CU23–CU25) que CU26 debe respetar al cambiar jornadas (D-020). */
@FunctionalInterface
public interface CitasActivas {
    /** Para registros sin citas. */
    CitasActivas NINGUNA = (idMedico, fecha) -> List.of();

    /** Huecos ocupados por citas activas del médico en ese día. */
    List<Hueco> de(String idMedico, LocalDate fecha);
}
