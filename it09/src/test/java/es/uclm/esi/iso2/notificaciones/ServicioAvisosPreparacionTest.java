package es.uclm.esi.iso2.notificaciones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import configuracion.GestorParametrosSistema;
import configuracion.TipoPrueba;
import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.citas.Cita;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class ServicioAvisosPreparacionTest {

    private final LocalDateTime ahora = LocalDateTime.of(2026, 12, 1, 10, 0);

    private Cita cita(long id, String prueba, LocalDateTime fechaHora, EstadoSolicitud estado) {
        SolicitudPrueba solicitud = new SolicitudPrueba(
                id, "medico-1", "12345678Z", prueba,
                "Indicacion", "Justificacion", Prioridad.ORDINARIO, estado, ahora);
        Hueco hueco = new Hueco("h" + id, "medico-1",
                fechaHora.toLocalDate(), fechaHora.toLocalTime(),
                fechaHora.toLocalTime().plusHours(1));
        return new Cita(solicitud, hueco);
    }

    private GestorParametrosSistema configuracion(String codigo, String preparacion) {
        GestorParametrosSistema gestor = new GestorParametrosSistema();
        gestor.configurarTipoPrueba(
                new TipoPrueba(codigo, "TAC", "Sala TAC", 30, preparacion,
                        true, true, false),
                "admin-01");
        return gestor;
    }

    private ServicioAvisosPreparacion servicio(
            GestorParametrosSistema configuracion, RegistroAvisosPreparacion registro) {
        return new ServicioAvisosPreparacion(configuracion, registro);
    }

    @Test
    void generaAvisoConInstruccionesConfiguradasParaLaPrueba() {
        RegistroAvisosPreparacion registro = new RegistroAvisosPreparacion();
        ServicioAvisosPreparacion servicio = servicio(
                configuracion("TAC_CRANEAL", "Ayuno de 4 horas"), registro);
        Cita cita = cita(1, "tac_craneal", ahora.plusDays(2), EstadoSolicitud.CITADA);

        List<AvisoPreparacion> generados = servicio.generar(
                List.of(cita), ahora, Duration.ofHours(24));

        assertEquals(1, generados.size());
        AvisoPreparacion aviso = generados.get(0);
        assertEquals(1, aviso.idSolicitud());
        assertEquals("12345678Z", aviso.dniPaciente());
        assertEquals("TAC_CRANEAL", aviso.prueba());
        assertEquals(cita.hueco().fecha(), aviso.fecha());
        assertEquals(cita.hueco().inicio(), aviso.hora());
        assertEquals("Ayuno de 4 horas", aviso.instrucciones());
        assertEquals(List.of(aviso), registro.dePaciente("12345678z"));
    }

    @Test
    void noGeneraAvisoCuandoLaPruebaNoNecesitaPreparacion() {
        ServicioAvisosPreparacion servicio = servicio(
                configuracion("RX_TORAX", null), new RegistroAvisosPreparacion());

        assertEquals(List.of(), servicio.generar(
                List.of(cita(1, "RX_TORAX", ahora.plusDays(2), EstadoSolicitud.CITADA)),
                ahora,
                Duration.ofHours(24)));
    }

    @Test
    void soloGeneraAvisoSiLaCitaCumpleLaAntelacionMinima() {
        ServicioAvisosPreparacion servicio = servicio(
                configuracion("TAC_CRANEAL", "Ayuno de 4 horas"),
                new RegistroAvisosPreparacion());

        assertEquals(List.of(), servicio.generar(
                List.of(cita(1, "TAC_CRANEAL", ahora.plusHours(23), EstadoSolicitud.CITADA)),
                ahora,
                Duration.ofHours(24)));
        assertEquals(1, servicio.generar(
                List.of(cita(2, "TAC_CRANEAL", ahora.plusHours(24), EstadoSolicitud.CITADA)),
                ahora,
                Duration.ofHours(24)).size());
    }

    @Test
    void ignoraTiposSinConfiguracionYSolicitudesQueNoEstanCitadas() {
        ServicioAvisosPreparacion servicio = servicio(
                configuracion("TAC_CRANEAL", "Ayuno de 4 horas"),
                new RegistroAvisosPreparacion());

        List<AvisoPreparacion> generados = servicio.generar(List.of(
                cita(1, "TIPO_DESCONOCIDO", ahora.plusDays(2), EstadoSolicitud.CITADA),
                cita(2, "TAC_CRANEAL", ahora.plusDays(2), EstadoSolicitud.PENDIENTE),
                cita(3, "TAC_CRANEAL", ahora.minusHours(1), EstadoSolicitud.CITADA)),
                ahora, Duration.ofHours(24));

        assertEquals(List.of(), generados);
    }

    @Test
    void noDuplicaAvisosEnEjecucionesRepetidas() {
        RegistroAvisosPreparacion registro = new RegistroAvisosPreparacion();
        ServicioAvisosPreparacion servicio = servicio(
                configuracion("TAC_CRANEAL", "Ayuno de 4 horas"), registro);
        List<Cita> citas = List.of(
                cita(1, "TAC_CRANEAL", ahora.plusDays(2), EstadoSolicitud.CITADA));

        assertEquals(1, servicio.generar(citas, ahora, Duration.ofHours(24)).size());
        assertEquals(0, servicio.generar(citas, ahora, Duration.ofHours(24)).size());
        assertEquals(1, registro.dePaciente("12345678Z").size());
    }

    @Test
    void rechazaUnaAntelacionMinimaNoPositiva() {
        ServicioAvisosPreparacion servicio = servicio(
                configuracion("TAC_CRANEAL", "Ayuno de 4 horas"),
                new RegistroAvisosPreparacion());

        assertThrows(IllegalArgumentException.class,
                () -> servicio.generar(List.of(), ahora, Duration.ZERO));
    }
}
