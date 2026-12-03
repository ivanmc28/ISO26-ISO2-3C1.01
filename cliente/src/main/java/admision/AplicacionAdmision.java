package admision;

import javafx.application.Application;
import javafx.application.Platform;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class AplicacionAdmision extends Application {
    private final Map<String, TextField> entradas = new LinkedHashMap<>();
    private final ClienteAltaPacientes cliente;
    private final ClienteModificarPacientes clienteModificacion;

    public AplicacionAdmision() {
        this(new ClienteAltaPacientes(URI.create("http://127.0.0.1:8080/pacientes")));
    }

    AplicacionAdmision(ClienteAltaPacientes cliente) {
        this.cliente = cliente;
        clienteModificacion = new ClienteModificarPacientes(URI.create("http://127.0.0.1:8080/pacientes"),
                "admision-demo");
    }

    @Override
    public void start(Stage ventana) {
        GridPane campos = new GridPane();
        campos.setHgap(12);
        campos.setVgap(12);
        ColumnConstraints columnaCampos = new ColumnConstraints();
        columnaCampos.setHgrow(Priority.ALWAYS);
        campos.getColumnConstraints().addAll(new ColumnConstraints(), columnaCampos);

        agregarCampo(campos, 0, "DNI", "dni");
        agregarCampo(campos, 1, "Nombre", "nombre");
        agregarCampo(campos, 2, "Apellido", "apellido");
        agregarCampo(campos, 3, "Edad", "edad");
        agregarCampo(campos, 4, "Teléfono", "telefono");

        Button darDeAlta = new Button("Dar de alta");
        darDeAlta.setId("darDeAlta");
        darDeAlta.setDefaultButton(true);

        Label resultado = new Label();
        resultado.setId("resultado");
        resultado.setWrapText(true);
        resultado.setMinHeight(40);

        darDeAlta.setOnAction(evento -> {
            Map<String, String> datos = new LinkedHashMap<>();
            entradas.forEach((nombre, campo) -> datos.put(nombre, campo.getText()));
            darDeAlta.setDisable(true);
            campos.setDisable(true);
            resultado.setText("Enviando alta…");
            cliente.darDeAlta(datos).whenComplete((respuesta, error) -> Platform.runLater(() -> {
                darDeAlta.setDisable(false);
                campos.setDisable(false);
                if (error != null) {
                    resultado.setText("No se pudo conectar con el servidor. Comprueba la conexión e inténtalo de nuevo.");
                } else {
                    resultado.setText(respuesta.mensaje());
                }
            }));
        });

        VBox formulario = new VBox(16, new Label("Alta de pacientes"), campos, darDeAlta, resultado);
        formulario.setPadding(new Insets(24));
        Tab alta = new Tab("Alta", formulario);
        Tab modificar = new Tab("Modificar", new FormularioModificarPaciente(clienteModificacion));
        Tab baja = new Tab("Baja", new FormularioBajaPaciente(clienteModificacion));
        TabPane pestanas = new TabPane(alta, modificar, baja);
        pestanas.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        ventana.setTitle("Admisión · Pacientes");
        ventana.setScene(new Scene(pestanas, 660, 480));
        ventana.setMinWidth(600);
        ventana.setMinHeight(480);
        ventana.show();
    }

    private void agregarCampo(GridPane campos, int fila, String nombre, String id) {
        TextField campo = new TextField();
        campo.setId(id);
        entradas.put(id, campo);
        Label etiqueta = new Label(nombre);
        etiqueta.setLabelFor(campo);
        campos.addRow(fila, etiqueta, campo);
    }

    @Override
    public void stop() {
        cliente.close();
        clienteModificacion.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
