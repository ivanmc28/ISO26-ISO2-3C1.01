package es.uclm.esi.iso2.informes;

import java.util.List;

/** Origen de las agendas (las reales pertenecen a otra iteración; en tests se simula). */
public interface FuenteAgendas {
    List<DatosAgenda> obtenerAgendas();
}
