package admision;

import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.Consumer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public final class AplicacionPrioridades extends Application {
    private static final URI DESTINO = URI.create("http://127.0.0.1:8087/prioridades");
    private final PasswordField sesion = new PasswordField();
    private final ListView<Solicitud> solicitudes = new ListView<>();
    private final ComboBox<String> prioridad = new ComboBox<>();
    private final Label estado = new Label();
    private final SimpleBooleanProperty ocupado = new SimpleBooleanProperty();
    private final URI destino;
    private HttpClient cliente;

    private record Solicitud(long id, String dni, String tipo, String prioridad) {
        @Override
        public String toString() {
            return "#" + id + " · " + tipo.replaceAll("\\R", " ") + " · " + dni + " · " + prioridad;
        }
    }

    public AplicacionPrioridades() {
        this(DESTINO);
    }

    AplicacionPrioridades(URI destino) {
        this.destino = destino;
    }

    @Override
    public void start(Stage ventana) {
        cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var etiquetaSesion = etiqueta("Token de Admisión", sesion);
        sesion.setId("tokenPrioridades");
        solicitudes.setId("solicitudesPendientes");
        prioridad.setId("nivelPrioridad");
        estado.setId("estadoPrioridad");
        var cargar = new Button("Cargar solicitudes");
        cargar.setId("cargarPrioridades");
        var guardar = new Button("Guardar prioridad");
        guardar.setId("guardarPrioridad");
        var seleccion = solicitudes.getSelectionModel().selectedItemProperty();
        cargar.disableProperty().bind(sesion.textProperty().isEmpty().or(ocupado));
        guardar.disableProperty().bind(seleccion.isNull().or(prioridad.valueProperty().isNull()).or(ocupado));
        prioridad.disableProperty().bind(seleccion.isNull().or(ocupado));
        sesion.disableProperty().bind(ocupado);
        sesion.textProperty().addListener((valor, anterior, nuevo) -> {
            solicitudes.getItems().clear();
            prioridad.getItems().clear();
            estado.setText("");
        });
        seleccion.addListener((valor, anterior, actual) -> prioridad.setValue(actual == null ? null : actual.prioridad()));
        cargar.setOnAction(evento -> cargar(""));
        guardar.setOnAction(evento -> {
            long id = seleccion.get().id();
            enviar(URI.create(destino + "/" + id), HttpRequest.BodyPublishers.ofString(prioridad.getValue()),
                    "", this::cargar);
        });

        var contenido = new VBox(10, etiquetaSesion, new HBox(8, sesion, cargar),
                etiqueta("Solicitudes pendientes", solicitudes), solicitudes,
                new HBox(8, etiqueta("Prioridad", prioridad), prioridad, guardar), estado);
        contenido.setPadding(new Insets(16));
        VBox.setVgrow(solicitudes, Priority.ALWAYS);
        ventana.setTitle("Prioridades de las pruebas");
        ventana.setScene(new Scene(contenido, 650, 400));
        ventana.show();
    }

    private void cargar(String resultadoGuardado) {
        solicitudes.getItems().clear();
        prioridad.getItems().clear();
        enviar(destino, null, resultadoGuardado, cuerpo -> {
            String[] lineas = cuerpo.split("\n", -1);
            try {
                if (lineas[0].isBlank()) {
                    throw new IllegalArgumentException();
                }
                prioridad.getItems().setAll(lineas[0].split("\t"));
                for (int i = 1; i < lineas.length && !lineas[i].isEmpty(); i++) {
                    String[] datos = lineas[i].split("\t");
                    if (datos.length != 4) {
                        throw new IllegalArgumentException();
                    }
                    solicitudes.getItems().add(new Solicitud(Long.parseLong(datos[0]),
                            URLDecoder.decode(datos[1], StandardCharsets.UTF_8),
                            URLDecoder.decode(datos[2], StandardCharsets.UTF_8), datos[3]));
                }
                boolean vacio = solicitudes.getItems().isEmpty();
                estado.setText(vacio && resultadoGuardado.isEmpty() ? "No hay solicitudes pendientes" : resultadoGuardado);
            } catch (IllegalArgumentException error) {
                solicitudes.getItems().clear();
                estado.setText(conResultado(resultadoGuardado, "La lista recibida del servidor no es válida"));
            }
        });
    }

    private void enviar(URI uri, HttpRequest.BodyPublisher cuerpo, String resultadoGuardado, Consumer<String> mostrar) {
        HttpRequest peticion;
        try {
            var builder = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + sesion.getText().strip());
            peticion = (cuerpo == null ? builder.GET() : builder.POST(cuerpo)).build();
        } catch (IllegalArgumentException error) {
            estado.setText("El token de sesión tiene un formato no válido");
            return;
        }
        ocupado.set(true);
        estado.setText("Consultando…");
        cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .whenComplete((respuesta, error) -> Platform.runLater(() -> {
                    ocupado.set(false);
                    if (error != null) {
                        estado.setText(conResultado(resultadoGuardado, "No se pudo conectar con el servidor"));
                    } else if (respuesta.statusCode() != 200) {
                        estado.setText(conResultado(resultadoGuardado, respuesta.body()));
                    } else {
                        mostrar.accept(respuesta.body());
                    }
                }));
    }

    private static String conResultado(String resultadoGuardado, String mensaje) {
        return resultadoGuardado.isEmpty() ? mensaje : resultadoGuardado + ". " + mensaje;
    }

    private static Label etiqueta(String texto, javafx.scene.Node campo) {
        var etiqueta = new Label(texto);
        etiqueta.setLabelFor(campo);
        return etiqueta;
    }

    @Override
    public void stop() {
        cliente.shutdownNow();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
