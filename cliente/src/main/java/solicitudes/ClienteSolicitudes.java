package solicitudes;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class ClienteSolicitudes implements AutoCloseable {

    public record Solicitudes(int codigo, String mensaje, List<String> solicitudes) {
    }

    private final URI destino;
    private final String token;
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ClienteSolicitudes(URI destino, String token) {
        this.destino = destino;
        this.token = token;
    }

    /** Consulta las solicitudes del médico; con {@code estado} nulo o vacío, todas. */
    public CompletableFuture<Solicitudes> consultar(String estado) {
        URI consulta = estado == null || estado.isBlank() ? destino
                : URI.create(destino + "?estado=" + URLEncoder.encode(estado, StandardCharsets.UTF_8));
        HttpRequest peticion = HttpRequest.newBuilder(consulta).timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token).GET().build();
        return cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(r -> {
                    if (r.statusCode() != 200) {
                        return new Solicitudes(r.statusCode(), r.body(), List.of());
                    }
                    List<String> lineas = new ArrayList<>();
                    r.body().lines().filter(linea -> !linea.isBlank()).forEach(linea -> lineas.add(describir(linea)));
                    String mensaje = lineas.isEmpty() ? "No hay solicitudes" : "Solicitudes: " + lineas.size();
                    return new Solicitudes(200, mensaje, List.copyOf(lineas));
                });
    }

    static String etiqueta(String estado) {
        return switch (estado == null ? "" : estado) {
            case "PENDIENTE" -> "Pendiente";
            case "CITADA" -> "Citada";
            case "REALIZADA" -> "Realizada";
            case "CON_INFORME" -> "Con informe";
            default -> String.valueOf(estado);
        };
    }

    private static String describir(String linea) {
        Map<String, String> campos = new HashMap<>();
        for (String campo : linea.split("&")) {
            String[] par = campo.split("=", 2);
            if (par.length == 2) {
                campos.put(par[0], URLDecoder.decode(par[1], StandardCharsets.UTF_8));
            }
        }
        return etiqueta(campos.get("estado")) + " · " + campos.get("tipoPrueba") + " · paciente "
                + campos.get("dni") + " · " + campos.get("prioridad") + " · " + campos.get("fecha");
    }

    @Override
    public void close() {
        cliente.close();
    }
}
