package configuracion;

/**
 * Parámetro inmutable de política de citación y reprogramación.
 */
public record PoliticaCitacion(
        String codigo,
        int antelacionMinimaHoras,
        int antelacionMaximaDias,
        int maxReprogramaciones,
        boolean permiteAutocancelacion) {

    public PoliticaCitacion {
        codigo = ValidacionesConfiguracion.normalizarClave(codigo, "El código de la política de citación es obligatorio");
        antelacionMinimaHoras = ValidacionesConfiguracion.exigirRango(
                antelacionMinimaHoras, 0, 8760, "La antelación mínima en horas debe estar entre 0 y 8760");
        antelacionMaximaDias = ValidacionesConfiguracion.exigirRango(
                antelacionMaximaDias, 1, 365, "La antelación máxima en días debe estar entre 1 y 365");
        if (antelacionMaximaDias * 24L < antelacionMinimaHoras) {
            throw new IllegalArgumentException("La antelación máxima debe ser mayor o igual que la antelación mínima");
        }
        maxReprogramaciones = ValidacionesConfiguracion.exigirRango(
                maxReprogramaciones, 0, 20, "El máximo de reprogramaciones debe estar entre 0 y 20");
    }

    public String resumen() {
        return "min=" + antelacionMinimaHoras + "h | max=" + antelacionMaximaDias + "d"
                + " | maxReprog=" + maxReprogramaciones + " | autocancel=" + permiteAutocancelacion;
    }
}
