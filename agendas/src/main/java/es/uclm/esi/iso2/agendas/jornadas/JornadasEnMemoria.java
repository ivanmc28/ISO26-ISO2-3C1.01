package es.uclm.esi.iso2.agendas.jornadas;

import es.uclm.esi.iso2.agendas.comun.Permisos;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class JornadasEnMemoria implements ServicioJornadas {
    private final Map<String, Jornada> jornadas = new HashMap<>();

    private static String clave(String idMedico, LocalDate fecha) {
        return idMedico + "|" + fecha;
    }

    private static void validar(String idMedico, LocalDate fecha) {
        if (idMedico == null || idMedico.isBlank()) {
            throw new IllegalArgumentException("Identificador de médico vacío");
        }
        if (fecha == null) {
            throw new IllegalArgumentException("Fecha nula");
        }
    }

    @Override
    public void definir(UsuarioAutenticado solicitante, Jornada jornada) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        if (jornada == null) {
            throw new IllegalArgumentException("Jornada nula");
        }
        jornadas.put(clave(jornada.idMedico(), jornada.fecha()), jornada);
    }

    @Override
    public boolean eliminar(UsuarioAutenticado solicitante, String idMedico, LocalDate fecha) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        validar(idMedico, fecha);
        return jornadas.remove(clave(idMedico, fecha)) != null;
    }

    @Override
    public Optional<Jornada> consultar(UsuarioAutenticado solicitante, String idMedico, LocalDate fecha) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO, Rol.MEDICO);
        validar(idMedico, fecha);
        return Optional.ofNullable(jornadas.get(clave(idMedico, fecha)));
    }

    @Override
    public List<Jornada> jornadasDelDia(UsuarioAutenticado solicitante, LocalDate fecha) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        if (fecha == null) {
            throw new IllegalArgumentException("Fecha nula");
        }
        return jornadas.values().stream()
                .filter(j -> j.fecha().equals(fecha))
                .sorted(Comparator.comparing(Jornada::inicio).thenComparing(Jornada::idMedico))
                .toList();
    }
}