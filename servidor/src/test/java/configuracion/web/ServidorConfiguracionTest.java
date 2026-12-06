package configuracion.web;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import configuracion.GestorParametrosSistema;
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
import java.time.ZoneOffset;
import org.junit.jupiter.api.*;

class ServidorConfiguracionTest {

    private static final String TOKEN_ADMIN = "token-admin";
    private static final String TOKEN_MEDICO = "token-medico";

    private GestorParametrosSistema gestor;
    private HttpServer servidor;
    private HttpClient cliente;
    private URI rutaParametros;
    private URI rutaHistorial;

    @BeforeEach
    void setup() throws IOException {
        gestor = new GestorParametrosSistema(Clock.fixed(Instant.parse("2026-11-16T12:00:00Z"), ZoneOffset.UTC));
        SsoSimulado sso = new SsoSimulado();
        sso.registrar(TOKEN_ADMIN, new UsuarioAutenticado("admin-01", "Admin", Rol.ADMINISTRADOR));
        sso.registrar(TOKEN_MEDICO, new UsuarioAutenticado("med-01", "Médico", Rol.MEDICO));

        servidor = ServidorConfiguracion.iniciar(0, gestor, sso);
        cliente = HttpClient.newHttpClient();
        int puerto = servidor.getAddress().getPort();
        rutaParametros = URI.create("http://127.0.0.1:" + puerto + "/parametros");
        rutaHistorial = URI.create("http://127.0.0.1:" + puerto + "/parametros/historial");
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
    @DisplayName("El administrador configura las cinco categorías y consulta el historial")
    void configuraTodasLasCategoriasYConsultaHistorial() throws Exception {
        // Ejecutar
        HttpResponse<String> r1 = post(TOKEN_ADMIN,
                "categoria=TIPO_PRUEBA&codigo=TAC_CRANEAL&modalidad=TAC&equipoSala=Sala+1"
                        + "&duracionMinutos=20&preparacionPrevia=Ayuno&requiereContraste=true"
                        + "&requiereConsentimiento=true&permiteSeguimiento=false");
        HttpResponse<String> r2 = post(TOKEN_ADMIN,
                "categoria=PROTOCOLO&codigo=PROT_TAC&nombre=Protocolo+TAC&modalidad=TAC"
                        + "&pasos=Comprobar+alergias&requiereAyuno=true");
        HttpResponse<String> r3 = post(TOKEN_ADMIN,
                "categoria=HORARIO&codigo=MANANA_TAC&diaSemana=LUNES&horaInicio=08:00"
                        + "&horaFin=14:00&capacidadPorFranja=6");
        HttpResponse<String> r4 = post(TOKEN_ADMIN,
                "categoria=POLITICA_CITACION&codigo=POL_GEN&antelacionMinimaHoras=24"
                        + "&antelacionMaximaDias=60&maxReprogramaciones=2&permiteAutocancelacion=true");
        HttpResponse<String> r5 = post(TOKEN_ADMIN,
                "categoria=PRIORIDAD&codigo=URGENTE&nivel=1&plazoMaximoDias=1&descripcion=Inmediata");

        HttpResponse<String> consulta = get(rutaParametros, TOKEN_ADMIN);
        HttpResponse<String> historial = get(rutaHistorial, TOKEN_ADMIN);

        // Comprobar
        assertAll(
                () -> assertEquals(201, r1.statusCode()),
                () -> assertEquals(201, r2.statusCode()),
                () -> assertEquals(201, r3.statusCode()),
                () -> assertEquals(201, r4.statusCode()),
                () -> assertEquals(201, r5.statusCode()),
                () -> assertTrue(r5.body().contains("versión 5")),
                () -> assertEquals(200, consulta.statusCode()),
                () -> assertTrue(consulta.body().contains("TAC_CRANEAL")),
                () -> assertTrue(consulta.body().contains("URGENTE")),
                () -> assertEquals(200, historial.statusCode()),
                () -> assertTrue(historial.body().contains("admin-01")),
                () -> assertTrue(historial.body().contains("POLITICA_CITACION")));
    }

    @Test
    @DisplayName("Filtra la consulta por categoría y muestra mensaje si no hay historial")
    void consultaFiltradaEHistorialVacio() throws Exception {
        HttpResponse<String> vacio = get(rutaHistorial, TOKEN_ADMIN);
        post(TOKEN_ADMIN, "categoria=PRIORIDAD&codigo=ORDINARIO&nivel=5&plazoMaximoDias=30&descripcion=Normal");
        HttpResponse<String> filtrado = get(URI.create(rutaParametros + "?categoria=PRIORIDAD"), TOKEN_ADMIN);

        assertAll(
                () -> assertEquals(200, vacio.statusCode()),
                () -> assertEquals("Sin cambios registrados", vacio.body()),
                () -> assertEquals(200, filtrado.statusCode()),
                () -> assertTrue(filtrado.body().contains("ORDINARIO")));
    }

    @Test
    @DisplayName("Rechaza peticiones sin token válido (401) o de usuarios no administradores (403)")
    void rechazaNoAutenticadosYNoAdministradores() throws Exception {
        // Preparar
        HttpRequest sinToken = HttpRequest.newBuilder(rutaParametros)
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();
        HttpRequest tokenInvalido = HttpRequest.newBuilder(rutaParametros)
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer invalido")
                .GET()
                .build();

        // Ejecutar
        HttpResponse<String> rSinToken = cliente.send(sinToken, HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> rTokenInvalido = cliente.send(tokenInvalido, HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> rMedico = post(TOKEN_MEDICO,
                "categoria=PRIORIDAD&codigo=URGENTE&nivel=1&plazoMaximoDias=1&descripcion=Inmediata");

        // Comprobar
        assertAll(
                () -> assertEquals(401, rSinToken.statusCode()),
                () -> assertEquals("Bearer", rSinToken.headers().firstValue("WWW-Authenticate").orElse("")),
                () -> assertEquals(401, rTokenInvalido.statusCode()),
                () -> assertEquals(403, rMedico.statusCode()),
                () -> assertTrue(gestor.consultarHistorialCambios().isEmpty()));
    }

    @Test
    @DisplayName("Rechaza datos inválidos, categoría desconocida, cuerpo gigante y métodos/rutas incorrectos")
    void rechazaErroresDeEntradaYProtocolo() throws Exception {
        HttpResponse<String> catInvalida = post(TOKEN_ADMIN, "categoria=OTRA");
        HttpResponse<String> enteroInvalido = post(TOKEN_ADMIN,
                "categoria=PRIORIDAD&codigo=P1&nivel=abc&plazoMaximoDias=1&descripcion=Desc");
        HttpResponse<String> horaInvalida = post(TOKEN_ADMIN,
                "categoria=HORARIO&codigo=H1&diaSemana=LUNES&horaInicio=25:99&horaFin=12:00&capacidadPorFranja=4");
        HttpResponse<String> boolInvalido = post(TOKEN_ADMIN,
                "categoria=PROTOCOLO&codigo=P1&nombre=Nom&modalidad=RX&pasos=Pasos&requiereAyuno=quizas");
        HttpResponse<String> cuerpoGigante = post(TOKEN_ADMIN, "x=" + "a".repeat(4200));

        HttpRequest deleteParametros = HttpRequest.newBuilder(rutaParametros)
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + TOKEN_ADMIN)
                .DELETE()
                .build();
        HttpRequest rutaDesconocida = HttpRequest.newBuilder(URI.create(rutaParametros + "/desconocida"))
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + TOKEN_ADMIN)
                .GET()
                .build();
        HttpRequest postHistorial = HttpRequest.newBuilder(rutaHistorial)
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + TOKEN_ADMIN)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        HttpResponse<String> rDelete = cliente.send(deleteParametros, HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> r404 = cliente.send(rutaDesconocida, HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> rPostHistorial = cliente.send(postHistorial, HttpResponse.BodyHandlers.ofString());

        assertAll(
                () -> assertEquals(400, catInvalida.statusCode()),
                () -> assertEquals(400, enteroInvalido.statusCode()),
                () -> assertEquals(400, horaInvalida.statusCode()),
                () -> assertEquals(400, boolInvalido.statusCode()),
                () -> assertEquals(413, cuerpoGigante.statusCode()),
                () -> assertEquals(405, rDelete.statusCode()),
                () -> assertEquals("GET, POST", rDelete.headers().firstValue("Allow").orElse("")),
                () -> assertEquals(404, r404.statusCode()),
                () -> assertEquals(405, rPostHistorial.statusCode()));
    }

    private HttpResponse<String> get(URI uri, String token) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        return cliente.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String token, String cuerpo) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(rutaParametros)
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                .build();
        return cliente.send(req, HttpResponse.BodyHandlers.ofString());
    }
}
