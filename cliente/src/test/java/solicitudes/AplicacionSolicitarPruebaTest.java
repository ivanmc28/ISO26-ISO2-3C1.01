package solicitudes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import admision.SoporteJavaFx;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AplicacionSolicitarPruebaTest {
    private Stage ventana;
    private AplicacionSolicitarPrueba aplicacion;
    private ClienteControlado cliente;

    @BeforeAll
    static void iniciarJavaFx() throws Exception {
        SoporteJavaFx.iniciar();
    }

    @BeforeEach
    void abrir() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            cliente = new ClienteControlado();
            aplicacion = new AplicacionSolicitarPrueba(cliente);
            ventana = new Stage();
            aplicacion.start(ventana);
        });
    }

    @AfterEach
    void cerrar() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            ventana.close();
            aplicacion.stop();
        });
    }

    @Test
    @DisplayName("CP11-15 ofrece las tres prioridades y empieza sin ninguna elegida")
    void ofrecePrioridades() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            ComboBox<?> prioridad = nodo("prioridad", ComboBox.class);
            assertEquals(List.of("Urgente", "Preferente", "Ordinario"), prioridad.getItems());
            assertNull(prioridad.getValue());
        });
    }

    @Test
    @DisplayName("CP11-16 envía la solicitud, bloquea el botón y limpia la prueba al registrarla")
    void enviaLaSolicitud() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            rellenar();
            boton().fire();

            assertTrue(boton().isDisabled());
            assertEquals("Enviando…", resultado());
            assertEquals(List.of("12345678Z|TAC de tórax|Dolor torácico|Descartar embolia|PREFERENTE"),
                    cliente.envios);
        });
        cliente.respuesta.complete(new ClienteSolicitudes.Envio(201,
                "Solicitud registrada con el número 1 (pendiente)"));

        SoporteJavaFx.ejecutar(() -> {
            assertEquals("Solicitud registrada con el número 1 (pendiente)", resultado());
            assertFalse(boton().isDisabled());
            assertEquals("12345678Z", texto("dni").getText());
            assertEquals("", texto("tipoPrueba").getText());
            assertEquals("", texto("indicacion").getText());
            assertEquals("", texto("justificacion").getText());
            assertNull(nodo("prioridad", ComboBox.class).getValue());
        });
    }

    @ParameterizedTest
    @CsvSource({
        "dni, Falta el DNI del paciente",
        "tipoPrueba, Falta el tipo de prueba",
        "indicacion, Falta la indicación clínica",
        "justificacion, Falta la justificación",
        "prioridad, Falta la prioridad"})
    @DisplayName("CP11-17 avisa del primer dato que falta sin llamar al servidor")
    void avisaDeLoQueFalta(String vacio, String mensaje) throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            rellenar();
            if ("prioridad".equals(vacio)) {
                nodo("prioridad", ComboBox.class).getSelectionModel().clearSelection();
            } else {
                texto(vacio).setText("   ");
            }
            boton().fire();

            assertEquals(mensaje, resultado());
            assertTrue(cliente.envios.isEmpty());
            assertFalse(boton().isDisabled());
        });
    }

    @Test
    @DisplayName("CP11-18 muestra el rechazo del servidor sin borrar el formulario y el fallo de conexión")
    void muestraErrores() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            rellenar();
            boton().fire();
        });
        cliente.respuesta.complete(new ClienteSolicitudes.Envio(409, "El paciente no está dado de alta"));
        SoporteJavaFx.ejecutar(() -> {
            assertEquals("El paciente no está dado de alta", resultado());
            assertEquals("TAC de tórax", texto("tipoPrueba").getText());
            assertEquals("Preferente", nodo("prioridad", ComboBox.class).getValue());
        });

        cliente.respuesta = new CompletableFuture<>();
        SoporteJavaFx.ejecutar(() -> boton().fire());
        cliente.respuesta.completeExceptionally(new IOException("sin conexión"));
        SoporteJavaFx.ejecutar(() -> {
            assertEquals("No se pudo conectar con el servidor", resultado());
            assertFalse(boton().isDisabled());
        });
    }

    @SuppressWarnings("unchecked")
    private void rellenar() {
        texto("dni").setText("12345678Z");
        texto("tipoPrueba").setText("TAC de tórax");
        texto("indicacion").setText("Dolor torácico");
        texto("justificacion").setText("Descartar embolia");
        ((ComboBox<String>) nodo("prioridad", ComboBox.class)).setValue("Preferente");
    }

    private <T> T nodo(String id, Class<T> tipo) {
        return tipo.cast(ventana.getScene().lookup("#" + id));
    }

    private TextInputControl texto(String id) {
        return nodo(id, TextInputControl.class);
    }

    private Button boton() {
        return nodo("enviar", Button.class);
    }

    private String resultado() {
        return nodo("resultado", Label.class).getText();
    }

    private static class ClienteControlado extends ClienteSolicitudes {
        private volatile CompletableFuture<Envio> respuesta = new CompletableFuture<>();
        private final List<String> envios = new ArrayList<>();

        ClienteControlado() {
            super(URI.create("http://127.0.0.1:8087/solicitudes"), "medico");
        }

        @Override
        public CompletableFuture<Envio> solicitar(String dni, String tipoPrueba, String indicacion,
                String justificacion, String prioridad) {
            envios.add(String.join("|", dni, tipoPrueba, indicacion, justificacion, prioridad));
            return respuesta;
        }
    }
}
