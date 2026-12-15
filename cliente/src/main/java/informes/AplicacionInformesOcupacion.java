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
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/** CU30: el personal administrativo elige un periodo, ve la ocupación de las agendas y la exporta a CSV. */
public class AplicacionInformesOcupacion extends Application {

    private static final URI URI_POR_DEFECTO = URI.create("http://127.0.0.1:8085/informes/ocupacion");

    private final ClienteInformesOcupacion cliente;
    private final Function<Stage, File> elegirFichero;

    public AplicacionInformesOcupacion() {
        this(new ClienteInformesOcupacion(URI_POR_DEFECTO, "administrativo-demo"),
                AplicacionInformesOcupacion::preguntarFichero);
    }

    /** {@code elegirFichero} devuelve dónde guardar el CSV, o {@code null} si se cancela. */
    public AplicacionInformesOcupacion(ClienteInformesOcupacion cliente, Function<Stage, File> elegirFichero) {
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

        Label resultado = new Label();
        resultado.setId("resultado");
        resultado.setWrapText(true);

        TableView<ClienteInformesOcupacion.Fila> tabla = new TableView<>();
        tabla.setId("tabla");
        tabla.setPlaceholder(new Label("Elige un periodo y pulsa «Generar informe»"));
        tabla.getColumns().add(columna("Agenda", 220, f -> f.agenda()));
        tabla.getColumns().add(columna("Franjas", 90, f -> f.franjas()));
        tabla.getColumns().add(columna("Ocupadas", 90, f -> f.ocupadas()));
        tabla.getColumns().add(columna("Ocupación", 110, f -> f.porcentaje()));

        Button generar = new Button("Generar informe");
        generar.setId("generar");
        Button exportar = new Button("Exportar CSV");
        exportar.setId("exportar");
        exportar.setDisable(true);
        // Cambiar el periodo invalida el informe mostrado: hay que volver a generarlo antes de exportar.
        desde.valueProperty().addListener((o, a, n) -> exportar.setDisable(true));
        hasta.valueProperty().addListener((o, a, n) -> exportar.setDisable(true));

        generar.setOnAction(evento -> {
            String error = comprobarPeriodo(desde.getValue(), hasta.getValue());
            if (error != null) {
                resultado.setText(error);
                return;
            }
            generar.setDisable(true);
            exportar.setDisable(true);
            resultado.setText("Generando…");
            tabla.getItems().clear();
            cliente.generar(desde.getValue(), hasta.getValue()).whenComplete((informe, fallo) ->
                    Platform.runLater(() -> {
                        generar.setDisable(false);
                        if (fallo != null) {
                            resultado.setText("No se pudo conectar con el servidor");
                            return;
                        }
                        resultado.setText(informe.mensaje());
                        tabla.getItems().setAll(informe.filas());
                        exportar.setDisable(informe.codigo() != 200 || informe.filas().isEmpty());
                    }));
        });

        exportar.setOnAction(evento -> {
            File destino = elegirFichero.apply(stage);
            if (destino == null) {
                return;
            }
            exportar.setDisable(true);
            resultado.setText("Exportando…");
            cliente.exportarCsv(desde.getValue(), hasta.getValue()).whenComplete((csv, fallo) ->
                    Platform.runLater(() -> {
                        exportar.setDisable(false);
                        resultado.setText(guardar(csv, fallo, destino));
                    }));
        });

        VBox raiz = new VBox(12, new Label("Informe de ocupación de agendas"),
                new HBox(12, new Label("Desde"), desde, new Label("Hasta"), hasta, generar),
                resultado, tabla, exportar);
        raiz.setPadding(new Insets(16));

        stage.setTitle("Ocupación de agendas");
        stage.setScene(new Scene(raiz, 720, 480));
        stage.show();
    }

    static String comprobarPeriodo(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null) {
            return "Elige las dos fechas del periodo";
        }
        if (desde.isAfter(hasta)) {
            return "La fecha inicial no puede ser posterior a la final";
        }
        return null;
    }

    private static String guardar(ClienteInformesOcupacion.Csv csv, Throwable fallo, File destino) {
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

    private static <T> TableColumn<ClienteInformesOcupacion.Fila, T> columna(String titulo, double ancho,
            Function<ClienteInformesOcupacion.Fila, T> valor) {
        TableColumn<ClienteInformesOcupacion.Fila, T> columna = new TableColumn<>(titulo);
        columna.setPrefWidth(ancho);
        columna.setCellValueFactory(celda -> new ReadOnlyObjectWrapper<>(valor.apply(celda.getValue())));
        return columna;
    }

    private static File preguntarFichero(Stage stage) {
        FileChooser selector = new FileChooser();
        selector.setTitle("Guardar informe de ocupación");
        selector.setInitialFileName("ocupacion-agendas.csv");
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
