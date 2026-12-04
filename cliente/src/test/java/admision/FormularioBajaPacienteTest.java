package admision;

import static admision.SoporteJavaFx.ejecutar;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FormularioBajaPacienteTest {
    private static final String DNI = "12345678Z";
    private static final Map<String, String> FICHA = Map.of("dni", DNI, "nombre", "Ana",
            "apellido", "López", "edad", "32", "telefono", "600000001");
    private Stage ventana;
    private ClienteControlado cliente;

    @BeforeAll
    static void iniciarJavaFx() throws Exception {
        SoporteJavaFx.iniciar();
    }

    @BeforeEach
    void prepararVentana() throws Exception {
        ejecutar(() -> {
            cliente = new ClienteControlado();
            ventana = new Stage();
            ventana.setScene(new Scene(new FormularioBajaPaciente(cliente), 660, 480));
            ventana.show();
        });
    }

    @AfterEach
    void cerrarVentana() throws Exception {
        ejecutar(() -> {
            ventana.close();
            cliente.close();
        });
    }

    @Test
    @DisplayName("CP22-16 · No hay baja sin ficha cargada")
    void requiereCargarUnaFicha() throws Exception {
        ejecutar(() -> {
            assertTrue(baja().isDisabled());
            baja().fire();
            busqueda().setText(DNI);
            buscar().fire();
            assertTrue(buscar().isDisabled());
            assertTrue(baja().isDisabled());
            baja().fire();
            assertTrue(cliente.dnisEnviados.isEmpty());
        });
    }

    @Test
    @DisplayName("CP22-17 · Cancelar la confirmación no envía la baja")
    void cancelarDejaLaFichaDisponible() throws Exception {
        cargarFicha(DNI);

        ejecutar(() -> {
            baja().fire();
            DialogPane aviso = dialogo();
            assertTrue(aviso.getContentText().contains("Ana López"));
            assertTrue(aviso.getContentText().contains(DNI));
            assertTrue(cliente.dnisEnviados.isEmpty());
            ((Button) aviso.lookupButton(ButtonType.CANCEL)).fire();

            assertTrue(cliente.dnisEnviados.isEmpty());
            assertEquals(DNI, campo("dni").getText());
            assertFalse(baja().isDisabled());
        });
    }

    @Test
    @DisplayName("CP22-18 · Confirmar envía una vez el DNI de la ficha mostrada")
    void confirmaLaFichaQueDevolvioLaBusqueda() throws Exception {
        cargarFicha(" 12345678z ");
        ejecutar(() -> {
            FICHA.forEach((id, valor) -> {
                assertEquals(valor, campo(id).getText());
                assertFalse(campo(id).isEditable());
            });
            confirmar();
            assertTrue(baja().isDisabled());
            assertTrue(buscar().isDisabled());
            baja().fire();
            assertEquals(List.of(DNI), cliente.dnisEnviados);
        });
        cliente.respuestaBaja.complete(new ClienteModificarPacientes.ResultadoBaja(200, "Paciente dado de baja"));

        ejecutar(() -> {
            assertEquals("Paciente dado de baja", resultado().getText());
            assertEquals(DNI, campo("dni").getText());
            assertTrue(baja().isDisabled());
            assertFalse(buscar().isDisabled());
        });
    }

    @Test
    @DisplayName("CP22-19 · Editar el DNI invalida la ficha anterior")
    void unaBusquedaFallidaNoPermiteDarDeBajaLaFichaAnterior() throws Exception {
        cargarFicha(DNI);
        cliente.respuestaBusqueda = new CompletableFuture<>();
        ejecutar(() -> {
            busqueda().setText("00000000T");
            assertTrue(baja().isDisabled());
            assertEquals("", campo("dni").getText());
            buscar().fire();
        });
        cliente.respuestaBusqueda.complete(
                new ClienteModificarPacientes.ResultadoBusqueda(404, "El paciente no existe", Map.of()));

        ejecutar(() -> {
            assertEquals("El paciente no existe", resultado().getText());
            assertTrue(baja().isDisabled());
            baja().fire();
            assertTrue(cliente.dnisEnviados.isEmpty());
        });
    }

    @Test
    @DisplayName("CP22-26 · Reintentar tras un fallo exige una nueva confirmación")
    void permiteReintentarTrasUnFalloDeConexion() throws Exception {
        cargarFicha(DNI);
        ejecutar(this::confirmar);
        cliente.respuestaBaja.completeExceptionally(new IOException("Conexión rechazada"));

        ejecutar(() -> {
            assertTrue(resultado().getText().contains("No se pudo comunicar con el servidor"));
            assertEquals(DNI, campo("dni").getText());
            assertFalse(baja().isDisabled());
            baja().fire();
            assertTrue(dialogo().getContentText().contains(DNI));
            assertEquals(List.of(DNI), cliente.dnisEnviados);
            cliente.respuestaBaja = new CompletableFuture<>();
            confirmarDialogoAbierto();
            assertEquals(List.of(DNI, DNI), cliente.dnisEnviados);
            assertTrue(baja().isDisabled());
        });
    }

    @DisplayName("CP22-27 · Una ficha obsoleta no admite otra baja")
    @ParameterizedTest(name = "HTTP {0}: {1}")
    @CsvSource({"404, El paciente no existe, ''", "409, El paciente ya está de baja, 12345678Z"})
    void invalidaLaBajaTrasUnRechazoPorEstado(int codigo, String mensaje, String dniVisible) throws Exception {
        cargarFicha(DNI);
        ejecutar(this::confirmar);
        cliente.respuestaBaja.complete(new ClienteModificarPacientes.ResultadoBaja(codigo, mensaje));

        ejecutar(() -> {
            assertEquals(mensaje, resultado().getText());
            assertEquals(dniVisible, campo("dni").getText());
            assertTrue(baja().isDisabled());
            assertFalse(buscar().isDisabled());
        });
    }

    private void cargarFicha(String dniBuscado) throws Exception {
        ejecutar(() -> {
            busqueda().setText(dniBuscado);
            buscar().fire();
        });
        cliente.respuestaBusqueda.complete(new ClienteModificarPacientes.ResultadoBusqueda(200, "Paciente cargado", FICHA));
        ejecutar(() -> assertFalse(baja().isDisabled()));
    }

    private void confirmar() {
        baja().fire();
        confirmarDialogoAbierto();
    }

    private void confirmarDialogoAbierto() {
        DialogPane aviso = dialogo();
        ButtonType confirmar = aviso.getButtonTypes().stream()
                .filter(tipo -> tipo.getButtonData() == ButtonBar.ButtonData.OK_DONE).findFirst().orElseThrow();
        ((Button) aviso.lookupButton(confirmar)).fire();
    }

    private DialogPane dialogo() {
        return Window.getWindows().stream().map(window -> window.getScene().getRoot())
                .filter(DialogPane.class::isInstance).map(DialogPane.class::cast).findFirst().orElseThrow();
    }

    private TextField busqueda() {
        return (TextField) ventana.getScene().lookup("#dniBusquedaBaja");
    }

    private Button buscar() {
        return (Button) ventana.getScene().lookup("#buscarPacienteBaja");
    }

    private Button baja() {
        return (Button) ventana.getScene().lookup("#darDeBaja");
    }

    private TextField campo(String id) {
        return (TextField) ventana.getScene().lookup("#baja-" + id);
    }

    private Label resultado() {
        return (Label) ventana.getScene().lookup("#resultadoBaja");
    }

    private static class ClienteControlado extends ClienteModificarPacientes {
        private CompletableFuture<ResultadoBusqueda> respuestaBusqueda = new CompletableFuture<>();
        private CompletableFuture<ResultadoBaja> respuestaBaja = new CompletableFuture<>();
        private final List<String> dnisEnviados = new ArrayList<>();

        ClienteControlado() {
            super(URI.create("http://127.0.0.1:8080/pacientes"), "sesion-pruebas");
        }

        @Override
        public CompletableFuture<ResultadoBusqueda> buscarPorDni(String dni) {
            return respuestaBusqueda;
        }

        @Override
        public CompletableFuture<ResultadoBaja> darDeBaja(String dni) {
            dnisEnviados.add(dni);
            return respuestaBaja;
        }
    }
}
