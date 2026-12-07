package auditoria;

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
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;

class AplicacionAccesosClinicosTest {

    private HttpServer servidorSimulado;
    private ClienteAccesosClinicos cliente;
    private Stage stage;
    private Scene scene;
    private final AtomicReference<String> ultimaQuery = new AtomicReference<>("");
    private final AtomicInteger estadoSimulado = new AtomicInteger(200);
    private final AtomicReference<String> respuestaSimulada = new AtomicReference<>("");

    @BeforeAll
    static void iniciarJavaFX() throws InterruptedException {
        System.setProperty("glass.platform", "Monocle");
        System.setProperty("monocle.platform", "Headless");
        System.setProperty("prism.order", "sw");
        try {
            CountDownLatch latch = new CountDownLatch(1);
            Platform.startup(() -> {
                Platform.setImplicitExit(false);
                latch.countDown();
            });
            latch.await(10, TimeUnit.SECONDS);
        } catch (IllegalStateException yaIniciado) {
            // Toolkit de JavaFX ya iniciado
        }
    }

    @BeforeEach
    void setup() throws Exception {
        servidorSimulado = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidorSimulado.createContext("/accesos-clinicos", intercambio -> {
            try (intercambio) {
                ultimaQuery.set(intercambio.getRequestURI().getRawQuery());
                byte[] texto = respuestaSimulada.get().getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
                intercambio.sendResponseHeaders(estadoSimulado.get(), texto.length);
                intercambio.getResponseBody().write(texto);
            }
        });
        servidorSimulado.start();

        URI uri = URI.create("http://127.0.0.1:" + servidorSimulado.getAddress().getPort() + "/accesos-clinicos");
        cliente = new ClienteAccesosClinicos(uri, "admin-demo");

        ejecutarEnFX(() -> {
            stage = new Stage();
            new AplicacionAccesosClinicos(cliente).start(stage);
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
    @DisplayName("Filtra por paciente y usuario desde JavaFX y muestra los registros de auditoría")
    void consultaAccesosDesdeJavaFX() throws Exception {
        Label lblEstado = (Label) scene.lookup("#lblEstado");
        TextArea txtResultados = (TextArea) scene.lookup("#txtResultadosAccesos");
        Button btnConsultar = (Button) scene.lookup("#btnConsultarAccesos");

        estadoSimulado.set(200);
        respuestaSimulada.set("#1 | 2026-12-07T10:30:00Z | usuario=med01 | paciente=12345678Z");

        ejecutarEnFX(() -> {
            ((TextField) scene.lookup("#txtFiltroPaciente")).setText("12345678Z");
            ((TextField) scene.lookup("#txtFiltroUsuario")).setText("med01");
            ((TextField) scene.lookup("#txtFiltroDesde")).setText("2026-12-07T00:00:00Z");
            ((TextField) scene.lookup("#txtFiltroHasta")).setText("2026-12-07T23:59:59Z");
            btnConsultar.fire();
        });
        esperarTextoLabel(lblEstado, "Auditoría actualizada");

        assertAll(
                () -> assertEquals("Auditoría actualizada", lblEstado.getText()),
                () -> assertTrue(txtResultados.getText().contains("12345678Z")),
                () -> assertTrue(ultimaQuery.get().contains("paciente=12345678Z")),
                () -> assertTrue(ultimaQuery.get().contains("usuario=med01")));
    }

    @Test
    @DisplayName("Muestra mensajes de error HTTP 403 y fallo de conexión sin cerrar la pantalla")
    void muestraErroresDePermisoYConexion() throws Exception {
        Label lblEstado = (Label) scene.lookup("#lblEstado");
        Button btnConsultar = (Button) scene.lookup("#btnConsultarAccesos");

        estadoSimulado.set(403);
        respuestaSimulada.set("Solo el administrador puede auditar los accesos a datos clínicos");
        ejecutarEnFX(btnConsultar::fire);
        esperarTextoLabel(lblEstado, "Solo el administrador puede auditar los accesos a datos clínicos");

        servidorSimulado.stop(0);
        servidorSimulado = null;
        ejecutarEnFX(() -> {
            lblEstado.setText("");
            btnConsultar.fire();
        });
        esperarTextoLabel(lblEstado, "Error de conexión con el servidor");
        assertEquals("Error de conexión con el servidor", lblEstado.getText());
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
        for (int i = 0; i < 60; i++) {
            if (esperado.equals(label.getText())) {
                return;
            }
            Thread.sleep(50);
        }
    }
}
