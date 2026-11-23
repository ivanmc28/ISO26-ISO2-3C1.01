package pacientes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AltaPacienteTest {
    @Test
    void pacienteDadoDeAltaSePuedeRecuperarPorDni() {
        // Preparar
        AltaPaciente altaPaciente = new AltaPaciente();
        Paciente paciente = new Paciente("12345678Z", "José", "Gómez", 32, "600000000");

        // Ejecutar
        altaPaciente.darDeAlta(paciente);
        Paciente recuperado = altaPaciente.buscarPorDni("12345678Z");

        // Comprobar
        assertNotNull(recuperado);
        assertEquals("12345678Z", recuperado.getDni());
        assertEquals("José", recuperado.getNombre());
        assertEquals("Gómez", recuperado.getApellido());
        assertEquals(32, recuperado.getEdad());
        assertEquals("600000000", recuperado.getTelefono());
    }

    @ParameterizedTest
    @CsvSource({
        ", José, Gómez, 32, 600000000, El DNI es obligatorio",
        "' ', José, Gómez, 32, 600000000, El DNI es obligatorio",
        "12345678Z, , Gómez, 32, 600000000, El nombre es obligatorio",
        "12345678Z, José, , 32, 600000000, El apellido es obligatorio",
        "12345678Z, José, Gómez, 32, ' ', El teléfono es obligatorio",
        "12345678Z, José, Gómez, , 600000000, La edad es obligatoria y debe ser mayor o igual a cero",
        "12345678Z, José, Gómez, -1, 600000000, La edad es obligatoria y debe ser mayor o igual a cero"
    })
    void rechazaDatosInvalidos(String dni, String nombre, String apellido, Integer edad, String telefono,
            String mensajeEsperado) {
        AltaPaciente altaPaciente = new AltaPaciente();
        Paciente paciente = new Paciente(dni, nombre, apellido, edad, telefono);

        IllegalArgumentException excepcion = assertThrows(IllegalArgumentException.class,
                () -> altaPaciente.darDeAlta(paciente));

        assertEquals(mensajeEsperado, excepcion.getMessage());
        assertNull(altaPaciente.buscarPorDni(dni));
    }

    @Test
    void admiteEdadCeroCuandoSeIndicaEnElAlta() {
        AltaPaciente altaPaciente = new AltaPaciente();
        Paciente paciente = new Paciente();
        paciente.setDni("12345678Z");
        paciente.setNombre("José");
        paciente.setApellido("Gómez");
        paciente.setEdad(0);
        paciente.setTelefono("600000000");

        altaPaciente.darDeAlta(paciente);

        assertEquals(0, altaPaciente.buscarPorDni("12345678Z").getEdad());
    }

    @Test
    void rechazaUnaFichaNula() {
        AltaPaciente altaPaciente = new AltaPaciente();

        IllegalArgumentException excepcion = assertThrows(IllegalArgumentException.class,
                () -> altaPaciente.darDeAlta(null));

        assertEquals("El paciente es obligatorio", excepcion.getMessage());
    }

    @Test
    void rechazaDniDuplicadoYConservaLaFichaOriginal() {
        AltaPaciente altaPaciente = new AltaPaciente();
        Paciente original = new Paciente("12345678Z", "José", "Gómez", 32, "600000000");
        Paciente duplicado = new Paciente(" 12345678z ", "Luis", "López", 40, "600000001");
        altaPaciente.darDeAlta(original);

        IllegalStateException excepcion = assertThrows(IllegalStateException.class,
                () -> altaPaciente.darDeAlta(duplicado));

        assertEquals("Ya existe un paciente con ese DNI", excepcion.getMessage());
        assertEquals("José", altaPaciente.buscarPorDni("12345678Z").getNombre());
    }

    @Test
    void cambiarDniDelObjetoOriginalNoModificaLaFichaRegistrada() {
        AltaPaciente altaPaciente = new AltaPaciente();
        Paciente paciente = new Paciente("12345678Z", "José", "Gómez", 32, "600000000");
        altaPaciente.darDeAlta(paciente);

        paciente.setDni("87654321X");

        Paciente ficha = altaPaciente.buscarPorDni("12345678Z");
        assertNotNull(ficha);
        assertEquals("12345678Z", ficha.getDni());
        assertNull(altaPaciente.buscarPorDni("87654321X"));
    }

    @Test
    void cambiarDniDelResultadoDeBusquedaNoModificaLaFichaRegistrada() {
        AltaPaciente altaPaciente = new AltaPaciente();
        altaPaciente.darDeAlta(new Paciente("12345678Z", "José", "Gómez", 32, "600000000"));

        Paciente ficha = altaPaciente.buscarPorDni("12345678Z");
        ficha.setDni("87654321X");

        assertEquals("12345678Z", altaPaciente.buscarPorDni("12345678Z").getDni());
        assertNull(altaPaciente.buscarPorDni("87654321X"));
    }
}
