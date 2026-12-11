package es.uclm.esi.iso2.realizacion;

import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.time.Clock;
import java.util.Objects;

public final class RegistroRealizacion {
    private final SolicitudPruebas solicitudes;
    private final Clock reloj;

    public RegistroRealizacion(SolicitudPruebas solicitudes) {
        this(solicitudes, Clock.systemUTC());
    }

    public RegistroRealizacion(SolicitudPruebas solicitudes, Clock reloj) {
        this.solicitudes = Objects.requireNonNull(solicitudes);
        this.reloj = Objects.requireNonNull(reloj);
    }

    public SolicitudPrueba registrarRealizacion(long idSolicitud) {
        return solicitudes.registrarRealizacion(idSolicitud, reloj.instant());
    }
}
