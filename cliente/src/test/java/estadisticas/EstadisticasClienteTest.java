package estadisticas;

import static org.junit.jupiter.api.Assertions.*;

import admision.SoporteJavaFx;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.concurrent.CompletableFuture;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EstadisticasClienteTest {
    @Test
    @DisplayName("CU19-P04 el cliente envía el periodo y recibe el informe")
    void cliente() throws Exception {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", i -> {
            byte[] cuerpo = i.getRequestURI().getQuery().getBytes();
            i.sendResponseHeaders(200, cuerpo.length);
            i.getResponseBody().write(cuerpo);
            i.close();
        });
        servidor.start();
        try (ClienteEstadisticas cliente = new ClienteEstadisticas(
                URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/e"), "t")) {
            assertEquals("desde=2026-12-01&hasta=2026-12-02",
                    cliente.consultar(" 2026-12-01", "2026-12-02 ").get());
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    @DisplayName("CU41-P03 la pantalla muestra el informe o el fallo de conexión")
    void pantalla() throws Exception {
        for (boolean caido : new boolean[] {false, true}) {
            SoporteJavaFx.iniciar();
            Stage[] ventana = new Stage[1];
            SoporteJavaFx.ejecutar(() -> {
                ventana[0] = new Stage();
                new AplicacionEstadisticas(new ClienteEstadisticas(URI.create("http://127.0.0.1:1/e"), "t") {
                    @Override
                    public CompletableFuture<String> consultar(String desde, String hasta) {
                        return caido ? CompletableFuture.failedFuture(new IOException())
                                : CompletableFuture.completedFuture("Solicitudes: 3");
                    }
                }).start(ventana[0]);
                ((Button) ventana[0].getScene().lookup("#consultar")).fire();
            });
            SoporteJavaFx.ejecutar(() -> { });
            SoporteJavaFx.ejecutar(() -> {
                assertEquals(caido ? "No se pudo conectar con el servidor" : "Solicitudes: 3",
                        ((TextArea) ventana[0].getScene().lookup("#informe")).getText());
                ventana[0].close();
            });
        }
    }
}
