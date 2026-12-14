package es.uclm.esi.iso2.estadisticas;

import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;

/** Contrato de CU19 y CU41. El periodo se refiere a la fecha de la solicitud, con extremos incluidos. */
public interface ServicioEstadisticas {
    /** CU19: métricas de las solicitudes del médico autenticado. */
    Estadisticas deMedico(UsuarioAutenticado medico, LocalDate desde, LocalDate hasta);

    /** CU41: métricas de todas las solicitudes. */
    Estadisticas globales(UsuarioAutenticado administrador, LocalDate desde, LocalDate hasta);
}
