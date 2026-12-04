package admision;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AplicacionAdmisionTest {
    private Stage ventana;
    private AplicacionAdmision aplicacion;
    private ClienteControlado cliente;

    @BeforeAll
    static void iniciarJavaFx() throws Exception {
        SoporteJavaFx.iniciar();
    }

    @BeforeEach
    void prepararVentana() throws Exception {
        enJavaFx(() -> {
            cliente = new ClienteControlado();
            aplicacion = new AplicacionAdmision(cliente);
            ventana = new Stage();
            aplicacion.start(ventana);
        });
    }

    @AfterEach
    void cerrarVentana() throws Exception {
        enJavaFx(() -> {
            ventana.close();
            aplicacion.stop();
        });
    }

    @Test
    void permiteAbrirLaPestanaDeBajaDesdeAdmision() throws Exception {
        enJavaFx(() -> {
            TabPane pestanas = (TabPane) ventana.getScene().getRoot();
            var baja = pestanas.getTabs().stream().filter(tab -> tab.getText().equals("Baja"))
                    .findFirst().orElseThrow();

            pestanas.getSelectionModel().select(baja);

            assertEquals(baja, pestanas.getSelectionModel().getSelectedItem());
            assertTrue(baja.getContent() instanceof FormularioBajaPaciente);
        });
    }

    @Test
    void enviaLosCamposYEvitaRepetirElEnvioMientrasEspera() throws Exception {
        // Preparar
        Map<String, String> datos = Map.of("dni", "12345678Z", "nombre", "José", "apellido", "Gómez",
                "edad", "32", "telefono", "600000000");
        enJavaFx(() -> datos.forEach((id, valor) -> campo(id).setText(valor)));

        // Ejecutar
        enJavaFx(() -> boton().fire());

        // Comprobar
        enJavaFx(() -> {
            assertEquals(datos, cliente.recibidos);
            assertTrue(boton().isDisabled());
            assertEquals("Enviando alta…", resultado().getText());
            assertTrue(ventana.isShowing());
            ventana.setTitle("Admisión responde durante el envío");
            assertEquals("Admisión responde durante el envío", ventana.getTitle());
        });
        cliente.respuesta.complete(new ClienteAltaPacientes.ResultadoAlta(201, "Paciente dado de alta correctamente"));
        enJavaFx(() -> {
            assertFalse(boton().isDisabled());
            assertEquals("Paciente dado de alta correctamente", resultado().getText());
            assertEquals("José", campo("nombre").getText());
        });
    }

    @ParameterizedTest(name = "HTTP {0} muestra el mensaje y permite corregir")
    @CsvSource({"400, El DNI es obligatorio", "409, Ya existe un paciente con ese DNI"})
    void muestraElErrorDeValidacionYPermiteCorregirLosDatos(int codigo, String mensaje) throws Exception {
        // Preparar y ejecutar
        enJavaFx(() -> boton().fire());
        cliente.respuesta.complete(new ClienteAltaPacientes.ResultadoAlta(codigo, mensaje));

        // Comprobar
        enJavaFx(() -> {
            assertEquals(mensaje, resultado().getText());
            assertFalse(boton().isDisabled());
            assertFalse(campo("dni").isDisabled());
        });
    }

    @Test
    void permiteReintentarTrasFalloDeConexion() throws Exception {
        // Preparar y ejecutar
        enJavaFx(() -> boton().fire());
        cliente.respuesta.completeExceptionally(new IOException("Conexión rechazada"));

        // Comprobar
        enJavaFx(() -> {
            assertTrue(resultado().getText().contains("No se pudo conectar con el servidor"));
            assertFalse(boton().isDisabled());
            assertFalse(campo("dni").isDisabled());
        });
        // Ejecutar un segundo envío tras recuperar la conexión.
        cliente.respuesta = new CompletableFuture<>();
        enJavaFx(() -> {
            campo("dni").setText("12345678Z");
            boton().fire();
            assertTrue(boton().isDisabled());
            assertEquals("12345678Z", cliente.recibidos.get("dni"));
        });
        cliente.respuesta.complete(new ClienteAltaPacientes.ResultadoAlta(201, "Paciente dado de alta correctamente"));
        enJavaFx(() -> {
            assertEquals("Paciente dado de alta correctamente", resultado().getText());
            assertFalse(boton().isDisabled());
        });
    }

    private Button boton() {
        return (Button) ventana.getScene().lookup("#darDeAlta");
    }

    private Label resultado() {
        return (Label) ventana.getScene().lookup("#resultado");
    }

    private TextField campo(String id) {
        return (TextField) ventana.getScene().lookup("#" + id);
    }

    private static void enJavaFx(Runnable accion) throws Exception {
        FutureTask<Void> tarea = new FutureTask<>(accion, null);
        Platform.runLater(tarea);
        tarea.get(5, TimeUnit.SECONDS);
    }

    private static class ClienteControlado extends ClienteAltaPacientes {
        private CompletableFuture<ResultadoAlta> respuesta = new CompletableFuture<>();
        private Map<String, String> recibidos;

        ClienteControlado() {
            super(URI.create("http://127.0.0.1:8080/pacientes"));
        }

        @Override
        public CompletableFuture<ResultadoAlta> darDeAlta(Map<String, String> datos) {
            recibidos = Map.copyOf(datos);
            return respuesta;
        }
    }
}
