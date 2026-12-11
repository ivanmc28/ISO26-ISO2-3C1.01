package solicitudes;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class AplicacionSolicitudes extends Application {

    private static final URI URI_POR_DEFECTO = URI.create("http://127.0.0.1:8087/solicitudes");
    private static final String TODOS = "Todos";

    private final ClienteSolicitudes cliente;

    public AplicacionSolicitudes() {
        this(new ClienteSolicitudes(URI_POR_DEFECTO, "medico-demo"));
    }

    public AplicacionSolicitudes(ClienteSolicitudes cliente) {
        this.cliente = cliente;
    }

    @Override
    public void start(Stage stage) {
        Map<String, String> estados = new LinkedHashMap<>();
        estados.put(TODOS, null);
        for (String estado : new String[] {"PENDIENTE", "CITADA", "REALIZADA", "CON_INFORME"}) {
            estados.put(ClienteSolicitudes.etiqueta(estado), estado);
        }
        ComboBox<String> filtro = new ComboBox<>();
        filtro.setId("filtro");
        filtro.getItems().addAll(estados.keySet());
        filtro.getSelectionModel().selectFirst();

        Label resultado = new Label();
        resultado.setId("resultado");
        resultado.setWrapText(true);
        ListView<String> lista = new ListView<>();
        lista.setId("solicitudes");
        lista.setPrefHeight(260);

        Button consultar = new Button("Actualizar");
        consultar.setId("consultar");
        consultar.setOnAction(evento -> {
            consultar.setDisable(true);
            resultado.setText("Consultando…");
            lista.getItems().clear();
            cliente.consultar(estados.get(filtro.getValue())).whenComplete((respuesta, error) ->
                    Platform.runLater(() -> {
                        consultar.setDisable(false);
                        if (error != null) {
                            resultado.setText("No se pudo conectar con el servidor");
                        } else {
                            resultado.setText(respuesta.mensaje());
                            lista.getItems().setAll(respuesta.solicitudes());
                        }
                    }));
        });
        filtro.setOnAction(evento -> consultar.fire());

        VBox raiz = new VBox(12, new Label("Estado de mis solicitudes de pruebas"),
                new HBox(12, new Label("Estado"), filtro, consultar), resultado, lista);
        raiz.setPadding(new Insets(16));

        stage.setTitle("Mis solicitudes de pruebas");
        stage.setScene(new Scene(raiz, 620, 420));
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
