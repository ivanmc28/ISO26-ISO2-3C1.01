package miscitas;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClienteMisCitasTest {
    @ParameterizedTest
    @DisplayName("CU01-P04 interpreta la respuesta del servidor")
    @CsvSource(delimiter = '|', value = {
        "200|id=1&tipoPrueba=TAC&fecha=2026-12-20&hora=10:00&confirmada=true&cambio=true&cancelacion=true|Citas programadas: 1|1",
        "200|''|No tiene citas programadas|0",
        "403|Sin permiso|Sin permiso|0"
    })
    void consulta(int codigo, String cuerpo, String mensaje, int citas) throws Exception {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", intercambio -> {
            byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(codigo, bytes.length == 0 ? -1 : bytes.length);
            intercambio.getResponseBody().write(bytes);
            intercambio.close();
        });
        servidor.start();
        try (ClienteMisCitas cliente = new ClienteMisCitas(
                URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/"), "p")) {
            ClienteMisCitas.Respuesta respuesta = cliente.consultar().get();
            assertEquals(mensaje, respuesta.mensaje());
            assertEquals(citas, respuesta.citas().size());
            assertEquals(codigo, cliente.operar("confirmar", 1, null).get().codigo());
        } finally {
            servidor.stop(0);
        }
    }
}
