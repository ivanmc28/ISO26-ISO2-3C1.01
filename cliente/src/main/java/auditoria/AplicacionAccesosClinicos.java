package auditoria;

import java.net.URI;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Pantalla JavaFX de solo lectura para que el administrador audite los accesos a datos clínicos (CU36).
 */
public class AplicacionAccesosClinicos extends Application {

    private static final URI URI_POR_DEFECTO = URI.create("http://127.0.0.1:8084/accesos-clinicos");
    private final ClienteAccesosClinicos cliente;

    public AplicacionAccesosClinicos() {
        this(new ClienteAccesosClinicos(URI_POR_DEFECTO));
    }

    public AplicacionAccesosClinicos(ClienteAccesosClinicos cliente) {
        this.cliente = cliente;
    }

    @Override
    public void start(Stage stage) {
        Label lblEstado = new Label();
        lblEstado.setId("lblEstado");
        lblEstado.setWrapText(true);

        TextField txtPaciente = crearCampo("txtFiltroPaciente", "Ej. 12345678Z (opcional)");
        TextField txtUsuario = crearCampo("txtFiltroUsuario", "Ej. med01 (opcional)");
        TextField txtDesde = crearCampo("txtFiltroDesde", "Ej. 2026-12-07T00:00:00Z (opcional)");
        TextField txtHasta = crearCampo("txtFiltroHasta", "Ej. 2026-12-07T23:59:59Z (opcional)");

        Button btnConsultar = new Button("Consultar accesos");
        btnConsultar.setId("btnConsultarAccesos");

        TextArea txtResultados = new TextArea();
        txtResultados.setId("txtResultadosAccesos");
        txtResultados.setEditable(false);
        txtResultados.setWrapText(true);

        btnConsultar.setOnAction(evento -> {
            btnConsultar.setDisable(true);
            cliente.consultarAccesos(
                    txtPaciente.getText(),
                    txtUsuario.getText(),
                    txtDesde.getText(),
                    txtHasta.getText())
                    .whenComplete((resultado, error) -> Platform.runLater(() -> {
                        btnConsultar.setDisable(false);
                        if (error != null) {
                            lblEstado.setText("Error de conexión con el servidor");
                            return;
                        }
                        if (resultado.esExito()) {
                            txtResultados.setText(resultado.mensaje());
                            lblEstado.setText("Auditoría actualizada");
                        } else {
                            lblEstado.setText(resultado.mensaje());
                        }
                    }));
        });

        GridPane filtros = new GridPane();
        filtros.setHgap(10);
        filtros.setVgap(8);
        filtros.addRow(0, new Label("Paciente (DNI/ID):"), txtPaciente);
        filtros.addRow(1, new Label("Usuario:"), txtUsuario);
        filtros.addRow(2, new Label("Desde (ISO-8601):"), txtDesde);
        filtros.addRow(3, new Label("Hasta (ISO-8601):"), txtHasta);

        VBox raiz = new VBox(10,
                new Label("Auditoría de accesos a datos clínicos"),
                lblEstado,
                filtros,
                btnConsultar,
                txtResultados);
        raiz.setPadding(new Insets(16));
        VBox.setVgrow(txtResultados, Priority.ALWAYS);

        stage.setTitle("Auditoría de accesos a datos clínicos");
        stage.setScene(new Scene(raiz, 660, 480));
        stage.show();
    }

    private static TextField crearCampo(String id, String prompt) {
        TextField campo = new TextField();
        campo.setId(id);
        campo.setPromptText(prompt);
        return campo;
    }

    @Override
    public void stop() {
        cliente.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
