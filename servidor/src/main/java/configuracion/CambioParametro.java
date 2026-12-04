package configuracion;

import java.time.Instant;

/**
 * Registro inmutable de auditoría que refleja quién modificó qué parámetro y en qué momento.
 */
public record CambioParametro(
        long version,
        CategoriaParametro categoria,
        String clave,
        String valorAnterior,
        String valorNuevo,
        String idUsuario,
        Instant fechaHora) {

    public CambioParametro {
        if (version < 1) {
            throw new IllegalArgumentException("La versión debe ser positiva");
        }
        categoria = ValidacionesConfiguracion.exigirNoNulo(categoria, "La categoría es obligatoria");
        clave = ValidacionesConfiguracion.normalizarClave(clave, "La clave del parámetro es obligatoria");
        valorNuevo = ValidacionesConfiguracion.exigirTexto(valorNuevo, "El valor nuevo es obligatorio");
        idUsuario = ValidacionesConfiguracion.exigirTexto(idUsuario, "El identificador de usuario es obligatorio");
        fechaHora = ValidacionesConfiguracion.exigirNoNulo(fechaHora, "La fecha y hora son obligatorias");
    }
}
