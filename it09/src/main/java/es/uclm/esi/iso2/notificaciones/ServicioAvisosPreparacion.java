package es.uclm.esi.iso2.notificaciones;

import configuracion.InstantaneaParametros;
import configuracion.ServicioConfiguracion;
import configuracion.TipoPrueba;
import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.citas.Cita;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class ServicioAvisosPreparacion {

    private static final String SIN_PREPARACION = "Sin preparación";

    private final ServicioConfiguracion configuracion;
    private final RegistroAvisosPreparacion registro;

    public ServicioAvisosPreparacion(
            ServicioConfiguracion configuracion,
            RegistroAvisosPreparacion registro) {
        this.configuracion = Objects.requireNonNull(configuracion, "configuracion");
        this.registro = Objects.requireNonNull(registro, "registro");
    }

    public List<AvisoPreparacion> generar(
            List<Cita> citas, LocalDateTime ahora, Duration antelacionMinima) {
        Objects.requireNonNull(citas, "citas");
        Objects.requireNonNull(ahora, "ahora");
        Objects.requireNonNull(antelacionMinima, "antelacionMinima");
        if (antelacionMinima.isZero() || antelacionMinima.isNegative()) {
            throw new IllegalArgumentException("La antelación mínima debe ser positiva");
        }

        InstantaneaParametros instantanea = Objects.requireNonNull(
                configuracion.obtenerInstantaneaActual(),
                "La configuración debe devolver una instantánea");
        List<Cita> ordenadas = new ArrayList<>(citas);
        ordenadas.forEach(cita -> Objects.requireNonNull(cita, "cita"));
        ordenadas.sort(Comparator
                .comparing((Cita cita) -> cita.hueco().fecha())
                .thenComparing(cita -> cita.hueco().inicio())
                .thenComparingLong(cita -> cita.solicitud().getId()));

        List<AvisoPreparacion> generados = new ArrayList<>();
        for (Cita cita : ordenadas) {
            if (cita.solicitud().getEstado() != EstadoSolicitud.CITADA) {
                continue;
            }

            TipoPrueba tipo = instantanea.tiposPrueba().get(
                    cita.solicitud().getTipoPrueba().strip().toUpperCase(Locale.ROOT));
            if (tipo == null || SIN_PREPARACION.equalsIgnoreCase(tipo.preparacionPrevia())) {
                continue;
            }

            Hueco hueco = cita.hueco();
            LocalDateTime fechaHoraCita = LocalDateTime.of(hueco.fecha(), hueco.inicio());
            if (!fechaHoraCita.isAfter(ahora)
                    || Duration.between(ahora, fechaHoraCita).compareTo(antelacionMinima) < 0) {
                continue;
            }

            AvisoPreparacion aviso = new AvisoPreparacion(
                    cita.solicitud().getId(),
                    cita.solicitud().getDniPaciente(),
                    tipo.codigo(),
                    hueco.fecha(),
                    hueco.inicio(),
                    tipo.preparacionPrevia());
            if (registro.registrarSiNuevo(aviso)) {
                generados.add(aviso);
            }
        }
        return List.copyOf(generados);
    }
}
