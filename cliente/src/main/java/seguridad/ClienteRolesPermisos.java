package seguridad;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class ClienteRolesPermisos implements AutoCloseable {

    public record ResultadoOperacion(int estadoHttp, String mensaje) {
        public boolean esExito() {
            return estadoHttp == 201;
        }
    }

    private static final Pattern PATRON_MENSAJE = Pattern.compile("<p[^>]*id=\"resultado\"[^>]*>(.*?)</p>", Pattern.DOTALL);
    private final URI destino;
    private final HttpClient cliente = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public ClienteRolesPermisos(URI destino) {
        this.destino = destino;
    }

    public CompletableFuture<ResultadoOperacion> guardarRol(String rol, String permisos) {
        return enviarFormulario(Map.of(
                "accion", "guardarRol",
                "rol", rol == null ? "" : rol,
                "permisos", permisos == null ? "" : permisos
        ));
    }

    public CompletableFuture<ResultadoOperacion> asignarRol(String usuario, String rolAsignado) {
        return enviarFormulario(Map.of(
                "accion", "asignarRol",
                "usuario", usuario == null ? "" : usuario,
                "rolAsignado", rolAsignado == null ? "" : rolAsignado
        ));
    }

    private CompletableFuture<ResultadoOperacion> enviarFormulario(Map<String, String> campos) {
        String cuerpo = campos.entrySet().stream()
                .map(campo -> codificar(campo.getKey()) + "=" + codificar(campo.getValue()))
                .collect(Collectors.joining("&"));

        HttpRequest peticion = HttpRequest.newBuilder(destino)
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8))
                .build();

        return cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(respuesta -> switch (respuesta.statusCode()) {
                    case 201, 400, 409, 413 -> new ResultadoOperacion(
                            respuesta.statusCode(),
                            extraerMensaje(respuesta.body(), respuesta.statusCode())
                    );
                    default -> new ResultadoOperacion(
                            respuesta.statusCode(),
                            "El servidor no respondió correctamente (HTTP " + respuesta.statusCode() + ")"
                    );
                });
    }

    private static String extraerMensaje(String html, int estado) {
        Matcher matcher = PATRON_MENSAJE.matcher(html);
        if (matcher.find() && !matcher.group(1).isBlank()) {
            return matcher.group(1).strip();
        }
        return switch (estado) {
            case 201 -> "Operación realizada correctamente";
            case 400 -> "Datos obligatorios ausentes o no válidos";
            case 409 -> "El rol especificado no existe";
            default -> "Error en la operación";
        };
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    @Override
    public void close() {
        cliente.close();
    }
}