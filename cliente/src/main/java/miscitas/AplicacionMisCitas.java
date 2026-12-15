package miscitas;

import java.net.URI;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** Pantalla del paciente: consultar (CU01), confirmar (CU02) y pedir cambio o cancelación (CU03, CU04). */
public class AplicacionMisCitas extends Application {
    private final ClienteMisCitas cliente;
    private final ListView<ClienteMisCitas.Fila> lista = new ListView<>();
    private final TextField motivo = new TextField();
    private final Label resultado = new Label();
    private final VBox raiz = new VBox(12);

    public AplicacionMisCitas() {
        this(new ClienteMisCitas(URI.create("http://127.0.0.1:8089/mis-citas"), "paciente-demo"));
    }

    public AplicacionMisCitas(ClienteMisCitas cliente) {
        this.cliente = cliente;
    }

    @Override
    public void start(Stage stage) {
        lista.setId("citas");
        motivo.setId("motivo");
        motivo.setPromptText("Motivo (para pedir cambio o cancelación)");
        resultado.setId("resultado");
        resultado.setWrapText(true);
        Button actualizar = new Button("Actualizar");
        actualizar.setId("actualizar");
        actualizar.setOnAction(e -> actualizar(""));
        raiz.getChildren().addAll(new Label("Mis próximas citas"), actualizar, lista, motivo,
                new HBox(12, boton("Confirmar asistencia", "confirmar"), boton("Solicitar cambio", "cambio"),
                        boton("Solicitar cancelación", "cancelacion")),
                resultado);
        raiz.setPadding(new Insets(16));
        stage.setTitle("Mis citas");
        stage.setScene(new Scene(raiz, 640, 440));
        stage.show();
    }

    private Button boton(String texto, String accion) {
        Button boton = new Button(texto);
        boton.setId(accion);
        boton.setOnAction(e -> {
            ClienteMisCitas.Fila cita = lista.getSelectionModel().getSelectedItem();
            if (cita == null) {
                resultado.setText("Seleccione una cita");
                return;
            }
            esperar(cliente.operar(accion, cita.id(), motivo.getText()), respuesta -> {
                if (respuesta.codigo() == 200) {
                    motivo.clear();
                    actualizar(respuesta.mensaje() + ". ");
                } else {
                    resultado.setText(respuesta.mensaje());
                }
            });
        });
        return boton;
    }

    private void actualizar(String aviso) {
        lista.getItems().clear();
        esperar(cliente.consultar(), respuesta -> {
            lista.getItems().setAll(respuesta.citas());
            resultado.setText(aviso + respuesta.mensaje());
        });
    }

    private void esperar(CompletableFuture<ClienteMisCitas.Respuesta> futuro,
            Consumer<ClienteMisCitas.Respuesta> alTerminar) {
        raiz.setDisable(true);
        resultado.setText("Espere…");
        futuro.whenComplete((respuesta, error) -> Platform.runLater(() -> {
            raiz.setDisable(false);
            if (error != null) {
                resultado.setText("No se pudo conectar con el servidor");
            } else {
                alTerminar.accept(respuesta);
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
