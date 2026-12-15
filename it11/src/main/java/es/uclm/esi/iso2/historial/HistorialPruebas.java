package es.uclm.esi.iso2.historial;

import es.uclm.esi.iso2.paciente.IdentidadPaciente;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class HistorialPruebas {
    public record PruebaRealizada(long idSolicitud, String tipoPrueba, Instant fechaRealizacion) { }

    private final IdentidadPaciente identidad;
    private final SolicitudPruebas solicitudes;

    public HistorialPruebas(IdentidadPaciente identidad, SolicitudPruebas solicitudes) {
        this.identidad = Objects.requireNonNull(identidad);
        this.solicitudes = Objects.requireNonNull(solicitudes);
    }

    public List<PruebaRealizada> consultar(String token) {
        var dni = identidad.dniAutenticado(token);
        return solicitudes.solicitudesDe(dni).stream()
                .filter(solicitud -> {
                    var estado = solicitud.getEstado();
                    return estado == EstadoSolicitud.REALIZADA || estado == EstadoSolicitud.CON_INFORME;
                })
                .map(s -> new PruebaRealizada(s.getId(), s.getTipoPrueba(), s.getFechaRealizacion()))
                .sorted(Comparator.comparing(PruebaRealizada::fechaRealizacion,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }
}
