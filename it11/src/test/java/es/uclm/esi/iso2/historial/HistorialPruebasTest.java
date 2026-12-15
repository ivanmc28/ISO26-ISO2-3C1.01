package es.uclm.esi.iso2.historial;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.paciente.IdentidadPaciente;
import es.uclm.esi.iso2.realizacion.ControladorRealizacion;
import es.uclm.esi.iso2.realizacion.RegistroRealizacion;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HistorialPruebasTest {
    private static final String ANA = "12345678Z";
    private static final String LUIS = "87654321X";
    private static final Instant REALIZACION = Instant.parse("2026-12-01T10:00:00Z");
    private final SsoSimulado sso = new SsoSimulado();
    private final Map<String, String> dnis = Map.of("usuario-ana", ANA, "usuario-luis", LUIS);
    private final IdentidadPaciente identidad = new IdentidadPaciente(sso, dnis::get);
    private final SolicitudPruebas solicitudes = new SolicitudPruebas(dnis::containsValue,
            Clock.fixed(REALIZACION.minusSeconds(86400), ZoneOffset.UTC));
    private final HistorialPruebas historial = new HistorialPruebas(identidad, solicitudes);

    @BeforeEach
    void registrarSesiones() {
        sso.registrar("ana", new UsuarioAutenticado("usuario-ana", "Ana", Rol.PACIENTE));
        sso.registrar("luis", new UsuarioAutenticado("usuario-luis", "Luis", Rol.PACIENTE));
        sso.registrar("medico", new UsuarioAutenticado("usuario-ana", "Médico", Rol.MEDICO));
        sso.registrar("sin-asociar", new UsuarioAutenticado(ANA, "Sin asociación", Rol.PACIENTE));
    }

    @Test
    void consultaSoloRealizadasPropiasYOrdenaPorElInstanteRegistrado() {
        var antigua = realizada(ANA, "RX", REALIZACION.minusSeconds(500));
        var reciente = realizada(ANA, "TAC", REALIZACION.plusSeconds(60));
        var intermedia = realizada(ANA, "Ecografía", REALIZACION);
        solicitudes.marcarConInforme(reciente.getId());
        nueva(ANA, "Pendiente");
        solicitudes.marcarCitada(nueva(ANA, "Citada").getId());
        var ajena = realizada(LUIS, "Resonancia", REALIZACION.plusSeconds(100));

        assertEquals(List.of(
                new HistorialPruebas.PruebaRealizada(reciente.getId(), "TAC", REALIZACION.plusSeconds(60)),
                new HistorialPruebas.PruebaRealizada(intermedia.getId(), "Ecografía", REALIZACION),
                new HistorialPruebas.PruebaRealizada(antigua.getId(), "RX", REALIZACION.minusSeconds(500))),
                historial.consultar("ana"));
        assertEquals(List.of(ajena.getId()), historial.consultar("luis").stream()
                .map(HistorialPruebas.PruebaRealizada::idSolicitud).toList());
    }

    @Test
    void muestraLaFechaRegistradaPorCu17InclusoDespuesDelInforme() throws Exception {
        var controlador = new ControladorRealizacion(sso,
                new RegistroRealizacion(solicitudes, Clock.fixed(REALIZACION, ZoneOffset.UTC)));
        var citada = solicitudes.marcarCitada(nueva(ANA, "TAC").getId());
        var servidor = iniciar(historial);
        try (var cliente = HttpClient.newHttpClient()) {
            assertEquals("No hay pruebas realizadas en tu historial.",
                    enviar(cliente, servidor, "/mi-historial", "ana", "GET").body());

            controlador.registrarRealizacion("medico", citada.getId());
            var realizada = enviar(cliente, servidor, "/mi-historial", "ana", "GET");
            assertEquals(200, realizada.statusCode());
            assertEquals("TAC · 01/12/2026 10:00:00 UTC", realizada.body());

            solicitudes.marcarConInforme(citada.getId());
            assertEquals(realizada.body(), enviar(cliente, servidor, "/mi-historial", "ana", "GET").body());
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void deniegaIdentidadesNoAutorizadasYDevuelveVacioSinPruebasRealizadas() {
        realizada(LUIS, "TAC", REALIZACION);
        nueva(ANA, "RX");
        assertTrue(historial.consultar("ana").isEmpty());
        assertThrows(AutenticacionException.class, () -> historial.consultar("invalido"));
        assertThrows(AccesoDenegadoException.class, () -> historial.consultar("medico"));
        assertThrows(AccesoDenegadoException.class, () -> historial.consultar("sin-asociar"));
    }

    @Test
    void muestraUnaPruebaAntiguaSinInventarUnaFecha() throws Exception {
        var antigua = new SolicitudPrueba(19, "m1", ANA, "RX antigua", "Control", "Motivo",
                Prioridad.ORDINARIO, EstadoSolicitud.REALIZADA, LocalDateTime.of(2026, 11, 5, 10, 0));
        var fechada = realizada(ANA, "Ecografía", REALIZACION);
        var registroConDatosAnteriores = new SolicitudPruebas(dnis::containsValue) {
            @Override
            public synchronized List<SolicitudPrueba> solicitudesDe(String dni) {
                assertEquals(ANA, dni);
                return List.of(antigua, fechada);
            }
        };
        var consulta = new HistorialPruebas(identidad, registroConDatosAnteriores);
        assertEquals(List.of(new HistorialPruebas.PruebaRealizada(fechada.getId(), "Ecografía", REALIZACION),
                new HistorialPruebas.PruebaRealizada(19, "RX antigua", null)), consulta.consultar("ana"));
        var servidor = iniciar(consulta);
        try (var cliente = HttpClient.newHttpClient()) {
            assertEquals("Ecografía · 01/12/2026 10:00:00 UTC\nRX antigua · Fecha de realización no disponible",
                    enviar(cliente, servidor, "/mi-historial", "ana", "GET").body());
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void respondePorHttpSinAceptarUnDniYConMensajeDeHistorialVacio() throws Exception {
        realizada(LUIS, "TAC", REALIZACION);
        var servidor = iniciar(historial);
        try (var cliente = HttpClient.newHttpClient()) {
            var vacio = enviar(cliente, servidor, "/mi-historial", "ana", "GET");
            assertEquals(200, vacio.statusCode());
            assertEquals("No hay pruebas realizadas en tu historial.", vacio.body());
            assertEquals("no-store", vacio.headers().firstValue("Cache-Control").orElseThrow());
            assertEquals("TAC · 01/12/2026 10:00:00 UTC",
                    enviar(cliente, servidor, "/mi-historial", "luis", "GET").body());
            assertEquals(400, enviar(cliente, servidor, "/mi-historial?dni=" + LUIS, "ana", "GET").statusCode());
            var noAutenticado = enviar(cliente, servidor, "/mi-historial", null, "GET");
            assertEquals(401, noAutenticado.statusCode());
            assertEquals("Bearer", noAutenticado.headers().firstValue("WWW-Authenticate").orElseThrow());
            assertEquals(401, enviar(cliente, servidor, "/mi-historial", "invalido", "GET").statusCode());
            assertEquals(403, enviar(cliente, servidor, "/mi-historial", "medico", "GET").statusCode());
            assertEquals(404, enviar(cliente, servidor, "/mi-historial/otra", "ana", "GET").statusCode());
            assertEquals(405, enviar(cliente, servidor, "/mi-historial", "ana", "POST").statusCode());
        } finally {
            servidor.stop(0);
        }
    }

    private SolicitudPrueba nueva(String dni, String tipo) {
        return solicitudes.solicitar(dni, tipo, "Control", "Prueba", Prioridad.ORDINARIO);
    }

    private SolicitudPrueba realizada(String dni, String tipo, Instant fecha) {
        var solicitud = nueva(dni, tipo);
        solicitudes.marcarCitada(solicitud.getId());
        return solicitudes.registrarRealizacion(solicitud.getId(), fecha);
    }

    private static HttpServer iniciar(HistorialPruebas consulta) throws Exception {
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        ServidorHistorial.registrar(servidor, consulta);
        servidor.start();
        return servidor;
    }

    private static HttpResponse<String> enviar(HttpClient cliente, HttpServer servidor, String ruta, String token,
            String metodo) throws Exception {
        var peticion = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + ruta))
                .method(metodo, HttpRequest.BodyPublishers.noBody());
        if (token != null) {
            peticion.header("Authorization", "Bearer " + token);
        }
        return cliente.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }
}
