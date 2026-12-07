package configuracion;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;

class ClienteConfiguracionTest {

    private HttpServer servidor;
    private ClienteConfiguracion cliente;
    private final AtomicReference<String> ultimaRuta = new AtomicReference<>("");
    private final AtomicReference<String> ultimoMetodo = new AtomicReference<>("");
    private final AtomicReference<String> ultimoAuth = new AtomicReference<>("");
    private final AtomicReference<String> ultimoCuerpo = new AtomicReference<>("");
    private final AtomicInteger estadoRespuesta = new AtomicInteger(201);
    private final AtomicReference<String> cuerpoRespuesta = new AtomicReference<>("Parámetro guardado correctamente");

    @BeforeEach
    void setup() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/parametros", intercambio -> {
            try (intercambio) {
                ultimaRuta.set(intercambio.getRequestURI().getPath());
                ultimoMetodo.set(intercambio.getRequestMethod());
                ultimoAuth.set(intercambio.getRequestHeaders().getFirst("Authorization"));
                ultimoCuerpo.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] bytes = cuerpoRespuesta.get().getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
                intercambio.sendResponseHeaders(estadoRespuesta.get(), bytes.length);
                intercambio.getResponseBody().write(bytes);
            }
        });
        servidor.start();
        cliente = new ClienteConfiguracion(
                URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/parametros"),
                "token-prueba");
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
    @DisplayName("Envía todas las categorías con cabecera Bearer y procesa la respuesta")
    void enviaTodasLasCategorias() throws Exception {
        ClienteConfiguracion.ResultadoOperacion r1 = cliente.guardarTipoPrueba(
                "TAC_CRANEAL", "TAC", "Sala 1", "20", "Ayuno", true, true, false).get();
        assertAll(
                () -> assertTrue(r1.esExito()),
                () -> assertEquals(201, r1.estadoHttp()),
                () -> assertEquals("POST", ultimoMetodo.get()),
                () -> assertEquals("Bearer token-prueba", ultimoAuth.get()),
                () -> assertTrue(ultimoCuerpo.get().contains("categoria=TIPO_PRUEBA")));

        assertTrue(cliente.guardarProtocolo("P1", "Prot", "TAC", "Pasos", true).get().esExito());
        assertTrue(ultimoCuerpo.get().contains("categoria=PROTOCOLO"));

        assertTrue(cliente.guardarHorario("H1", "LUNES", "08:00", "14:00", "5").get().esExito());
        assertTrue(ultimoCuerpo.get().contains("categoria=HORARIO"));

        assertTrue(cliente.guardarPoliticaCitacion("POL", "24", "60", "2", true).get().esExito());
        assertTrue(ultimoCuerpo.get().contains("categoria=POLITICA_CITACION"));

        assertTrue(cliente.guardarPrioridad("URG", "1", "1", "Urgente").get().esExito());
        assertTrue(ultimoCuerpo.get().contains("categoria=PRIORIDAD"));
    }

    @Test
    @DisplayName("Consulta parámetros vigentes e historial y maneja errores HTTP")
    void consultaParametrosEHistorialYErrores() throws Exception {
        estadoRespuesta.set(200);
        cuerpoRespuesta.set("Versión vigente: 1");
        ClienteConfiguracion.ResultadoOperacion consulta = cliente.consultarParametros().get();

        cuerpoRespuesta.set("v1 | admin-01 | PRIORIDAD");
        ClienteConfiguracion.ResultadoOperacion historial = cliente.consultarHistorial().get();
        String rutaHistorial = ultimaRuta.get();

        estadoRespuesta.set(500);
        cuerpoRespuesta.set("Fallo interno");
        ClienteConfiguracion.ResultadoOperacion error = cliente.guardarPrioridad("URG", "1", "1", "Desc").get();

        assertAll(
                () -> assertTrue(consulta.esExito()),
                () -> assertEquals("Versión vigente: 1", consulta.mensaje()),
                () -> assertTrue(historial.esExito()),
                () -> assertEquals("/parametros/historial", rutaHistorial),
                () -> assertFalse(error.esExito()),
                () -> assertTrue(error.mensaje().contains("HTTP 500")));
    }
}
