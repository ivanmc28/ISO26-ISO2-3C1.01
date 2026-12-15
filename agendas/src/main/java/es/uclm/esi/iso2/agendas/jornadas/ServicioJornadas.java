package es.uclm.esi.iso2.agendas.jornadas;

import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** CU26: gestionar las agendas de los médicos por día. */
public interface ServicioJornadas {
    /**
     * Crea o reemplaza la jornada del médico en ese día. Solo administrativos.
     * Rechaza con IllegalStateException una jornada que deje citas activas fuera del horario
     * y conserva la anterior (D-020).
     */
    void definir(UsuarioAutenticado solicitante, Jornada jornada);

    /**
     * Devuelve true si existía la jornada. Solo administrativos.
     * Rechaza con IllegalStateException la eliminación de una jornada con citas activas (D-020).
     */
    boolean eliminar(UsuarioAutenticado solicitante, String idMedico, LocalDate fecha);

    /** Administrativos y médicos. */
    Optional<Jornada> consultar(UsuarioAutenticado solicitante, String idMedico, LocalDate fecha);

    /** Todas las jornadas de un día, ordenadas por hora de inicio. Solo administrativos. */
    List<Jornada> jornadasDelDia(UsuarioAutenticado solicitante, LocalDate fecha);
}