package estadisticas;

import java.net.URI;
import java.time.LocalDate;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** Estadísticas del médico (CU19) o, con el argumento {@code admin}, globales (CU41). */
public class AplicacionEstadisticas extends Application {
    private ClienteEstadisticas cliente;

    public AplicacionEstadisticas() {
    }

    public AplicacionEstadisticas(ClienteEstadisticas cliente) {
        this.cliente = cliente;
    }

    @Override
    public void start(Stage stage) {
        boolean admin = getParameters() != null && getParameters().getRaw().contains("admin");
        if (cliente == null) {
            cliente = new ClienteEstadisticas(
                    URI.create("http://127.0.0.1:8090/estadisticas/" + (admin ? "globales" : "mias")),
                    admin ? "admin-demo" : "medico-demo");
        }
        TextField desde = new TextField(LocalDate.now().minusMonths(1).toString());
        desde.setId("desde");
        TextField hasta = new TextField(LocalDate.now().toString());
        hasta.setId("hasta");
        TextArea informe = new TextArea();
        informe.setId("informe");
        informe.setEditable(false);
        Button consultar = new Button("Consultar");
        consultar.setId("consultar");
        consultar.setOnAction(e -> {
            consultar.setDisable(true);
            informe.setText("Consultando…");
            cliente.consultar(desde.getText(), hasta.getText()).whenComplete((texto, error) ->
                    Platform.runLater(() -> {
                        consultar.setDisable(false);
                        informe.setText(error == null ? texto : "No se pudo conectar con el servidor");
                    }));
        });
        VBox raiz = new VBox(12, new Label("Periodo (AAAA-MM-DD)"),
                new HBox(12, new Label("Desde"), desde, new Label("Hasta"), hasta, consultar), informe);
        raiz.setPadding(new Insets(16));
        stage.setTitle("Estadísticas");
        stage.setScene(new Scene(raiz, 640, 420));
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
