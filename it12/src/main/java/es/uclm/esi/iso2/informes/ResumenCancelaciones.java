package es.uclm.esi.iso2.informes;

import java.util.Map;

/** Resultado del informe: total de cancelaciones y desglose por motivo (cantidad y porcentaje). */
public record ResumenCancelaciones(int total, Map<String, Integer> porMotivo, Map<String, Double> porcentajes) {
    public ResumenCancelaciones {
        porMotivo = Map.copyOf(porMotivo);
        porcentajes = Map.copyOf(porcentajes);
    }
}
