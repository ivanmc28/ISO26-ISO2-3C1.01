package es.uclm.esi.iso2.agendas.jornadas;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.comun.Permisos;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class JornadasEnMemoria implements ServicioJornadas {
    private final Map<String, Jornada> jornadas = new HashMap<>();
    private final CitasActivas citas;

    public JornadasEnMemoria() {
        this(CitasActivas.NINGUNA);
    }

    public JornadasEnMemoria(CitasActivas citas) {
        this.citas = Objects.requireNonNull(citas, "citas");
    }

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

    private static boolean contiene(Jornada jornada, Hueco cita) {
        return !cita.inicio().isBefore(jornada.inicio()) && !cita.fin().isAfter(jornada.fin());
    }

    @Override
    public synchronized void definir(UsuarioAutenticado solicitante, Jornada jornada) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        if (jornada == null) {
            throw new IllegalArgumentException("Jornada nula");
        }
        if (citas.de(jornada.idMedico(), jornada.fecha()).stream().anyMatch(c -> !contiene(jornada, c))) {
            throw new IllegalStateException("La jornada deja citas activas fuera del horario");
        }
        jornadas.put(clave(jornada.idMedico(), jornada.fecha()), jornada);
    }

    @Override
    public synchronized boolean eliminar(UsuarioAutenticado solicitante, String idMedico, LocalDate fecha) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        validar(idMedico, fecha);
        String clave = clave(idMedico, fecha);
        if (!jornadas.containsKey(clave)) {
            return false;
        }
        if (!citas.de(idMedico, fecha).isEmpty()) {
            throw new IllegalStateException("La jornada tiene citas activas");
        }
        jornadas.remove(clave);
        return true;
    }

    @Override
    public synchronized Optional<Jornada> consultar(UsuarioAutenticado solicitante, String idMedico,
            LocalDate fecha) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO, Rol.MEDICO);
        validar(idMedico, fecha);
        return Optional.ofNullable(jornadas.get(clave(idMedico, fecha)));
    }

    @Override
    public synchronized List<Jornada> jornadasDelDia(UsuarioAutenticado solicitante, LocalDate fecha) {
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
