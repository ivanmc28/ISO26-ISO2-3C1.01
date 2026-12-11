package informes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import admision.SoporteJavaFx;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Pantalla JavaFX de CU16 con un cliente controlado que no usa la red. */
class AplicacionInformesTest {
    private static final ClienteInformes.Informe PRIMERO = new ClienteInformes.Informe(1, "med-1",
            "2026-12-08T09:00:00Z", "Sin hallazgos", List.of("RX · pacs://1/pa", "RX · pacs://1/lateral"));
    private static final ClienteInformes.Informe SEGUNDO = new ClienteInformes.Informe(2, "med-1",
            "2026-12-09T10:00:00Z", "Nódulo de 4 mm", List.of());

    private Stage ventana;
    private AplicacionInformes aplicacion;
    private ClienteControlado cliente;

    @BeforeAll
    static void iniciarJavaFx() throws Exception {
        SoporteJavaFx.iniciar();
    }

    @BeforeEach
    void abrir() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            cliente = new ClienteControlado();
            aplicacion = new AplicacionInformes(cliente);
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
    @DisplayName("CP-CU16-33 · consulta el paciente y muestra el primer informe con sus imágenes")
    void consultaYMuestraElInforme() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            nodo("dni", TextField.class).setText("  11111111A ");
            boton().fire();

            assertTrue(boton().isDisabled());
            assertEquals("Consultando…", resultado());
            assertEquals(List.of("11111111A"), cliente.dnis);
        });
        cliente.respuesta.complete(new ClienteInformes.Informes(200, "Informes: 2", List.of(PRIMERO, SEGUNDO)));

        SoporteJavaFx.ejecutar(() -> {
            assertFalse(boton().isDisabled());
            assertEquals("Informes: 2", resultado());
            assertEquals(List.of(PRIMERO, SEGUNDO), informes().getItems());
            assertEquals("Sin hallazgos", nodo("contenido", TextArea.class).getText());
            assertFalse(nodo("contenido", TextArea.class).isEditable());
            assertEquals(PRIMERO.imagenes(), imagenes().getItems());
        });
    }

    @Test
    @DisplayName("CP-CU16-33 · al elegir otro informe cambian el texto y las imágenes")
    void cambiaDeInforme() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            nodo("dni", TextField.class).setText("11111111A");
            boton().fire();
        });
        cliente.respuesta.complete(new ClienteInformes.Informes(200, "Informes: 2", List.of(PRIMERO, SEGUNDO)));

        SoporteJavaFx.ejecutar(() -> {
            informes().getSelectionModel().select(SEGUNDO);

            assertEquals("Nódulo de 4 mm", nodo("contenido", TextArea.class).getText());
            assertTrue(imagenes().getItems().isEmpty());
        });
    }

    @ParameterizedTest(name = "CP-CU16-34 · DNI «{0}» no consulta")
    @ValueSource(strings = {"", "   "})
    void exigeElDni(String dni) throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            nodo("dni", TextField.class).setText(dni);
            boton().fire();

            assertEquals("Introduzca el DNI del paciente", resultado());
            assertTrue(cliente.dnis.isEmpty());
            assertFalse(boton().isDisabled());
        });
    }

    @Test
    @DisplayName("CP-CU16-35 · muestra la denegación del servidor y limpia los datos anteriores")
    void muestraLaDenegacion() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            nodo("dni", TextField.class).setText("11111111A");
            boton().fire();
        });
        cliente.respuesta.complete(new ClienteInformes.Informes(200, "Informes: 1", List.of(PRIMERO)));

        cliente.respuesta = new CompletableFuture<>();
        SoporteJavaFx.ejecutar(() -> {
            nodo("dni", TextField.class).setText("22222222B");
            boton().fire();
        });
        cliente.respuesta.complete(new ClienteInformes.Informes(403,
                "El médico no tiene relación asistencial con el paciente", List.of()));

        SoporteJavaFx.ejecutar(() -> {
            assertEquals("El médico no tiene relación asistencial con el paciente", resultado());
            assertTrue(informes().getItems().isEmpty());
            assertEquals("", nodo("contenido", TextArea.class).getText());
            assertTrue(imagenes().getItems().isEmpty());
        });
    }

    @Test
    @DisplayName("CP-CU16-35 · muestra el fallo de conexión y permite reintentar")
    void muestraElFalloDeConexion() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            nodo("dni", TextField.class).setText("11111111A");
            boton().fire();
        });
        cliente.respuesta.completeExceptionally(new IOException("sin conexión"));

        SoporteJavaFx.ejecutar(() -> {
            assertEquals("No se pudo conectar con el servidor", resultado());
            assertFalse(boton().isDisabled());
        });
    }

    private <T> T nodo(String id, Class<T> tipo) {
        return tipo.cast(ventana.getScene().lookup("#" + id));
    }

    private Button boton() {
        return nodo("consultar", Button.class);
    }

    private String resultado() {
        return nodo("resultado", Label.class).getText();
    }

    @SuppressWarnings("unchecked")
    private ListView<ClienteInformes.Informe> informes() {
        return nodo("informes", ListView.class);
    }

    @SuppressWarnings("unchecked")
    private ListView<String> imagenes() {
        return nodo("imagenes", ListView.class);
    }

    private static class ClienteControlado extends ClienteInformes {
        private volatile CompletableFuture<Informes> respuesta = new CompletableFuture<>();
        private final List<String> dnis = new ArrayList<>();

        ClienteControlado() {
            super(URI.create("http://127.0.0.1:8086/informes"), "medico");
        }

        @Override
        public CompletableFuture<Informes> consultarPaciente(String dni) {
            dnis.add(dni);
            return respuesta;
        }
    }
}
