package es.uclm.esi.iso2.agendas.jornadas;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;

/** Puerto hacia las citas activas (CU23–CU25) que CU26 debe respetar al cambiar jornadas (D-020). */
@FunctionalInterface
public interface CitasActivas {
    /** Para registros sin citas. */
    CitasActivas NINGUNA = (idMedico, fecha) -> List.of();

    /** Huecos ocupados por citas activas del médico en ese día. */
    List<Hueco> de(String idMedico, LocalDate fecha);

    /**
     * Ejecuta la operación con las citas activas del médico en ese día. Un registro compartido
     * la ejecuta bajo su bloqueo para que no se asignen citas entre la comprobación y el cambio.
     */
    default <T> T conCitas(String idMedico, LocalDate fecha, Function<List<Hueco>, T> operacion) {
        return operacion.apply(de(idMedico, fecha));
    }
}
