package es.uclm.esi.iso2.estadisticas;

import es.uclm.esi.iso2.citas.Cita;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Calcula las métricas a partir de los registros de solicitudes y citas. */
public final class CalculadoraEstadisticas implements ServicioEstadisticas {
    private final Supplier<List<SolicitudPrueba>> solicitudes;
    private final Supplier<List<Cita>> citas;

    public CalculadoraEstadisticas(Supplier<List<SolicitudPrueba>> solicitudes, Supplier<List<Cita>> citas) {
        this.solicitudes = Objects.requireNonNull(solicitudes, "solicitudes");
        this.citas = Objects.requireNonNull(citas, "citas");
    }

    @Override
    public Estadisticas deMedico(UsuarioAutenticado medico, LocalDate desde, LocalDate hasta) {
        exigir(medico, Rol.MEDICO);
        return calcular(desde, hasta, s -> medico.id().equals(s.getIdMedico()));
    }

    @Override
    public Estadisticas globales(UsuarioAutenticado administrador, LocalDate desde, LocalDate hasta) {
        exigir(administrador, Rol.ADMINISTRADOR);
        return calcular(desde, hasta, s -> true);
    }

    private static void exigir(UsuarioAutenticado usuario, Rol rol) {
        if (usuario == null || usuario.rol() != rol) {
            throw new AccesoDenegadoException("Sin permiso para consultar estas estadísticas");
        }
    }

    private Estadisticas calcular(LocalDate desde, LocalDate hasta, Predicate<SolicitudPrueba> filtro) {
        if (desde == null || hasta == null || desde.isAfter(hasta)) {
            throw new IllegalArgumentException("El periodo no es válido");
        }
        List<SolicitudPrueba> elegidas = solicitudes.get().stream()
                .filter(filtro)
                .filter(s -> !s.getFecha().toLocalDate().isBefore(desde)
                        && !s.getFecha().toLocalDate().isAfter(hasta))
                .toList();
        Map<Long, LocalDate> fechasCita = citas.get().stream()
                .collect(Collectors.toMap(c -> c.solicitud().getId(), c -> c.hueco().fecha()));
        List<Long> esperas = elegidas.stream()
                .filter(s -> fechasCita.containsKey(s.getId()))
                .map(s -> ChronoUnit.DAYS.between(s.getFecha().toLocalDate(), fechasCita.get(s.getId())))
                .toList();
        Double media = esperas.isEmpty() ? null
                : esperas.stream().mapToLong(Long::longValue).average().orElseThrow();
        return new Estadisticas(elegidas.size(),
                contar(elegidas, s -> s.getEstado().name()),
                contar(elegidas, s -> s.getPrioridad().name()),
                contar(elegidas, SolicitudPrueba::getTipoPrueba),
                esperas.size(), media,
                (int) elegidas.stream().map(SolicitudPrueba::getIdMedico).filter(Objects::nonNull)
                        .distinct().count(),
                (int) elegidas.stream().map(SolicitudPrueba::getDniPaciente).distinct().count());
    }

    private static Map<String, Long> contar(List<SolicitudPrueba> lista, Function<SolicitudPrueba, String> clave) {
        return lista.stream().collect(Collectors.groupingBy(clave, TreeMap::new, Collectors.counting()));
    }
}
