package pacientes;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ModificarPacienteTest {
    private AltaPaciente alta;
    private ModificarPaciente modificacion;

    @BeforeEach
    void prepararRegistroCompartido() {
        RegistroPacientes registro = new RegistroPacientes();
        alta = new AltaPaciente(registro);
        modificacion = new ModificarPaciente(registro);
        alta.darDeAlta(new Paciente("12345678Z", "José", "Gómez", 32, "600000000"));
    }

    @Test
    void actualizaTodosLosDatosYLosComparteConElAlta() {
        // Preparar
        Paciente nuevosDatos = new Paciente("12345678Z", "Luis", "López", 40, "600000001");

        // Ejecutar
        modificacion.modificar("12345678Z", nuevosDatos, "admision-01");

        // Comprobar
        comprobarFicha(nuevosDatos, alta.buscarPorDni("12345678Z"));
    }

    @Test
    void cambiarDniActualizaLaClaveYLiberalaAnterior() {
        // Preparar
        Paciente nuevosDatos = new Paciente("87654321X", "Luis", "López", 40, "600000001");

        // Ejecutar
        modificacion.modificar("12345678Z", nuevosDatos, "admision-01");

        // Comprobar
        assertNull(alta.buscarPorDni("12345678Z"));
        comprobarFicha(nuevosDatos, alta.buscarPorDni("87654321X"));
        Paciente otraFicha = new Paciente("12345678Z", "Pedro", "Ruiz", 50, "600000002");
        assertDoesNotThrow(() -> alta.darDeAlta(otraFicha));
        comprobarFicha(otraFicha, alta.buscarPorDni("12345678Z"));
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> alta.darDeAlta(nuevosDatos));
        assertEquals("Ya existe un paciente con ese DNI", error.getMessage());
        comprobarFicha(nuevosDatos, alta.buscarPorDni("87654321X"));
    }

    @ParameterizedTest(name = "Buscar por {0} y guardar como {1} identifica la misma ficha")
    @CsvSource({"12345678Z, 12345678Z", "' 12345678z ', ' 12345678z '",
        "' 12345678z ', 87654321X"})
    void normalizaElDniActualYElNuevo(String dniActual, String dniNuevo) {
        // Preparar
        Paciente nuevosDatos = new Paciente(dniNuevo, "Luis", "López", 40, "600000001");

        // Ejecutar
        modificacion.modificar(dniActual, nuevosDatos, "admision-01");

        // Comprobar
        comprobarFicha(nuevosDatos, alta.buscarPorDni(dniNuevo.strip().toUpperCase(java.util.Locale.ROOT)));
    }

    @Test
    void rechazaPacienteInexistenteSinCrearUnaFicha() {
        // Preparar
        Paciente originales = alta.buscarPorDni("12345678Z");
        Paciente nuevosDatos = new Paciente("87654321X", "Luis", "López", 40, "600000001");

        // Ejecutar
        NoSuchElementException error = assertThrows(NoSuchElementException.class,
                () -> modificacion.modificar("00000000T", nuevosDatos, "admision-01"));

        // Comprobar
        assertEquals("El paciente no existe", error.getMessage());
        comprobarFicha(originales, alta.buscarPorDni("12345678Z"));
        assertNull(alta.buscarPorDni("87654321X"));
        assertNull(alta.buscarPorDni("00000000T"));
    }

    @ParameterizedTest(name = "DNI actual ausente [{0}] conserva la ficha")
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rechazaDniActualAusente(String dniActual) {
        // Preparar
        Paciente original = alta.buscarPorDni("12345678Z");

        // Ejecutar
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> modificacion.modificar(dniActual, original, "admision-01"));

        // Comprobar
        assertEquals("El DNI actual es obligatorio", error.getMessage());
        comprobarFicha(original, alta.buscarPorDni("12345678Z"));
    }

    @ParameterizedTest(name = "Datos inválidos: {5}")
    @CsvSource({
        ", Luis, López, 40, 600000001, El DNI es obligatorio",
        "'', Luis, López, 40, 600000001, El DNI es obligatorio",
        "' ', Luis, López, 40, 600000001, El DNI es obligatorio",
        "87654321X, , López, 40, 600000001, El nombre es obligatorio",
        "87654321X, '', López, 40, 600000001, El nombre es obligatorio",
        "87654321X, ' ', López, 40, 600000001, El nombre es obligatorio",
        "87654321X, Luis, , 40, 600000001, El apellido es obligatorio",
        "87654321X, Luis, '', 40, 600000001, El apellido es obligatorio",
        "87654321X, Luis, ' ', 40, 600000001, El apellido es obligatorio",
        "87654321X, Luis, López, 40, , El teléfono es obligatorio",
        "87654321X, Luis, López, 40, '', El teléfono es obligatorio",
        "87654321X, Luis, López, 40, ' ', El teléfono es obligatorio",
        "87654321X, Luis, López, , 600000001, La edad es obligatoria y debe ser mayor o igual a cero",
        "87654321X, Luis, López, -1, 600000001, La edad es obligatoria y debe ser mayor o igual a cero"
    })
    void aplicaLasValidacionesDelAltaYConservaLaFicha(String dni, String nombre, String apellido,
            Integer edad, String telefono, String mensaje) {
        // Preparar
        Paciente original = alta.buscarPorDni("12345678Z");
        Paciente nuevosDatos = new Paciente(dni, nombre, apellido, edad, telefono);

        // Ejecutar
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> modificacion.modificar("12345678Z", nuevosDatos, "admision-01"));

        // Comprobar
        assertEquals(mensaje, error.getMessage());
        comprobarFicha(original, alta.buscarPorDni("12345678Z"));
        assertNull(alta.buscarPorDni("87654321X"));
    }

    @Test
    void rechazaFichaNulaYPermiteUnaCorreccionPosterior() {
        // Preparar
        Paciente original = alta.buscarPorDni("12345678Z");

        // Ejecutar
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> modificacion.modificar("12345678Z", null, "admision-01"));

        // Comprobar
        assertEquals("El paciente es obligatorio", error.getMessage());
        comprobarFicha(original, alta.buscarPorDni("12345678Z"));
        Paciente nuevosDatos = new Paciente("87654321X", "Luis", "López", 40, "600000001");
        modificacion.modificar("12345678Z", nuevosDatos, "admision-01");
        comprobarFicha(nuevosDatos, alta.buscarPorDni("87654321X"));
        assertNull(alta.buscarPorDni("12345678Z"));
    }

    @ParameterizedTest(name = "Edad límite válida {0}")
    @ValueSource(ints = {0, 1})
    void admiteElLimiteInferiorDeEdad(int edad) {
        // Preparar
        Paciente nuevosDatos = new Paciente("12345678Z", "Luis", "López", edad, "600000001");

        // Ejecutar
        assertDoesNotThrow(() -> modificacion.modificar("12345678Z", nuevosDatos, "admision-01"));

        // Comprobar
        comprobarFicha(nuevosDatos, alta.buscarPorDni("12345678Z"));
    }

    @ParameterizedTest(name = "DNI ocupado [{0}] conserva ambas fichas")
    @ValueSource(strings = {"87654321X", " 87654321x "})
    void rechazaDniDeOtroPaciente(String dniNuevo) {
        // Preparar
        Paciente original = alta.buscarPorDni("12345678Z");
        Paciente otro = new Paciente("87654321X", "Pedro", "Ruiz", 50, "600000002");
        alta.darDeAlta(otro);
        Paciente nuevosDatos = new Paciente(dniNuevo, "Luis", "López", 40, "600000001");

        // Ejecutar
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> modificacion.modificar("12345678Z", nuevosDatos, "admision-01"));

        // Comprobar
        assertEquals("Ya existe un paciente con ese DNI", error.getMessage());
        comprobarFicha(original, alta.buscarPorDni("12345678Z"));
        comprobarFicha(otro, alta.buscarPorDni("87654321X"));
    }

    @Test
    void lasMutacionesExternasNoCambianLaFichaModificada() {
        // Preparar
        Paciente nuevosDatos = new Paciente("87654321X", "Luis", "López", 40, "600000001");
        modificacion.modificar("12345678Z", nuevosDatos, "admision-01");

        // Ejecutar
        nuevosDatos.setDni("00000000T");
        nuevosDatos.setNombre("Cambio externo");
        Paciente consulta = alta.buscarPorDni("87654321X");
        consulta.setApellido("Apellido externo");

        // Comprobar
        comprobarFicha(new Paciente("87654321X", "Luis", "López", 40, "600000001"),
                alta.buscarPorDni("87654321X"));
        assertNull(alta.buscarPorDni("00000000T"));
    }

    private static void comprobarFicha(Paciente esperada, Paciente real) {
        assertNotNull(real);
        assertAll(
                () -> assertEquals(esperada.getDni(), real.getDni()),
                () -> assertEquals(esperada.getNombre(), real.getNombre()),
                () -> assertEquals(esperada.getApellido(), real.getApellido()),
                () -> assertEquals(esperada.getEdad(), real.getEdad()),
                () -> assertEquals(esperada.getTelefono(), real.getTelefono()));
    }
}
