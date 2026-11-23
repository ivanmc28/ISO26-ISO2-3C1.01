package admision;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class AplicacionAdmision extends Application {
    @Override
    public void start(Stage ventana) {
        ventana.setTitle("Admisión · Alta de pacientes");
        ventana.setScene(new Scene(new StackPane(new Label("Alta de pacientes")), 600, 400));
        ventana.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
