package seguridad;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GestionRolesPermisosTest {

    private GestionRolesPermisos gestion;

    @BeforeEach
    void setup() {
        gestion = new GestionRolesPermisos();
    }

    @AfterEach
    void tearDown() {
        gestion = null;
    }

    @Test
    @DisplayName("Un usuario solo puede hacer lo que permite su rol")
    void usuarioSoloHaceLoQuePermiteSuRol() {
        // Preparar
        gestion.guardarRol("MEDICO", Set.of("VER_HISTORIAL", "PRESCRIBIR_RECETA"));
        gestion.asignarRolAUsuario("user01", "MEDICO");

        // Ejecutar
        boolean puedeVer = gestion.puedeRealizarAccion("user01", "VER_HISTORIAL");
        boolean puedePrescribir = gestion.puedeRealizarAccion("user01", "PRESCRIBIR_RECETA");
        boolean puedeBorrar = gestion.puedeRealizarAccion("user01", "BORRAR_SISTEMA");
        boolean usuarioDesconocido = gestion.puedeRealizarAccion("inexistente", "VER_HISTORIAL");

        // Comprobar
        assertAll(
            () -> assertTrue(puedeVer, "Debe permitir ver el historial"),
            () -> assertTrue(puedePrescribir, "Debe permitir prescribir recetas"),
            () -> assertFalse(puedeBorrar, "No debe permitir una acción ajena a su rol"),
            () -> assertFalse(usuarioDesconocido, "Un usuario sin rol no tiene permisos")
        );
    }

    @Test
    @DisplayName("Se pueden crear y modificar permisos de un rol")
    void crearYModificarPermisosDeRol() {
        // Preparar
        gestion.guardarRol("ADMISION", Set.of("ALTA_PACIENTE"));
        gestion.asignarRolAUsuario("user02", "ADMISION");

        // Ejecutar
        gestion.guardarRol("ADMISION", Set.of("ALTA_PACIENTE", "GESTIONAR_CITAS"));
        Rol rolActualizado = gestion.obtenerRol("ADMISION");

        // Comprobar
        assertAll(
            () -> assertNotNull(rolActualizado),
            () -> assertEquals(2, rolActualizado.getPermisos().size()),
            () -> assertTrue(gestion.puedeRealizarAccion("user02", "GESTIONAR_CITAS"))
        );
    }

    @Test
    @DisplayName("Un cambio de rol se aplica en el siguiente acceso")
    void cambioDeRolSeAplicaEnElSiguienteAcceso() {
        // Preparar
        gestion.guardarRol("ENFERMERIA", Set.of("REGISTRAR_CONSTANTES"));
        gestion.guardarRol("ADMINISTRADOR", Set.of("GESTIONAR_ROLES", "AUDITORIA"));
        gestion.asignarRolAUsuario("user03", "ENFERMERIA");

        // Ejecutar
        gestion.asignarRolAUsuario("user03", "ADMINISTRADOR");

        // Comprobar
        assertAll(
            () -> assertEquals("ADMINISTRADOR", gestion.obtenerRolDeUsuario("user03")),
            () -> assertFalse(gestion.puedeRealizarAccion("user03", "REGISTRAR_CONSTANTES")),
            () -> assertTrue(gestion.puedeRealizarAccion("user03", "GESTIONAR_ROLES"))
        );
    }

    @Test
    @DisplayName("No se puede asignar un rol que no existe")
    void rechazaAsignarRolInexistente() {
        // Preparar
        String usuario = "user01";
        String rolInexistente = "ROL_FANTASMA";

        // Ejecutar
        IllegalStateException e = assertThrows(
            IllegalStateException.class,
            () -> gestion.asignarRolAUsuario(usuario, rolInexistente)
        );

        // Comprobar
        assertEquals("El rol especificado no existe", e.getMessage());
        assertNull(gestion.obtenerRolDeUsuario(usuario));
    }

    @ParameterizedTest(name = "asignarRolAUsuario({0}, {1}) lanza excepción")
    @CsvSource({
        ", MEDICO, El identificador de usuario es obligatorio",
        "' ', MEDICO, El identificador de usuario es obligatorio",
        "user01, , El nombre del rol es obligatorio",
        "user01, ' ', El nombre del rol es obligatorio"
    })
    @DisplayName("Rechaza datos nulos o en blanco al asignar roles")
    void rechazaDatosInvalidosEnAsignacion(String usuario, String rol, String mensajeEsperado) {
        // Preparar
        gestion.guardarRol("MEDICO", Set.of("VER_HISTORIAL"));

        // Ejecutar
        IllegalArgumentException e = assertThrows(
            IllegalArgumentException.class,
            () -> gestion.asignarRolAUsuario(usuario, rol)
        );

        // Comprobar
        assertEquals(mensajeEsperado, e.getMessage());
    }

    @ParameterizedTest(name = "puedeRealizarAccion({0}, {1}) devuelve false")
    @CsvSource({
        ", VER_HISTORIAL",
        "' ', VER_HISTORIAL",
        "user01, ",
        "user01, ' '"
    })
    @DisplayName("Comprobar acción con datos nulos o vacíos devuelve false")
    void comprobarAccionConDatosInvalidosDevuelveFalse(String usuario, String permiso) {
        // Preparar
        gestion.guardarRol("MEDICO", Set.of("VER_HISTORIAL"));
        gestion.asignarRolAUsuario("user01", "MEDICO");

        // Ejecutar
        boolean resultado = gestion.puedeRealizarAccion(usuario, permiso);

        // Comprobar
        assertFalse(resultado);
    }
}
