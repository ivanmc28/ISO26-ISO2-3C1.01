package auditoria;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.integracion.hce.EntradaHistorial;
import es.uclm.esi.iso2.integracion.hce.HceSimulada;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.*;

class HceAuditadaTest {

    private static final Instant INSTANTE = Instant.parse("2026-12-07T11:00:00Z");
    private HceSimulada hceBase;
    private ServicioAuditoriaAccesos auditoria;
    private HceAuditada hceAuditada;

    @BeforeEach
    void setup() {
        hceBase = new HceSimulada();
        hceBase.agregar(new EntradaHistorial("12345678Z", LocalDate.of(2026, 12, 7), "Informe RX tórax normal"));
        auditoria = new ServicioAuditoriaAccesos(Clock.fixed(INSTANTE, ZoneOffset.UTC));
        hceAuditada = new HceAuditada(hceBase, auditoria);
    }

    @Test
    @DisplayName("Registra cada consulta autorizada de médico o propio paciente")
    void registraAccesosAutorizadosALaHce() {
        // Preparar
        UsuarioAutenticado medico = new UsuarioAutenticado("med-01", "Dra. Pérez", Rol.MEDICO);
        UsuarioAutenticado paciente = new UsuarioAutenticado("12345678Z", "Paciente", Rol.PACIENTE);

        // Ejecutar
        List<EntradaHistorial> paraMedico = hceAuditada.consultarHistorial(medico, "12345678Z");
        List<EntradaHistorial> paraPaciente = hceAuditada.consultarHistorial(paciente, "12345678Z");

        // Comprobar
        List<RegistroAccesoClinico> registros = auditoria.consultarPorPaciente("12345678Z");
        assertAll(
                () -> assertEquals(1, paraMedico.size()),
                () -> assertEquals(1, paraPaciente.size()),
                () -> assertEquals(2, registros.size()),
                () -> assertEquals("med-01", registros.get(0).idUsuario()),
                () -> assertTrue(registros.get(0).autorizado()),
                () -> assertEquals("HISTORIAL_HCE", registros.get(0).tipoDatoClinico()),
                () -> assertEquals("12345678Z", registros.get(1).idUsuario()),
                () -> assertTrue(registros.get(1).autorizado()));
    }

    @Test
    @DisplayName("Registra los intentos denegados de acceso a datos clínicos y propaga la excepción")
    void registraIntentosDenegados() {
        // Preparar
        UsuarioAutenticado admin = new UsuarioAutenticado("admin-01", "Admin", Rol.ADMINISTRADOR);
        UsuarioAutenticado otroPaciente = new UsuarioAutenticado("99999999R", "Otro", Rol.PACIENTE);

        // Ejecutar y comprobar
        assertThrows(AccesoDenegadoException.class, () -> hceAuditada.consultarHistorial(admin, "12345678Z"));
        assertThrows(AccesoDenegadoException.class, () -> hceAuditada.consultarHistorial(otroPaciente, "12345678Z"));
        assertThrows(AccesoDenegadoException.class, () -> hceAuditada.consultarHistorial(null, "12345678Z"));

        List<RegistroAccesoClinico> registros = auditoria.obtenerTodos();
        assertAll(
                () -> assertEquals(2, registros.size()),
                () -> assertFalse(registros.get(0).autorizado()),
                () -> assertEquals("admin-01", registros.get(0).idUsuario()),
                () -> assertFalse(registros.get(1).autorizado()),
                () -> assertEquals("99999999R", registros.get(1).idUsuario()));
    }
}
