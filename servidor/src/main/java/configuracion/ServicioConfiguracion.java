package configuracion;

import java.util.List;

/**
 * Contrato de servicio para configurar parámetros del sistema y consultar su historial e instantáneas.
 */
public interface ServicioConfiguracion {

    void configurarTipoPrueba(TipoPrueba tipoPrueba, String idUsuario);

    void configurarProtocolo(Protocolo protocolo, String idUsuario);

    void configurarHorario(Horario horario, String idUsuario);

    void configurarPoliticaCitacion(PoliticaCitacion politica, String idUsuario);

    void configurarPrioridad(PrioridadParametro prioridad, String idUsuario);

    InstantaneaParametros obtenerInstantaneaActual();

    List<CambioParametro> consultarHistorialCambios();
}
