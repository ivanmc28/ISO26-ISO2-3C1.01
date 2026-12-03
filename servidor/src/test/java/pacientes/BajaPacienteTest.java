package pacientes;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class BajaPacienteTest {
    private static final String DNI = "12345678Z";
    private static final Instant FECHA_SERVIDOR = Instant.parse("2026-12-03T17:00:00Z");

    private RegistroPacientes registro;
    private AltaPaciente alta;
    private ModificarPaciente modificacion;
    private BajaPaciente baja;
    private Paciente fichaActual;
    private List<CambioPaciente> historialPrevio;

    @BeforeEach
    void prepararRegistroCompartidoConUnCambioPrevio() {
        registro = new RegistroPacientes(Clock.fixed(FECHA_SERVIDOR, ZoneOffset.UTC));
        alta = new AltaPaciente(registro);
        modificacion = new ModificarPaciente(registro);
        baja = new BajaPaciente(registro);
        alta.darDeAlta(new Paciente(DNI, "Ana", "López", 32, "600000000"));
        fichaActual = new Paciente(DNI, "Ana", "López", 32, "600000001");
        modificacion.modificar(DNI, fichaActual, "admision-01");
        historialPrevio = List.of(new CambioPaciente(DNI, DNI, "admision-01", FECHA_SERVIDOR));
    }

    @Test
    @DisplayName("CP22-01 · La baja deja la ficha consultable")
    void daDeBajaUnaFichaActiva() {
        assertDoesNotThrow(() -> baja.darDeBaja(DNI));

        assertFalse(alta.buscarPorDni(DNI).estaActivo());
    }

    @Test
    @DisplayName("CP22-02 · Se conservan los datos, el historial y las otras fichas")
    void conservaFichaHistorialYOtrosPacientes() {
        Paciente otraFicha = new Paciente("87654321X", "Luis", "Ruiz", 40, "600000002");
        alta.darDeAlta(otraFicha);

        baja.darDeBaja(DNI);

        comprobarFicha(fichaActual, alta.buscarPorDni(DNI), false);
        comprobarFicha(otraFicha, alta.buscarPorDni(otraFicha.getDni()), true);
        assertEquals(historialPrevio, modificacion.consultarCambios());
    }

    @Test
    @DisplayName("CP22-03 · El DNI se normaliza al solicitar la baja")
    void aceptaElDniConEspaciosYMinusculas() {
        baja.darDeBaja(" 12345678z ");

        comprobarFicha(fichaActual, alta.buscarPorDni(DNI), false);
    }

    @ParameterizedTest(name = "CP22-04 / CP22-05 · DNI ausente [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void rechazaUnDniAusenteSinCambios(String dni) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> baja.darDeBaja(dni));

        assertEquals("El DNI es obligatorio", error.getMessage());
        comprobarFicha(fichaActual, alta.buscarPorDni(DNI), true);
        assertEquals(historialPrevio, modificacion.consultarCambios());
    }

    @Test
    @DisplayName("CP22-05 · El DNI registrado de un carácter permite la baja")
    void aceptaElDniRegistradoDeUnCaracter() {
        Paciente ficha = new Paciente("Z", "Luis", "Ruiz", 40, "600000002");
        alta.darDeAlta(ficha);

        baja.darDeBaja("Z");

        comprobarFicha(ficha, alta.buscarPorDni("Z"), false);
    }

    @Test
    @DisplayName("CP22-06 · Un DNI inexistente se rechaza sin cambios")
    void rechazaUnaFichaInexistente() {
        String dniInexistente = "00000000T";

        NoSuchElementException error = assertThrows(NoSuchElementException.class,
                () -> baja.darDeBaja(dniInexistente));

        assertEquals("El paciente no existe", error.getMessage());
        assertNull(alta.buscarPorDni(dniInexistente));
        comprobarFicha(fichaActual, alta.buscarPorDni(DNI), true);
        assertEquals(historialPrevio, modificacion.consultarCambios());
    }

    @Test
    @DisplayName("CP22-07 · Repetir una baja conserva la ficha y su historial")
    void rechazaUnaSegundaBaja() {
        baja.darDeBaja(DNI);

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> baja.darDeBaja(DNI));

        assertEquals("El paciente ya está de baja", error.getMessage());
        comprobarFicha(fichaActual, alta.buscarPorDni(DNI), false);
        assertEquals(historialPrevio, modificacion.consultarCambios());
    }

    @Test
    @DisplayName("CP22-08 · Una ficha de baja conserva reservado su DNI")
    void elAltaNoPuedeReutilizarElDniDeUnaFichaDeBaja() {
        baja.darDeBaja(DNI);
        Paciente otraFicha = new Paciente(" 12345678z ", "Luis", "Ruiz", 40, "600000002");

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> alta.darDeAlta(otraFicha));

        assertEquals("Ya existe un paciente con ese DNI", error.getMessage());
        comprobarFicha(fichaActual, alta.buscarPorDni(DNI), false);
        assertEquals(historialPrevio, modificacion.consultarCambios());
    }

    @Test
    @DisplayName("CP22-09 · Solo un paciente activo puede pedir citas nuevas")
    void pierdeLaElegibilidadAlDarseDeBaja() {
        assertTrue(registro.puedePedirCitas(DNI));

        baja.darDeBaja(DNI);

        assertFalse(registro.puedePedirCitas(DNI));
        assertFalse(registro.puedePedirCitas("00000000T"));
    }

    @Test
    @DisplayName("CP22-28 · Una ficha activa permite ejecutar la operación una vez bajo el bloqueo del registro")
    void ejecutaLaOperacionParaUnDniActivoNormalizado() {
        List<String> ejecuciones = new ArrayList<>();
        Object resultadoEsperado = new Object();

        Object resultado = registro.conPacienteAptoParaCita(" 12345678z ", () -> {
            assertTrue(Thread.holdsLock(registro));
            ejecuciones.add("asignación");
            return resultadoEsperado;
        });

        assertSame(resultadoEsperado, resultado);
        assertEquals(List.of("asignación"), ejecuciones);
        assertEquals(historialPrevio, modificacion.consultarCambios());
    }

    @Test
    @DisplayName("CP22-29 · La baja impide ejecutar otra operación y conserva los efectos previos")
    void rechazaOtraOperacionDespuesDeLaBaja() {
        List<String> operacionesEjecutadas = new ArrayList<>();
        registro.conPacienteAptoParaCita(DNI, () -> operacionesEjecutadas.add("primera"));
        baja.darDeBaja(DNI);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> registro.conPacienteAptoParaCita(DNI, () -> operacionesEjecutadas.add("segunda")));

        assertEquals("El paciente no está habilitado para recibir nuevas citas", error.getMessage());
        assertEquals(List.of("primera"), operacionesEjecutadas);
        comprobarFicha(fichaActual, alta.buscarPorDni(DNI), false);
        assertEquals(historialPrevio, modificacion.consultarCambios());
    }

    @ParameterizedTest(name = "CP22-30 · DNI no registrado o ausente [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "00000000T"})
    void rechazaUnDniSinFichaActiva(String dni) {
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> registro.conPacienteAptoParaCita(dni, () -> fail("Se ejecutó una operación sin ficha activa")));

        assertEquals("El paciente no está habilitado para recibir nuevas citas", error.getMessage());
        comprobarFicha(fichaActual, alta.buscarPorDni(DNI), true);
        assertEquals(historialPrevio, modificacion.consultarCambios());
    }

    @Test
    @DisplayName("CP22-30 · Un DNI de un carácter permite ejecutar la operación si está registrado")
    void aceptaUnDniRegistradoDeUnCaracter() {
        alta.darDeAlta(new Paciente("Z", "Luis", "Ruiz", 40, "600000002"));

        String resultado = registro.conPacienteAptoParaCita("Z", () -> "resultado de prueba");

        assertEquals("resultado de prueba", resultado);
    }

    @Test
    @DisplayName("CP22-22 · Corregir el DNI conserva el estado de baja")
    void cambiarElDniNoReactivaUnaFicha() {
        baja.darDeBaja(DNI);
        Paciente fichaCorregida = new Paciente("87654321X", "Ana", "López", 32, "600000001");

        modificacion.modificar(DNI, fichaCorregida, "admision-02");

        assertNull(alta.buscarPorDni(DNI));
        comprobarFicha(fichaCorregida, alta.buscarPorDni(fichaCorregida.getDni()), false);
        assertFalse(registro.puedePedirCitas(fichaCorregida.getDni()));
    }

    private static void comprobarFicha(Paciente esperada, Paciente real, boolean activa) {
        assertNotNull(real);
        assertAll(
                () -> assertEquals(esperada.getDni(), real.getDni()),
                () -> assertEquals(esperada.getNombre(), real.getNombre()),
                () -> assertEquals(esperada.getApellido(), real.getApellido()),
                () -> assertEquals(esperada.getEdad(), real.getEdad()),
                () -> assertEquals(esperada.getTelefono(), real.getTelefono()),
                () -> assertEquals(activa, real.estaActivo()));
    }
}
