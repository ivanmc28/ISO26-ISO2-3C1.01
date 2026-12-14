package opiniones;

import static org.junit.jupiter.api.Assertions.*;

import admision.SoporteJavaFx;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.concurrent.CompletableFuture;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OpinionesClienteTest {
    @Test
    @DisplayName("CU09-P06 el cliente envía el formulario")
    void cliente() throws Exception {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", i -> {
            byte[] recibido = i.getRequestBody().readAllBytes();
            i.sendResponseHeaders(201, recibido.length);
            i.getResponseBody().write(recibido);
            i.close();
        });
        servidor.start();
        try (ClienteOpiniones cliente = new ClienteOpiniones(
                URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/"), "t")) {
            assertEquals("tipo=encuesta&puntuacion=5&texto=Muy+bien",
                    cliente.enviar("encuesta", 5, "Muy bien").get().mensaje());
            assertEquals("tipo=incidencia&puntuacion=&texto=a",
                    cliente.enviar("incidencia", null, "a").get().mensaje());
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    @DisplayName("CU09-P07 la pantalla limpia el texto solo si se registra")
    void pantalla() throws Exception {
        for (int codigo : new int[] {201, 400, 0}) {
            SoporteJavaFx.iniciar();
            Stage[] ventana = new Stage[1];
            SoporteJavaFx.ejecutar(() -> {
                ventana[0] = new Stage();
                new AplicacionOpiniones(new ClienteOpiniones(URI.create("http://127.0.0.1:1/"), "t") {
                    @Override
                    public CompletableFuture<Respuesta> enviar(String tipo, Integer nota, String texto) {
                        return codigo == 0 ? CompletableFuture.failedFuture(new IOException())
                                : CompletableFuture.completedFuture(new Respuesta(codigo, "r" + codigo));
                    }
                }).start(ventana[0]);
                ((TextArea) ventana[0].getScene().lookup("#incidencia")).setText("Fallo");
                ((Button) ventana[0].getScene().lookup("#enviarIncidencia")).fire();
                ((Button) ventana[0].getScene().lookup("#enviarEncuesta")).fire();
            });
            SoporteJavaFx.ejecutar(() -> { });
            SoporteJavaFx.ejecutar(() -> {
                assertEquals(codigo == 0 ? "No se pudo conectar con el servidor" : "r" + codigo,
                        ((Label) ventana[0].getScene().lookup("#resultado")).getText());
                assertEquals(codigo == 201 ? "" : "Fallo",
                        ((TextArea) ventana[0].getScene().lookup("#incidencia")).getText());
                ventana[0].close();
            });
        }
    }
}
