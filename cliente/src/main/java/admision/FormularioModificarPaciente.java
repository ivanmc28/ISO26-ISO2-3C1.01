package admision;

import java.util.LinkedHashMap;
import java.util.Map;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class FormularioModificarPaciente extends VBox {
    private final Map<String, TextField> entradas = new LinkedHashMap<>();
    private final BooleanProperty ocupado = new SimpleBooleanProperty(false);
    private final StringProperty dniCargado = new SimpleStringProperty();
    private final Label resultado = new Label();

    public FormularioModificarPaciente(ClienteModificarPacientes cliente) {
        super(16);
        setPadding(new Insets(24));
        TextField dniBusqueda = new TextField();
        dniBusqueda.setId("dniBusqueda");
        Label etiquetaBusqueda = new Label("DNI actual");
        etiquetaBusqueda.setLabelFor(dniBusqueda);
        Button buscar = new Button("Buscar paciente");
        buscar.setId("buscarPaciente");
        HBox busqueda = new HBox(12, etiquetaBusqueda, dniBusqueda, buscar);
        HBox.setHgrow(dniBusqueda, Priority.ALWAYS);
        busqueda.disableProperty().bind(ocupado);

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
        campos.disableProperty().bind(ocupado.or(dniCargado.isNull()));

        Button guardar = new Button("Guardar cambios");
        guardar.setId("guardarCambios");
        guardar.disableProperty().bind(ocupado.or(dniCargado.isNull()));
        resultado.setId("resultadoModificacion");
        resultado.setWrapText(true);
        resultado.setMinHeight(40);

        buscar.setOnAction(evento -> {
            dniCargado.set(null);
            entradas.values().forEach(campo -> campo.clear());
            ocupado.set(true);
            resultado.setText("Buscando paciente…");
            cliente.buscarPorDni(dniBusqueda.getText()).whenComplete((respuesta, error) -> Platform.runLater(() -> {
                ocupado.set(false);
                if (error != null) {
                    mostrarErrorConexion();
                    return;
                }
                resultado.setText(respuesta.mensaje());
                if (respuesta.codigo() == 200) {
                    entradas.forEach((nombre, campo) -> campo.setText(respuesta.datos().get(nombre)));
                    dniCargado.set(respuesta.datos().get("dni"));
                }
            }));
        });
        dniBusqueda.setOnAction(evento -> buscar.fire());

        guardar.setOnAction(evento -> {
            Map<String, String> datos = new LinkedHashMap<>();
            entradas.forEach((nombre, campo) -> datos.put(nombre, campo.getText()));
            ocupado.set(true);
            resultado.setText("Guardando cambios…");
            cliente.modificar(dniCargado.get(), datos).whenComplete((respuesta, error) -> Platform.runLater(() -> {
                ocupado.set(false);
                if (error != null) {
                    mostrarErrorConexion();
                    return;
                }
                resultado.setText(respuesta.mensaje());
                if (respuesta.codigo() == 200) {
                    dniCargado.set(datos.get("dni"));
                    dniBusqueda.setText(datos.get("dni"));
                } else if (respuesta.codigo() == 404) {
                    dniCargado.set(null);
                }
            }));
        });
        getChildren().addAll(busqueda, campos, guardar, resultado);
    }

    private void agregarCampo(GridPane campos, int fila, String nombre, String id) {
        TextField campo = new TextField();
        campo.setId("modificar-" + id);
        entradas.put(id, campo);
        Label etiqueta = new Label(nombre);
        etiqueta.setLabelFor(campo);
        campos.addRow(fila, etiqueta, campo);
    }

    private void mostrarErrorConexion() {
        resultado.setText("No se pudo comunicar con el servidor. Comprueba la conexión e inténtalo de nuevo.");
    }
}
