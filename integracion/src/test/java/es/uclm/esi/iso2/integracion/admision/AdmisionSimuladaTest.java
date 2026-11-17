package es.uclm.esi.iso2.integracion.admision;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AdmisionSimuladaTest {
    private AdmisionSimulada admision;
    private final UsuarioAutenticado adm = new UsuarioAutenticado("a1", "Admisión", Rol.ADMINISTRATIVO);
    private final UsuarioAutenticado sys = new UsuarioAutenticado("s1", "Sistema", Rol.ADMINISTRADOR);
    private final UsuarioAutenticado medico = new UsuarioAutenticado("m1", "Dra. Pérez", Rol.MEDICO);
    private final DatosPaciente ana = new DatosPaciente("p1", "Ana", "11111111A");

    @BeforeEach
    void preparar() {
        admision = new AdmisionSimulada();
        admision.registrar(adm, ana);
    }

    @Test
    void administrativoBuscaPacienteExistente() {
        assertEquals(ana, admision.buscar(adm, "p1").orElseThrow());
    }

    @Test
    void administradorTambienPuede() {
        assertTrue(admision.buscar(sys, "p1").isPresent());
    }

    @Test
    void pacienteInexistenteDevuelveVacio() {
        assertTrue(admision.buscar(adm, "zz").isEmpty());
    }

    @Test
    void medicoNoTienePermiso() {
        assertThrows(AccesoDenegadoException.class, () -> admision.buscar(medico, "p1"));
        assertThrows(AccesoDenegadoException.class, () -> admision.registrar(medico, ana));
    }

    @Test
    void solicitanteNuloDenegado() {
        assertThrows(AccesoDenegadoException.class, () -> admision.buscar(null, "p1"));
    }

    @Test
    void idVacioInvalido() {
        assertThrows(IllegalArgumentException.class, () -> admision.buscar(adm, " "));
        assertThrows(IllegalArgumentException.class, () -> admision.buscar(adm, null));
    }

    @Test
    void registrarPacienteNuloInvalido() {
        assertThrows(IllegalArgumentException.class, () -> admision.registrar(adm, null));
    }

    @Test
    void datosNoAdmitenNulos() {
        assertThrows(NullPointerException.class, () -> new DatosPaciente(null, "x", "y"));
        assertThrows(NullPointerException.class, () -> new DatosPaciente("i", null, "y"));
        assertThrows(NullPointerException.class, () -> new DatosPaciente("i", "x", null));
    }
}