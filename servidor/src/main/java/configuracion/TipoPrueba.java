package configuracion;

/**
 * Parámetro inmutable de un tipo de prueba del catálogo de radiodiagnóstico.
 */
public record TipoPrueba(
        String codigo,
        String modalidad,
        String equipoSala,
        int duracionMinutos,
        String preparacionPrevia,
        boolean requiereContraste,
        boolean requiereConsentimiento,
        boolean permiteSeguimiento) {

    public TipoPrueba {
        codigo = ValidacionesConfiguracion.normalizarClave(codigo, "El código del tipo de prueba es obligatorio");
        modalidad = ValidacionesConfiguracion.normalizarClave(modalidad, "La modalidad es obligatoria");
        equipoSala = ValidacionesConfiguracion.exigirTexto(equipoSala, "El equipo o sala es obligatorio");
        duracionMinutos = ValidacionesConfiguracion.exigirRango(
                duracionMinutos, 1, 480, "La duración estimada debe estar entre 1 y 480 minutos");
        preparacionPrevia = ValidacionesConfiguracion.textoOpcional(preparacionPrevia, "Sin preparación");
    }

    public String resumen() {
        return modalidad + " | " + equipoSala + " | " + duracionMinutos + " min"
                + " | prep=" + preparacionPrevia
                + " | contraste=" + requiereContraste
                + " | consentimiento=" + requiereConsentimiento
                + " | seguimiento=" + permiteSeguimiento;
    }
}
