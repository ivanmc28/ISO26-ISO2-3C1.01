package miscitas;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Cliente HTTP de las citas del paciente (CU01 a CU04). */
public class ClienteMisCitas implements AutoCloseable {
    public record Fila(long id, String texto) {
        @Override
        public String toString() {
            return texto;
        }
    }

    public record Respuesta(int codigo, String mensaje, List<Fila> citas) {
    }

    private final URI destino;
    private final String token;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ClienteMisCitas(URI destino, String token) {
        this.destino = destino;
        this.token = token;
    }

    public CompletableFuture<Respuesta> consultar() {
        return enviar(peticion().GET().build()).thenApply(r -> {
            if (r.statusCode() != 200) {
                return new Respuesta(r.statusCode(), r.body(), List.of());
            }
            List<Fila> filas = r.body().lines().filter(l -> !l.isBlank()).map(ClienteMisCitas::fila).toList();
            return new Respuesta(200, filas.isEmpty() ? "No tiene citas programadas"
                    : "Citas programadas: " + filas.size(), filas);
        });
    }

    /** {@code accion} es confirmar, cambio o cancelacion. */
    public CompletableFuture<Respuesta> operar(String accion, long id, String motivo) {
        String formulario = "accion=" + accion + "&id=" + id + "&motivo="
                + URLEncoder.encode(motivo == null ? "" : motivo, StandardCharsets.UTF_8);
        return enviar(peticion().header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formulario)).build())
                .thenApply(r -> new Respuesta(r.statusCode(), r.body(), List.of()));
    }

    private HttpRequest.Builder peticion() {
        return HttpRequest.newBuilder(destino).timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token);
    }

    private CompletableFuture<HttpResponse<String>> enviar(HttpRequest peticion) {
        return http.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static Fila fila(String linea) {
        Map<String, String> c = new HashMap<>();
        for (String campo : linea.split("&")) {
            String[] par = campo.split("=", 2);
            c.put(par[0], URLDecoder.decode(par[1], StandardCharsets.UTF_8));
        }
        String texto = c.get("fecha") + " " + c.get("hora") + " · " + c.get("tipoPrueba") + " · "
                + ("true".equals(c.get("confirmada")) ? "Confirmada" : "Sin confirmar")
                + ("true".equals(c.get("cambio")) ? " · Cambio solicitado" : "")
                + ("true".equals(c.get("cancelacion")) ? " · Cancelación solicitada" : "");
        return new Fila(Long.parseLong(c.get("id")), texto);
    }

    @Override
    public void close() {
        http.close();
    }
}
