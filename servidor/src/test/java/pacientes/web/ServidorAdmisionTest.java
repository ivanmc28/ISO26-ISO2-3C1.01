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
import pacientes.AltaPaciente;
import pacientes.Paciente;

class ServidorAdmisionTest {
    private static final String FORMULARIO_VALIDO =
            "dni=12345678Z&nombre=Jos%C3%A9&apellido=G%C3%B3mez&edad=32&telefono=600000000";
    private AltaPaciente altaPaciente;
    private HttpServer servidor;
    private HttpClient cliente;
    private URI rutaAlta;

    @BeforeEach
    void arrancarServidor() throws IOException {
        altaPaciente = new AltaPaciente();
        servidor = ServidorAdmision.iniciar(0, altaPaciente);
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
    @DisplayName("Admisión puede abrir el formulario de alta")
    void muestraFormularioDeAlta() throws Exception {
        // Preparar
        HttpRequest peticion = HttpRequest.newBuilder(rutaAlta).timeout(Duration.ofSeconds(5)).GET().build();

        // Ejecutar
        HttpResponse<String> respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertEquals(200, respuesta.statusCode());
        assertTrue(respuesta.body().contains("<form action=\"/pacientes\" method=\"post\""));
        for (String campo : new String[]{"dni", "nombre", "apellido", "edad", "telefono"}) {
            assertTrue(respuesta.body().contains("name=\"" + campo + "\""), campo);
        }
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
}
