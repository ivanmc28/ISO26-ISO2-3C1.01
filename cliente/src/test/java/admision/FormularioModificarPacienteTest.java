package admision;

import static admision.SoporteJavaFx.ejecutar;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FormularioModificarPacienteTest {
    private static final Map<String, String> FICHA = Map.of("dni", "12345678Z", "nombre", "José",
            "apellido", "Gómez", "edad", "32", "telefono", "600000000");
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
            ventana.setScene(new Scene(new FormularioModificarPaciente(cliente), 660, 480));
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
    void requiereCargarLaFichaYNoBloqueaElHiloDuranteLaBusqueda() throws Exception {
        // Preparar
        ejecutar(() -> {
            assertTrue(guardar().isDisabled());
            assertTrue(campo("nombre").isDisabled());
            busqueda().setText("12345678Z");
        });

        // Ejecutar
        ejecutar(() -> buscar().fire());

        // Comprobar
        ejecutar(() -> {
            assertEquals("12345678Z", cliente.dniBuscado);
            assertTrue(buscar().isDisabled());
            assertTrue(guardar().isDisabled());
            ventana.setTitle("Ventana disponible");
            assertEquals("Ventana disponible", ventana.getTitle());
        });
        cliente.busqueda.complete(new ClienteModificarPacientes.ResultadoBusqueda(200, "Paciente cargado", FICHA));
        ejecutar(() -> {
            FICHA.forEach((id, valor) -> assertEquals(valor, campo(id).getText()));
            assertFalse(guardar().isDisabled());
            assertFalse(buscar().isDisabled());
        });
    }

    @Test
    void guardaContraElDniCargadoYUsaElNuevoEnLaSiguienteModificacion() throws Exception {
        // Preparar
        cargarFicha();
        ejecutar(() -> {
            campo("dni").setText("87654321X");
            campo("nombre").setText("Luis");
            campo("apellido").setText("López");
            campo("edad").setText("40");
            campo("telefono").setText("600000001");
            busqueda().setText("00000000T");
        });

        // Ejecutar
        ejecutar(() -> guardar().fire());

        // Comprobar
        ejecutar(() -> {
            assertEquals("12345678Z", cliente.dniModificado);
            assertEquals(Map.of("dni", "87654321X", "nombre", "Luis", "apellido", "López",
                    "edad", "40", "telefono", "600000001"), cliente.datosModificados);
            assertTrue(guardar().isDisabled());
            assertTrue(buscar().isDisabled());
            assertTrue(campo("dni").isDisabled());
        });
        cliente.modificacion.complete(new ClienteModificarPacientes.ResultadoModificacion(200, "Paciente modificado"));
        ejecutar(() -> {
            assertEquals("Paciente modificado", resultado().getText());
            assertEquals("87654321X", busqueda().getText());
            assertFalse(guardar().isDisabled());
        });
        cliente.modificacion = new CompletableFuture<>();
        ejecutar(() -> guardar().fire());
        assertEquals("87654321X", cliente.dniModificado);
    }

    @ParameterizedTest(name = "Búsqueda HTTP {0} invalida la ficha anterior")
    @CsvSource({"404, El paciente no existe", "401, Token no válido", "500, Error del servidor"})
    void unaBusquedaFallidaInvalidaLaFichaAnterior(int codigo, String mensaje) throws Exception {
        // Preparar
        cargarFicha();
        cliente.busqueda = new CompletableFuture<>();
        ejecutar(() -> busqueda().setText("00000000T"));

        // Ejecutar
        ejecutar(() -> buscar().fire());
        cliente.busqueda.complete(new ClienteModificarPacientes.ResultadoBusqueda(codigo, mensaje, Map.of()));

        // Comprobar
        ejecutar(() -> {
            assertEquals(mensaje, resultado().getText());
            assertTrue(guardar().isDisabled());
            assertEquals("", campo("nombre").getText());
            assertFalse(buscar().isDisabled());
        });
    }

    @Test
    void permiteReintentarLaBusquedaTrasUnFalloDeConexion() throws Exception {
        // Preparar y ejecutar
        ejecutar(() -> buscar().fire());
        cliente.busqueda.completeExceptionally(new IOException("Conexión rechazada"));

        // Comprobar
        ejecutar(() -> {
            assertTrue(resultado().getText().contains("No se pudo comunicar"));
            assertFalse(buscar().isDisabled());
            assertTrue(guardar().isDisabled());
        });
        cliente.busqueda = new CompletableFuture<>();
        cargarFicha();
        ejecutar(() -> assertFalse(guardar().isDisabled()));
    }

    @ParameterizedTest(name = "Guardado HTTP {0} conserva datos y clave original")
    @CsvSource({"400, Datos inválidos", "409, DNI duplicado", "401, Token no válido"})
    void conservaDatosTrasUnRechazoDeGuardado(int codigo, String mensaje) throws Exception {
        // Preparar
        cargarFicha();
        ejecutar(() -> campo("dni").setText("87654321X"));

        // Ejecutar
        ejecutar(() -> guardar().fire());
        cliente.modificacion.complete(new ClienteModificarPacientes.ResultadoModificacion(codigo, mensaje));

        // Comprobar
        ejecutar(() -> {
            assertEquals(mensaje, resultado().getText());
            assertEquals("87654321X", campo("dni").getText());
            assertFalse(guardar().isDisabled());
        });
        cliente.modificacion = new CompletableFuture<>();
        ejecutar(() -> guardar().fire());
        assertEquals("12345678Z", cliente.dniModificado);
    }

    @Test
    void unGuardadoConPacienteInexistenteExigeBuscarDeNuevo() throws Exception {
        // Preparar
        cargarFicha();

        // Ejecutar
        ejecutar(() -> guardar().fire());
        cliente.modificacion.complete(new ClienteModificarPacientes.ResultadoModificacion(404, "El paciente no existe"));

        // Comprobar
        ejecutar(() -> {
            assertEquals("El paciente no existe", resultado().getText());
            assertTrue(guardar().isDisabled());
            assertFalse(buscar().isDisabled());
        });
    }

    @Test
    void unFalloDeConexionAlGuardarConservaLosCambiosYPermiteReintentar() throws Exception {
        // Preparar
        cargarFicha();
        ejecutar(() -> campo("nombre").setText("Luis"));

        // Ejecutar
        ejecutar(() -> guardar().fire());
        cliente.modificacion.completeExceptionally(new IOException("Sin conexión"));

        // Comprobar
        ejecutar(() -> {
            assertTrue(resultado().getText().contains("No se pudo comunicar"));
            assertEquals("Luis", campo("nombre").getText());
            assertFalse(guardar().isDisabled());
        });
        cliente.modificacion = new CompletableFuture<>();
        ejecutar(() -> guardar().fire());
        assertEquals("Luis", cliente.datosModificados.get("nombre"));
        assertEquals("12345678Z", cliente.dniModificado);
    }

    private void cargarFicha() throws Exception {
        ejecutar(() -> {
            busqueda().setText("12345678Z");
            buscar().fire();
        });
        cliente.busqueda.complete(new ClienteModificarPacientes.ResultadoBusqueda(200, "Paciente cargado", FICHA));
        ejecutar(() -> assertEquals("José", campo("nombre").getText()));
    }

    private TextField campo(String id) {
        return (TextField) ventana.getScene().lookup("#modificar-" + id);
    }

    private TextField busqueda() {
        return (TextField) ventana.getScene().lookup("#dniBusqueda");
    }

    private Button buscar() {
        return (Button) ventana.getScene().lookup("#buscarPaciente");
    }

    private Button guardar() {
        return (Button) ventana.getScene().lookup("#guardarCambios");
    }

    private Label resultado() {
        return (Label) ventana.getScene().lookup("#resultadoModificacion");
    }

    private static class ClienteControlado extends ClienteModificarPacientes {
        private CompletableFuture<ResultadoBusqueda> busqueda = new CompletableFuture<>();
        private CompletableFuture<ResultadoModificacion> modificacion = new CompletableFuture<>();
        private String dniBuscado;
        private String dniModificado;
        private Map<String, String> datosModificados;

        ClienteControlado() {
            super(URI.create("http://127.0.0.1:8080/pacientes"), "sesion-pruebas");
        }

        @Override
        public CompletableFuture<ResultadoBusqueda> buscarPorDni(String dni) {
            dniBuscado = dni;
            return busqueda;
        }

        @Override
        public CompletableFuture<ResultadoModificacion> modificar(String dniActual, Map<String, String> campos) {
            dniModificado = dniActual;
            datosModificados = Map.copyOf(campos);
            return modificacion;
        }
    }
}
