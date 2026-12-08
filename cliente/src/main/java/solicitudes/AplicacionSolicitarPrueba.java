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
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** CU11: el médico solicita una prueba diagnóstica para un paciente. */
public class AplicacionSolicitarPrueba extends Application {

    private static final URI URI_POR_DEFECTO = URI.create("http://127.0.0.1:8087/solicitudes");

    private final ClienteSolicitudes cliente;

    public AplicacionSolicitarPrueba() {
        this(new ClienteSolicitudes(URI_POR_DEFECTO, "medico-demo"));
    }

    public AplicacionSolicitarPrueba(ClienteSolicitudes cliente) {
        this.cliente = cliente;
    }

    @Override
    public void start(Stage stage) {
        Map<String, String> prioridades = new LinkedHashMap<>();
        prioridades.put("Urgente", "URGENTE");
        prioridades.put("Preferente", "PREFERENTE");
        prioridades.put("Ordinario", "ORDINARIO");

        TextField dni = campo("dni", "DNI del paciente");
        TextField tipo = campo("tipoPrueba", "Por ejemplo, TAC de tórax");
        TextArea indicacion = texto("indicacion", "Motivo clínico de la prueba");
        TextArea justificacion = texto("justificacion", "Por qué es necesaria");
        ComboBox<String> prioridad = new ComboBox<>();
        prioridad.setId("prioridad");
        prioridad.getItems().addAll(prioridades.keySet());
        prioridad.setPromptText("Elige la prioridad");

        Label resultado = new Label();
        resultado.setId("resultado");
        resultado.setWrapText(true);

        Button enviar = new Button("Enviar solicitud");
        enviar.setId("enviar");
        enviar.setDefaultButton(true);
        enviar.setOnAction(evento -> {
            String falta = primerCampoVacio(dni, tipo, indicacion, justificacion);
            if (falta == null && prioridad.getValue() == null) {
                falta = "la prioridad";
            }
            if (falta != null) {
                resultado.setText("Falta " + falta);
                return;
            }
            enviar.setDisable(true);
            resultado.setText("Enviando…");
            cliente.solicitar(dni.getText(), tipo.getText(), indicacion.getText(), justificacion.getText(),
                    prioridades.get(prioridad.getValue())).whenComplete((respuesta, error) ->
                    Platform.runLater(() -> {
                        enviar.setDisable(false);
                        if (error != null) {
                            resultado.setText("No se pudo conectar con el servidor");
                        } else {
                            resultado.setText(respuesta.mensaje());
                            if (respuesta.registrada()) {
                                tipo.clear();
                                indicacion.clear();
                                justificacion.clear();
                                prioridad.getSelectionModel().clearSelection();
                            }
                        }
                    }));
        });

        GridPane formulario = new GridPane();
        formulario.setHgap(12);
        formulario.setVgap(10);
        ColumnConstraints etiquetas = new ColumnConstraints();
        etiquetas.setMinWidth(Region.USE_PREF_SIZE);
        ColumnConstraints campos = new ColumnConstraints();
        campos.setHgrow(Priority.ALWAYS);
        formulario.getColumnConstraints().addAll(etiquetas, campos);
        formulario.addRow(0, new Label("Paciente (DNI)"), dni);
        formulario.addRow(1, new Label("Prueba"), tipo);
        formulario.addRow(2, new Label("Indicación clínica"), indicacion);
        formulario.addRow(3, new Label("Justificación"), justificacion);
        formulario.addRow(4, new Label("Prioridad"), prioridad);

        VBox raiz = new VBox(12, new Label("Nueva solicitud de prueba diagnóstica"), formulario, enviar, resultado);
        raiz.setPadding(new Insets(16));

        stage.setTitle("Solicitar prueba diagnóstica");
        stage.setScene(new Scene(raiz, 560, 460));
        stage.show();
    }

    private static TextField campo(String id, String ayuda) {
        TextField campo = new TextField();
        campo.setId(id);
        campo.setPromptText(ayuda);
        return campo;
    }

    private static TextArea texto(String id, String ayuda) {
        TextArea texto = new TextArea();
        texto.setId(id);
        texto.setPromptText(ayuda);
        texto.setPrefRowCount(3);
        texto.setWrapText(true);
        return texto;
    }

    /** Nombre del primer campo de texto vacío, o {@code null} si están todos rellenos. */
    private static String primerCampoVacio(TextField dni, TextField tipo, TextArea indicacion,
            TextArea justificacion) {
        if (dni.getText().isBlank()) {
            return "el DNI del paciente";
        }
        if (tipo.getText().isBlank()) {
            return "el tipo de prueba";
        }
        if (indicacion.getText().isBlank()) {
            return "la indicación clínica";
        }
        if (justificacion.getText().isBlank()) {
            return "la justificación";
        }
        return null;
    }

    @Override
    public void stop() {
        cliente.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
