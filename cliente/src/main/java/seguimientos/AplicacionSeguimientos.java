package seguimientos;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.concurrent.CompletableFuture;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class AplicacionSeguimientos extends Application {

    private static final URI URI_POR_DEFECTO = URI.create("http://127.0.0.1:8088/seguimientos");
    private final ClienteSeguimientos cliente;

    public AplicacionSeguimientos() {
        this(new ClienteSeguimientos(URI_POR_DEFECTO, "medico-demo"));
    }

    public AplicacionSeguimientos(ClienteSeguimientos cliente) {
        this.cliente = cliente;
    }

    @Override
    public void start(Stage stage) {
        GridPane formulario = new GridPane();
        formulario.setHgap(12);
        formulario.setVgap(8);
        ColumnConstraints datos = new ColumnConstraints();
        datos.setHgrow(Priority.ALWAYS);
        formulario.getColumnConstraints().addAll(new ColumnConstraints(), datos);

        TextField dni = campo(formulario, 0, "DNI del paciente", "dni");
        TextField tipo = campo(formulario, 1, "Tipo de prueba", "tipoPrueba");
        TextField indicacion = campo(formulario, 2, "Indicación clínica", "indicacion");
        TextField justificacion = campo(formulario, 3, "Justificación", "justificacion");
        ComboBox<String> prioridad = desplegable("prioridad", "ORDINARIO", "PREFERENTE", "URGENTE");
        formulario.addRow(4, new Label("Prioridad"), prioridad);
        DatePicker primera = new DatePicker();
        primera.setId("primeraRevision");
        formulario.addRow(5, new Label("Primera revisión"), primera);
        TextField cada = new TextField();
        cada.setId("cada");
        cada.setPrefColumnCount(4);
        ComboBox<String> unidad = desplegable("unidad", "MESES", "DIAS", "SEMANAS", "ANOS");
        formulario.addRow(6, new Label("Repetir cada"), new HBox(8, cada, unidad));
        TextField revisiones = campo(formulario, 7, "Número de revisiones", "revisiones");
        DatePicker fin = new DatePicker();
        fin.setId("fin");
        formulario.addRow(8, new Label("o fecha de fin"), fin);

        Label resultado = new Label();
        resultado.setId("resultado");
        resultado.setWrapText(true);
        ListView<String> lista = new ListView<>();
        lista.setId("activos");
        lista.setPrefHeight(120);

        Button prescribir = new Button("Prescribir");
        prescribir.setId("prescribir");
        prescribir.setOnAction(evento -> {
            Map<String, String> campos = new LinkedHashMap<>();
            campos.put("dni", dni.getText());
            campos.put("tipoPrueba", tipo.getText());
            campos.put("indicacion", indicacion.getText());
            campos.put("justificacion", justificacion.getText());
            campos.put("prioridad", prioridad.getValue());
            campos.put("primeraRevision", primera.getValue() == null ? "" : primera.getValue().toString());
            campos.put("cada", cada.getText());
            campos.put("unidad", unidad.getValue());
            if (!revisiones.getText().isBlank()) {
                campos.put("revisiones", revisiones.getText());
            }
            if (fin.getValue() != null) {
                campos.put("fin", fin.getValue().toString());
            }
            esperar(prescribir, resultado, cliente.prescribir(campos),
                    (respuesta, texto) -> texto.setText(respuesta.mensaje()));
        });

        Button consultar = new Button("Ver seguimientos activos");
        consultar.setId("consultar");
        consultar.setOnAction(evento -> {
            lista.getItems().clear();
            esperar(consultar, resultado, cliente.activos(dni.getText()), (activos, texto) -> {
                texto.setText(activos.mensaje());
                lista.getItems().setAll(activos.seguimientos());
            });
        });

        VBox raiz = new VBox(12, new Label("Prescripción de pruebas de seguimiento"), formulario,
                new HBox(12, prescribir, consultar), resultado, lista);
        raiz.setPadding(new Insets(16));

        stage.setTitle("Seguimientos periódicos");
        stage.setScene(new Scene(raiz, 520, 580));
        stage.show();
    }

    private static <T> void esperar(Button boton, Label resultado, CompletableFuture<T> peticion,
            BiConsumer<T, Label> mostrar) {
        boton.setDisable(true);
        resultado.setText("Enviando…");
        peticion.whenComplete((respuesta, error) -> Platform.runLater(() -> {
            boton.setDisable(false);
            if (error != null) {
                resultado.setText("No se pudo conectar con el servidor");
            } else {
                mostrar.accept(respuesta, resultado);
            }
        }));
    }

    private static TextField campo(GridPane formulario, int fila, String etiqueta, String id) {
        TextField campo = new TextField();
        campo.setId(id);
        Label texto = new Label(etiqueta);
        texto.setLabelFor(campo);
        formulario.addRow(fila, texto, campo);
        return campo;
    }

    private static ComboBox<String> desplegable(String id, String... valores) {
        ComboBox<String> caja = new ComboBox<>();
        caja.setId(id);
        caja.getItems().addAll(valores);
        caja.getSelectionModel().selectFirst();
        return caja;
    }

    @Override
    public void stop() {
        cliente.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
