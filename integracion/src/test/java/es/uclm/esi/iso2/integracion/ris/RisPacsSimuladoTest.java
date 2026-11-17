package es.uclm.esi.iso2.integracion.ris;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RisPacsSimuladoTest {
    private RisPacsSimulado ris;
    private final UsuarioAutenticado medico = new UsuarioAutenticado("m1", "Dra. Pérez", Rol.MEDICO);
    private final UsuarioAutenticado sys = new UsuarioAutenticado("s1", "Sistema", Rol.ADMINISTRADOR);
    private final UsuarioAutenticado pac = new UsuarioAutenticado("p1", "Ana", Rol.PACIENTE);

    @BeforeEach
    void preparar() {
        ris = new RisPacsSimulado();
        ris.almacenar(new ImagenEstudio("t1", "TAC", "dicom://t1/1"));
        ris.almacenar(new ImagenEstudio("t1", "TAC", "dicom://t1/2"));
    }

    @Test
    void medicoRecopilaImagenes() {
        assertEquals(2, ris.recopilarImagenes(medico, "t1").size());
    }

    @Test
    void administradorTambienPuede() {
        assertEquals(2, ris.recopilarImagenes(sys, "t1").size());
    }

    @Test
    void pruebaSinImagenesDevuelveVacio() {
        assertTrue(ris.recopilarImagenes(medico, "t9").isEmpty());
    }

    @Test
    void pacienteDenegado() {
        assertThrows(AccesoDenegadoException.class, () -> ris.recopilarImagenes(pac, "t1"));
    }

    @Test
    void solicitanteNuloDenegado() {
        assertThrows(AccesoDenegadoException.class, () -> ris.recopilarImagenes(null, "t1"));
    }

    @Test
    void idVacioInvalido() {
        assertThrows(IllegalArgumentException.class, () -> ris.recopilarImagenes(medico, " "));
        assertThrows(IllegalArgumentException.class, () -> ris.recopilarImagenes(medico, null));
    }

    @Test
    void imagenNoAdmiteNulos() {
        assertThrows(NullPointerException.class, () -> new ImagenEstudio(null, "TAC", "r"));
        assertThrows(NullPointerException.class, () -> new ImagenEstudio("t", null, "r"));
        assertThrows(NullPointerException.class, () -> new ImagenEstudio("t", "TAC", null));
    }
}