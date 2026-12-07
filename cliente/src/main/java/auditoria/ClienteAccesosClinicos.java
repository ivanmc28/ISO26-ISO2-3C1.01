package auditoria;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Cliente HTTP asíncrono para consultar y registrar accesos a datos clínicos (CU36).
 */
public class ClienteAccesosClinicos implements AutoCloseable {

    public record ResultadoOperacion(int estadoHttp, String mensaje) {
        public boolean esExito() {
            return estadoHttp == 200 || estadoHttp == 201;
        }
    }

    private final URI destino;
    private final String token;
    private final HttpClient cliente = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public ClienteAccesosClinicos(URI destino) {
        this(destino, "admin-demo");
    }

    public ClienteAccesosClinicos(URI destino, String token) {
        this.destino = Objects.requireNonNull(destino, "La URI de destino es obligatoria");
        this.token = token == null ? "" : token;
    }

    public CompletableFuture<ResultadoOperacion> consultarAccesos(
            String paciente,
            String usuario,
            String desde,
            String hasta) {
        Map<String, String> filtros = new LinkedHashMap<>();
        agregarSiPresente(filtros, "paciente", paciente);
        agregarSiPresente(filtros, "usuario", usuario);
        agregarSiPresente(filtros, "desde", desde);
        agregarSiPresente(filtros, "hasta", hasta);

        String consulta = filtros.isEmpty() ? "" : "?" + codificarMapa(filtros);
        HttpRequest peticion = basePeticion(URI.create(destino + consulta)).GET().build();
        return ejecutar(peticion);
    }

    public CompletableFuture<ResultadoOperacion> registrarAcceso(
            String paciente,
            String tipoDato,
            String motivo,
            boolean autorizado) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("paciente", texto(paciente));
        campos.put("tipoDato", texto(tipoDato));
        campos.put("motivo", texto(motivo));
        campos.put("autorizado", Boolean.toString(autorizado));

        HttpRequest peticion = basePeticion(destino)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(codificarMapa(campos), StandardCharsets.UTF_8))
                .build();
        return ejecutar(peticion);
    }

    private HttpRequest.Builder basePeticion(URI uri) {
        return HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token);
    }

    private CompletableFuture<ResultadoOperacion> ejecutar(HttpRequest peticion) {
        return cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(respuesta -> new ResultadoOperacion(
                        respuesta.statusCode(),
                        extraerMensaje(respuesta)));
    }

    private static String extraerMensaje(HttpResponse<String> respuesta) {
        return switch (respuesta.statusCode()) {
            case 200, 201, 400, 401, 403, 405, 413 -> respuesta.body();
            default -> "El servidor no respondió correctamente (HTTP " + respuesta.statusCode() + ")";
        };
    }

    private static void agregarSiPresente(Map<String, String> mapa, String clave, String valor) {
        if (valor != null && !valor.isBlank()) {
            mapa.put(clave, valor.strip());
        }
    }

    private static String codificarMapa(Map<String, String> campos) {
        return campos.entrySet().stream()
                .map(campo -> codificar(campo.getKey()) + "=" + codificar(campo.getValue()))
                .collect(Collectors.joining("&"));
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor;
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    @Override
    public void close() {
        cliente.close();
    }
}
