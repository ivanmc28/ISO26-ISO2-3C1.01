package es.uclm.esi.iso2.informes;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public class InformeCancelaciones {
    private final FuenteCancelaciones fuente;

    public InformeCancelaciones(FuenteCancelaciones fuente) {
        if (fuente == null) {
            throw new IllegalArgumentException("La fuente de cancelaciones es obligatoria");
        }
        this.fuente = fuente;
    }

    /** Cancelaciones del periodo [desde, hasta], ambos incluidos, con desglose por motivo. */
    public ResumenCancelaciones generar(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null) {
            throw new IllegalArgumentException("El periodo es obligatorio");
        }
        if (desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La fecha inicial no puede ser posterior a la final");
        }
        Map<String, Integer> porMotivo = new TreeMap<>();
        int total = 0;
        List<Cancelacion> todas = fuente.obtenerCancelaciones();
        if (todas != null) {
            for (Cancelacion c : todas) {
                if (!c.fecha().isBefore(desde) && !c.fecha().isAfter(hasta)) {
                    total++;
                    porMotivo.merge(c.motivo().strip(), 1, Integer::sum);
                }
            }
        }
        Map<String, Double> porcentajes = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : porMotivo.entrySet()) {
            porcentajes.put(e.getKey(), 100.0 * e.getValue() / total);
        }
        return new ResumenCancelaciones(total, porMotivo, porcentajes);
    }

    /** Exporta el informe a CSV (separador «;», porcentaje con dos decimales y punto). */
    public String exportarCsv(ResumenCancelaciones resumen) {
        if (resumen == null) {
            throw new IllegalArgumentException("El informe es obligatorio");
        }
        StringBuilder sb = new StringBuilder("motivo;cancelaciones;porcentaje\n");
        for (Map.Entry<String, Integer> e : new TreeMap<>(resumen.porMotivo()).entrySet()) {
            sb.append(campo(e.getKey())).append(';').append(e.getValue()).append(';')
                    .append(String.format(Locale.ROOT, "%.2f", resumen.porcentajes().get(e.getKey()))).append('\n');
        }
        sb.append("TOTAL;").append(resumen.total()).append(';')
                .append(resumen.total() == 0 ? "0.00" : "100.00").append('\n');
        return sb.toString();
    }

    private static String campo(String valor) {
        if (valor.contains(";") || valor.contains("\"") || valor.contains("\n")) {
            return '"' + valor.replace("\"", "\"\"") + '"';
        }
        return valor;
    }
}
