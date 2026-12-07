package es.uclm.esi.iso2.realizacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RegistroRealizacionTest {
    private static final String DNI = "12345678Z";
    private static final Instant REALIZACION = Instant.parse("2026-12-07T10:15:00Z");
    private SolicitudPruebas solicitudes;
    private SolicitudPrueba pendiente;
    private RegistroRealizacion registro;

    @BeforeEach
    void preparar() {
        solicitudes = new SolicitudPruebas(DNI::equals);
        pendiente = solicitudes.solicitar(DNI, "TAC", "Control", "Seguimiento", Prioridad.ORDINARIO);
        registro = registroEn(REALIZACION);
    }

    @Test
    @DisplayName("CP-CU17-01 · Registrar y volver a consultar")
    void registraUnaPruebaCitadaYConservaLosDatosAlConsultar() {
        SolicitudPrueba citada = solicitudes.marcarCitada(pendiente.getId());

        SolicitudPrueba realizada = registro.registrarRealizacion(citada.getId());

        assertEquals(1, citada.getId());
        assertNull(citada.getFechaRealizacion());
        assertEquals(EstadoSolicitud.REALIZADA, realizada.getEstado());
        assertEquals(REALIZACION, realizada.getFechaRealizacion());
        assertEquals(citada.getFecha(), realizada.getFecha());
        assertEquals(citada.getId(), realizada.getId());
        assertEquals(citada.getDniPaciente(), realizada.getDniPaciente());
        assertEquals(citada.getTipoPrueba(), realizada.getTipoPrueba());
        assertEquals(citada.getIndicacionClinica(), realizada.getIndicacionClinica());
        assertEquals(citada.getJustificacion(), realizada.getJustificacion());
        assertEquals(citada.getPrioridad(), realizada.getPrioridad());
        assertSame(realizada, solicitudes.buscarPorId(citada.getId()));
        assertSame(realizada, solicitudes.solicitudesDe(DNI).getFirst());
    }

    @ParameterizedTest(name = "CP-CU17-02 · Identificador inválido {0}")
    @ValueSource(longs = {-1, 0})
    void rechazaIdentificadoresNoPositivos(long id) {
        assertThrows(IllegalArgumentException.class, () -> registro.registrarRealizacion(id));

        assertNull(solicitudes.buscarPorId(id));
        assertSame(pendiente, solicitudes.buscarPorId(pendiente.getId()));
    }

    @Test
    @DisplayName("CP-CU17-03 · Solicitud inexistente")
    void rechazaUnaSolicitudInexistente() {
        long idInexistente = pendiente.getId() + 1;

        assertThrows(NoSuchElementException.class, () -> registro.registrarRealizacion(idInexistente));

        assertNull(solicitudes.buscarPorId(idInexistente));
        assertSame(pendiente, solicitudes.buscarPorId(pendiente.getId()));
    }

    @Test
    @DisplayName("CP-CU17-04 · Prueba sin cita vigente")
    void conservaLaSolicitudPendienteCuandoNoTieneCita() {
        long id = pendiente.getId();

        assertThrows(IllegalStateException.class, () -> registro.registrarRealizacion(id));

        assertSame(pendiente, solicitudes.buscarPorId(id));
        assertEquals(EstadoSolicitud.PENDIENTE, pendiente.getEstado());
        assertNull(pendiente.getFechaRealizacion());
    }

    @Test
    @DisplayName("CP-CU17-05 · Segundo intento de realización")
    void conservaLaFechaOriginalSiSeIntentaRealizarOtraVez() {
        long id = pendiente.getId();
        solicitudes.marcarCitada(id);
        SolicitudPrueba realizada = registro.registrarRealizacion(id);
        RegistroRealizacion segundoRegistro = registroEn(REALIZACION.plusSeconds(60));

        assertThrows(IllegalStateException.class, () -> segundoRegistro.registrarRealizacion(id));

        assertSame(realizada, solicitudes.buscarPorId(id));
        assertEquals(EstadoSolicitud.REALIZADA, realizada.getEstado());
        assertEquals(REALIZACION, realizada.getFechaRealizacion());
    }

    @Test
    @DisplayName("CP-CU17-06 · Dos intentos simultáneos")
    void soloUnoDeDosIntentosSimultaneosRegistraLaRealizacion() throws Exception {
        long id = pendiente.getId();
        solicitudes.marcarCitada(id);
        RegistroRealizacion otroRegistro = registroEn(REALIZACION.plusSeconds(1));
        CountDownLatch listos = new CountDownLatch(2);
        CountDownLatch salida = new CountDownLatch(1);

        try (var ejecutor = Executors.newFixedThreadPool(2)) {
            var primero = ejecutor.submit(() -> intentar(registro, id, listos, salida));
            var segundo = ejecutor.submit(() -> intentar(otroRegistro, id, listos, salida));
            try {
                assertTrue(listos.await(5, TimeUnit.SECONDS), "Los dos intentos deben estar listos");
            } finally {
                salida.countDown();
            }

            var resultadoPrimero = primero.get(5, TimeUnit.SECONDS);
            var resultadoSegundo = segundo.get(5, TimeUnit.SECONDS);
            assertEquals(1, resultadoPrimero.stream().count() + resultadoSegundo.stream().count());
            SolicitudPrueba ganadora = resultadoPrimero.or(() -> resultadoSegundo).orElseThrow();
            assertSame(ganadora, solicitudes.buscarPorId(id));
            assertEquals(EstadoSolicitud.REALIZADA, ganadora.getEstado());
            assertEquals(resultadoPrimero.isPresent() ? REALIZACION : REALIZACION.plusSeconds(1),
                    ganadora.getFechaRealizacion());
        }
    }

    private RegistroRealizacion registroEn(Instant instante) {
        return new RegistroRealizacion(solicitudes, Clock.fixed(instante, ZoneOffset.UTC));
    }

    private static Optional<SolicitudPrueba> intentar(RegistroRealizacion registro, long id,
            CountDownLatch listos, CountDownLatch salida) throws InterruptedException {
        listos.countDown();
        salida.await();
        try {
            return Optional.of(registro.registrarRealizacion(id));
        } catch (IllegalStateException rechazada) {
            return Optional.empty();
        }
    }
}
