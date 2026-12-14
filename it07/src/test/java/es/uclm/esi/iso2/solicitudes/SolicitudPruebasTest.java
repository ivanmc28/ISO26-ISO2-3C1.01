package es.uclm.esi.iso2.solicitudes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class SolicitudPruebasTest {
    private final Set<String> altas = Set.of("12345678Z");
    private SolicitudPruebas solicitudes;

    @BeforeEach
    void preparar() {
        solicitudes = new SolicitudPruebas(altas::contains);
    }

    @Test
    void solicitudValidaQuedaPendienteYRegistrada() {
        SolicitudPrueba s = solicitudes.solicitar("12345678Z", "TAC", "Dolor torácico", "Descartar embolia",
                Prioridad.URGENTE);

        assertEquals(EstadoSolicitud.PENDIENTE, s.getEstado());
        assertEquals("12345678Z", s.getDniPaciente());
        assertEquals("TAC", s.getTipoPrueba());
        assertEquals("Dolor torácico", s.getIndicacionClinica());
        assertEquals("Descartar embolia", s.getJustificacion());
        assertEquals(Prioridad.URGENTE, s.getPrioridad());
        assertNotNull(s.getFecha());
        assertEquals(s, solicitudes.buscarPorId(s.getId()));
    }

    @ParameterizedTest
    @EnumSource(Prioridad.class)
    void aceptaCadaPrioridad(Prioridad prioridad) {
        SolicitudPrueba s = solicitudes.solicitar("12345678Z", "Radiografía", "Tos", "Valorar neumonía", prioridad);
        assertEquals(prioridad, s.getPrioridad());
    }

    @Test
    void asignaIdentificadoresDistintosYListaPorPaciente() {
        SolicitudPrueba a = solicitudes.solicitar("12345678Z", "TAC", "A", "B", Prioridad.ORDINARIO);
        SolicitudPrueba b = solicitudes.solicitar(" 12345678z ", "RM", "C", "D", Prioridad.PREFERENTE);

        assertNotEquals(a.getId(), b.getId());
        assertEquals(2, solicitudes.solicitudesDe("12345678Z").size());
        assertEquals(a, solicitudes.solicitudesDe("12345678Z").get(0));
        assertEquals("12345678Z", b.getDniPaciente());
    }

    @Test
    void listaVaciaSiNoHaySolicitudesODniNulo() {
        assertTrue(solicitudes.solicitudesDe("12345678Z").isEmpty());
        assertTrue(solicitudes.solicitudesDe(null).isEmpty());
        assertNull(solicitudes.buscarPorId(99));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void indicacionClinicaObligatoria(String valor) {
        assertThrows(IllegalArgumentException.class,
                () -> solicitudes.solicitar("12345678Z", "TAC", valor, "Justif", Prioridad.URGENTE));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void justificacionObligatoria(String valor) {
        assertThrows(IllegalArgumentException.class,
                () -> solicitudes.solicitar("12345678Z", "TAC", "Indic", valor, Prioridad.URGENTE));
    }

    @Test
    void prioridadObligatoria() {
        assertThrows(IllegalArgumentException.class,
                () -> solicitudes.solicitar("12345678Z", "TAC", "Indic", "Justif", null));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void dniYTipoDePruebaObligatorios(String valor) {
        assertThrows(IllegalArgumentException.class,
                () -> solicitudes.solicitar(valor, "TAC", "Indic", "Justif", Prioridad.URGENTE));
        assertThrows(IllegalArgumentException.class,
                () -> solicitudes.solicitar("12345678Z", valor, "Indic", "Justif", Prioridad.URGENTE));
    }

    @Test
    void pacienteNoDadoDeAltaSeRechazaYNoSeRegistra() {
        assertThrows(IllegalStateException.class,
                () -> solicitudes.solicitar("00000000T", "TAC", "Indic", "Justif", Prioridad.URGENTE));
        assertTrue(solicitudes.solicitudesDe("00000000T").isEmpty());
    }

    @Test
    void solicitudInvalidaNoConsultaAlServicioNiRegistra() {
        boolean[] consultado = {false};
        SolicitudPruebas otras = new SolicitudPruebas(dni -> {
            consultado[0] = true;
            return true;
        });
        assertThrows(IllegalArgumentException.class,
                () -> otras.solicitar("12345678Z", "TAC", "", "Justif", Prioridad.URGENTE));
        assertTrue(!consultado[0]);
        assertNull(otras.buscarPorId(1));
    }

    @Test
    void servicioDePacientesObligatorio() {
        assertThrows(IllegalArgumentException.class, () -> new SolicitudPruebas(null));
    }

    @Test
    @DisplayName("CP31-47 fecha las solicitudes con el reloj indicado y las lista en orden de alta")
    void fechaConRelojYListaEnOrden() {
        LocalDateTime instante = LocalDateTime.of(2027, 1, 12, 23, 59);
        SolicitudPruebas conReloj = new SolicitudPruebas(altas::contains,
                Clock.fixed(instante.toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
        SolicitudPrueba primera = conReloj.solicitar("12345678Z", "TAC", "Dolor", "Descartar", Prioridad.URGENTE);
        SolicitudPrueba segunda = conReloj.solicitar("12345678Z", "Resonancia", "Dolor", "Descartar",
                Prioridad.ORDINARIO);

        assertEquals(instante, primera.getFecha());
        assertEquals(List.of(primera, segunda), conReloj.listar());
        assertTrue(solicitudes.listar().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new SolicitudPruebas(altas::contains, null));
    }

    @Test
    void devolverACitaPendientePermiteVolverACitarLaSolicitud() {
        SolicitudPrueba solicitud = solicitudes.solicitar(
                "12345678Z", "TAC", "Indic", "Justif", Prioridad.URGENTE);

        assertThrows(IllegalStateException.class,
                () -> solicitudes.devolverAPendiente(solicitud.getId()));

        solicitudes.marcarCitada(solicitud.getId());
        solicitudes.devolverAPendiente(solicitud.getId());

        assertEquals(EstadoSolicitud.PENDIENTE, solicitud.getEstado());

        solicitudes.marcarCitada(solicitud.getId());
        assertEquals(EstadoSolicitud.CITADA, solicitud.getEstado());
    }
}
