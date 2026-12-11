package seguimientos;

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
import java.util.stream.Collectors;

public class ClienteSeguimientos implements AutoCloseable {

    public record Respuesta(int codigo, String mensaje) {
    }

    public record Activos(int codigo, String mensaje, List<String> seguimientos) {
    }

    private final URI destino;
    private final String token;
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ClienteSeguimientos(URI destino, String token) {
        this.destino = destino;
        this.token = token;
    }

    public CompletableFuture<Respuesta> prescribir(Map<String, String> campos) {
        String cuerpo = campos.entrySet().stream()
                .map(c -> codificar(c.getKey()) + "=" + codificar(c.getValue()))
                .collect(Collectors.joining("&"));
        HttpRequest peticion = peticion(destino)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8))
                .build();
        return enviar(peticion).thenApply(r -> new Respuesta(r.statusCode(), r.body()));
    }

    public CompletableFuture<Activos> activos(String dni) {
        URI consulta = URI.create(destino + "?dni=" + codificar(dni == null ? "" : dni));
        return enviar(peticion(consulta).GET().build()).thenApply(r -> {
            if (r.statusCode() != 200) {
                return new Activos(r.statusCode(), r.body(), List.of());
            }
            List<String> lineas = new ArrayList<>();
            r.body().lines().filter(linea -> !linea.isBlank()).forEach(linea -> lineas.add(describir(linea)));
            String mensaje = lineas.isEmpty() ? "No hay seguimientos activos" : "Seguimientos activos: " + lineas.size();
            return new Activos(200, mensaje, List.copyOf(lineas));
        });
    }

    private HttpRequest.Builder peticion(URI uri) {
        return HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10)).header("Authorization", "Bearer " + token);
    }

    private CompletableFuture<HttpResponse<String>> enviar(HttpRequest peticion) {
        return cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String describir(String linea) {
        Map<String, String> campos = new HashMap<>();
        for (String campo : linea.split("&")) {
            String[] par = campo.split("=", 2);
            if (par.length == 2) {
                campos.put(par[0], URLDecoder.decode(par[1], StandardCharsets.UTF_8));
            }
        }
        return campos.get("tipoPrueba") + " · " + campos.get("prioridad") + " · próxima revisión "
                + campos.get("proxima");
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    @Override
    public void close() {
        cliente.close();
    }
}
