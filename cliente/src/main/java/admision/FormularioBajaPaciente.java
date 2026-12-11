package admision;

import java.util.LinkedHashMap;
import java.util.Map;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;

public class FormularioBajaPaciente extends VBox {
    private final ClienteModificarPacientes cliente;
    private final Map<String, TextField> camposFicha = new LinkedHashMap<>();
    private final BooleanProperty ocupado = new SimpleBooleanProperty(false);
    private final StringProperty dniCargado = new SimpleStringProperty();
    private final Label resultado = new Label();

    public FormularioBajaPaciente(ClienteModificarPacientes cliente) {
        super(16);
        this.cliente = cliente;
        setPadding(new Insets(24));

        TextField dniBusqueda = new TextField();
        dniBusqueda.setId("dniBusquedaBaja");
        Label etiquetaBusqueda = new Label("DNI del paciente");
        etiquetaBusqueda.setLabelFor(dniBusqueda);
        Button buscar = new Button("Buscar paciente");
        buscar.setId("buscarPacienteBaja");
        HBox busqueda = new HBox(12, etiquetaBusqueda, dniBusqueda, buscar);
        HBox.setHgrow(dniBusqueda, Priority.ALWAYS);
        busqueda.disableProperty().bind(ocupado);
        dniBusqueda.textProperty().addListener((observable, anterior, nuevo) -> {
            limpiarFicha();
            resultado.setText("");
        });
        buscar.setOnAction(evento -> buscarPaciente(dniBusqueda.getText()));
        dniBusqueda.setOnAction(evento -> buscar.fire());

        GridPane ficha = new GridPane();
        ficha.setHgap(12);
        ficha.setVgap(12);
        ColumnConstraints columnaDatos = new ColumnConstraints();
        columnaDatos.setHgrow(Priority.ALWAYS);
        ficha.getColumnConstraints().addAll(new ColumnConstraints(), columnaDatos);
        agregarCampo(ficha, 0, "DNI", "dni");
        agregarCampo(ficha, 1, "Nombre", "nombre");
        agregarCampo(ficha, 2, "Apellido", "apellido");
        agregarCampo(ficha, 3, "Edad", "edad");
        agregarCampo(ficha, 4, "Teléfono", "telefono");

        Button darDeBaja = new Button("Dar de baja");
        darDeBaja.setId("darDeBaja");
        darDeBaja.disableProperty().bind(ocupado.or(dniCargado.isNull()));
        darDeBaja.setOnAction(evento -> confirmarBaja());
        resultado.setId("resultadoBaja");
        resultado.setWrapText(true);
        resultado.setMinHeight(40);

        getChildren().addAll(busqueda, ficha, darDeBaja, resultado);
    }

    private void buscarPaciente(String dni) {
        limpiarFicha();
        ocupado.set(true);
        resultado.setText("Buscando paciente.");
        cliente.buscarPorDni(dni).whenComplete((respuesta, error) -> Platform.runLater(() -> {
            ocupado.set(false);
            if (error != null) {
                mostrarErrorConexion();
                return;
            }
            resultado.setText(respuesta.mensaje());
            if (respuesta.codigo() == 200) {
                camposFicha.forEach((nombre, campo) -> campo.setText(respuesta.datos().get(nombre)));
                dniCargado.set(respuesta.datos().get("dni"));
            }
        }));
    }

    private void confirmarBaja() {
        String dni = dniCargado.get();
        String nombre = camposFicha.get("nombre").getText() + " " + camposFicha.get("apellido").getText();
        ButtonType confirmar = new ButtonType("Dar de baja", ButtonBar.ButtonData.OK_DONE);
        Alert aviso = new Alert(Alert.AlertType.CONFIRMATION,
                "Se dará de baja a " + nombre + " (DNI " + dni + ").", confirmar, ButtonType.CANCEL);
        aviso.initOwner(getScene().getWindow());
        aviso.initModality(Modality.WINDOW_MODAL);
        aviso.setTitle("Confirmar baja");
        aviso.setHeaderText("¿Dar de baja al paciente?");
        ((Button) aviso.getDialogPane().lookupButton(confirmar)).setDefaultButton(false);
        ((Button) aviso.getDialogPane().lookupButton(ButtonType.CANCEL)).setDefaultButton(true);
        aviso.setOnHidden(evento -> {
            if (aviso.getResult() == confirmar) {
                darDeBaja(dni);
            }
        });
        aviso.show();
    }

    private void darDeBaja(String dni) {
        ocupado.set(true);
        resultado.setText("Enviando baja.");
        cliente.darDeBaja(dni).whenComplete((respuesta, error) -> Platform.runLater(() -> {
            ocupado.set(false);
            if (error != null) {
                mostrarErrorConexion();
                return;
            }
            resultado.setText(respuesta.mensaje());
            switch (respuesta.codigo()) {
                case 200, 409 -> dniCargado.set(null);
                case 404 -> limpiarFicha();
                default -> { }
            }
        }));
    }

    private void agregarCampo(GridPane ficha, int fila, String nombre, String id) {
        TextField campo = new TextField();
        campo.setEditable(false);
        campo.setId("baja-" + id);
        Label etiqueta = new Label(nombre);
        etiqueta.setLabelFor(campo);
        camposFicha.put(id, campo);
        ficha.addRow(fila, etiqueta, campo);
    }

    private void limpiarFicha() {
        dniCargado.set(null);
        camposFicha.values().forEach(TextField::clear);
    }

    private void mostrarErrorConexion() {
        resultado.setText("No se pudo comunicar con el servidor. Comprueba la conexión e inténtalo de nuevo.");
    }
}
