package auditoria;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;

class ClienteAccesosClinicosTest {

    private HttpServer servidor;
    private ClienteAccesosClinicos cliente;
    private final AtomicReference<String> ultimoMetodo = new AtomicReference<>("");
    private final AtomicReference<String> ultimaQuery = new AtomicReference<>("");
    private final AtomicReference<String> ultimoAuth = new AtomicReference<>("");
    private final AtomicReference<String> ultimoCuerpo = new AtomicReference<>("");
    private final AtomicInteger estadoRespuesta = new AtomicInteger(200);
    private final AtomicReference<String> cuerpoRespuesta = new AtomicReference<>("");

    @BeforeEach
    void setup() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/accesos-clinicos", intercambio -> {
            try (intercambio) {
                ultimoMetodo.set(intercambio.getRequestMethod());
                ultimaQuery.set(intercambio.getRequestURI().getRawQuery());
                ultimoAuth.set(intercambio.getRequestHeaders().getFirst("Authorization"));
                ultimoCuerpo.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] bytes = cuerpoRespuesta.get().getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
                intercambio.sendResponseHeaders(estadoRespuesta.get(), bytes.length);
                intercambio.getResponseBody().write(bytes);
            }
        });
        servidor.start();
        cliente = new ClienteAccesosClinicos(
                URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/accesos-clinicos"),
                "token-admin");
    }

    @AfterEach
    void tearDown() {
        if (cliente != null) {
            cliente.close();
        }
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    @DisplayName("Consulta accesos clínicos con y sin filtros enviando cabecera Bearer")
    void consultaAccesosConYSinFiltros() throws Exception {
        estadoRespuesta.set(200);
        cuerpoRespuesta.set("#1 | usuario=med01 | paciente=12345678Z");

        ClienteAccesosClinicos.ResultadoOperacion conFiltros = cliente.consultarAccesos(
                "12345678Z", "med01", "2026-12-07T00:00:00Z", "2026-12-07T23:59:59Z").get();
        String queryConFiltros = ultimaQuery.get();

        ClienteAccesosClinicos.ResultadoOperacion sinFiltros = cliente.consultarAccesos("", " ", null, null).get();
        String querySinFiltros = ultimaQuery.get();

        assertAll(
                () -> assertTrue(conFiltros.esExito()),
                () -> assertEquals("GET", ultimoMetodo.get()),
                () -> assertEquals("Bearer token-admin", ultimoAuth.get()),
                () -> assertTrue(queryConFiltros.contains("paciente=12345678Z")),
                () -> assertTrue(queryConFiltros.contains("usuario=med01")),
                () -> assertNull(querySinFiltros),
                () -> assertTrue(sinFiltros.esExito()));
    }

    @Test
    @DisplayName("Solicita una consulta HCE por POST sin enviar el resultado de autorización")
    void consultaHceSinEnviarElResultadoDeAutorizacion() throws Exception {
        estadoRespuesta.set(201);
        cuerpoRespuesta.set("Consulta realizada");

        ClienteAccesosClinicos.ResultadoOperacion creado = cliente.consultarHistorial("12345678Z").get();
        String cuerpoPost = ultimoCuerpo.get();
        String metodoPost = ultimoMetodo.get();

        estadoRespuesta.set(403);
        cuerpoRespuesta.set("Solo el administrador puede auditar los accesos a datos clínicos");
        ClienteAccesosClinicos.ResultadoOperacion prohibido = cliente.consultarAccesos(null, null, null, null).get();

        estadoRespuesta.set(500);
        cuerpoRespuesta.set("Error interno");
        ClienteAccesosClinicos.ResultadoOperacion error500 = cliente.consultarAccesos(null, null, null, null).get();

        assertAll(
                () -> assertTrue(creado.esExito()),
                () -> assertEquals(201, creado.estadoHttp()),
                () -> assertEquals("POST", metodoPost),
                () -> assertTrue(cuerpoPost.contains("paciente=12345678Z")),
                () -> assertFalse(cuerpoPost.contains("autorizado")),
                () -> assertFalse(prohibido.esExito()),
                () -> assertEquals(403, prohibido.estadoHttp()),
                () -> assertFalse(error500.esExito()),
                () -> assertTrue(error500.mensaje().contains("HTTP 500")));
    }
}
