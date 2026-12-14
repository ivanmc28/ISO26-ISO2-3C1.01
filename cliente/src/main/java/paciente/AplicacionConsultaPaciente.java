package paciente;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** Pantalla de solo lectura para las consultas autenticadas del paciente. */
public abstract class AplicacionConsultaPaciente extends Application {
    private HttpClient cliente;

    protected abstract String titulo();

    protected abstract URI destino();

    @Override
    public void start(Stage ventana) {
        cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var sesion = new PasswordField();
        sesion.setId("tokenPaciente");
        var etiqueta = new Label("Token de sesión");
        etiqueta.setLabelFor(sesion);
        var consultar = new Button("Consultar");
        consultar.setId("consultarPaciente");
        consultar.setDisable(true);
        consultar.setDefaultButton(true);
        var resultado = new TextArea();
        resultado.setId("resultadoPaciente");
        resultado.setEditable(false);
        resultado.setWrapText(true);
        var estado = new Label();
        estado.setId("estadoConsultaPaciente");
        sesion.textProperty().addListener((valor, anterior, nuevo) -> {
            consultar.setDisable(nuevo.isBlank());
            resultado.clear();
            estado.setText("");
        });
        consultar.setOnAction(evento -> {
            HttpRequest peticion;
            try {
                peticion = HttpRequest.newBuilder(destino()).timeout(Duration.ofSeconds(10))
                        .header("Authorization", "Bearer " + sesion.getText().strip()).GET().build();
            } catch (IllegalArgumentException error) {
                estado.setText("El token de sesión tiene un formato no válido");
                return;
            }
            consultar.setDisable(true);
            sesion.setDisable(true);
            resultado.clear();
            estado.setText("Consultando…");
            cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                    .whenComplete((respuesta, error) -> Platform.runLater(() -> {
                        sesion.setDisable(false);
                        consultar.setDisable(false);
                        estado.setText("");
                        if (error != null) {
                            estado.setText("No se pudo conectar con el servidor");
                        } else if (respuesta.statusCode() != 200) {
                            estado.setText(respuesta.body());
                        } else {
                            resultado.setText(respuesta.body());
                        }
                    }));
        });
        var contenido = new VBox(10, etiqueta, sesion, consultar, estado, resultado);
        contenido.setPadding(new Insets(16));
        VBox.setVgrow(resultado, Priority.ALWAYS);
        ventana.setTitle(titulo());
        ventana.setScene(new Scene(contenido, 560, 340));
        ventana.show();
    }

    @Override
    public void stop() {
        cliente.shutdownNow();
    }
}
