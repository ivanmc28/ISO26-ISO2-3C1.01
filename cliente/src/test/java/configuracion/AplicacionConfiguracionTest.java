package configuracion;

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
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;

class AplicacionConfiguracionTest {

    private HttpServer servidorSimulado;
    private ClienteConfiguracion cliente;
    private Stage stage;
    private Scene scene;
    private final AtomicReference<String> ultimoCuerpo = new AtomicReference<>("");
    private final AtomicReference<String> ultimaRuta = new AtomicReference<>("");
    private final AtomicInteger estadoSimulado = new AtomicInteger(201);
    private final AtomicReference<String> mensajeSimulado = new AtomicReference<>("Parámetro guardado correctamente");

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
            // Toolkit de JavaFX ya iniciado en esta JVM
        }
    }

    @BeforeEach
    void setup() throws Exception {
        servidorSimulado = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidorSimulado.createContext("/parametros", intercambio -> {
            try (intercambio) {
                ultimaRuta.set(intercambio.getRequestURI().getPath());
                ultimoCuerpo.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] texto = mensajeSimulado.get().getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
                intercambio.sendResponseHeaders(estadoSimulado.get(), texto.length);
                intercambio.getResponseBody().write(texto);
            }
        });
        servidorSimulado.start();

        URI uri = URI.create("http://127.0.0.1:" + servidorSimulado.getAddress().getPort() + "/parametros");
        cliente = new ClienteConfiguracion(uri, "admin-demo");

        ejecutarEnFX(() -> {
            stage = new Stage();
            new AplicacionConfiguracion(cliente).start(stage);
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
    @DisplayName("Guarda cada tipo de parámetro desde los formularios JavaFX")
    void guardaParametrosDesdeJavaFX() throws Exception {
        Label lblEstado = (Label) scene.lookup("#lblEstado");

        // Tipo de prueba
        ejecutarEnFX(() -> {
            ((TextField) scene.lookup("#txtTipoCodigo")).setText("TAC_CRANEAL");
            ((TextField) scene.lookup("#txtTipoModalidad")).setText("TAC");
            ((TextField) scene.lookup("#txtTipoEquipo")).setText("Sala 1");
            ((TextField) scene.lookup("#txtTipoDuracion")).setText("20");
            ((TextField) scene.lookup("#txtTipoPreparacion")).setText("Ayuno");
            ((CheckBox) scene.lookup("#chkTipoContraste")).setSelected(true);
            ((Button) scene.lookup("#btnGuardarTipoPrueba")).fire();
        });
        esperarTextoLabel(lblEstado, "Parámetro guardado correctamente");
        assertTrue(ultimoCuerpo.get().contains("categoria=TIPO_PRUEBA"));

        // Protocolo
        ejecutarEnFX(() -> {
            lblEstado.setText("");
            ((TextField) scene.lookup("#txtProtCodigo")).setText("PROT_1");
            ((TextField) scene.lookup("#txtProtNombre")).setText("Protocolo");
            ((TextField) scene.lookup("#txtProtModalidad")).setText("TAC");
            ((TextField) scene.lookup("#txtProtPasos")).setText("Verificar");
            ((Button) scene.lookup("#btnGuardarProtocolo")).fire();
        });
        esperarTextoLabel(lblEstado, "Parámetro guardado correctamente");
        assertTrue(ultimoCuerpo.get().contains("categoria=PROTOCOLO"));

        // Horario
        ejecutarEnFX(() -> {
            lblEstado.setText("");
            ((TextField) scene.lookup("#txtHorarioCodigo")).setText("H1");
            ((TextField) scene.lookup("#txtHorarioDia")).setText("LUNES");
            ((TextField) scene.lookup("#txtHorarioInicio")).setText("08:00");
            ((TextField) scene.lookup("#txtHorarioFin")).setText("14:00");
            ((TextField) scene.lookup("#txtHorarioCapacidad")).setText("6");
            ((Button) scene.lookup("#btnGuardarHorario")).fire();
        });
        esperarTextoLabel(lblEstado, "Parámetro guardado correctamente");
        assertTrue(ultimoCuerpo.get().contains("categoria=HORARIO"));

        // Política de citación
        ejecutarEnFX(() -> {
            lblEstado.setText("");
            ((TextField) scene.lookup("#txtPolCodigo")).setText("POL_1");
            ((TextField) scene.lookup("#txtPolMinHoras")).setText("24");
            ((TextField) scene.lookup("#txtPolMaxDias")).setText("60");
            ((TextField) scene.lookup("#txtPolMaxReprog")).setText("2");
            ((Button) scene.lookup("#btnGuardarPolitica")).fire();
        });
        esperarTextoLabel(lblEstado, "Parámetro guardado correctamente");
        assertTrue(ultimoCuerpo.get().contains("categoria=POLITICA_CITACION"));

        // Prioridad
        ejecutarEnFX(() -> {
            lblEstado.setText("");
            ((TextField) scene.lookup("#txtPrioCodigo")).setText("URGENTE");
            ((TextField) scene.lookup("#txtPrioNivel")).setText("1");
            ((TextField) scene.lookup("#txtPrioPlazo")).setText("1");
            ((TextField) scene.lookup("#txtPrioDescripcion")).setText("Inmediata");
            ((Button) scene.lookup("#btnGuardarPrioridad")).fire();
        });
        esperarTextoLabel(lblEstado, "Parámetro guardado correctamente");
        assertTrue(ultimoCuerpo.get().contains("categoria=PRIORIDAD"));
    }

    @Test
    @DisplayName("Consulta parámetros e historial y muestra errores de validación o conexión")
    void consultaHistorialYMuestraErrores() throws Exception {
        Label lblEstado = (Label) scene.lookup("#lblEstado");
        TextArea txtResultado = (TextArea) scene.lookup("#txtResultadoConsulta");

        estadoSimulado.set(200);
        mensajeSimulado.set("v1 | admin-01 | PRIORIDAD | URGENTE");
        ejecutarEnFX(() -> ((Button) scene.lookup("#btnConsultarHistorial")).fire());
        esperarTextoLabel(lblEstado, "Consulta actualizada");
        assertEquals("v1 | admin-01 | PRIORIDAD | URGENTE", txtResultado.getText());
        assertEquals("/parametros/historial", ultimaRuta.get());

        mensajeSimulado.set("Versión vigente: 1");
        ejecutarEnFX(() -> {
            lblEstado.setText("");
            ((Button) scene.lookup("#btnConsultarParametros")).fire();
        });
        esperarTextoLabel(lblEstado, "Consulta actualizada");
        assertEquals("Versión vigente: 1", txtResultado.getText());

        estadoSimulado.set(400);
        mensajeSimulado.set("La duración estimada debe estar entre 1 y 480 minutos");
        ejecutarEnFX(() -> {
            lblEstado.setText("");
            ((Button) scene.lookup("#btnGuardarTipoPrueba")).fire();
        });
        esperarTextoLabel(lblEstado, "La duración estimada debe estar entre 1 y 480 minutos");

        servidorSimulado.stop(0);
        servidorSimulado = null;
        ejecutarEnFX(() -> {
            lblEstado.setText("");
            ((Button) scene.lookup("#btnGuardarPrioridad")).fire();
        });
        esperarTextoLabel(lblEstado, "Error de conexión con el servidor");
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
