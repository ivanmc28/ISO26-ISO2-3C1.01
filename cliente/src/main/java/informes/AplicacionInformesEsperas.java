package informes;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.function.Function;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/**
 * CU31: el personal administrativo elige un periodo y, si quiere, un tipo de prueba, ve el tiempo medio y
 * máximo de espera y lo exporta a CSV.
 */
public class AplicacionInformesEsperas extends Application {

    private static final URI URI_POR_DEFECTO = URI.create("http://127.0.0.1:8085/informes/esperas");

    private final ClienteInformesEsperas cliente;
    private final Function<Stage, File> elegirFichero;

    public AplicacionInformesEsperas() {
        this(new ClienteInformesEsperas(URI_POR_DEFECTO, "administrativo-demo"),
                AplicacionInformesEsperas::preguntarFichero);
    }

    /** {@code elegirFichero} devuelve dónde guardar el CSV, o {@code null} si se cancela. */
    public AplicacionInformesEsperas(ClienteInformesEsperas cliente, Function<Stage, File> elegirFichero) {
        this.cliente = cliente;
        this.elegirFichero = elegirFichero;
    }

    @Override
    public void start(Stage stage) {
        LocalDate hoy = LocalDate.now();
        DatePicker desde = new DatePicker(hoy.withDayOfMonth(1));
        desde.setId("desde");
        DatePicker hasta = new DatePicker(hoy);
        hasta.setId("hasta");
        TextField tipo = new TextField();
        tipo.setId("tipo");
        tipo.setPromptText("Todos los tipos");

        Label resultado = new Label("Elige un periodo y pulsa «Generar informe»");
        resultado.setId("resultado");
        resultado.setWrapText(true);
        Label solicitudes = dato("solicitudes");
        Label conCita = dato("conCita");
        Label medio = dato("medio");
        Label maximo = dato("maximo");

        GridPane datos = new GridPane();
        datos.setHgap(16);
        datos.setVgap(8);
        datos.addRow(0, new Label("Solicitudes del periodo"), solicitudes);
        datos.addRow(1, new Label("Con cita asignada"), conCita);
        datos.addRow(2, new Label("Espera media (días)"), medio);
        datos.addRow(3, new Label("Espera máxima (días)"), maximo);

        Button generar = new Button("Generar informe");
        generar.setId("generar");
        Button exportar = new Button("Exportar CSV");
        exportar.setId("exportar");
        exportar.setDisable(true);
        // Cambiar el periodo o el tipo invalida el informe mostrado: hay que volver a generarlo antes de exportar.
        desde.valueProperty().addListener((o, a, n) -> exportar.setDisable(true));
        hasta.valueProperty().addListener((o, a, n) -> exportar.setDisable(true));
        tipo.textProperty().addListener((o, a, n) -> exportar.setDisable(true));

        generar.setOnAction(evento -> {
            String error = AplicacionInformesOcupacion.comprobarPeriodo(desde.getValue(), hasta.getValue());
            if (error != null) {
                resultado.setText(error);
                return;
            }
            generar.setDisable(true);
            exportar.setDisable(true);
            resultado.setText("Generando…");
            mostrar(null, solicitudes, conCita, medio, maximo);
            cliente.generar(desde.getValue(), hasta.getValue(), tipo.getText()).whenComplete((informe, fallo) ->
                    Platform.runLater(() -> {
                        generar.setDisable(false);
                        if (fallo != null) {
                            resultado.setText("No se pudo conectar con el servidor");
                            return;
                        }
                        resultado.setText(informe.mensaje());
                        mostrar(informe.tiempos(), solicitudes, conCita, medio, maximo);
                        exportar.setDisable(informe.codigo() != 200);
                    }));
        });

        exportar.setOnAction(evento -> {
            File destino = elegirFichero.apply(stage);
            if (destino == null) {
                return;
            }
            exportar.setDisable(true);
            resultado.setText("Exportando…");
            cliente.exportarCsv(desde.getValue(), hasta.getValue(), tipo.getText()).whenComplete((csv, fallo) ->
                    Platform.runLater(() -> {
                        exportar.setDisable(false);
                        resultado.setText(guardar(csv, fallo, destino));
                    }));
        });

        VBox raiz = new VBox(12, new Label("Informe de tiempos de espera"),
                new HBox(12, new Label("Desde"), desde, new Label("Hasta"), hasta),
                new HBox(12, new Label("Tipo de prueba"), tipo, generar),
                resultado, datos, exportar);
        raiz.setPadding(new Insets(16));

        stage.setTitle("Tiempos de espera");
        stage.setScene(new Scene(raiz, 640, 400));
        stage.show();
    }

    private static Label dato(String id) {
        Label etiqueta = new Label("—");
        etiqueta.setId(id);
        return etiqueta;
    }

    private static void mostrar(ClienteInformesEsperas.Tiempos tiempos, Label solicitudes, Label conCita,
            Label medio, Label maximo) {
        solicitudes.setText(tiempos == null ? "—" : String.valueOf(tiempos.solicitudes()));
        conCita.setText(tiempos == null ? "—" : String.valueOf(tiempos.conCita()));
        // Sin solicitudes con cita no hay espera que medir.
        boolean sinEsperas = tiempos == null || tiempos.conCita() == 0;
        medio.setText(sinEsperas ? "—" : tiempos.medio());
        maximo.setText(sinEsperas ? "—" : String.valueOf(tiempos.maximo()));
    }

    private static String guardar(ClienteInformesEsperas.Csv csv, Throwable fallo, File destino) {
        if (fallo != null) {
            return "No se pudo conectar con el servidor";
        }
        if (csv.codigo() != 200) {
            return csv.contenido();
        }
        try {
            Files.writeString(destino.toPath(), csv.contenido(), StandardCharsets.UTF_8);
            return "Informe guardado en " + destino.getName();
        } catch (IOException error) {
            return "No se pudo guardar el fichero";
        }
    }

    private static File preguntarFichero(Stage stage) {
        FileChooser selector = new FileChooser();
        selector.setTitle("Guardar informe de tiempos de espera");
        selector.setInitialFileName("tiempos-espera.csv");
        selector.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        return selector.showSaveDialog(stage);
    }

    @Override
    public void stop() {
        cliente.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
