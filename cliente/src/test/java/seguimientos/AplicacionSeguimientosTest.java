package seguimientos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import admision.SoporteJavaFx;
import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AplicacionSeguimientosTest {
    private Stage ventana;
    private AplicacionSeguimientos aplicacion;
    private ClienteControlado cliente;

    @BeforeAll
    static void iniciarJavaFx() throws Exception {
        SoporteJavaFx.iniciar();
    }

    @BeforeEach
    void abrir() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            cliente = new ClienteControlado();
            aplicacion = new AplicacionSeguimientos(cliente);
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
    @DisplayName("CP12-26 envía los campos y bloquea el botón")
    void enviaLaPrescripcion() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            campo("dni").setText("12345678Z");
            campo("tipoPrueba").setText("TAC");
            campo("cada").setText("6");
            campo("revisiones").setText("3");
            nodo("primeraRevision", DatePicker.class).setValue(LocalDate.of(2027, 2, 1));
            boton("prescribir").fire();

            assertTrue(boton("prescribir").isDisabled());
            assertEquals("12345678Z", cliente.enviados.get("dni"));
            assertEquals("2027-02-01", cliente.enviados.get("primeraRevision"));
            assertEquals("MESES", cliente.enviados.get("unidad"));
            assertEquals("ORDINARIO", cliente.enviados.get("prioridad"));
            assertEquals("3", cliente.enviados.get("revisiones"));
            assertFalse(cliente.enviados.containsKey("fin"));
        });
    }

    @Test
    @DisplayName("CP12-26 envía la fecha de fin en lugar del número")
    void enviaFechaDeFin() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            nodo("fin", DatePicker.class).setValue(LocalDate.of(2028, 2, 1));
            boton("prescribir").fire();

            assertEquals("2028-02-01", cliente.enviados.get("fin"));
            assertEquals("", cliente.enviados.get("primeraRevision"));
            assertFalse(cliente.enviados.containsKey("revisiones"));
        });
    }

    @ParameterizedTest
    @CsvSource({"201, Seguimiento registrado correctamente", "400, La prioridad no es válida"})
    @DisplayName("CP12-27 muestra la respuesta del servidor")
    void muestraLaRespuesta(int codigo, String mensaje) throws Exception {
        SoporteJavaFx.ejecutar(() -> boton("prescribir").fire());
        cliente.respuesta.complete(new ClienteSeguimientos.Respuesta(codigo, mensaje));

        SoporteJavaFx.ejecutar(() -> {
            assertEquals(mensaje, resultado());
            assertFalse(boton("prescribir").isDisabled());
        });
    }

    @Test
    @DisplayName("CP12-27 fallo de conexión")
    void falloDeConexion() throws Exception {
        SoporteJavaFx.ejecutar(() -> boton("prescribir").fire());
        cliente.respuesta.completeExceptionally(new IOException("sin conexión"));

        SoporteJavaFx.ejecutar(() -> {
            assertEquals("No se pudo conectar con el servidor", resultado());
            assertFalse(boton("prescribir").isDisabled());
        });
    }

    @Test
    @DisplayName("CP12-28 lista los seguimientos activos")
    void listaActivos() throws Exception {
        SoporteJavaFx.ejecutar(() -> boton("consultar").fire());
        cliente.activos.complete(new ClienteSeguimientos.Activos(200, "Seguimientos activos: 1", List.of("TAC")));

        SoporteJavaFx.ejecutar(() -> {
            assertEquals("Seguimientos activos: 1", resultado());
            assertEquals(List.of("TAC"), nodo("activos", ListView.class).getItems());
        });
    }

    private <T> T nodo(String id, Class<T> tipo) {
        return tipo.cast(ventana.getScene().lookup("#" + id));
    }

    private TextField campo(String id) {
        return nodo(id, TextField.class);
    }

    private Button boton(String id) {
        return nodo(id, Button.class);
    }

    private String resultado() {
        return nodo("resultado", Label.class).getText();
    }

    private static class ClienteControlado extends ClienteSeguimientos {
        private final CompletableFuture<Respuesta> respuesta = new CompletableFuture<>();
        private final CompletableFuture<Activos> activos = new CompletableFuture<>();
        private Map<String, String> enviados;

        ClienteControlado() {
            super(URI.create("http://127.0.0.1:8088/seguimientos"), "medico");
        }

        @Override
        public CompletableFuture<Respuesta> prescribir(Map<String, String> campos) {
            enviados = Map.copyOf(campos);
            return respuesta;
        }

        @Override
        public CompletableFuture<Activos> activos(String dni) {
            return activos;
        }
    }
}
