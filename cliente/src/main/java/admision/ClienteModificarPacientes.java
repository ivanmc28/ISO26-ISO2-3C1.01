package admision;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

public class ClienteModificarPacientes implements AutoCloseable {
    private final URI destino;
    private final String token;
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ClienteModificarPacientes(URI destino, String token) {
        this.destino = destino;
        this.token = token;
    }

    public CompletableFuture<ResultadoBusqueda> buscarPorDni(String dni) {
        return cliente.sendAsync(peticion(destino, dni).GET().build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(respuesta -> {
                    if (respuesta.statusCode() == 200) {
                        return new ResultadoBusqueda(200, "Paciente cargado", leerFicha(respuesta.body()));
                    }
                    return new ResultadoBusqueda(respuesta.statusCode(), mensaje(respuesta), Map.of());
                });
    }

    public CompletableFuture<ResultadoModificacion> modificar(String dniActual, Map<String, String> campos) {
        String cuerpo = campos.entrySet().stream()
                .map(campo -> codificar(campo.getKey()) + "=" + codificar(campo.getValue()))
                .collect(Collectors.joining("&"));
        HttpRequest peticion = peticion(destino, dniActual)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .PUT(HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8)).build();
        return cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(respuesta -> new ResultadoModificacion(respuesta.statusCode(), mensaje(respuesta)));
    }

    public CompletableFuture<ResultadoBaja> darDeBaja(String dni) {
        URI destinoBaja = URI.create(destino + "/baja");
        HttpRequest peticion = peticion(destinoBaja, dni).POST(HttpRequest.BodyPublishers.noBody()).build();
        return cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(respuesta -> new ResultadoBaja(respuesta.statusCode(), mensaje(respuesta)));
    }

    private HttpRequest.Builder peticion(URI ruta, String dni) {
        return HttpRequest.newBuilder(URI.create(ruta + "?dni=" + codificar(dni)))
                .timeout(Duration.ofSeconds(10)).header("Authorization", "Bearer " + token);
    }

    private static Map<String, String> leerFicha(String cuerpo) {
        Map<String, String> ficha = new HashMap<>();
        for (String campo : cuerpo.split("&")) {
            String[] par = campo.split("=", 2);
            if (par.length != 2) {
                throw new IllegalArgumentException("La respuesta del servidor está incompleta");
            }
            ficha.put(URLDecoder.decode(par[0], StandardCharsets.UTF_8),
                    URLDecoder.decode(par[1], StandardCharsets.UTF_8));
        }
        if (!ficha.keySet().containsAll(Set.of("dni", "nombre", "apellido", "edad", "telefono"))) {
            throw new IllegalArgumentException("La respuesta del servidor está incompleta");
        }
        return Map.copyOf(ficha);
    }

    private static String mensaje(HttpResponse<String> respuesta) {
        return switch (respuesta.statusCode()) {
            case 200, 400, 401, 403, 404, 409, 413 -> respuesta.body();
            default -> "El servidor no pudo procesar la operación";
        };
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    @Override
    public void close() {
        cliente.shutdownNow();
    }

    public record ResultadoBusqueda(int codigo, String mensaje, Map<String, String> datos) {
    }

    public record ResultadoModificacion(int codigo, String mensaje) {
    }

    public record ResultadoBaja(int codigo, String mensaje) {
    }
}
