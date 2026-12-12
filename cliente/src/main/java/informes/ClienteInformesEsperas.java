package informes;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Cliente HTTP del informe de tiempos de espera (CU31). */
public class ClienteInformesEsperas implements AutoCloseable {

    /** Resumen de esperas; {@code medio} va ya con coma decimal. */
    public record Tiempos(int solicitudes, int conCita, String medio, long maximo) {
    }

    /** {@code tiempos} es {@code null} si el código no es 200; entonces {@code mensaje} es el error. */
    public record Informe(int codigo, String mensaje, Tiempos tiempos) {
    }

    /** Respuesta de la exportación: {@code contenido} es el CSV si el código es 200, o el error. */
    public record Csv(int codigo, String contenido) {
    }

    private final URI destino;
    private final String token;
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ClienteInformesEsperas(URI destino, String token) {
        this.destino = destino;
        this.token = token;
    }

    /** {@code tipo} vacío o {@code null} pide todos los tipos de prueba. */
    public CompletableFuture<Informe> generar(LocalDate desde, LocalDate hasta, String tipo) {
        return enviar(desde, hasta, tipo, "").thenApply(r -> {
            if (r.statusCode() != 200) {
                return new Informe(r.statusCode(), r.body(), null);
            }
            Tiempos tiempos = tiempos(r.body());
            String mensaje = tiempos.solicitudes() == 0 ? "No hay solicitudes en el periodo"
                    : "Solicitudes: " + tiempos.solicitudes();
            return new Informe(200, mensaje, tiempos);
        });
    }

    public CompletableFuture<Csv> exportarCsv(LocalDate desde, LocalDate hasta, String tipo) {
        return enviar(desde, hasta, tipo, "&formato=csv").thenApply(r -> new Csv(r.statusCode(), r.body()));
    }

    private CompletableFuture<HttpResponse<String>> enviar(LocalDate desde, LocalDate hasta, String tipo,
            String extra) {
        String filtro = tipo == null || tipo.isBlank() ? ""
                : "&tipo=" + URLEncoder.encode(tipo.strip(), StandardCharsets.UTF_8);
        URI consulta = URI.create(destino + "?desde=" + texto(desde) + "&hasta=" + texto(hasta) + filtro + extra);
        HttpRequest peticion = HttpRequest.newBuilder(consulta).timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token).GET().build();
        return cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String texto(LocalDate fecha) {
        return fecha == null ? "" : fecha.toString();
    }

    private static Tiempos tiempos(String cuerpo) {
        Map<String, String> campos = new HashMap<>();
        for (String campo : cuerpo.strip().split("&")) {
            String[] par = campo.split("=", 2);
            if (par.length == 2) {
                campos.put(par[0], par[1]);
            }
        }
        return new Tiempos((int) numero(campos.get("solicitudes")), (int) numero(campos.get("conCita")),
                campos.getOrDefault("medio", "0.00").replace('.', ','), numero(campos.get("maximo")));
    }

    private static long numero(String valor) {
        return valor == null ? 0 : Long.parseLong(valor);
    }

    @Override
    public void close() {
        cliente.close();
    }
}
