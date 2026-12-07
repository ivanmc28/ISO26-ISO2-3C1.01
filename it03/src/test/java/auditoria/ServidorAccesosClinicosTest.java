package auditoria;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.hce.EntradaHistorial;
import es.uclm.esi.iso2.integracion.hce.HceSimulada;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.*;

class ServidorAccesosClinicosTest {

    private static final String TOKEN_ADMIN = "token-admin";
    private static final String TOKEN_MEDICO = "token-medico";
    private static final String TOKEN_PACIENTE = "token-paciente";

    private ServicioAuditoriaAccesos servicio;
    private HttpServer servidor;
    private HttpClient cliente;
    private String baseUrl;

    @BeforeEach
    void setup() throws IOException {
        servicio = new ServicioAuditoriaAccesos(Clock.fixed(Instant.parse("2026-12-07T10:30:00Z"), ZoneOffset.UTC));
        SsoSimulado sso = new SsoSimulado();
        sso.registrar(TOKEN_ADMIN, new UsuarioAutenticado("admin-01", "Admin", Rol.ADMINISTRADOR));
        sso.registrar(TOKEN_MEDICO, new UsuarioAutenticado("med-01", "Médico", Rol.MEDICO));
        sso.registrar(TOKEN_PACIENTE, new UsuarioAutenticado("12345678Z", "Paciente", Rol.PACIENTE));

        HceSimulada hce = new HceSimulada();
        hce.agregar(new EntradaHistorial(
                "12345678Z", LocalDate.of(2026, 12, 7), "Informe RX tórax normal"));
        hce.agregar(new EntradaHistorial(
                "99999999R", LocalDate.of(2026, 12, 6), "Radiografía de control"));
        HceAuditada hceAuditada = new HceAuditada(hce, servicio);
        servidor = ServidorAccesosClinicos.iniciar(0, servicio, hceAuditada, sso);
        cliente = HttpClient.newHttpClient();
        baseUrl = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/accesos-clinicos";
    }

    @AfterEach
    void tearDown() {
        if (servidor != null) {
            servidor.stop(0);
        }
        if (cliente != null) {
            cliente.close();
        }
    }

    @Test
    @DisplayName("Consulta historiales vía POST y permite al administrador filtrar las trazas")
    void registraYAuditaPorPacienteYUsuario() throws Exception {
        HttpResponse<String> r1 = post(TOKEN_MEDICO, "paciente=12345678Z");
        HttpResponse<String> r2 = post(TOKEN_PACIENTE, "paciente=12345678Z");
        HttpResponse<String> r3 = post(TOKEN_MEDICO, "paciente=99999999R");

        // Consultar como administrador
        HttpResponse<String> porPaciente = get(baseUrl + "?paciente=12345678Z", TOKEN_ADMIN);
        HttpResponse<String> porUsuario = get(baseUrl + "?usuario=med-01", TOKEN_ADMIN);
        HttpResponse<String> combinado = get(
                baseUrl + "?paciente=12345678Z&usuario=med-01&desde=2026-12-07T10:00:00Z&hasta=2026-12-07T11:00:00Z",
                TOKEN_ADMIN);

        // Comprobar
        assertAll(
                () -> assertEquals(201, r1.statusCode()),
                () -> assertEquals(201, r2.statusCode()),
                () -> assertEquals(201, r3.statusCode()),
                () -> assertTrue(r1.body().contains("Informe RX tórax normal")),
                () -> assertEquals(200, porPaciente.statusCode()),
                () -> assertTrue(porPaciente.body().contains("med-01")),
                () -> assertTrue(porPaciente.body().contains("usuario=12345678Z")),
                () -> assertFalse(porPaciente.body().contains("99999999R")),
                () -> assertEquals(200, porUsuario.statusCode()),
                () -> assertTrue(porUsuario.body().contains("12345678Z")),
                () -> assertTrue(porUsuario.body().contains("99999999R")),
                () -> assertEquals(200, combinado.statusCode()),
                () -> assertTrue(combinado.body().contains("HISTORIAL_HCE")),
                () -> assertFalse(combinado.body().contains("99999999R")));
    }

    @Test
    @DisplayName("La consulta de una HCE ficticia genera una traza visible para el administrador")
    void consultaHceGeneraTrazaSinInsercionManual() throws Exception {
        HttpResponse<String> consulta = post(TOKEN_MEDICO, "paciente=12345678Z");
        HttpResponse<String> auditoria = get(baseUrl + "?paciente=12345678Z", TOKEN_ADMIN);

        assertAll(
                () -> assertEquals(201, consulta.statusCode()),
                () -> assertTrue(consulta.body().contains("Informe RX tórax normal")),
                () -> assertEquals(200, auditoria.statusCode()),
                () -> assertTrue(auditoria.body().contains("usuario=med-01")),
                () -> assertTrue(auditoria.body().contains("dato=HISTORIAL_HCE")),
                () -> assertTrue(auditoria.body().contains("autorizado=true")));
    }

    @Test
    @DisplayName("La denegación de la HCE determina y registra el resultado del acceso")
    void registraDenegacionDecididaPorLaHce() throws Exception {
        HttpResponse<String> consulta = post(TOKEN_PACIENTE, "paciente=99999999R");
        HttpResponse<String> auditoria = get(baseUrl + "?usuario=12345678Z", TOKEN_ADMIN);

        assertAll(
                () -> assertEquals(403, consulta.statusCode()),
                () -> assertEquals(200, auditoria.statusCode()),
                () -> assertTrue(auditoria.body().contains("paciente=99999999R")),
                () -> assertTrue(auditoria.body().contains("autorizado=false")));
    }

    @Test
    @DisplayName("Devuelve mensaje vacío cuando no hay registros y protege acceso solo para administrador")
    void controlaAccesoDeConsultaYEstadoVacio() throws Exception {
        HttpResponse<String> vacio = get(baseUrl, TOKEN_ADMIN);
        HttpResponse<String> medicoGet = get(baseUrl, TOKEN_MEDICO);
        HttpResponse<String> sinToken = cliente.send(
                HttpRequest.newBuilder(URI.create(baseUrl)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> tokenInvalido = get(baseUrl, "no-existe");

        assertAll(
                () -> assertEquals(200, vacio.statusCode()),
                () -> assertEquals("Sin registros de acceso", vacio.body()),
                () -> assertEquals(403, medicoGet.statusCode()),
                () -> assertEquals(401, sinToken.statusCode()),
                () -> assertEquals("Bearer", sinToken.headers().firstValue("WWW-Authenticate").orElse("")),
                () -> assertEquals(401, tokenInvalido.statusCode()));
    }

    @Test
    @DisplayName("Prohíbe DELETE y PUT (405) para garantizar que no se borran ni modifican registros")
    void prohibeBorradoYModificacion() throws Exception {
        post(TOKEN_MEDICO, "paciente=12345678Z");

        HttpRequest reqDelete = HttpRequest.newBuilder(URI.create(baseUrl))
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + TOKEN_ADMIN)
                .DELETE()
                .build();
        HttpRequest reqPut = HttpRequest.newBuilder(URI.create(baseUrl))
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + TOKEN_ADMIN)
                .PUT(HttpRequest.BodyPublishers.ofString("paciente=12345678Z"))
                .build();

        HttpResponse<String> respDelete = cliente.send(reqDelete, HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> respPut = cliente.send(reqPut, HttpResponse.BodyHandlers.ofString());

        assertAll(
                () -> assertEquals(405, respDelete.statusCode()),
                () -> assertEquals("GET, POST", respDelete.headers().firstValue("Allow").orElse("")),
                () -> assertEquals(405, respPut.statusCode()),
                () -> assertEquals(1, servicio.obtenerTodos().size()));
    }

    @Test
    @DisplayName("Rechaza peticiones mal formadas, fechas inválidas, cuerpos grandes y rutas desconocidas")
    void rechazaEntradasInvalidasYLimites() throws Exception {
        HttpResponse<String> fechaMala = get(baseUrl + "?desde=no-fecha", TOKEN_ADMIN);
        HttpResponse<String> rangoInvertido = get(
                baseUrl + "?desde=2026-12-07T12:00:00Z&hasta=2026-12-07T08:00:00Z", TOKEN_ADMIN);
        HttpResponse<String> resultadoFalsificado = post(TOKEN_MEDICO,
                "paciente=12345678Z&autorizado=false");
        HttpResponse<String> faltaPaciente = post(TOKEN_MEDICO, "tipoDato=HCE");
        HttpResponse<String> gigante = post(TOKEN_MEDICO, "motivo=" + "a".repeat(4200));
        HttpResponse<String> ruta404 = get(baseUrl + "/otro", TOKEN_ADMIN);

        assertAll(
                () -> assertEquals(400, fechaMala.statusCode()),
                () -> assertEquals(400, rangoInvertido.statusCode()),
                () -> assertEquals(400, resultadoFalsificado.statusCode()),
                () -> assertEquals(400, faltaPaciente.statusCode()),
                () -> assertEquals(413, gigante.statusCode()),
                () -> assertEquals(404, ruta404.statusCode()));
    }

    private HttpResponse<String> get(String url, String token) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        return cliente.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String token, String cuerpo) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl))
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                .build();
        return cliente.send(req, HttpResponse.BodyHandlers.ofString());
    }
}
