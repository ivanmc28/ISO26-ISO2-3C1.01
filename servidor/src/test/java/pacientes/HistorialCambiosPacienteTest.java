package pacientes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class HistorialCambiosPacienteTest {
    private static final Instant FECHA_SERVIDOR = Instant.parse("2026-11-23T17:00:00Z");
    private AltaPaciente alta;
    private ModificarPaciente modificacion;

    @BeforeEach
    void prepararRegistroConRelojDelServidor() {
        RegistroPacientes registro = new RegistroPacientes(Clock.fixed(FECHA_SERVIDOR, ZoneOffset.UTC));
        alta = new AltaPaciente(registro);
        modificacion = new ModificarPaciente(registro);
        alta.darDeAlta(new Paciente("12345678Z", "José", "Gómez", 32, "600000000"));
    }

    @Test
    void unAltaNoGeneraUnaModificacionEnElHistorial() {
        // Ejecutar
        List<CambioPaciente> historial = modificacion.consultarCambios();

        // Comprobar
        assertTrue(historial.isEmpty());
    }

    @Test
    void registraAutorHoraDelServidorYDnisDelCambio() {
        // Preparar
        Paciente nuevosDatos = new Paciente(" 87654321x ", "Luis", "López", 40, "600000001");

        // Ejecutar
        modificacion.modificar(" 12345678z ", nuevosDatos, "admision-01");

        // Comprobar
        List<CambioPaciente> historial = modificacion.consultarCambios();
        assertEquals(1, historial.size());
        assertEquals("12345678Z", historial.getFirst().dniAnterior());
        assertEquals("87654321X", historial.getFirst().dniNuevo());
        assertEquals("admision-01", historial.getFirst().idUsuario());
        assertEquals(FECHA_SERVIDOR, historial.getFirst().fechaHora());
        assertEquals("Luis", alta.buscarPorDni("87654321X").getNombre());
        assertNull(alta.buscarPorDni("12345678Z"));
    }

    @Test
    void conservaTodosLosCambiosEnOrdenInclusoAlCambiarDeDni() {
        // Preparar
        Paciente primeraFicha = new Paciente("87654321X", "Luis", "López", 40, "600000001");
        Paciente segundaFicha = new Paciente("87654321X", "Pedro", "Ruiz", 50, "600000002");

        // Ejecutar
        modificacion.modificar("12345678Z", primeraFicha, "admision-01");
        modificacion.modificar("87654321X", segundaFicha, "admision-02");

        // Comprobar
        assertEquals(List.of(
                new CambioPaciente("12345678Z", "87654321X", "admision-01", FECHA_SERVIDOR),
                new CambioPaciente("87654321X", "87654321X", "admision-02", FECHA_SERVIDOR)),
                modificacion.consultarCambios());
        assertEquals("Pedro", alta.buscarPorDni("87654321X").getNombre());
    }

    @ParameterizedTest(name = "Identificador de usuario ausente [{0}] rechaza la modificación")
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rechazaUsuarioAusenteSinCambios(String idUsuario) {
        // Preparar
        Paciente nuevosDatos = new Paciente("87654321X", "Luis", "López", 40, "600000001");

        // Ejecutar
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> modificacion.modificar("12345678Z", nuevosDatos, idUsuario));

        // Comprobar
        assertEquals("El identificador de usuario es obligatorio", error.getMessage());
        comprobarFichaOriginal();
        assertTrue(modificacion.consultarCambios().isEmpty());
    }

    @Test
    void rechazosNoBorranNiAnadenEntradasAlHistorial() {
        // Preparar
        Paciente original = alta.buscarPorDni("12345678Z");
        modificacion.modificar("12345678Z", original, "admision-01");
        List<CambioPaciente> historial = modificacion.consultarCambios();
        Paciente otro = new Paciente("87654321X", "Pedro", "Ruiz", 50, "600000002");
        alta.darDeAlta(otro);
        Paciente invalido = new Paciente("12345678Z", "", "Gómez", 32, "600000000");

        // Ejecutar y comprobar cada rechazo.
        assertThrows(NoSuchElementException.class,
                () -> modificacion.modificar("00000000T", original, "admision-02"));
        assertEquals(historial, modificacion.consultarCambios());
        assertThrows(IllegalArgumentException.class,
                () -> modificacion.modificar("12345678Z", invalido, "admision-02"));
        assertEquals(historial, modificacion.consultarCambios());
        assertThrows(IllegalStateException.class,
                () -> modificacion.modificar("12345678Z", otro, "admision-02"));
        assertEquals(historial, modificacion.consultarCambios());
        assertEquals("José", alta.buscarPorDni("12345678Z").getNombre());
        assertEquals("Pedro", alta.buscarPorDni("87654321X").getNombre());
    }

    @Test
    void lasConsultasDelHistorialSonInmutablesYEstables() {
        // Preparar
        Paciente ficha = alta.buscarPorDni("12345678Z");
        modificacion.modificar("12345678Z", ficha, "admision-01");
        List<CambioPaciente> consultaAnterior = modificacion.consultarCambios();

        // Ejecutar
        assertThrows(UnsupportedOperationException.class, () -> consultaAnterior.clear());
        modificacion.modificar("12345678Z", ficha, "admision-02");

        // Comprobar
        assertEquals(1, consultaAnterior.size());
        assertEquals("admision-01", consultaAnterior.getFirst().idUsuario());
        assertEquals(2, modificacion.consultarCambios().size());
    }

    @Test
    void unFalloDelRelojConservaLaFichaYElHistorial() {
        // Preparar
        Clock relojFallido = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zona) {
                return this;
            }

            @Override
            public Instant instant() {
                throw new IllegalStateException("Reloj no disponible");
            }
        };
        RegistroPacientes registro = new RegistroPacientes(relojFallido);
        alta = new AltaPaciente(registro);
        modificacion = new ModificarPaciente(registro);
        alta.darDeAlta(new Paciente("12345678Z", "José", "Gómez", 32, "600000000"));
        Paciente nuevosDatos = new Paciente("87654321X", "Luis", "López", 40, "600000001");

        // Ejecutar
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> modificacion.modificar("12345678Z", nuevosDatos, "admision-01"));

        // Comprobar
        assertEquals("Reloj no disponible", error.getMessage());
        comprobarFichaOriginal();
        assertTrue(modificacion.consultarCambios().isEmpty());
    }

    private void comprobarFichaOriginal() {
        Paciente ficha = alta.buscarPorDni("12345678Z");
        assertEquals("12345678Z", ficha.getDni());
        assertEquals("José", ficha.getNombre());
        assertEquals("Gómez", ficha.getApellido());
        assertEquals(32, ficha.getEdad());
        assertEquals("600000000", ficha.getTelefono());
        assertNull(alta.buscarPorDni("87654321X"));
    }
}
