package estadisticas;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** Cliente HTTP de las estadísticas (CU19 y CU41). */
public class ClienteEstadisticas implements AutoCloseable {
    private final URI destino;
    private final String token;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ClienteEstadisticas(URI destino, String token) {
        this.destino = destino;
        this.token = token;
    }

    /** Devuelve el informe o, si el servidor rechaza la consulta, su mensaje de error. */
    public CompletableFuture<String> consultar(String desde, String hasta) {
        URI uri = URI.create(destino + "?desde=" + codificar(desde) + "&hasta=" + codificar(hasta));
        HttpRequest peticion = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token).GET().build();
        return http.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(HttpResponse::body);
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor.strip(), StandardCharsets.UTF_8);
    }

    @Override
    public void close() {
        http.close();
    }
}
