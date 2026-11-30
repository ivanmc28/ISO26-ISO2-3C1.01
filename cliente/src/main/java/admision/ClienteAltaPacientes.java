package admision;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

public class ClienteAltaPacientes implements AutoCloseable {
    private final URI destino;
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ClienteAltaPacientes(URI destino) {
        this.destino = destino;
    }

    public CompletableFuture<ResultadoAlta> darDeAlta(Map<String, String> campos) {
        String cuerpo = campos.entrySet().stream()
                .map(campo -> codificar(campo.getKey()) + "=" + codificar(campo.getValue()))
                .collect(Collectors.joining("&"));
        HttpRequest peticion = HttpRequest.newBuilder(destino)
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8)).build();
        return cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(respuesta -> switch (respuesta.statusCode()) {
                    case 201, 400, 409, 413 -> new ResultadoAlta(respuesta.statusCode(), respuesta.body());
                    default -> new ResultadoAlta(respuesta.statusCode(), "El servidor no pudo procesar el alta");
                });
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    @Override
    public void close() {
        cliente.shutdownNow();
    }

    public record ResultadoAlta(int codigo, String mensaje) {
    }
}
