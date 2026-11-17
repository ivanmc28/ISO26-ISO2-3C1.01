package es.uclm.esi.iso2.integracion.hce;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HceSimuladaTest {
    private HceSimulada hce;
    private final UsuarioAutenticado medico = new UsuarioAutenticado("m1", "Dra. Pérez", Rol.MEDICO);
    private final UsuarioAutenticado pac1 = new UsuarioAutenticado("p1", "Ana", Rol.PACIENTE);
    private final UsuarioAutenticado pac2 = new UsuarioAutenticado("p2", "Luis", Rol.PACIENTE);
    private final UsuarioAutenticado admin = new UsuarioAutenticado("a1", "Admin", Rol.ADMINISTRATIVO);

    @BeforeEach
    void preparar() {
        hce = new HceSimulada();
        hce.agregar(new EntradaHistorial("p1", LocalDate.of(2026, 1, 10), "Rx tórax"));
    }

    @Test
    void medicoVeElHistorial() {
        assertEquals(1, hce.consultarHistorial(medico, "p1").size());
    }

    @Test
    void pacienteVeElSuyo() {
        assertEquals("Rx tórax", hce.consultarHistorial(pac1, "p1").get(0).descripcion());
    }

    @Test
    void pacienteNoVeElDeOtro() {
        assertThrows(AccesoDenegadoException.class, () -> hce.consultarHistorial(pac2, "p1"));
    }

    @Test
    void administrativoDenegado() {
        assertThrows(AccesoDenegadoException.class, () -> hce.consultarHistorial(admin, "p1"));
    }

    @Test
    void solicitanteNuloDenegado() {
        assertThrows(AccesoDenegadoException.class, () -> hce.consultarHistorial(null, "p1"));
    }

    @Test
    void idVacioOInvalido() {
        assertThrows(IllegalArgumentException.class, () -> hce.consultarHistorial(medico, " "));
        assertThrows(IllegalArgumentException.class, () -> hce.consultarHistorial(medico, null));
    }

    @Test
    void pacienteSinEntradasDevuelveListaVacia() {
        assertTrue(hce.consultarHistorial(medico, "p9").isEmpty());
    }

    @Test
    void entradaNoAdmiteNulos() {
        assertThrows(NullPointerException.class, () -> new EntradaHistorial(null, LocalDate.now(), "x"));
        assertThrows(NullPointerException.class, () -> new EntradaHistorial("p1", null, "x"));
        assertThrows(NullPointerException.class, () -> new EntradaHistorial("p1", LocalDate.now(), null));
    }
}