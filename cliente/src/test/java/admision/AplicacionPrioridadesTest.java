package admision;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;

class AplicacionPrioridadesTest {
    @Test
    @SuppressWarnings("unchecked")
    void guardaLaPrioridadElegidaParaLaSolicitudSeleccionadaYRecarga() throws Exception {
        SoporteJavaFx.iniciar();
        var nivel = new AtomicReference<>("ORDINARIO");
        var peticiones = new LinkedBlockingQueue<String>();
        var estados = new LinkedBlockingQueue<String>();
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/prioridades", intercambio -> {
            try (intercambio) {
                var auth = intercambio.getRequestHeaders().getFirst("Authorization");
                String ruta = intercambio.getRequestURI().getPath();
                boolean guardar = "POST".equals(intercambio.getRequestMethod());
                String cuerpo = new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                peticiones.add(auth + " " + ruta + " " + cuerpo);
                if (guardar) {
                    nivel.set(cuerpo);
                }
                String mensaje = guardar ? "Prioridad guardada"
                        : "URGENTE\tPREFERENTE\tORDINARIO\n7\t12345678Z\tTAC\t" + nivel.get();
                byte[] bytes = mensaje.getBytes(StandardCharsets.UTF_8);
                intercambio.sendResponseHeaders(200, bytes.length);
                intercambio.getResponseBody().write(bytes);
            }
        });
        servidor.start();
        var app = new AplicacionPrioridades(URI.create("http://127.0.0.1:" + servidor.getAddress().getPort()
                + "/prioridades"));
        var ventana = new Stage[1];
        try {
            SoporteJavaFx.ejecutar(() -> {
                ventana[0] = new Stage();
                app.start(ventana[0]);
                var escena = ventana[0].getScene();
                var estado = (Label) escena.lookup("#estadoPrioridad");
                estado.textProperty().addListener((valor, antes, nuevo) -> estados.add(nuevo));
                var boton = (Button) escena.lookup("#cargarPrioridades");
                assertTrue(boton.isDisabled());
                ((PasswordField) escena.lookup("#tokenPrioridades")).setText("admision");
                boton.fire();
            });
            assertEquals("Bearer admision /prioridades ", peticiones.poll(5, TimeUnit.SECONDS));
            assertEquals("Consultando…", estados.poll(5, TimeUnit.SECONDS));
            assertEquals("", estados.poll(5, TimeUnit.SECONDS));

            SoporteJavaFx.ejecutar(() -> {
                var escena = ventana[0].getScene();
                var lista = (ListView<?>) escena.lookup("#solicitudesPendientes");
                var guardar = (Button) escena.lookup("#guardarPrioridad");
                var niveles = (ComboBox<String>) escena.lookup("#nivelPrioridad");
                assertEquals(1, lista.getItems().size());
                assertTrue(guardar.isDisabled());
                lista.getSelectionModel().select(0);
                assertEquals("ORDINARIO", niveles.getValue());
                niveles.setValue("PREFERENTE");
                guardar.fire();
            });
            assertEquals("Bearer admision /prioridades/7 PREFERENTE", peticiones.poll(5, TimeUnit.SECONDS));
            assertEquals("Bearer admision /prioridades ", peticiones.poll(5, TimeUnit.SECONDS));
            assertEquals("Consultando…", estados.poll(5, TimeUnit.SECONDS));
            assertEquals("Prioridad guardada", estados.poll(5, TimeUnit.SECONDS));

            SoporteJavaFx.ejecutar(() -> {
                var escena = ventana[0].getScene();
                var lista = (ListView<?>) escena.lookup("#solicitudesPendientes");
                assertTrue(lista.getItems().getFirst().toString().endsWith("PREFERENTE"));
                ((PasswordField) escena.lookup("#tokenPrioridades")).setText("otra-sesion");
                assertTrue(lista.getItems().isEmpty());
            });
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
