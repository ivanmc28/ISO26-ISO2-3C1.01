package opiniones;

import java.net.URI;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** Formulario de incidencias y encuesta de satisfacción del paciente (CU09). */
public class AplicacionOpiniones extends Application {
    private final ClienteOpiniones cliente;
    private final TextArea incidencia = new TextArea();
    private final ComboBox<Integer> puntuacion = new ComboBox<>();
    private final TextArea comentario = new TextArea();
    private final Label resultado = new Label();
    private final VBox raiz = new VBox(10);

    public AplicacionOpiniones() {
        this(new ClienteOpiniones(URI.create("http://127.0.0.1:8091/opiniones"), "paciente-demo"));
    }

    public AplicacionOpiniones(ClienteOpiniones cliente) {
        this.cliente = cliente;
    }

    @Override
    public void start(Stage stage) {
        incidencia.setId("incidencia");
        incidencia.setPrefRowCount(4);
        puntuacion.setId("puntuacion");
        puntuacion.getItems().addAll(1, 2, 3, 4, 5);
        comentario.setId("comentario");
        comentario.setPrefRowCount(3);
        resultado.setId("resultado");
        resultado.setWrapText(true);
        Button enviarIncidencia = new Button("Enviar incidencia");
        enviarIncidencia.setId("enviarIncidencia");
        enviarIncidencia.setOnAction(e -> enviar("incidencia", null, incidencia));
        Button enviarEncuesta = new Button("Enviar encuesta");
        enviarEncuesta.setId("enviarEncuesta");
        enviarEncuesta.setOnAction(e -> enviar("encuesta", puntuacion.getValue(), comentario));
        raiz.getChildren().addAll(new Label("Comunicar una incidencia"), incidencia, enviarIncidencia,
                new Label("Encuesta: puntúe la atención de 1 a 5"), puntuacion,
                new Label("Comentario (opcional)"), comentario, enviarEncuesta, resultado);
        raiz.setPadding(new Insets(16));
        stage.setTitle("Incidencias y encuestas");
        stage.setScene(new Scene(raiz, 560, 500));
        stage.show();
    }

    private void enviar(String tipo, Integer nota, TextArea texto) {
        raiz.setDisable(true);
        resultado.setText("Enviando…");
        cliente.enviar(tipo, nota, texto.getText()).whenComplete((respuesta, error) -> Platform.runLater(() -> {
            raiz.setDisable(false);
            if (error != null) {
                resultado.setText("No se pudo conectar con el servidor");
                return;
            }
            resultado.setText(respuesta.mensaje());
            if (respuesta.codigo() == 201) {
                texto.clear();
            }
        }));
    }

    @Override
    public void stop() {
        cliente.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
