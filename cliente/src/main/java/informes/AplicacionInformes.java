package informes;

import java.net.URI;
import java.util.List;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** Pantalla de CU16: el médico consulta los informes e imágenes de las pruebas de un paciente. */
public class AplicacionInformes extends Application {

    private static final URI URI_POR_DEFECTO = URI.create("http://127.0.0.1:8086/informes");

    private final ClienteInformes cliente;

    public AplicacionInformes() {
        this(new ClienteInformes(URI_POR_DEFECTO, "medico-demo"));
    }

    public AplicacionInformes(ClienteInformes cliente) {
        this.cliente = cliente;
    }

    @Override
    public void start(Stage stage) {
        TextField dni = new TextField();
        dni.setId("dni");
        dni.setPromptText("DNI del paciente");

        Label resultado = new Label();
        resultado.setId("resultado");
        resultado.setWrapText(true);

        ListView<ClienteInformes.Informe> informes = new ListView<>();
        informes.setId("informes");
        informes.setPrefHeight(150);

        TextArea contenido = new TextArea();
        contenido.setId("contenido");
        contenido.setEditable(false);
        contenido.setWrapText(true);
        contenido.setPrefRowCount(6);

        ListView<String> imagenes = new ListView<>();
        imagenes.setId("imagenes");
        imagenes.setPrefHeight(110);

        informes.getSelectionModel().selectedItemProperty().addListener((propiedad, anterior, informe) -> {
            contenido.setText(informe == null ? "" : informe.contenido());
            imagenes.getItems().setAll(informe == null ? List.of() : informe.imagenes());
        });

        Button consultar = new Button("Consultar");
        consultar.setId("consultar");
        consultar.setDefaultButton(true);
        consultar.setOnAction(evento -> {
            informes.getItems().clear();
            if (dni.getText() == null || dni.getText().isBlank()) {
                resultado.setText("Introduzca el DNI del paciente");
                return;
            }
            consultar.setDisable(true);
            resultado.setText("Consultando…");
            cliente.consultarPaciente(dni.getText().strip()).whenComplete((respuesta, error) ->
                    Platform.runLater(() -> {
                        consultar.setDisable(false);
                        if (error != null) {
                            resultado.setText("No se pudo conectar con el servidor");
                        } else {
                            resultado.setText(respuesta.mensaje());
                            informes.getItems().setAll(respuesta.informes());
                            informes.getSelectionModel().selectFirst();
                        }
                    }));
        });

        VBox raiz = new VBox(10, new Label("Informes e imágenes de mis pacientes"),
                new HBox(10, new Label("Paciente"), dni, consultar), resultado, informes,
                new Label("Informe"), contenido, new Label("Imágenes"), imagenes);
        raiz.setPadding(new Insets(16));

        stage.setTitle("Informes de pruebas");
        stage.setScene(new Scene(raiz, 640, 560));
        stage.show();
    }

    @Override
    public void stop() {
        cliente.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
