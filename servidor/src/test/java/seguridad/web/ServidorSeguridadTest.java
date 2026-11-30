package seguridad.web;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.*;
import seguridad.GestionRolesPermisos;

class ServidorSeguridadTest {

    private GestionRolesPermisos gestion;
    private HttpServer servidor;
    private HttpClient cliente;
    private URI rutaRoles;

    @BeforeEach
    void setup() throws IOException {
        gestion = new GestionRolesPermisos();
        servidor = ServidorSeguridad.iniciar(0, gestion);
        cliente = HttpClient.newHttpClient();
        rutaRoles = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/roles");
    }

    @AfterEach
    void tearDown() {
        if (servidor != null) {
            servidor.stop(0);
        }
        if (cliente != null) {
            cliente.close();
        }
    }

    @Test
    @DisplayName("El administrador puede abrir el formulario de roles y permisos")
    void muestraFormularioRoles() throws Exception {
        // Preparar
        HttpRequest peticion = HttpRequest.newBuilder(rutaRoles).timeout(Duration.ofSeconds(5)).GET().build();

        // Ejecutar
        HttpResponse<String> respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertAll(
            () -> assertEquals(200, respuesta.statusCode()),
            () -> assertTrue(respuesta.body().contains("Gestión de roles y permisos"))
        );
    }

    @Test
    @DisplayName("El formulario crea un rol y lo asigna a un usuario")
    void creaRolYAsignaAUsuario() throws Exception {
        // Preparar
        HttpRequest peticionRol = peticionPost("accion=guardarRol&rol=MEDICO&permisos=VER_HISTORIAL,RECETAR");
        HttpRequest peticionAsignar = peticionPost("accion=asignarRol&usuario=med01&rolAsignado=MEDICO");

        // Ejecutar
        HttpResponse<String> respRol = cliente.send(peticionRol, HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> respAsignar = cliente.send(peticionAsignar, HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertAll(
            () -> assertEquals(201, respRol.statusCode()),
            () -> assertTrue(respRol.body().contains("Rol guardado correctamente")),
            () -> assertEquals(201, respAsignar.statusCode()),
            () -> assertTrue(gestion.puedeRealizarAccion("med01", "RECETAR"))
        );
    }

    @Test
    @DisplayName("El servidor devuelve conflicto 409 al asignar un rol inexistente")
    void rechazaAsignarRolInexistentePorWeb() throws Exception {
        // Preparar
        HttpRequest peticion = peticionPost("accion=asignarRol&usuario=med01&rolAsignado=NO_EXISTE");

        // Ejecutar
        HttpResponse<String> respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());

        // Comprobar
        assertAll(
            () -> assertEquals(409, respuesta.statusCode()),
            () -> assertTrue(respuesta.body().contains("El rol especificado no existe"))
        );
    }

    private HttpRequest peticionPost(String campos) {
        return HttpRequest.newBuilder(rutaRoles)
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(campos))
                .build();
    }
}
