package es.uclm.esi.iso2.informes;

import java.util.List;
import java.time.LocalDate;
import java.util.Locale;

/** CU31: informe de tiempos de espera por periodo y tipo de prueba. */
public class InformeTiemposEspera {
    private final FuenteEsperas fuente;

    public InformeTiemposEspera(FuenteEsperas fuente) {
        if (fuente == null) {
            throw new IllegalArgumentException("La fuente es obligatoria");
        }
        this.fuente = fuente;
    }

    /**
     * Calcula el informe de las solicitudes hechas entre desde y hasta (ambos incluidos).
     * tipoPrueba null o vacío significa todos los tipos.
     */
    public ResultadoEsperas generar(LocalDate desde, LocalDate hasta, String tipoPrueba) {
        if (desde == null || hasta == null) {
            throw new IllegalArgumentException("El periodo es obligatorio");
        }
        if (hasta.isBefore(desde)) {
            throw new IllegalArgumentException("El fin del periodo no puede ser anterior al inicio");
        }
        String tipo = tipoPrueba == null || tipoPrueba.isBlank() ? null : tipoPrueba.trim();
        List<SolicitudEspera> elegidas = fuente.solicitudes().stream()
                .filter(s -> !s.fechaSolicitud().isBefore(desde) && !s.fechaSolicitud().isAfter(hasta))
                .filter(s -> tipo == null || s.tipoPrueba().equalsIgnoreCase(tipo))
                .toList();
        List<Long> esperas = elegidas.stream().filter(s -> s.fechaCita() != null)
                .map(SolicitudEspera::diasEspera).toList();
        double medio = esperas.stream().mapToLong(Long::longValue).average().orElse(0);
        long maximo = esperas.stream().mapToLong(Long::longValue).max().orElse(0);
        return new ResultadoEsperas(desde, hasta, tipo, elegidas.size(), esperas.size(), medio, maximo);
    }

    /** Exporta el resultado a CSV (cabecera y una fila). */
    public String exportarCsv(ResultadoEsperas r) {
        if (r == null) {
            throw new IllegalArgumentException("El resultado es obligatorio");
        }
        return "desde,hasta,tipoPrueba,solicitudes,conCita,medioDias,maximoDias\n"
                + String.format(Locale.ROOT, "%s,%s,%s,%d,%d,%.2f,%d%n", r.desde(), r.hasta(),
                        r.tipoPrueba() == null ? "TODOS" : r.tipoPrueba(), r.solicitudes(), r.conCita(),
                        r.medioDias(), r.maximoDias());
    }
}
