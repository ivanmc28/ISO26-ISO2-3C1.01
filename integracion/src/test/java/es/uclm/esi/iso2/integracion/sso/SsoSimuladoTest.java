package es.uclm.esi.iso2.integracion.sso;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SsoSimuladoTest {
    private SsoSimulado sso;
    private final UsuarioAutenticado medico =
            new UsuarioAutenticado("m1", "Dra. Pérez", Rol.MEDICO);

    @BeforeEach
    void preparar() {
        sso = new SsoSimulado();
        sso.registrar("tok-1", medico);
    }

    @Test
    void autenticaConTokenValido() {
        assertEquals(medico, sso.autenticar("tok-1"));
        assertTrue(sso.esValido("tok-1"));
    }

    @Test
    void rechazaTokenDesconocido() {
        assertThrows(AutenticacionException.class, () -> sso.autenticar("otro"));
        assertFalse(sso.esValido("otro"));
    }

    @Test
    void rechazaTokenNuloOVacio() {
        assertThrows(AutenticacionException.class, () -> sso.autenticar(null));
        assertThrows(AutenticacionException.class, () -> sso.autenticar("  "));
        assertFalse(sso.esValido(null));
    }

    @Test
    void tokenRevocadoYaNoEsValido() {
        sso.revocar("tok-1");
        assertFalse(sso.esValido("tok-1"));
        assertThrows(AutenticacionException.class, () -> sso.autenticar("tok-1"));
    }

    @Test
    void registrarConTokenVacioFalla() {
        assertThrows(IllegalArgumentException.class, () -> sso.registrar(" ", medico));
        assertThrows(IllegalArgumentException.class, () -> sso.registrar(null, medico));
    }

    @Test
    void usuarioNoAdmiteCamposNulos() {
        assertThrows(NullPointerException.class,
                () -> new UsuarioAutenticado(null, "x", Rol.PACIENTE));
    }
}