package paciente;

import java.net.URI;

public final class AplicacionSeguimientosPaciente extends AplicacionConsultaPaciente {
    @Override
    protected String titulo() {
        return "Pruebas de seguimiento";
    }

    @Override
    protected URI destino() {
        return URI.create("http://127.0.0.1:8088/mis-seguimientos");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
