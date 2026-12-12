package informes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Contrato del cliente con la operación HTTP de CU16 frente a un servidor de prueba. */
class ClienteInformesTest {
    private final AtomicReference<String> autorizacion = new AtomicReference<>();
    private final AtomicReference<String> consulta = new AtomicReference<>();
    private volatile int codigo = 200;
    private volatile String cuerpo = "";
    private HttpServer servidor;
    private ClienteInformes cliente;

    @BeforeEach
    void arrancar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/informes", intercambio -> {
            try (intercambio) {
                autorizacion.set(intercambio.getRequestHeaders().getFirst("Authorization"));
                consulta.set(intercambio.getRequestURI().getRawQuery());
                byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
                intercambio.sendResponseHeaders(codigo, bytes.length == 0 ? -1 : bytes.length);
                if (bytes.length > 0) {
                    intercambio.getResponseBody().write(bytes);
                }
            }
        });
        servidor.start();
        cliente = new ClienteInformes(
                URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/informes"), "medico");
    }

    @AfterEach
    void parar() {
        cliente.close();
        servidor.stop(0);
    }

    @Test
    @DisplayName("CP-CU16-30 · envía la sesión y el DNI e interpreta informes e imágenes")
    void interpretaLosInformes() throws Exception {
        cuerpo = "solicitud=1&autor=med-1&finalizador=med-2&fecha=2026-12-08T09%3A00%3A00Z"
                + "&contenido=N%C3%B3dulo+%26+quiste%0ASegunda+l%C3%ADnea"
                + "&imagen=RX+pacs%3A%2F%2F1%2Fpa&imagen=TC+pacs%3A%2F%2F1%2Fcorte+3\n"
                + "\n"
                + "solicitud=2&autor=med-1&finalizador=med-1&fecha=2026-12-09T10%3A00%3A00Z&contenido=Normal";

        ClienteInformes.Informes respuesta = cliente.consultarPaciente("11111111A").get(5, TimeUnit.SECONDS);

        assertEquals("Bearer medico", autorizacion.get());
        assertEquals("paciente=11111111A", consulta.get());
        assertEquals(200, respuesta.codigo());
        assertEquals("Informes: 2", respuesta.mensaje());
        assertEquals(List.of(
                new ClienteInformes.Informe(1, "med-2", "2026-12-08T09:00:00Z", "Nódulo & quiste\nSegunda línea",
                        List.of("RX · pacs://1/pa", "TC · pacs://1/corte 3")),
                new ClienteInformes.Informe(2, "med-1", "2026-12-09T10:00:00Z", "Normal", List.of())),
                respuesta.informes());
    }

    @Test
    @DisplayName("CP-CU16-30 · codifica el DNI en la consulta")
    void codificaElDni() throws Exception {
        cliente.consultarPaciente("11111111A&solicitud=1").get(5, TimeUnit.SECONDS);

        assertEquals("paciente=11111111A%26solicitud%3D1", consulta.get());
    }

    @Test
    @DisplayName("CP-CU16-31 · paciente sin informes finalizados")
    void sinInformes() throws Exception {
        ClienteInformes.Informes respuesta = cliente.consultarPaciente("33333333C").get(5, TimeUnit.SECONDS);

        assertEquals(200, respuesta.codigo());
        assertEquals("El paciente no tiene informes finalizados", respuesta.mensaje());
        assertEquals(List.of(), respuesta.informes());
    }

    @ParameterizedTest(name = "CP-CU16-32 · respuesta {0}")
    @CsvSource({
        "401, Token no válido",
        "403, El médico no tiene relación asistencial con el paciente",
        "400, Indique el paciente o la solicitud, solo uno de los dos"
    })
    void devuelveElErrorDelServidor(int estado, String mensaje) throws Exception {
        codigo = estado;
        cuerpo = mensaje;

        ClienteInformes.Informes respuesta = cliente.consultarPaciente("22222222B").get(5, TimeUnit.SECONDS);

        assertEquals(estado, respuesta.codigo());
        assertEquals(mensaje, respuesta.mensaje());
        assertEquals(List.of(), respuesta.informes());
    }

    @Test
    @DisplayName("CP-CU16-32 · resumen de cada informe en la lista")
    void resumenDelInforme() {
        assertEquals("Prueba 1 · finalizado por med-1 · hoy · 0 imágenes",
                new ClienteInformes.Informe(1, "med-1", "hoy", "", List.of()).toString());
        assertEquals("Prueba 2 · finalizado por med-1 · hoy · 1 imagen",
                new ClienteInformes.Informe(2, "med-1", "hoy", "", List.of("RX · a")).toString());
        assertEquals("Prueba 3 · finalizado por med-1 · hoy · 2 imágenes",
                new ClienteInformes.Informe(3, "med-1", "hoy", "", List.of("RX · a", "RX · b")).toString());
    }

    @Test
    @DisplayName("Conjetura de errores · las imágenes del informe no se pueden modificar")
    void imagenesInmutables() {
        List<String> original = new ArrayList<>(List.of("RX · a"));
        ClienteInformes.Informe informe = new ClienteInformes.Informe(1, "med-1", "hoy", "", original);
        original.add("RX · b");
        List<String> imagenes = informe.imagenes();

        assertEquals(List.of("RX · a"), imagenes);
        assertThrows(UnsupportedOperationException.class, () -> imagenes.add("RX · c"));
    }

    @Test
    @DisplayName("Conjetura de errores · ignora campos desconocidos o sin valor")
    void ignoraCamposDesconocidos() {
        assertEquals(new ClienteInformes.Informe(7, "", "", "", List.of()),
                ClienteInformes.interpretar("solicitud=7&otro=x&vacio"));
    }
}
