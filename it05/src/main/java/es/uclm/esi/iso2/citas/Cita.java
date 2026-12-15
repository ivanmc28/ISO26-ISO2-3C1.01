package es.uclm.esi.iso2.citas;

import java.util.Objects;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.agendas.comun.Hueco;

public record Cita(SolicitudPrueba solicitud, Hueco hueco) {

    public Cita {
        Objects.requireNonNull(solicitud, "solicitud");
        Objects.requireNonNull(hueco, "hueco");
    }
}