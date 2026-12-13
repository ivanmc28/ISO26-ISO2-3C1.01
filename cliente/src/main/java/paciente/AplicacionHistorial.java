package paciente;

import java.net.URI;

public final class AplicacionHistorial extends AplicacionConsultaPaciente {
    @Override
    protected String titulo() {
        return "Historial de pruebas realizadas";
    }

    @Override
    protected URI destino() {
        return URI.create("http://127.0.0.1:8091/mi-historial");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
