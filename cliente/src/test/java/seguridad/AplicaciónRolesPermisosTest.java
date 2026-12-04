package seguridad;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;

class AplicacionRolesPermisosTest {

    private HttpServer servidorSimulado;
    private ClienteRolesPermisos cliente;
    private Stage stage;
    private Scene scene;
    private final AtomicReference<String> ultimoCuerpoRecibido = new AtomicReference<>("");
    private final AtomicInteger estadoSimulado = new AtomicInteger(201);
    private final AtomicReference<String> mensajeSimulado = new AtomicReference<>("Rol guardado correctamente");

    @BeforeAll
    static void iniciarJavaFX() throws InterruptedException {
        try {
            CountDownLatch latch = new CountDownLatch(1);
            Platform.startup(latch::countDown);
            latch.await(5, TimeUnit.SECONDS);
        } catch (IllegalStateException yaIniciado) {
            // Toolkit de JavaFX ya iniciado
        }
    }

    @BeforeEach
    void setup() throws Exception {
        servidorSimulado = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidorSimulado.createContext("/roles", intercambio -> {
            try (intercambio) {
                ultimoCuerpoRecibido.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] html = ("<p id=\"resultado\">" + mensajeSimulado.get() + "</p>").getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
                intercambio.sendResponseHeaders(estadoSimulado.get(), html.length);
                intercambio.getResponseBody().write(html);
            }
        });
        servidorSimulado.start();

        URI uri = URI.create("http://127.0.0.1:" + servidorSimulado.getAddress().getPort() + "/roles");
        cliente = new ClienteRolesPermisos(uri);

        ejecutarEnFX(() -> {
            stage = new Stage();
            new AplicacionRolesPermisos(cliente).start(stage);
            scene = stage.getScene();
        });
    }

    @AfterEach
    void tearDown() throws Exception {
        ejecutarEnFX(() -> {
            if (stage != null) {
                stage.close();
            }
        });
        if (cliente != null) {
            cliente.close();
        }
        if (servidorSimulado != null) {
            servidorSimulado.stop(0);
        }
    }

    @Test
    @DisplayName("Envía creación y modificación de permisos de un rol desde JavaFX")
    void guardaRolDesdeJavaFX() throws Exception {
        // Preparar
        estadoSimulado.set(201);
        mensajeSimulado.set("Rol guardado correctamente");
        TextField txtRol = (TextField) scene.lookup("#txtRol");
        TextField txtPermisos = (TextField) scene.lookup("#txtPermisos");
        Button btnGuardar = (Button) scene.lookup("#btnGuardarRol");
        Label lblEstado = (Label) scene.lookup("#lblEstado");

        // Ejecutar
        ejecutarEnFX(() -> {
            txtRol.setText("MEDICO");
            txtPermisos.setText("VER_HISTORIAL,RECETAR");
            btnGuardar.fire();
        });
        esperarTextoLabel(lblEstado, "Rol guardado correctamente");

        // Comprobar
        assertAll(
            () -> assertEquals("Rol guardado correctamente", lblEstado.getText()),
            () -> assertTrue(ultimoCuerpoRecibido.get().contains("accion=guardarRol")),
            () -> assertTrue(ultimoCuerpoRecibido.get().contains("rol=MEDICO"))
        );
    }

    @Test
    @DisplayName("Envía asignación de rol a un usuario desde JavaFX")
    void asignaRolDesdeJavaFX() throws Exception {
        // Preparar
        estadoSimulado.set(201);
        mensajeSimulado.set("Rol asignado al usuario correctamente");
        TextField txtUsuario = (TextField) scene.lookup("#txtUsuario");
        TextField txtRolAsignado = (TextField) scene.lookup("#txtRolAsignado");
        Button btnAsignar = (Button) scene.lookup("#btnAsignarRol");
        Label lblEstado = (Label) scene.lookup("#lblEstado");

        // Ejecutar
        ejecutarEnFX(() -> {
            txtUsuario.setText("med01");
            txtRolAsignado.setText("MEDICO");
            btnAsignar.fire();
        });
        esperarTextoLabel(lblEstado, "Rol asignado al usuario correctamente");

        // Comprobar
        assertAll(
            () -> assertEquals("Rol asignado al usuario correctamente", lblEstado.getText()),
            () -> assertTrue(ultimoCuerpoRecibido.get().contains("accion=asignarRol")),
            () -> assertTrue(ultimoCuerpoRecibido.get().contains("usuario=med01"))
        );
    }

    @Test
    @DisplayName("Muestra el error HTTP 409 si se intenta asignar un rol inexistente")
    void muestraErrorRolInexistente() throws Exception {
        // Preparar
        estadoSimulado.set(409);
        mensajeSimulado.set("El rol especificado no existe");
        TextField txtUsuario = (TextField) scene.lookup("#txtUsuario");
        TextField txtRolAsignado = (TextField) scene.lookup("#txtRolAsignado");
        Button btnAsignar = (Button) scene.lookup("#btnAsignarRol");
        Label lblEstado = (Label) scene.lookup("#lblEstado");

        // Ejecutar
        ejecutarEnFX(() -> {
            txtUsuario.setText("med01");
            txtRolAsignado.setText("ROL_FANTASMA");
            btnAsignar.fire();
        });
        esperarTextoLabel(lblEstado, "El rol especificado no existe");

        // Comprobar
        assertEquals("El rol especificado no existe", lblEstado.getText());
    }

    private static void ejecutarEnFX(Runnable accion) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                accion.run();
            } finally {
                latch.countDown();
            }
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));
    }

    private static void esperarTextoLabel(Label label, String esperado) throws InterruptedException {
        for (int i = 0; i < 50; i++) {
            if (esperado.equals(label.getText())) {
                return;
            }
            Thread.sleep(50);
        }
    }
}

