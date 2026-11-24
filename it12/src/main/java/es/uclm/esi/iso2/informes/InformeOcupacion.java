package es.uclm.esi.iso2.informes;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class InformeOcupacion {
    private final FuenteAgendas fuente;

    public InformeOcupacion(FuenteAgendas fuente) {
        if (fuente == null) {
            throw new IllegalArgumentException("La fuente de agendas es obligatoria");
        }
        this.fuente = fuente;
    }

    /** Porcentaje de ocupación por agenda en el periodo [desde, hasta], ambos incluidos. */
    public List<OcupacionAgenda> generar(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null) {
            throw new IllegalArgumentException("El periodo es obligatorio");
        }
        if (desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La fecha inicial no puede ser posterior a la final");
        }
        List<DatosAgenda> agendas = fuente.obtenerAgendas();
        List<OcupacionAgenda> resultado = new ArrayList<>();
        if (agendas == null) {
            return resultado;
        }
        for (DatosAgenda agenda : agendas) {
            int total = 0;
            int ocupadas = 0;
            for (Franja franja : agenda.franjas()) {
                LocalDate dia = franja.inicio().toLocalDate();
                if (!dia.isBefore(desde) && !dia.isAfter(hasta)) {
                    total++;
                    if (franja.ocupada()) {
                        ocupadas++;
                    }
                }
            }
            double porcentaje = total == 0 ? 0.0 : 100.0 * ocupadas / total;
            resultado.add(new OcupacionAgenda(agenda.id(), agenda.nombre(), total, ocupadas, porcentaje));
        }
        return resultado;
    }

    /** Exporta el informe a CSV (separador «;», porcentaje con dos decimales y punto). */
    public String exportarCsv(List<OcupacionAgenda> informe) {
        if (informe == null) {
            throw new IllegalArgumentException("El informe es obligatorio");
        }
        StringBuilder sb = new StringBuilder("id;nombre;franjas;ocupadas;porcentaje\n");
        for (OcupacionAgenda o : informe) {
            sb.append(campo(o.id())).append(';').append(campo(o.nombre())).append(';')
                    .append(o.franjasTotales()).append(';').append(o.franjasOcupadas()).append(';')
                    .append(String.format(Locale.ROOT, "%.2f", o.porcentaje())).append('\n');
        }
        return sb.toString();
    }

    private static String campo(String valor) {
        if (valor.contains(";") || valor.contains("\"") || valor.contains("\n")) {
            return '"' + valor.replace("\"", "\"\"") + '"';
        }
        return valor;
    }
}
