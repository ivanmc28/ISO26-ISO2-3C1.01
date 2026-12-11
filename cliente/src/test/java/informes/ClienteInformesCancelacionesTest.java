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

class ClienteInformesCancelacionesTest {
    private static final LocalDate DESDE = LocalDate.of(2027, 1, 10);
    private static final LocalDate HASTA = LocalDate.of(2027, 1, 11);

    private final AtomicReference<String> autorizacion = new AtomicReference<>();
    private final AtomicReference<String> consulta = new AtomicReference<>();
    private volatile int codigo = 200;
    private volatile String cuerpo = "";
    private HttpServer servidor;
    private ClienteInformesCancelaciones cliente;

    @BeforeEach
    void arrancar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/informes/cancelaciones", intercambio -> {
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
        cliente = new ClienteInformesCancelaciones(URI.create("http://127.0.0.1:" + servidor.getAddress().getPort()
                + "/informes/cancelaciones"), "administrativo");
    }

    @AfterEach
    void parar() {
        cliente.close();
        servidor.stop(0);
    }

    @Test
    @DisplayName("CP32-28 envía el periodo con la sesión e interpreta las filas")
    void generar() throws Exception {
        cuerpo = "motivo=Aver%C3%ADa%3B+sala+2&cancelaciones=1&porcentaje=33.33\n\n"
                + "motivo=Petici%C3%B3n+del+paciente&cancelaciones=2&porcentaje=66.67";

        var informe = cliente.generar(DESDE, HASTA).get(5, TimeUnit.SECONDS);

        assertEquals(200, informe.codigo());
        assertEquals("Cancelaciones: 3", informe.mensaje());
        assertEquals(List.of(new ClienteInformesCancelaciones.Fila("Avería; sala 2", 1, "33,33 %"),
                new ClienteInformesCancelaciones.Fila("Petición del paciente", 2, "66,67 %")), informe.filas());
        assertEquals("Bearer administrativo", autorizacion.get());
        assertEquals("desde=2027-01-10&hasta=2027-01-11", consulta.get());

        cuerpo = "";
        assertEquals("No hay cancelaciones en el periodo",
                cliente.generar(DESDE, HASTA).get(5, TimeUnit.SECONDS).mensaje());
    }

    @Test
    @DisplayName("CP32-28 fila incompleta y error del servidor")
    void errores() throws Exception {
        cuerpo = "motivo=Sin+datos";
        assertEquals(new ClienteInformesCancelaciones.Fila("Sin datos", 0, "0,00 %"),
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
    @DisplayName("CP32-29 pide el CSV del mismo periodo")
    void exportar() throws Exception {
        cuerpo = "motivo;cancelaciones;porcentaje\nTOTAL;0;0.00\n";

        var csv = cliente.exportarCsv(DESDE, HASTA).get(5, TimeUnit.SECONDS);

        assertEquals(new ClienteInformesCancelaciones.Csv(200, cuerpo), csv);
        assertEquals("desde=2027-01-10&hasta=2027-01-11&formato=csv", consulta.get());
    }
}
