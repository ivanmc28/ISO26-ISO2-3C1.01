package opiniones;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** Cliente HTTP de incidencias y encuestas (CU09). */
public class ClienteOpiniones implements AutoCloseable {
    public record Respuesta(int codigo, String mensaje) {
    }

    private final URI destino;
    private final String token;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ClienteOpiniones(URI destino, String token) {
        this.destino = destino;
        this.token = token;
    }

    /** {@code puntuacion} es nula en las incidencias. */
    public CompletableFuture<Respuesta> enviar(String tipo, Integer puntuacion, String texto) {
        String formulario = "tipo=" + tipo + "&puntuacion=" + (puntuacion == null ? "" : puntuacion)
                + "&texto=" + URLEncoder.encode(texto, StandardCharsets.UTF_8);
        HttpRequest peticion = HttpRequest.newBuilder(destino).timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formulario)).build();
        return http.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(r -> new Respuesta(r.statusCode(), r.body()));
    }

    @Override
    public void close() {
        http.close();
    }
}
