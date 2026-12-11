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
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ClienteModificarPacientesTest {
    private HttpServer servidor;
    private ClienteModificarPacientes cliente;
    private int estado = 200;
    private String respuesta;
    private final AtomicReference<String> metodo = new AtomicReference<>();
    private final AtomicReference<String> ruta = new AtomicReference<>();
    private final AtomicReference<String> consulta = new AtomicReference<>();
    private final AtomicReference<String> autorizacion = new AtomicReference<>();
    private final AtomicReference<String> cuerpo = new AtomicReference<>();

    @BeforeEach
    void prepararServidor() throws Exception {
        respuesta = "dni=12345678Z&nombre=Jos%C3%A9&apellido=G%C3%B3mez&edad=32&telefono=%2B34+600000000";
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/pacientes", intercambio -> {
            metodo.set(intercambio.getRequestMethod());
            ruta.set(intercambio.getRequestURI().getPath());
            consulta.set(intercambio.getRequestURI().getRawQuery());
            autorizacion.set(intercambio.getRequestHeaders().getFirst("Authorization"));
            cuerpo.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = respuesta.getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(estado, bytes.length);
            intercambio.getResponseBody().write(bytes);
            intercambio.close();
        });
        servidor.start();
        cliente = new ClienteModificarPacientes(URI.create("http://127.0.0.1:" + servidor.getAddress().getPort()
                + "/pacientes"), "sesion-pruebas");
    }

    @DisplayName("CP22-25 · El cliente aplica el contrato HTTP de la baja")
    @ParameterizedTest(name = "HTTP {0}: {1}")
    @CsvSource({"200, Paciente dado de baja correctamente", "403, Solo el personal de Admisión puede dar de baja pacientes"})
    void enviaLaBajaPorPostYDevuelveElResultado(int codigo, String mensaje) throws Exception {
        estado = codigo;
        respuesta = mensaje;

        var resultado = cliente.darDeBaja(" 12345678z ").get(5, TimeUnit.SECONDS);

        assertEquals("POST", metodo.get());
        assertEquals("/pacientes/baja", ruta.get());
        assertEquals("dni=+12345678z+", consulta.get());
        assertEquals("Bearer sesion-pruebas", autorizacion.get());
        assertEquals("", cuerpo.get());
        assertEquals(codigo, resultado.codigo());
        assertEquals(mensaje, resultado.mensaje());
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

    @Test
    void buscaPorDniConSesionYDecodificaLosCincoCampos() throws Exception {
        // Ejecutar
        var resultado = cliente.buscarPorDni(" 12345678z ").get(5, TimeUnit.SECONDS);

        // Comprobar
        assertEquals("GET", metodo.get());
        assertEquals("dni=+12345678z+", consulta.get());
        assertEquals("Bearer sesion-pruebas", autorizacion.get());
        assertEquals(200, resultado.codigo());
        assertEquals("Paciente cargado", resultado.mensaje());
        assertEquals(Map.of("dni", "12345678Z", "nombre", "José", "apellido", "Gómez",
                "edad", "32", "telefono", "+34 600000000"), resultado.datos());
    }

    @ParameterizedTest(name = "Búsqueda HTTP {0}: {1}")
    @CsvSource({"400, DNI obligatorio", "401, Sesión no válida", "404, El paciente no existe"})
    void devuelveErroresDeBusquedaSinDatos(int codigo, String mensaje) throws Exception {
        // Preparar
        estado = codigo;
        respuesta = mensaje;

        // Ejecutar
        var resultado = cliente.buscarPorDni("12345678Z").get(5, TimeUnit.SECONDS);

        // Comprobar
        assertEquals(codigo, resultado.codigo());
        assertEquals(mensaje, resultado.mensaje());
        assertTrue(resultado.datos().isEmpty());
    }

    @ParameterizedTest(name = "Respuesta mal formada [{0}]")
    @ValueSource(strings = {"dni=12345678Z", "contenido-sin-campos", "nombre=%ZZ"})
    void rechazaUnaFichaIncompletaOMalCodificada(String contenido) {
        // Preparar
        respuesta = contenido;
        var peticion = cliente.buscarPorDni("12345678Z");

        // Ejecutar y comprobar
        ExecutionException error = assertThrows(ExecutionException.class,
                () -> peticion.get(5, TimeUnit.SECONDS));
        assertTrue(error.getCause() instanceof IllegalArgumentException);
    }

    @Test
    void enviaLaModificacionConLaClaveOriginalYDatosCodificados() throws Exception {
        // Preparar
        respuesta = "Paciente modificado correctamente";
        Map<String, String> campos = Map.of("dni", "87654321X", "nombre", "José & Luis", "apellido", "Gómez",
                "edad", "32", "telefono", "+34 600000000");

        // Ejecutar
        var resultado = cliente.modificar("12345678Z", campos).get(5, TimeUnit.SECONDS);

        // Comprobar
        assertEquals("PUT", metodo.get());
        assertEquals("dni=12345678Z", consulta.get());
        assertEquals("Bearer sesion-pruebas", autorizacion.get());
        Map<String, String> recibidos = new HashMap<>();
        for (String campo : cuerpo.get().split("&")) {
            String[] par = campo.split("=", 2);
            recibidos.put(URLDecoder.decode(par[0], StandardCharsets.UTF_8),
                    URLDecoder.decode(par[1], StandardCharsets.UTF_8));
        }
        assertEquals(campos, recibidos);
        assertEquals(200, resultado.codigo());
        assertEquals(respuesta, resultado.mensaje());
    }

    @ParameterizedTest(name = "Guardado HTTP {0}: {1}")
    @CsvSource({"400, Datos inválidos", "401, Sesión no válida", "404, El paciente no existe",
        "409, DNI duplicado", "413, Formulario demasiado grande", "500, El servidor no pudo procesar la operación"})
    void comunicaLosErroresDeGuardado(int codigo, String mensajeEsperado) throws Exception {
        // Preparar
        estado = codigo;
        respuesta = codigo == 500 ? "Detalle interno del servidor" : mensajeEsperado;

        // Ejecutar
        var resultado = cliente.modificar("12345678Z", Map.of()).get(5, TimeUnit.SECONDS);

        // Comprobar
        assertEquals(codigo, resultado.codigo());
        assertEquals(mensajeEsperado, resultado.mensaje());
    }

    @Test
    void comunicaUnFalloDeConexionAlBuscar() {
        // Preparar
        servidor.stop(0);
        var peticion = cliente.buscarPorDni("12345678Z");

        // Ejecutar y comprobar
        ExecutionException error = assertThrows(ExecutionException.class,
                () -> peticion.get(5, TimeUnit.SECONDS));
        assertTrue(error.getCause() instanceof java.io.IOException);
    }
}
