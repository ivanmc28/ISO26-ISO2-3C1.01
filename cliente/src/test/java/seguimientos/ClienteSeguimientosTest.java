package seguimientos;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClienteSeguimientosTest {
    private final AtomicReference<String> autorizacion = new AtomicReference<>();
    private final AtomicReference<String> peticion = new AtomicReference<>();
    private volatile int codigo = 200;
    private volatile String cuerpo = "";
    private HttpServer servidor;
    private ClienteSeguimientos cliente;

    @BeforeEach
    void arrancar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/seguimientos", intercambio -> {
            try (intercambio) {
                autorizacion.set(intercambio.getRequestHeaders().getFirst("Authorization"));
                String consulta = intercambio.getRequestURI().getRawQuery();
                String recibido = new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                peticion.set(intercambio.getRequestMethod() + " " + (consulta == null ? recibido : consulta));
                byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
                intercambio.sendResponseHeaders(codigo, bytes.length == 0 ? -1 : bytes.length);
                if (bytes.length > 0) {
                    intercambio.getResponseBody().write(bytes);
                }
            }
        });
        servidor.start();
        cliente = new ClienteSeguimientos(
                URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/seguimientos"), "medico");
    }

    @AfterEach
    void parar() {
        cliente.close();
        servidor.stop(0);
    }

    @Test
    @DisplayName("CP12-29 envía la prescripción codificada y con sesión")
    void prescribe() throws Exception {
        codigo = 201;
        cuerpo = "Seguimiento registrado correctamente";

        var respuesta = cliente.prescribir(Map.of("tipoPrueba", "TAC de tórax")).get(5, TimeUnit.SECONDS);

        assertEquals(201, respuesta.codigo());
        assertEquals(cuerpo, respuesta.mensaje());
        assertEquals("Bearer medico", autorizacion.get());
        assertEquals("POST tipoPrueba=TAC+de+t%C3%B3rax", peticion.get());
    }

    @Test
    @DisplayName("CP12-29 interpreta la lista, la lista vacía y un error")
    void consulta() throws Exception {
        cuerpo = "tipoPrueba=TAC+de+t%C3%B3rax&prioridad=URGENTE&proxima=2027-02-01";
        var activos = cliente.activos("12345678Z").get(5, TimeUnit.SECONDS);
        assertEquals(List.of("TAC de tórax · URGENTE · próxima revisión 2027-02-01"), activos.seguimientos());
        assertEquals("GET dni=12345678Z", peticion.get());

        cuerpo = "";
        assertEquals("No hay seguimientos activos", cliente.activos(null).get(5, TimeUnit.SECONDS).mensaje());

        codigo = 403;
        cuerpo = "Solo un médico puede gestionar seguimientos";
        var denegado = cliente.activos("1").get(5, TimeUnit.SECONDS);
        assertEquals(403, denegado.codigo());
        assertEquals(cuerpo, denegado.mensaje());
    }
}
