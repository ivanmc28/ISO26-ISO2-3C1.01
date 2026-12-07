package configuracion;

/**
 * Parámetro inmutable de nivel de prioridad y plazo máximo de atención.
 */
public record PrioridadParametro(
        String codigo,
        int nivel,
        int plazoMaximoDias,
        String descripcion) {

    public PrioridadParametro {
        codigo = ValidacionesConfiguracion.normalizarClave(codigo, "El código de la prioridad es obligatorio");
        nivel = ValidacionesConfiguracion.exigirRango(
                nivel, 1, 5, "El nivel de prioridad debe estar entre 1 y 5");
        plazoMaximoDias = ValidacionesConfiguracion.exigirRango(
                plazoMaximoDias, 0, 365, "El plazo máximo en días debe estar entre 0 y 365");
        descripcion = ValidacionesConfiguracion.exigirTexto(descripcion, "La descripción de la prioridad es obligatoria");
    }

    public String resumen() {
        return "nivel=" + nivel + " | plazo=" + plazoMaximoDias + "d | " + descripcion;
    }
}
