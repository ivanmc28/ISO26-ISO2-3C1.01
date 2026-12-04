package configuracion;

import java.time.Instant;
import java.util.Map;

/**
 * Instantánea inmutable de la configuración vigente en un instante dado.
 * Permite que las entidades creadas en ese momento conserven sus parámetros originales
 * aunque el administrador modifique posteriormente la configuración.
 */
public record InstantaneaParametros(
        long version,
        Instant fechaGeneracion,
        Map<String, TipoPrueba> tiposPrueba,
        Map<String, Protocolo> protocolos,
        Map<String, Horario> horarios,
        Map<String, PoliticaCitacion> politicasCitacion,
        Map<String, PrioridadParametro> prioridades) {

    public InstantaneaParametros {
        if (version < 0) {
            throw new IllegalArgumentException("La versión no puede ser negativa");
        }
        fechaGeneracion = ValidacionesConfiguracion.exigirNoNulo(
                fechaGeneracion, "La fecha de generación es obligatoria");
        tiposPrueba = Map.copyOf(ValidacionesConfiguracion.exigirNoNulo(tiposPrueba, "El mapa de tipos de prueba es obligatorio"));
        protocolos = Map.copyOf(ValidacionesConfiguracion.exigirNoNulo(protocolos, "El mapa de protocolos es obligatorio"));
        horarios = Map.copyOf(ValidacionesConfiguracion.exigirNoNulo(horarios, "El mapa de horarios es obligatorio"));
        politicasCitacion = Map.copyOf(ValidacionesConfiguracion.exigirNoNulo(
                politicasCitacion, "El mapa de políticas de citación es obligatorio"));
        prioridades = Map.copyOf(ValidacionesConfiguracion.exigirNoNulo(prioridades, "El mapa de prioridades es obligatorio"));
    }
}
