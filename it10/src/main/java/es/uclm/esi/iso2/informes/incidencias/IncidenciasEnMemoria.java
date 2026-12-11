package es.uclm.esi.iso2.informes.incidencias;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Almacén en memoria de las incidencias de cada prueba, en orden de registro (CU18). */
public final class IncidenciasEnMemoria {
    private final Map<Long, List<IncidenciaPrueba>> porSolicitud = new HashMap<>();

    /** Añade la incidencia al final de las de su prueba, aunque repita otra anterior. */
    public synchronized void guardar(IncidenciaPrueba incidencia) {
        Objects.requireNonNull(incidencia, "La incidencia es obligatoria");
        porSolicitud.computeIfAbsent(incidencia.idSolicitud(), id -> new ArrayList<>()).add(incidencia);
    }

    /** Copia inmutable de las incidencias de la prueba; vacía si no tiene ninguna. */
    public synchronized List<IncidenciaPrueba> listarPorSolicitud(long idSolicitud) {
        return List.copyOf(porSolicitud.getOrDefault(idSolicitud, List.of()));
    }
}
