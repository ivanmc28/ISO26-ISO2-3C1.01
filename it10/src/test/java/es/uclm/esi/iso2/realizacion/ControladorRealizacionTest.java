package es.uclm.esi.iso2.realizacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ControladorRealizacionTest {
    private SolicitudPruebas solicitudes;
    private SolicitudPrueba citada;
    private ControladorRealizacion controlador;

    @BeforeEach
    void preparar() {
        String dni = "12345678Z";
        solicitudes = new SolicitudPruebas(dni::equals);
        var pendiente = solicitudes.solicitar(dni, "TAC", "Control", "Seguimiento", Prioridad.ORDINARIO);
        citada = solicitudes.marcarCitada(pendiente.getId());
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("medico", new UsuarioAutenticado("M01", "Médico", Rol.MEDICO));
        sso.registrar("administrativo", new UsuarioAutenticado("A01", "Administrativo", Rol.ADMINISTRATIVO));
        controlador = new ControladorRealizacion(sso, new RegistroRealizacion(solicitudes));
    }

    @Test
    void autorizaAlMedicoYUsaElRelojDelServidor() {
        Instant antes = Instant.now();

        var realizada = controlador.registrarRealizacion("medico", citada.getId());

        Instant despues = Instant.now();
        assertSame(realizada, solicitudes.buscarPorId(citada.getId()));
        assertEquals(EstadoSolicitud.REALIZADA, realizada.getEstado());
        assertTrue(!realizada.getFechaRealizacion().isBefore(antes));
        assertTrue(!realizada.getFechaRealizacion().isAfter(despues));
    }

    @ParameterizedTest(name = "CP-CU17-07 · Token no válido {0}")
    @NullAndEmptySource
    @ValueSource(strings = "desconocido")
    void rechazaUnaSesionAusenteOInvalida(String token) {
        long id = citada.getId();

        assertThrows(AutenticacionException.class, () -> controlador.registrarRealizacion(token, id));

        assertSame(citada, solicitudes.buscarPorId(id));
        assertNull(citada.getFechaRealizacion());
    }

    @Test
    @DisplayName("CP-CU17-07 · Sesión sin rol MEDICO")
    void compruebaElRolAntesDeInvocarElServicio() {
        long id = citada.getId();

        assertThrows(AccesoDenegadoException.class, () -> controlador.registrarRealizacion("administrativo", id));
        assertThrows(AccesoDenegadoException.class, () -> controlador.registrarRealizacion("administrativo", 0));

        assertSame(citada, solicitudes.buscarPorId(id));
        assertNull(citada.getFechaRealizacion());
    }
}
