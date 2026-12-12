package informes;

import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Cliente HTTP del informe de cancelaciones (CU32). */
public class ClienteInformesCancelaciones implements AutoCloseable {

    /** Cancelaciones de un motivo tal y como se muestran en la tabla. */
    public record Fila(String motivo, int cancelaciones, String porcentaje) {
    }

    public record Informe(int codigo, String mensaje, List<Fila> filas) {
    }

    /** Respuesta de la exportación: {@code contenido} es el CSV si el código es 200, o el error. */
    public record Csv(int codigo, String contenido) {
    }

    private final URI destino;
    private final String token;
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ClienteInformesCancelaciones(URI destino, String token) {
        this.destino = destino;
        this.token = token;
    }

    public CompletableFuture<Informe> generar(LocalDate desde, LocalDate hasta) {
        return enviar(desde, hasta, "").thenApply(r -> {
            if (r.statusCode() != 200) {
                return new Informe(r.statusCode(), r.body(), List.of());
            }
            List<Fila> filas = r.body().lines().filter(linea -> !linea.isBlank())
                    .map(ClienteInformesCancelaciones::fila).toList();
            int total = filas.stream().mapToInt(Fila::cancelaciones).sum();
            String mensaje = total == 0 ? "No hay cancelaciones en el periodo" : "Cancelaciones: " + total;
            return new Informe(200, mensaje, filas);
        });
    }

    public CompletableFuture<Csv> exportarCsv(LocalDate desde, LocalDate hasta) {
        return enviar(desde, hasta, "&formato=csv").thenApply(r -> new Csv(r.statusCode(), r.body()));
    }

    private CompletableFuture<HttpResponse<String>> enviar(LocalDate desde, LocalDate hasta, String extra) {
        URI consulta = URI.create(destino + "?desde=" + texto(desde) + "&hasta=" + texto(hasta) + extra);
        HttpRequest peticion = HttpRequest.newBuilder(consulta).timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token).GET().build();
        return cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String texto(LocalDate fecha) {
        return fecha == null ? "" : fecha.toString();
    }

    private static Fila fila(String linea) {
        Map<String, String> campos = new HashMap<>();
        for (String campo : linea.split("&")) {
            String[] par = campo.split("=", 2);
            if (par.length == 2) {
                campos.put(par[0], URLDecoder.decode(par[1], StandardCharsets.UTF_8));
            }
        }
        String cancelaciones = campos.get("cancelaciones");
        return new Fila(campos.get("motivo"), cancelaciones == null ? 0 : Integer.parseInt(cancelaciones),
                campos.getOrDefault("porcentaje", "0.00").replace('.', ',') + " %");
    }

    @Override
    public void close() {
        cliente.close();
    }
}
