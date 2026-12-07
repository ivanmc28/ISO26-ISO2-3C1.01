package configuracion;

import java.util.Locale;

/**
 * Utilidades compartidas de validación y normalización para los parámetros del sistema.
 */
final class ValidacionesConfiguracion {

    private ValidacionesConfiguracion() {
    }

    static String exigirTexto(String valor, String mensajeError) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(mensajeError);
        }
        return valor.strip();
    }

    static String normalizarClave(String valor, String mensajeError) {
        return exigirTexto(valor, mensajeError).toUpperCase(Locale.ROOT);
    }

    static String textoOpcional(String valor, String porDefecto) {
        if (valor == null || valor.isBlank()) {
            return porDefecto;
        }
        return valor.strip();
    }

    static int exigirRango(int valor, int minimo, int maximo, String mensaje) {
        if (valor < minimo || valor > maximo) {
            throw new IllegalArgumentException(mensaje);
        }
        return valor;
    }

    static <T> T exigirNoNulo(T valor, String mensaje) {
        if (valor == null) {
            throw new IllegalArgumentException(mensaje);
        }
        return valor;
    }
}
