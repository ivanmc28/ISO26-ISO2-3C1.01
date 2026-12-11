package es.uclm.esi.iso2.agendas.consulta;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.comun.Permisos;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.agendas.jornadas.ServicioJornadas;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class ConsultaAgendasImpl implements ServicioConsultaAgendas {
    private final ServicioJornadas jornadas;
    private final HuecosLibres huecos;

    public ConsultaAgendasImpl(ServicioJornadas jornadas, HuecosLibres huecos) {
        this.jornadas = Objects.requireNonNull(jornadas, "jornadas");
        this.huecos = Objects.requireNonNull(huecos, "huecos");
    }

    @Override
    public List<Hueco> consultarDisponibles(UsuarioAutenticado solicitante, String idMedico, LocalDate fecha) {
        Permisos.exigir(solicitante, Rol.MEDICO, Rol.ADMINISTRATIVO);
        if (idMedico == null || idMedico.isBlank()) {
            throw new IllegalArgumentException("Identificador de médico vacío");
        }
        if (fecha == null) {
            throw new IllegalArgumentException("Fecha nula");
        }
        Optional<Jornada> jornada = jornadas.consultar(solicitante, idMedico, fecha);
        if (jornada.isEmpty()) {
            return List.of();
        }
        Jornada j = jornada.get();
        return huecos.huecosLibres(idMedico, fecha).stream()
                .filter(h -> !h.inicio().isBefore(j.inicio()) && !h.fin().isAfter(j.fin()))
                .sorted(Comparator.comparing(Hueco::inicio))
                .toList();
    }
}