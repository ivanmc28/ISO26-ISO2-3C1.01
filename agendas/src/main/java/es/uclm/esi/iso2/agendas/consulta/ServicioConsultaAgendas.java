package es.uclm.esi.iso2.agendas.consulta;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;
import java.util.List;

/** CU14: consultar las agendas de realización disponibles. */
public interface ServicioConsultaAgendas {
    /** Huecos libres dentro de la jornada del médico, ordenados por hora. Médicos y administrativos. */
    List<Hueco> consultarDisponibles(UsuarioAutenticado solicitante, String idMedico, LocalDate fecha);

    default List<Hueco> consultarDisponiblesPorTipo(UsuarioAutenticado solicitante, String tipoPrueba,
            LocalDate fecha) {
        throw new UnsupportedOperationException("La consulta por tipo no está configurada");
    }
}
