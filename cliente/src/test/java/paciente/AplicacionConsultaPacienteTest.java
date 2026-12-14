package paciente;

import static org.junit.jupiter.api.Assertions.*;

import admision.SoporteJavaFx;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;

class AplicacionConsultaPacienteTest {
    @Test
    void muestraLaConsultaPropiaYLimpiaLosResultadosAlCambiarDeSesion() throws Exception {
        SoporteJavaFx.iniciar();
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/consulta", intercambio -> {
            try (intercambio) {
                boolean autorizado = "Bearer paciente-1".equals(intercambio.getRequestHeaders().getFirst("Authorization"));
                byte[] cuerpo = (autorizado ? "Resultado propio" : "Sesión inválida").getBytes(StandardCharsets.UTF_8);
                intercambio.sendResponseHeaders(autorizado ? 200 : 401, cuerpo.length);
                intercambio.getResponseBody().write(cuerpo);
            }
        });
        servidor.start();
        var destino = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/consulta");
        var app = new AplicacionConsultaPaciente() {
            @Override
            protected String titulo() {
                return "Consulta";
            }

            @Override
            protected URI destino() {
                return destino;
            }
        };
        var cambiosResultado = new LinkedBlockingQueue<String>();
        var cambiosEstado = new LinkedBlockingQueue<String>();
        var ventana = new Stage[1];
        try {
            SoporteJavaFx.ejecutar(() -> {
                ventana[0] = new Stage();
                app.start(ventana[0]);
                var escena = ventana[0].getScene();
                var salida = (TextArea) escena.lookup("#resultadoPaciente");
                var estado = (Label) escena.lookup("#estadoConsultaPaciente");
                salida.textProperty().addListener((valor, antes, nuevo) -> cambiosResultado.add(nuevo));
                estado.textProperty().addListener((valor, antes, nuevo) -> cambiosEstado.add(nuevo));
                var boton = (Button) escena.lookup("#consultarPaciente");
                assertTrue(boton.isDisabled());
                ((PasswordField) escena.lookup("#tokenPaciente")).setText("paciente-1");
                boton.fire();
            });
            assertEquals("Resultado propio", cambiosResultado.poll(5, TimeUnit.SECONDS));
            cambiosEstado.clear();
            SoporteJavaFx.ejecutar(() -> {
                var escena = ventana[0].getScene();
                var token = (PasswordField) escena.lookup("#tokenPaciente");
                token.setText("otra-sesion");
                assertEquals("", ((TextArea) escena.lookup("#resultadoPaciente")).getText());
                ((Button) escena.lookup("#consultarPaciente")).fire();
            });
            assertEquals("Consultando…", cambiosEstado.poll(5, TimeUnit.SECONDS));
            assertEquals("", cambiosEstado.poll(5, TimeUnit.SECONDS));
            assertEquals("Sesión inválida", cambiosEstado.poll(5, TimeUnit.SECONDS));
        } finally {
            servidor.stop(0);
            SoporteJavaFx.ejecutar(() -> {
                if (ventana[0] != null) {
                    ventana[0].close();
                    app.stop();
                }
            });
        }
    }
}
