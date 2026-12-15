package informes;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClienteInformesOcupacionTest {
    private static final LocalDate DESDE = LocalDate.of(2027, 1, 10);
    private static final LocalDate HASTA = LocalDate.of(2027, 1, 11);

    private final AtomicReference<String> autorizacion = new AtomicReference<>();
    private final AtomicReference<String> consulta = new AtomicReference<>();
    private volatile int codigo = 200;
    private volatile String cuerpo = "";
    private HttpServer servidor;
    private ClienteInformesOcupacion cliente;

    @BeforeEach
    void arrancar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/informes/ocupacion", intercambio -> {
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
        cliente = new ClienteInformesOcupacion(URI.create("http://127.0.0.1:" + servidor.getAddress().getPort()
                + "/informes/ocupacion"), "administrativo");
    }

    @AfterEach
    void parar() {
        cliente.close();
        servidor.stop(0);
    }

    @Test
    @DisplayName("CP30-27 envía el periodo con la sesión e interpreta las filas")
    void generar() throws Exception {
        cuerpo = "id=TAC-1&nombre=TAC%3B+sala+1&franjas=4&ocupadas=3&porcentaje=75.00\n\n"
                + "id=RM-1&nombre=Resonancia&franjas=0&ocupadas=0&porcentaje=0.00";

        var informe = cliente.generar(DESDE, HASTA).get(5, TimeUnit.SECONDS);

        assertEquals(200, informe.codigo());
        assertEquals("Agendas: 2", informe.mensaje());
        assertEquals(List.of(new ClienteInformesOcupacion.Fila("TAC; sala 1", 4, 3, "75,00 %"),
                new ClienteInformesOcupacion.Fila("Resonancia", 0, 0, "0,00 %")), informe.filas());
        assertEquals("Bearer administrativo", autorizacion.get());
        assertEquals("desde=2027-01-10&hasta=2027-01-11", consulta.get());

        cuerpo = "";
        assertEquals("No hay agendas en el periodo", cliente.generar(DESDE, HASTA).get(5, TimeUnit.SECONDS).mensaje());
    }

    @Test
    @DisplayName("CP30-27 fila incompleta y error del servidor")
    void errores() throws Exception {
        cuerpo = "id=X&nombre=Sin+datos";
        assertEquals(new ClienteInformesOcupacion.Fila("Sin datos", 0, 0, "0,00 %"),
                cliente.generar(DESDE, HASTA).get(5, TimeUnit.SECONDS).filas().get(0));

        codigo = 400;
        cuerpo = "El periodo es obligatorio";
        var informe = cliente.generar(null, HASTA).get(5, TimeUnit.SECONDS);
        assertEquals(400, informe.codigo());
        assertEquals(cuerpo, informe.mensaje());
        assertEquals(List.of(), informe.filas());
        assertEquals("desde=&hasta=2027-01-11", consulta.get());
    }

    @Test
    @DisplayName("CP30-28 pide el CSV del mismo periodo")
    void exportar() throws Exception {
        cuerpo = "id;nombre;franjas;ocupadas;porcentaje\nTAC-1;TAC;4;3;75.00\n";

        var csv = cliente.exportarCsv(DESDE, HASTA).get(5, TimeUnit.SECONDS);

        assertEquals(new ClienteInformesOcupacion.Csv(200, cuerpo), csv);
        assertEquals("desde=2027-01-10&hasta=2027-01-11&formato=csv", consulta.get());
    }
}
