package es.uclm.esi.iso2.seguimientos;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.paciente.IdentidadPaciente;
import es.uclm.esi.iso2.solicitudes.PrescripcionSeguimientos;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.ServidorSeguimientos;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ConsultaSeguimientosTest {
    private static final String ANA = "12345678Z";
    private static final String LUIS = "87654321X";
    private static final LocalDate ENERO_31 = LocalDate.of(2027, 1, 31);
    private final SsoSimulado sso = new SsoSimulado();
    private final Map<String, String> dnis = Map.of("usuario-ana", ANA, "usuario-luis", LUIS);
    private final SolicitudPruebas solicitudes = new SolicitudPruebas(dnis::containsValue);
    private final PrescripcionSeguimientos prescripcion = new PrescripcionSeguimientos(dnis::containsValue,
            solicitudes);
    private final ConsultaSeguimientos consulta = new ConsultaSeguimientos(
            new IdentidadPaciente(sso, dnis::get), prescripcion);

    @BeforeEach
    void registrarSesiones() {
        sso.registrar("ana", new UsuarioAutenticado("usuario-ana", "Ana", Rol.PACIENTE));
        sso.registrar("luis", new UsuarioAutenticado("usuario-luis", "Luis", Rol.PACIENTE));
        sso.registrar("medico", new UsuarioAutenticado("usuario-ana", "Médico", Rol.MEDICO));
        sso.registrar("sin-asociar", new UsuarioAutenticado(ANA, "Sin asociación", Rol.PACIENTE));
    }

    @Test
    void muestraSoloLosPlanesPropiosConSusPeriodosYFechasPrescritas() {
        var febrero = LocalDate.of(2027, 2, 28);
        var marzo = LocalDate.of(2027, 3, 31);
        var semanal = Period.ofWeeks(2);
        prescribir(ANA, "TAC", ENERO_31, Period.ofMonths(1), 3);
        prescribir(ANA, "RX", ENERO_31.plusDays(2), semanal, 1);
        prescribir(LUIS, "Ecografía", ENERO_31, Period.ofYears(1), 1);

        assertEquals(List.of(
                new Seguimiento(ANA, "TAC", Period.ofMonths(1), ENERO_31, List.of(ENERO_31, febrero, marzo)),
                new Seguimiento(ANA, "RX", semanal, ENERO_31.plusDays(2), List.of(ENERO_31.plusDays(2)))),
                consulta.consultar("ana"));
        assertEquals(List.of(new Seguimiento(LUIS, "Ecografía", Period.ofYears(1), ENERO_31, List.of(ENERO_31))),
                consulta.consultar("luis"));
        assertTrue(solicitudes.listar().isEmpty());

        prescripcion.generarNecesidades(ENERO_31);
        var plan = consulta.consultar("ana").getFirst();
        assertEquals(febrero, plan.proximaFecha());
        assertEquals(List.of(febrero, marzo), plan.revisiones());
    }

    @Test
    void distingueCeroUnaYDosRevisionesPendientesYConservaInstantaneas() {
        assertTrue(consulta.consultar("ana").isEmpty());
        prescribir(ANA, "TAC", ENERO_31, Period.ofDays(1), 2);
        var dos = consulta.consultar("ana").getFirst();
        assertEquals(List.of(ENERO_31, ENERO_31.plusDays(1)), dos.revisiones());

        prescripcion.generarNecesidades(ENERO_31);
        assertEquals(List.of(ENERO_31.plusDays(1)), consulta.consultar("ana").getFirst().revisiones());
        prescripcion.generarNecesidades(ENERO_31.plusDays(1));
        assertTrue(consulta.consultar("ana").isEmpty());
        assertEquals(2, dos.revisiones().size());
        assertThrows(UnsupportedOperationException.class, () -> dos.revisiones().clear());
    }

    @Test
    void deniegaSesionesInvalidasRolesAjenosEIdentidadesSinPaciente() {
        prescribir(ANA, "TAC", ENERO_31, Period.ofMonths(1), 2);
        assertThrows(AutenticacionException.class, () -> consulta.consultar(null));
        assertThrows(AccesoDenegadoException.class, () -> consulta.consultar("medico"));
        assertThrows(AccesoDenegadoException.class, () -> consulta.consultar("sin-asociar"));
    }

    @Test
    void elPacienteVeLaPrescripcionDelMedicoEnElMismoServidor() throws Exception {
        Clock reloj = Clock.fixed(Instant.parse("2027-01-30T12:00:00Z"), ZoneOffset.UTC);
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        ServidorSeguimientos.registrar(servidor, prescripcion, sso, reloj);
        ServidorSeguimientosPaciente.registrar(servidor, consulta);
        servidor.start();
        try (var cliente = HttpClient.newHttpClient()) {
            assertEquals("No hay seguimientos activos.", get(cliente, servidor, "/mis-seguimientos", "ana").body());
            String campos = "dni=" + ANA + "&tipoPrueba=TAC&indicacion=Control&justificacion=Prueba"
                    + "&prioridad=ORDINARIO&primeraRevision=2027-01-31&cada=1&unidad=MESES&revisiones=2";
            var peticion = HttpRequest.newBuilder(uri(servidor, "/seguimientos"))
                    .header("Authorization", "Bearer medico")
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(campos)).build();
            assertEquals(201, cliente.send(peticion, HttpResponse.BodyHandlers.ofString()).statusCode());
            prescribir(ANA, "RX", ENERO_31, Period.of(1, 2, 3), 1);

            var respuesta = get(cliente, servidor, "/mis-seguimientos", "ana");
            assertEquals(200, respuesta.statusCode());
            assertEquals("TAC · Cada 1 mes · Próxima revisión 31/01/2027\nRevisiones posteriores: 28/02/2027"
                    + "\n\nRX · Cada 1 año, 2 meses, 3 días · Próxima revisión 31/01/2027", respuesta.body());
            assertEquals("No hay seguimientos activos.", get(cliente, servidor, "/mis-seguimientos", "luis").body());
            assertEquals(400, get(cliente, servidor, "/mis-seguimientos?dni=" + ANA, "luis").statusCode());
            assertEquals(401, get(cliente, servidor, "/mis-seguimientos", null).statusCode());
            assertEquals(403, get(cliente, servidor, "/mis-seguimientos", "medico").statusCode());
            assertEquals(404, get(cliente, servidor, "/mis-seguimientos/otra", "ana").statusCode());
            var postPaciente = HttpRequest.newBuilder(uri(servidor, "/mis-seguimientos"))
                    .POST(HttpRequest.BodyPublishers.noBody()).build();
            assertEquals(405, cliente.send(postPaciente, HttpResponse.BodyHandlers.ofString()).statusCode());
        } finally {
            servidor.stop(0);
        }
    }

    private void prescribir(String dni, String tipo, LocalDate primeraRevision, Period periodicidad, int revisiones) {
        prescripcion.prescribir(dni, tipo, "Control", "Seguimiento", Prioridad.ORDINARIO,
                primeraRevision, periodicidad, revisiones);
    }

    private static HttpResponse<String> get(HttpClient cliente, HttpServer servidor, String ruta, String token)
            throws Exception {
        var peticion = HttpRequest.newBuilder(uri(servidor, ruta));
        if (token != null) {
            peticion.header("Authorization", "Bearer " + token);
        }
        return cliente.send(peticion.GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private static URI uri(HttpServer servidor, String ruta) {
        return URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + ruta);
    }
}
