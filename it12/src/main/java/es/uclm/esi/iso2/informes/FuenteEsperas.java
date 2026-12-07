package es.uclm.esi.iso2.informes;

import java.util.List;

/** Origen de las solicitudes de pruebas (simulado en tests). */
public interface FuenteEsperas {
    List<SolicitudEspera> solicitudes();
}
