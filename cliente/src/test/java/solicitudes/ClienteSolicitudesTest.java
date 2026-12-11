package solicitudes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClienteSolicitudesTest {
    private final AtomicReference<String> autorizacion = new AtomicReference<>();
    private final AtomicReference<String> consulta = new AtomicReference<>();
    private final AtomicReference<String> metodo = new AtomicReference<>();
    private final AtomicReference<String> formulario = new AtomicReference<>();
    private volatile int codigo = 200;
    private volatile String cuerpo = "";
    private HttpServer servidor;
    private ClienteSolicitudes cliente;

    @BeforeEach
    void arrancar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/solicitudes", intercambio -> {
            try (intercambio) {
                autorizacion.set(intercambio.getRequestHeaders().getFirst("Authorization"));
                consulta.set(String.valueOf(intercambio.getRequestURI().getRawQuery()));
                metodo.set(intercambio.getRequestMethod());
                formulario.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
                intercambio.sendResponseHeaders(codigo, bytes.length == 0 ? -1 : bytes.length);
                if (bytes.length > 0) {
                    intercambio.getResponseBody().write(bytes);
                }
            }
        });
        servidor.start();
        cliente = new ClienteSolicitudes(
                URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/solicitudes"), "medico");
    }

    @AfterEach
    void parar() {
        cliente.close();
        servidor.stop(0);
    }

    @Test
    @DisplayName("CP13-23 envía la sesión, interpreta la lista y la lista vacía")
    void consulta() throws Exception {
        cuerpo = "id=1&dni=12345678Z&tipoPrueba=TAC+de+t%C3%B3rax&prioridad=URGENTE&estado=CON_INFORME"
                + "&fecha=2027-01-15T10%3A00%3A00\n\nid=2&dni=12345678Z&tipoPrueba=RM&prioridad=ORDINARIO"
                + "&estado=PENDIENTE&fecha=2027-01-16T09%3A30%3A00";
        var respuesta = cliente.consultar(null).get(5, TimeUnit.SECONDS);

        assertEquals(200, respuesta.codigo());
        assertEquals("Solicitudes: 2", respuesta.mensaje());
        assertEquals(List.of(
                "Con informe · TAC de tórax · paciente 12345678Z · URGENTE · 2027-01-15T10:00:00",
                "Pendiente · RM · paciente 12345678Z · ORDINARIO · 2027-01-16T09:30:00"),
                respuesta.solicitudes());
        assertEquals("Bearer medico", autorizacion.get());
        assertEquals("null", consulta.get());

        cuerpo = "";
        assertEquals("No hay solicitudes", cliente.consultar("").get(5, TimeUnit.SECONDS).mensaje());
    }

    @ParameterizedTest
    @CsvSource({"PENDIENTE, Pendiente", "CITADA, Citada", "REALIZADA, Realizada", "CON_INFORME, Con informe"})
    @DisplayName("CP13-23 envía el filtro por estado y lo muestra en español")
    void filtro(String estado, String etiqueta) throws Exception {
        cuerpo = "id=1&dni=1&tipoPrueba=TAC&prioridad=URGENTE&estado=" + estado + "&fecha=hoy";

        var respuesta = cliente.consultar(estado).get(5, TimeUnit.SECONDS);

        assertEquals("estado=" + estado, consulta.get());
        assertEquals(etiqueta + " · TAC · paciente 1 · URGENTE · hoy", respuesta.solicitudes().get(0));
    }

    @Test
    @DisplayName("CP13-23 estado desconocido y error del servidor")
    void errores() throws Exception {
        assertEquals("X", ClienteSolicitudes.etiqueta("X"));
        assertEquals("null", ClienteSolicitudes.etiqueta(null));

        codigo = 403;
        cuerpo = "Solo un médico puede consultar sus solicitudes";
        var denegado = cliente.consultar("CITADA").get(5, TimeUnit.SECONDS);
        assertEquals(403, denegado.codigo());
        assertEquals(cuerpo, denegado.mensaje());
        assertEquals(List.of(), denegado.solicitudes());
    }

    @Test
    @DisplayName("CP11-14 envía el formulario con la sesión y da el número de la solicitud")
    void solicitar() throws Exception {
        codigo = 201;
        cuerpo = "id=7&estado=PENDIENTE";

        var respuesta = cliente.solicitar(" 12345678Z ", "TAC de tórax", "Dolor & fiebre", "Descartar embolia",
                "PREFERENTE").get(5, TimeUnit.SECONDS);

        assertTrue(respuesta.registrada());
        assertEquals("Solicitud registrada con el número 7 (pendiente)", respuesta.mensaje());
        assertEquals("POST", metodo.get());
        assertEquals("Bearer medico", autorizacion.get());
        assertEquals("dni=12345678Z&tipoPrueba=TAC+de+t%C3%B3rax&indicacion=Dolor+%26+fiebre"
                + "&justificacion=Descartar+embolia&prioridad=PREFERENTE", formulario.get());
    }

    @Test
    @DisplayName("CP11-14 un rechazo del servidor llega con su mensaje y los nulos viajan vacíos")
    void solicitudRechazada() throws Exception {
        codigo = 409;
        cuerpo = "El paciente no está dado de alta";

        var respuesta = cliente.solicitar("00000000T", "RM", "a", "b", null).get(5, TimeUnit.SECONDS);

        assertFalse(respuesta.registrada());
        assertEquals(409, respuesta.codigo());
        assertEquals(cuerpo, respuesta.mensaje());
        assertTrue(formulario.get().endsWith("&prioridad="));
    }
}
