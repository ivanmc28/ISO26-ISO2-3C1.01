package miscitas;

import static org.junit.jupiter.api.Assertions.*;

import admision.SoporteJavaFx;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;

class AplicacionMisCitasTest {
    private final List<String> acciones = new ArrayList<>();
    private Stage ventana;
    private boolean caido;

    private class Falso extends ClienteMisCitas {
        Falso() {
            super(URI.create("http://127.0.0.1:1/mis-citas"), "p");
        }

        @Override
        public CompletableFuture<Respuesta> consultar() {
            return CompletableFuture.completedFuture(
                    new Respuesta(200, "Citas programadas: 1", List.of(new Fila(7, "TAC"))));
        }

        @Override
        public CompletableFuture<Respuesta> operar(String accion, long id, String motivo) {
            acciones.add(accion + " " + id);
            return caido ? CompletableFuture.failedFuture(new IOException())
                    : CompletableFuture.completedFuture(new Respuesta(200, "Hecho", List.of()));
        }
    }

    @BeforeEach
    void abrir() throws Exception {
        SoporteJavaFx.iniciar();
        SoporteJavaFx.ejecutar(() -> {
            ventana = new Stage();
            new AplicacionMisCitas(new Falso()).start(ventana);
        });
    }

    @AfterEach
    void cerrar() throws Exception {
        SoporteJavaFx.ejecutar(() -> ventana.close());
    }

    private <T> T nodo(String id, Class<T> tipo) {
        return tipo.cast(ventana.getScene().lookup("#" + id));
    }

    private void pulsar(String id) throws Exception {
        SoporteJavaFx.ejecutar(() -> nodo(id, Button.class).fire());
        SoporteJavaFx.ejecutar(() -> { });
        SoporteJavaFx.ejecutar(() -> { });
    }

    private void comprobar(String esperado) throws Exception {
        SoporteJavaFx.ejecutar(() -> assertEquals(esperado, nodo("resultado", Label.class).getText()));
    }

    @Test
    @DisplayName("CU01-P03 lista, exige selección, opera y avisa si no hay conexión")
    void flujo() throws Exception {
        pulsar("confirmar");
        comprobar("Seleccione una cita");
        pulsar("actualizar");
        SoporteJavaFx.ejecutar(() -> nodo("citas", ListView.class).getSelectionModel().select(0));
        pulsar("confirmar");
        comprobar("Hecho. Citas programadas: 1");
        SoporteJavaFx.ejecutar(() -> nodo("citas", ListView.class).getSelectionModel().select(0));
        caido = true;
        pulsar("cancelacion");
        comprobar("No se pudo conectar con el servidor");
        assertEquals(List.of("confirmar 7", "cancelacion 7"), acciones);
    }
}
