package seguridad;

import java.net.URI;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class AplicacionRolesPermisos extends Application {

    private static final URI URI_POR_DEFECTO = URI.create("http://127.0.0.1:8081/roles");
    private final ClienteRolesPermisos cliente;

    public AplicacionRolesPermisos() {
        this(new ClienteRolesPermisos(URI_POR_DEFECTO));
    }

    public AplicacionRolesPermisos(ClienteRolesPermisos cliente) {
        this.cliente = cliente;
    }

    @Override
    public void start(Stage stage) {
        Label lblEstado = new Label();
        lblEstado.setId("lblEstado");

        TextField txtRol = new TextField();
        txtRol.setId("txtRol");
        txtRol.setPromptText("Ej. MEDICO");

        TextField txtPermisos = new TextField();
        txtPermisos.setId("txtPermisos");
        txtPermisos.setPromptText("Ej. VER_HISTORIAL,RECETAR");

        Button btnGuardarRol = new Button("Guardar rol");
        btnGuardarRol.setId("btnGuardarRol");

        TextField txtUsuario = new TextField();
        txtUsuario.setId("txtUsuario");
        txtUsuario.setPromptText("Ej. med01");

        TextField txtRolAsignado = new TextField();
        txtRolAsignado.setId("txtRolAsignado");
        txtRolAsignado.setPromptText("Ej. MEDICO");

        Button btnAsignarRol = new Button("Asignar rol");
        btnAsignarRol.setId("btnAsignarRol");

        btnGuardarRol.setOnAction(evento -> {
            btnGuardarRol.setDisable(true);
            cliente.guardarRol(txtRol.getText(), txtPermisos.getText())
                    .whenComplete((resultado, error) -> Platform.runLater(() -> {
                        btnGuardarRol.setDisable(false);
                        if (error != null) {
                            lblEstado.setText("Error de conexión con el servidor");
                        } else {
                            lblEstado.setText(resultado.mensaje());
                        }
                    }));
        });

        btnAsignarRol.setOnAction(evento -> {
            btnAsignarRol.setDisable(true);
            cliente.asignarRol(txtUsuario.getText(), txtRolAsignado.getText())
                    .whenComplete((resultado, error) -> Platform.runLater(() -> {
                        btnAsignarRol.setDisable(false);
                        if (error != null) {
                            lblEstado.setText("Error de conexión con el servidor");
                        } else {
                            lblEstado.setText(resultado.mensaje());
                        }
                    }));
        });

        VBox raiz = new VBox(8,
                new Label("Gestión de roles y permisos"),
                lblEstado,
                new Separator(),
                new Label("Nombre del rol:"), txtRol,
                new Label("Permisos (separados por comas):"), txtPermisos,
                btnGuardarRol,
                new Separator(),
                new Label("Usuario (ID):"), txtUsuario,
                new Label("Rol a asignar:"), txtRolAsignado,
                btnAsignarRol
        );
        raiz.setPadding(new Insets(16));

        stage.setTitle("Gestión de roles y permisos");
        stage.setScene(new Scene(raiz, 420, 460));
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
