package admision;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClienteAltaPacientesTest {
    private HttpServer servidor;
    private ClienteAltaPacientes cliente;
    private int estado;
    private String mensaje;
    private final AtomicReference<Map<String, String>> recibidos = new AtomicReference<>();

    @BeforeEach
    void prepararServidor() throws Exception {
        estado = 201;
        mensaje = "Paciente dado de alta correctamente";
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/pacientes", intercambio -> {
            Map<String, String> campos = new HashMap<>();
            String cuerpo = new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            for (String campo : cuerpo.split("&")) {
                String[] par = campo.split("=", 2);
                campos.put(URLDecoder.decode(par[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(par[1], StandardCharsets.UTF_8));
            }
            recibidos.set(campos);
            byte[] respuesta = mensaje.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
            intercambio.sendResponseHeaders(estado, respuesta.length);
            intercambio.getResponseBody().write(respuesta);
            intercambio.close();
        });
        servidor.start();
        cliente = new ClienteAltaPacientes(URI.create("http://127.0.0.1:" + servidor.getAddress().getPort()
                + "/pacientes"));
    }

    @AfterEach
    void cerrarRecursos() {
        if (servidor != null) {
            servidor.stop(0);
        }
        if (cliente != null) {
            cliente.close();
        }
    }

    @ParameterizedTest(name = "HTTP {0} comunica {1}")
    @CsvSource({
        "201, Paciente dado de alta correctamente",
        "400, El nombre es obligatorio",
        "409, Ya existe un paciente con ese DNI",
        "413, El formulario supera el tamaño permitido"
    })
    void conservaCodigoYMensaje(int codigo, String texto) throws Exception {
        // Preparar
        estado = codigo;
        mensaje = texto;

        // Ejecutar
        var resultado = cliente.darDeAlta(datos()).get(5, TimeUnit.SECONDS);

        // Comprobar
        assertEquals(codigo, resultado.codigo());
        assertEquals(texto, resultado.mensaje());
    }

    @Test
    void transmiteLosCincoCamposConCaracteresEspeciales() throws Exception {
        // Preparar
        Map<String, String> datos = datos();

        // Ejecutar
        cliente.darDeAlta(datos).get(5, TimeUnit.SECONDS);

        // Comprobar
        assertEquals(datos, recibidos.get());
    }

    @Test
    void comunicaUnErrorInesperadoDelServidor() throws Exception {
        // Preparar
        estado = 500;
        mensaje = "Detalle interno";

        // Ejecutar
        var resultado = cliente.darDeAlta(datos()).get(5, TimeUnit.SECONDS);

        // Comprobar
        assertEquals(500, resultado.codigo());
        assertEquals("El servidor no pudo procesar el alta", resultado.mensaje());
    }

    @Test
    void comunicaFalloSiElServidorEstaApagado() {
        // Preparar
        servidor.stop(0);
        Map<String, String> datos = datos();

        // Ejecutar y comprobar
        CompletionException error = assertThrows(CompletionException.class,
                () -> cliente.darDeAlta(datos).join());
        assertTrue(error.getCause() instanceof java.io.IOException);
    }

    @Test
    void terminaLaPeticionCuandoElServidorNoResponde() throws Exception {
        // Preparar
        CountDownLatch terminar = new CountDownLatch(1);
        servidor.removeContext("/pacientes");
        servidor.createContext("/pacientes", intercambio -> {
            try {
                terminar.await(20, TimeUnit.SECONDS);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            } finally {
                intercambio.close();
            }
        });
        Map<String, String> datos = datos();
        var peticion = cliente.darDeAlta(datos);

        // Ejecutar y comprobar
        try {
            ExecutionException error = assertThrows(ExecutionException.class,
                    () -> peticion.get(15, TimeUnit.SECONDS));
            assertTrue(error.getCause() instanceof java.net.http.HttpTimeoutException);
        } finally {
            terminar.countDown();
        }
    }

    private static Map<String, String> datos() {
        return Map.of("dni", "12345678Z", "nombre", "José & Luis", "apellido", "Gómez",
                "edad", "32", "telefono", "+34 600000000");
    }
}
