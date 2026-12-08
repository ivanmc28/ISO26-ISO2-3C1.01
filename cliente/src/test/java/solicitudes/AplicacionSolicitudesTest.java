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
import javafx.scene.control.ListView;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AplicacionSolicitudesTest {
    private Stage ventana;
    private AplicacionSolicitudes aplicacion;
    private ClienteControlado cliente;

    @BeforeAll
    static void iniciarJavaFx() throws Exception {
        SoporteJavaFx.iniciar();
    }

    @BeforeEach
    void abrir() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            cliente = new ClienteControlado();
            aplicacion = new AplicacionSolicitudes(cliente);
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
    @DisplayName("CP13-20 el filtro ofrece todos los estados y empieza en Todos")
    void ofreceLosEstados() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            ComboBox<?> filtro = nodo("filtro", ComboBox.class);
            assertEquals(List.of("Todos", "Pendiente", "Citada", "Realizada", "Con informe"), filtro.getItems());
            assertEquals("Todos", filtro.getValue());
        });
    }

    @Test
    @DisplayName("CP13-21 consulta todas, lista el estado y bloquea el botón hasta la respuesta")
    void consultaTodas() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            boton("consultar").fire();

            assertTrue(boton("consultar").isDisabled());
            assertEquals(1, cliente.filtros.size());
            assertNull(cliente.filtros.get(0));
        });
        cliente.respuesta.complete(new ClienteSolicitudes.Solicitudes(200, "Solicitudes: 2",
                List.of("Pendiente · TAC", "Citada · RM")));

        SoporteJavaFx.ejecutar(() -> {
            assertEquals("Solicitudes: 2", resultado());
            assertEquals(List.of("Pendiente · TAC", "Citada · RM"), nodo("solicitudes", ListView.class).getItems());
            assertFalse(boton("consultar").isDisabled());
        });
    }

    @Test
    @DisplayName("CP13-21 al cambiar el filtro consulta solo ese estado")
    @SuppressWarnings("unchecked")
    void cambiaElFiltro() throws Exception {
        SoporteJavaFx.ejecutar(() -> nodo("filtro", ComboBox.class).setValue("Con informe"));
        cliente.respuesta.complete(new ClienteSolicitudes.Solicitudes(200, "No hay solicitudes", List.of()));

        SoporteJavaFx.ejecutar(() -> {
            assertEquals(List.of("CON_INFORME"), cliente.filtros);
            assertEquals("No hay solicitudes", resultado());
            assertTrue(nodo("solicitudes", ListView.class).getItems().isEmpty());
        });
    }

    @Test
    @DisplayName("CP13-22 muestra el error del servidor y el fallo de conexión")
    void muestraErrores() throws Exception {
        SoporteJavaFx.ejecutar(() -> boton("consultar").fire());
        cliente.respuesta.complete(new ClienteSolicitudes.Solicitudes(403,
                "Solo un médico puede consultar sus solicitudes", List.of()));
        SoporteJavaFx.ejecutar(() -> assertEquals("Solo un médico puede consultar sus solicitudes", resultado()));

        cliente.respuesta = new CompletableFuture<>();
        SoporteJavaFx.ejecutar(() -> boton("consultar").fire());
        cliente.respuesta.completeExceptionally(new IOException("sin conexión"));
        SoporteJavaFx.ejecutar(() -> {
            assertEquals("No se pudo conectar con el servidor", resultado());
            assertFalse(boton("consultar").isDisabled());
        });
    }

    private <T> T nodo(String id, Class<T> tipo) {
        return tipo.cast(ventana.getScene().lookup("#" + id));
    }

    private Button boton(String id) {
        return nodo(id, Button.class);
    }

    private String resultado() {
        return nodo("resultado", Label.class).getText();
    }

    private static class ClienteControlado extends ClienteSolicitudes {
        private volatile CompletableFuture<Solicitudes> respuesta = new CompletableFuture<>();
        private final List<String> filtros = new ArrayList<>();

        ClienteControlado() {
            super(URI.create("http://127.0.0.1:8083/solicitudes"), "medico");
        }

        @Override
        public CompletableFuture<Solicitudes> consultar(String estado) {
            filtros.add(estado);
            return respuesta;
        }
    }
}
