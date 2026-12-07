package auditoria;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.*;

class ServidorAuditoriaTest {

    private ServicioAuditoria servicio;
    private HttpServer servidor;
    private HttpClient cliente;
    private String baseUrl;

    @BeforeEach
    void setup() throws IOException {
        servicio = new ServicioAuditoria();
        servidor = ServidorAuditoria.iniciar(0, servicio);
        cliente = HttpClient.newHttpClient();
        baseUrl = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/auditoria";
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
    @DisplayName("Registra actividades por HTTP POST y permite filtrarlas por GET")
    void registraYFiltraPorHttp() throws Exception {
        // Preparar
        HttpRequest post1 = HttpRequest.newBuilder(URI.create(baseUrl))
                .timeout(Duration.ofSeconds(5))
                .POST(HttpRequest.BodyPublishers.ofString("usuario=med01&accion=RECETAR&fechaHora=2026-11-25T09:15:00"))
                .build();
        HttpRequest post2 = HttpRequest.newBuilder(URI.create(baseUrl))
                .timeout(Duration.ofSeconds(5))
                .POST(HttpRequest.BodyPublishers.ofString("usuario=admin01&accion=BORRAR_ROL&fechaHora=2026-11-25T10:00:00"))
                .build();
        HttpRequest getFiltrado = HttpRequest.newBuilder(URI.create(baseUrl + "?usuario=med01&fecha=2026-11-25"))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();

        // Ejecutar
        HttpResponse<String> r1 = cliente.send(post1, HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> r2 = cliente.send(post2, HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> consulta = cliente.send(getFiltrado, HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertAll(
            () -> assertEquals(201, r1.statusCode()),
            () -> assertEquals(201, r2.statusCode()),
            () -> assertEquals(200, consulta.statusCode()),
            () -> assertTrue(consulta.body().contains("med01 | RECETAR")),
            () -> assertFalse(consulta.body().contains("admin01"))
        );
    }

    @Test
    @DisplayName("Rechaza peticiones HTTP de modificación (PUT) para proteger la inmutabilidad")
    void rechazaModificacionPorHttp() throws Exception {
        // Preparar
        HttpRequest peticionPut = HttpRequest.newBuilder(URI.create(baseUrl))
                .timeout(Duration.ofSeconds(5))
                .PUT(HttpRequest.BodyPublishers.ofString("usuario=med01&accion=EDITAR"))
                .build();

        // Ejecutar
        HttpResponse<String> respuesta = cliente.send(peticionPut, HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertEquals(405, respuesta.statusCode());
    }
}