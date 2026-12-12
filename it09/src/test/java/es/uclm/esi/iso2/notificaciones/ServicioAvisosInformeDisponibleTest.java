package es.uclm.esi.iso2.notificaciones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.informes.ServicioInformes;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ServicioAvisosInformeDisponibleTest {

    private static final String DNI_A = "12345678Z";
    private static final String DNI_B = "87654321X";
    private static final String TOKEN_MEDICO = "token-medico";
    private static final String TOKEN_PACIENTE_A = "token-paciente-a";
    private static final String TOKEN_PACIENTE_B = "token-paciente-b";
    private static final Instant AHORA = Instant.parse("2026-12-11T12:00:00Z");
    private static final String CONTENIDO_CLINICO = "Hallazgo clínico confidencial";

    private SsoSimulado sso;
    private SolicitudPruebas solicitudes;
    private ServicioInformes informes;
    private ServicioAvisosInformeDisponible servicio;
    private SolicitudPrueba solicitud;

    @BeforeEach
    void prepararEscenario() {
        sso = new SsoSimulado();
        sso.registrar(TOKEN_MEDICO, new UsuarioAutenticado("med-01", "Médico", Rol.MEDICO));
        sso.registrar(TOKEN_PACIENTE_A, new UsuarioAutenticado("usuario-a", "Paciente A", Rol.PACIENTE));
        sso.registrar(TOKEN_PACIENTE_B, new UsuarioAutenticado("usuario-b", "Paciente B", Rol.PACIENTE));

        solicitudes = new SolicitudPruebas(dni -> true);
        solicitud = solicitudes.solicitar("med-01", DNI_A, "RX_TORAX",
                "Indicación", "Justificación", Prioridad.ORDINARIO);
        solicitudes.marcarCitada(solicitud.getId());
        solicitudes.marcarRealizada(solicitud.getId());

        informes = new ServicioInformes(
                sso, (medico, dni) -> true, solicitudes, Clock.fixed(AHORA, ZoneOffset.UTC));
        informes.guardarBorrador(TOKEN_MEDICO, solicitud.getId(), CONTENIDO_CLINICO);

        servicio = new ServicioAvisosInformeDisponible(
                sso,
                informes,
                solicitudes,
                new RegistroAvisosInformeDisponible(),
                Map.of("usuario-a", DNI_A, "usuario-b", DNI_B)::get);
    }

    @Test
    void finalizarInformeRegistraAvisoSinExponerContenidoClinico() {
        assertTrue(servicio.avisosDelPaciente(TOKEN_PACIENTE_A).isEmpty());

        AvisoInformeDisponible aviso = servicio.finalizarYNotificar(TOKEN_MEDICO, solicitud.getId());

        assertEquals(solicitud.getId(), aviso.idSolicitud());
        assertEquals(AHORA, aviso.fechaDisponible());
        assertEquals(EstadoSolicitud.CON_INFORME, solicitud.getEstado());
        assertEquals(List.of(aviso), servicio.avisosDelPaciente(TOKEN_PACIENTE_A));
        assertFalse(aviso.toString().contains(CONTENIDO_CLINICO));
    }

    @Test
    void elPacienteSoloConsultaSusPropiosAvisos() {
        servicio.finalizarYNotificar(TOKEN_MEDICO, solicitud.getId());

        assertEquals(1, servicio.avisosDelPaciente(TOKEN_PACIENTE_A).size());
        assertTrue(servicio.avisosDelPaciente(TOKEN_PACIENTE_B).isEmpty());
    }

    @Test
    void soloElPacientePuedeConsultarElBuzon() {
        servicio.finalizarYNotificar(TOKEN_MEDICO, solicitud.getId());

        assertThrows(AccesoDenegadoException.class,
                () -> servicio.avisosDelPaciente(TOKEN_MEDICO));
    }

    @Test
    void noRegistraAvisoSiNoSePuedeFinalizarElInforme() {
        ServicioInformes sinBorrador = new ServicioInformes(
                sso, (medico, dni) -> true, solicitudes, Clock.fixed(AHORA, ZoneOffset.UTC));
        ServicioAvisosInformeDisponible servicioSinBorrador = new ServicioAvisosInformeDisponible(
                sso,
                sinBorrador,
                solicitudes,
                new RegistroAvisosInformeDisponible(),
                Map.of("usuario-a", DNI_A)::get);

        assertThrows(IllegalStateException.class,
                () -> servicioSinBorrador.finalizarYNotificar(TOKEN_MEDICO, solicitud.getId()));

        assertEquals(EstadoSolicitud.REALIZADA, solicitud.getEstado());
        assertTrue(servicioSinBorrador.avisosDelPaciente(TOKEN_PACIENTE_A).isEmpty());
    }

    @Test
    void reintentarLaOperacionNoDuplicaElAviso() {
        AvisoInformeDisponible primero = servicio.finalizarYNotificar(TOKEN_MEDICO, solicitud.getId());
        AvisoInformeDisponible segundo = servicio.finalizarYNotificar(TOKEN_MEDICO, solicitud.getId());

        assertEquals(primero, segundo);
        assertEquals(List.of(primero), servicio.avisosDelPaciente(TOKEN_PACIENTE_A));
    }

    @Test
    void rechazaIdentidadesPacienteSinDniAsociado() {
        sso.registrar("token-sin-vinculo",
                new UsuarioAutenticado("usuario-desconocido", "Paciente", Rol.PACIENTE));

        assertThrows(AccesoDenegadoException.class,
                () -> servicio.avisosDelPaciente("token-sin-vinculo"));
    }
}
