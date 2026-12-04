package configuracion;

/**
 * Parámetro inmutable de un protocolo clínico o de seguridad para pruebas diagnósticas.
 */
public record Protocolo(
        String codigo,
        String nombre,
        String modalidad,
        String pasos,
        boolean requiereAyuno) {

    public Protocolo {
        codigo = ValidacionesConfiguracion.normalizarClave(codigo, "El código del protocolo es obligatorio");
        nombre = ValidacionesConfiguracion.exigirTexto(nombre, "El nombre del protocolo es obligatorio");
        modalidad = ValidacionesConfiguracion.normalizarClave(modalidad, "La modalidad es obligatoria");
        pasos = ValidacionesConfiguracion.exigirTexto(pasos, "Los pasos del protocolo son obligatorios");
    }

    public String resumen() {
        return nombre + " (" + modalidad + ") | pasos=" + pasos + " | ayuno=" + requiereAyuno;
    }
}
