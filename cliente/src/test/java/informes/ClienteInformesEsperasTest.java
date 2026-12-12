package informes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClienteInformesEsperasTest {
    private static final LocalDate DESDE = LocalDate.of(2027, 1, 10);
    private static final LocalDate HASTA = LocalDate.of(2027, 1, 11);

    private final AtomicReference<String> autorizacion = new AtomicReference<>();
    private final AtomicReference<String> consulta = new AtomicReference<>();
    private volatile int codigo = 200;
    private volatile String cuerpo = "";
    private HttpServer servidor;
    private ClienteInformesEsperas cliente;

    @BeforeEach
    void arrancar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/informes/esperas", intercambio -> {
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
        cliente = new ClienteInformesEsperas(URI.create("http://127.0.0.1:" + servidor.getAddress().getPort()
                + "/informes/esperas"), "administrativo");
    }

    @AfterEach
    void parar() {
        cliente.close();
        servidor.stop(0);
    }

    @Test
    @DisplayName("CP31-28 envía el periodo y el tipo con la sesión e interpreta el resumen")
    void generar() throws Exception {
        cuerpo = "solicitudes=3&conCita=2&medio=7.50&maximo=10";

        var informe = cliente.generar(DESDE, HASTA, " Ecografía ").get(5, TimeUnit.SECONDS);

        assertEquals(200, informe.codigo());
        assertEquals("Solicitudes: 3", informe.mensaje());
        assertEquals(new ClienteInformesEsperas.Tiempos(3, 2, "7,50", 10), informe.tiempos());
        assertEquals("Bearer administrativo", autorizacion.get());
        assertEquals("desde=2027-01-10&hasta=2027-01-11&tipo=Ecograf%C3%ADa", consulta.get());

        cuerpo = "solicitudes=0&conCita=0&medio=0.00&maximo=0";
        assertEquals("No hay solicitudes en el periodo",
                cliente.generar(DESDE, HASTA, "  ").get(5, TimeUnit.SECONDS).mensaje());
        assertEquals("desde=2027-01-10&hasta=2027-01-11", consulta.get());
    }

    @Test
    @DisplayName("CP31-28 resumen incompleto y error del servidor")
    void errores() throws Exception {
        cuerpo = "solicitudes=1&raro";
        assertEquals(new ClienteInformesEsperas.Tiempos(1, 0, "0,00", 0),
                cliente.generar(DESDE, HASTA, null).get(5, TimeUnit.SECONDS).tiempos());

        codigo = 400;
        cuerpo = "El periodo es obligatorio";
        var informe = cliente.generar(null, HASTA, null).get(5, TimeUnit.SECONDS);
        assertEquals(400, informe.codigo());
        assertEquals(cuerpo, informe.mensaje());
        assertNull(informe.tiempos());
        assertEquals("desde=&hasta=2027-01-11", consulta.get());
    }

    @Test
    @DisplayName("CP31-29 pide el CSV del mismo periodo y tipo")
    void exportar() throws Exception {
        cuerpo = "desde,hasta,tipoPrueba,solicitudes,conCita,medioDias,maximoDias\n";

        var csv = cliente.exportarCsv(DESDE, HASTA, "TAC").get(5, TimeUnit.SECONDS);

        assertEquals(new ClienteInformesEsperas.Csv(200, cuerpo), csv);
        assertEquals("desde=2027-01-10&hasta=2027-01-11&tipo=TAC&formato=csv", consulta.get());
    }
}
