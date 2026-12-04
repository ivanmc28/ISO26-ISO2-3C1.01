package configuracion;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Gestor en memoria de los parámetros del sistema con validación previa,
 * instantáneas inmutables para evitar retroactividad y registro de auditoría de cambios.
 */
public class GestorParametrosSistema implements ServicioConfiguracion {

    private final Map<String, TipoPrueba> tiposPrueba = new LinkedHashMap<>();
    private final Map<String, Protocolo> protocolos = new LinkedHashMap<>();
    private final Map<String, Horario> horarios = new LinkedHashMap<>();
    private final Map<String, PoliticaCitacion> politicasCitacion = new LinkedHashMap<>();
    private final Map<String, PrioridadParametro> prioridades = new LinkedHashMap<>();
    private final List<CambioParametro> historialCambios = new ArrayList<>();
    private final Clock reloj;
    private long versionActual;

    public GestorParametrosSistema() {
        this(Clock.systemUTC());
    }

    public GestorParametrosSistema(Clock reloj) {
        this.reloj = Objects.requireNonNull(reloj, "El reloj del servidor es obligatorio");
    }

    @Override
    public synchronized void configurarTipoPrueba(TipoPrueba tipoPrueba, String idUsuario) {
        ValidacionesConfiguracion.exigirNoNulo(tipoPrueba, "El tipo de prueba es obligatorio");
        guardarParametro(
                tiposPrueba,
                CategoriaParametro.TIPO_PRUEBA,
                tipoPrueba.codigo(),
                tipoPrueba,
                TipoPrueba::resumen,
                idUsuario);
    }

    @Override
    public synchronized void configurarProtocolo(Protocolo protocolo, String idUsuario) {
        ValidacionesConfiguracion.exigirNoNulo(protocolo, "El protocolo es obligatorio");
        guardarParametro(
                protocolos,
                CategoriaParametro.PROTOCOLO,
                protocolo.codigo(),
                protocolo,
                Protocolo::resumen,
                idUsuario);
    }

    @Override
    public synchronized void configurarHorario(Horario horario, String idUsuario) {
        ValidacionesConfiguracion.exigirNoNulo(horario, "El horario es obligatorio");
        guardarParametro(
                horarios,
                CategoriaParametro.HORARIO,
                horario.codigo(),
                horario,
                Horario::resumen,
                idUsuario);
    }

    @Override
    public synchronized void configurarPoliticaCitacion(PoliticaCitacion politica, String idUsuario) {
        ValidacionesConfiguracion.exigirNoNulo(politica, "La política de citación es obligatoria");
        guardarParametro(
                politicasCitacion,
                CategoriaParametro.POLITICA_CITACION,
                politica.codigo(),
                politica,
                PoliticaCitacion::resumen,
                idUsuario);
    }

    @Override
    public synchronized void configurarPrioridad(PrioridadParametro prioridad, String idUsuario) {
        ValidacionesConfiguracion.exigirNoNulo(prioridad, "La prioridad es obligatoria");
        guardarParametro(
                prioridades,
                CategoriaParametro.PRIORIDAD,
                prioridad.codigo(),
                prioridad,
                PrioridadParametro::resumen,
                idUsuario);
    }

    @Override
    public synchronized InstantaneaParametros obtenerInstantaneaActual() {
        return new InstantaneaParametros(
                versionActual,
                reloj.instant(),
                tiposPrueba,
                protocolos,
                horarios,
                politicasCitacion,
                prioridades);
    }

    @Override
    public synchronized List<CambioParametro> consultarHistorialCambios() {
        return List.copyOf(historialCambios);
    }

    private <T> void guardarParametro(
            Map<String, T> mapa,
            CategoriaParametro categoria,
            String clave,
            T nuevoValor,
            Function<T, String> resumidor,
            String idUsuario) {
        String usuarioNormalizado = ValidacionesConfiguracion.exigirTexto(
                idUsuario, "El identificador de usuario es obligatorio");
        Instant instanteCambio = reloj.instant();
        T anterior = mapa.get(clave);
        String valorAnterior = anterior == null ? null : resumidor.apply(anterior);
        String valorNuevo = resumidor.apply(nuevoValor);
        long nuevaVersion = versionActual + 1;
        CambioParametro cambio = new CambioParametro(
                nuevaVersion,
                categoria,
                clave,
                valorAnterior,
                valorNuevo,
                usuarioNormalizado,
                instanteCambio);
        // La validación y la lectura del reloj concluyen antes de actualizar el estado.
        mapa.put(clave, nuevoValor);
        historialCambios.add(cambio);
        versionActual = nuevaVersion;
    }
}
