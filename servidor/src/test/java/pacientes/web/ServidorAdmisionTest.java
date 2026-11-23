package pacientes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pacientes.AltaPaciente;
import pacientes.Paciente;
import pacientes.RegistroPacientes;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;

class ServidorAdmisionTest {
    private static final String FORMULARIO_VALIDO =
            "dni=12345678Z&nombre=Jos%C3%A9&apellido=G%C3%B3mez&edad=32&telefono=600000000";
    private AltaPaciente altaPaciente;
    private HttpServer servidor;
    private HttpClient cliente;
    private URI rutaAlta;

    @BeforeEach
    void arrancarServidor() throws IOException {
        RegistroPacientes registro = new RegistroPacientes();
        altaPaciente = new AltaPaciente(registro);
        servidor = ServidorAdmision.iniciar(0, registro, new SsoSimulado());
        cliente = HttpClient.newHttpClient();
        rutaAlta = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/pacientes");
    }

    @AfterEach
    void detenerServidor() {
        if (servidor != null) {
            servidor.stop(0);
        }
        if (cliente != null) {
            cliente.close();
        }
    }

    @Test
    @DisplayName("El servicio informa de los métodos admitidos")
    void rechazaMetodoNoAdmitido() throws Exception {
        // Preparar
        HttpRequest peticion = HttpRequest.newBuilder(rutaAlta).timeout(Duration.ofSeconds(5)).DELETE().build();

        // Ejecutar
        HttpResponse<String> respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertEquals(405, respuesta.statusCode());
        assertEquals("GET, POST, PUT", respuesta.headers().firstValue("Allow").orElseThrow());
        assertEquals("Método no permitido", respuesta.body());
    }

    @Test
    @DisplayName("El formulario registra la ficha y confirma el alta")
    void registraPacienteDelFormulario() throws Exception {
        // Preparar
        HttpRequest peticion = peticionAlta(FORMULARIO_VALIDO);

        // Ejecutar
        HttpResponse<String> respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertEquals(201, respuesta.statusCode());
        assertEquals("text/plain; charset=utf-8", respuesta.headers().firstValue("Content-Type").orElseThrow());
        assertTrue(respuesta.body().contains("Paciente dado de alta correctamente"));
        Paciente ficha = altaPaciente.buscarPorDni("12345678Z");
        assertEquals("José", ficha.getNombre());
        assertEquals("Gómez", ficha.getApellido());
        assertEquals(32, ficha.getEdad());
        assertEquals("600000000", ficha.getTelefono());
    }

    @Test
    @DisplayName("El servidor rechaza un nombre ausente aunque se omita la validación del navegador")
    void rechazaUnCampoObligatorioAusente() throws Exception {
        // Preparar
        HttpRequest peticion = peticionAlta(FORMULARIO_VALIDO.replace("nombre=Jos%C3%A9&", ""));

        // Ejecutar
        HttpResponse<String> respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertEquals(400, respuesta.statusCode());
        assertTrue(respuesta.body().contains("El nombre es obligatorio"));
        assertNull(altaPaciente.buscarPorDni("12345678Z"));
    }

    @Test
    @DisplayName("Una edad no numérica produce un error y no registra la ficha")
    void rechazaEdadNoNumerica() throws Exception {
        // Preparar
        HttpRequest peticion = peticionAlta(FORMULARIO_VALIDO.replace("edad=32", "edad=abc"));

        // Ejecutar
        HttpResponse<String> respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertEquals(400, respuesta.statusCode());
        assertTrue(respuesta.body().contains("La edad debe ser un número entero"));
        assertNull(altaPaciente.buscarPorDni("12345678Z"));
    }

    @Test
    @DisplayName("Un DNI duplicado devuelve un conflicto y conserva la ficha original")
    void rechazaDuplicadoEntrePeticiones() throws Exception {
        // Preparar
        cliente.send(peticionAlta(FORMULARIO_VALIDO), HttpResponse.BodyHandlers.discarding());
        HttpRequest peticion = peticionAlta(FORMULARIO_VALIDO.replace("nombre=Jos%C3%A9", "nombre=Luis"));

        // Ejecutar
        HttpResponse<String> respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertEquals(409, respuesta.statusCode());
        assertTrue(respuesta.body().contains("Ya existe un paciente con ese DNI"));
        assertEquals("José", altaPaciente.buscarPorDni("12345678Z").getNombre());
    }

    private HttpRequest peticionAlta(String campos) {
        return HttpRequest.newBuilder(rutaAlta)
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(campos))
                .build();
    }

    @ParameterizedTest(name = "Edad {0}: HTTP {1}")
    @CsvSource({"'', 400", "-1, 400", "abc, 400", "2.5, 400", "2147483648, 400", "0, 201", "1, 201"})
    void validaClasesDeEdadYLimiteInferior(String edad, int estadoEsperado) throws Exception {
        // Preparar
        HttpRequest peticion = peticionAlta(FORMULARIO_VALIDO.replace("edad=32", "edad=" + edad));

        // Ejecutar
        var respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertEquals(estadoEsperado, respuesta.statusCode());
        if (estadoEsperado == 201) {
            assertEquals(Integer.valueOf(edad), altaPaciente.buscarPorDni("12345678Z").getEdad());
        } else {
            assertNull(altaPaciente.buscarPorDni("12345678Z"));
        }
    }

    @ParameterizedTest(name = "Campo ausente {0}: rechazo sin guardar")
    @CsvSource({"dni, El DNI es obligatorio", "nombre, El nombre es obligatorio",
        "apellido, El apellido es obligatorio", "telefono, El teléfono es obligatorio",
        "edad, La edad es obligatoria y debe ser mayor o igual a cero"})
    void rechazaCadaCampoAusente(String campo, String mensaje) throws Exception {
        // Preparar
        String cuerpo = FORMULARIO_VALIDO.replaceAll("(^|&)" + campo + "=[^&]*", "");

        // Ejecutar
        var respuesta = cliente.send(peticionAlta(cuerpo), HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertEquals(400, respuesta.statusCode());
        assertEquals(mensaje, respuesta.body());
        assertNull(altaPaciente.buscarPorDni("12345678Z"));
    }

    @ParameterizedTest(name = "Cuerpo de {0} bytes: HTTP {1}")
    @CsvSource({"4096, 201", "4097, 413"})
    void compruebaLimiteDeTamano(int bytes, int estadoEsperado) throws Exception {
        // Preparar
        String prefijo = FORMULARIO_VALIDO + "&extra=";
        String cuerpo = prefijo + "x".repeat(bytes - prefijo.length());

        // Ejecutar
        var respuesta = cliente.send(peticionAlta(cuerpo), HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertEquals(estadoEsperado, respuesta.statusCode());
        if (estadoEsperado == 413) {
            assertNull(altaPaciente.buscarPorDni("12345678Z"));
        } else {
            assertEquals("José", altaPaciente.buscarPorDni("12345678Z").getNombre());
        }
    }
}
