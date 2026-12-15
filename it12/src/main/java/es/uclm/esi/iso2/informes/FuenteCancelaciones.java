package es.uclm.esi.iso2.informes;

import java.util.List;

/** Origen de las cancelaciones (las reales pertenecen a otra iteración; en tests se simula). */
public interface FuenteCancelaciones {
    List<Cancelacion> obtenerCancelaciones();
}
