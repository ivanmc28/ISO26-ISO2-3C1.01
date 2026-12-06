package configuracion;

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
 * Cliente HTTP asíncrono para configurar y consultar los parámetros del sistema (CU33).
 */
public class ClienteConfiguracion implements AutoCloseable {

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

    public ClienteConfiguracion(URI destino) {
        this(destino, "admin-demo");
    }

    public ClienteConfiguracion(URI destino, String token) {
        this.destino = Objects.requireNonNull(destino, "La URI de destino es obligatoria");
        this.token = token == null ? "" : token;
    }

    public CompletableFuture<ResultadoOperacion> guardarTipoPrueba(
            String codigo,
            String modalidad,
            String equipoSala,
            String duracionMinutos,
            String preparacionPrevia,
            boolean requiereContraste,
            boolean requiereConsentimiento,
            boolean permiteSeguimiento) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("categoria", "TIPO_PRUEBA");
        campos.put("codigo", texto(codigo));
        campos.put("modalidad", texto(modalidad));
        campos.put("equipoSala", texto(equipoSala));
        campos.put("duracionMinutos", texto(duracionMinutos));
        campos.put("preparacionPrevia", texto(preparacionPrevia));
        campos.put("requiereContraste", Boolean.toString(requiereContraste));
        campos.put("requiereConsentimiento", Boolean.toString(requiereConsentimiento));
        campos.put("permiteSeguimiento", Boolean.toString(permiteSeguimiento));
        return enviarFormulario(campos);
    }

    public CompletableFuture<ResultadoOperacion> guardarProtocolo(
            String codigo,
            String nombre,
            String modalidad,
            String pasos,
            boolean requiereAyuno) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("categoria", "PROTOCOLO");
        campos.put("codigo", texto(codigo));
        campos.put("nombre", texto(nombre));
        campos.put("modalidad", texto(modalidad));
        campos.put("pasos", texto(pasos));
        campos.put("requiereAyuno", Boolean.toString(requiereAyuno));
        return enviarFormulario(campos);
    }

    public CompletableFuture<ResultadoOperacion> guardarHorario(
            String codigo,
            String diaSemana,
            String horaInicio,
            String horaFin,
            String capacidadPorFranja) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("categoria", "HORARIO");
        campos.put("codigo", texto(codigo));
        campos.put("diaSemana", texto(diaSemana));
        campos.put("horaInicio", texto(horaInicio));
        campos.put("horaFin", texto(horaFin));
        campos.put("capacidadPorFranja", texto(capacidadPorFranja));
        return enviarFormulario(campos);
    }

    public CompletableFuture<ResultadoOperacion> guardarPoliticaCitacion(
            String codigo,
            String antelacionMinimaHoras,
            String antelacionMaximaDias,
            String maxReprogramaciones,
            boolean permiteAutocancelacion) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("categoria", "POLITICA_CITACION");
        campos.put("codigo", texto(codigo));
        campos.put("antelacionMinimaHoras", texto(antelacionMinimaHoras));
        campos.put("antelacionMaximaDias", texto(antelacionMaximaDias));
        campos.put("maxReprogramaciones", texto(maxReprogramaciones));
        campos.put("permiteAutocancelacion", Boolean.toString(permiteAutocancelacion));
        return enviarFormulario(campos);
    }

    public CompletableFuture<ResultadoOperacion> guardarPrioridad(
            String codigo,
            String nivel,
            String plazoMaximoDias,
            String descripcion) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("categoria", "PRIORIDAD");
        campos.put("codigo", texto(codigo));
        campos.put("nivel", texto(nivel));
        campos.put("plazoMaximoDias", texto(plazoMaximoDias));
        campos.put("descripcion", texto(descripcion));
        return enviarFormulario(campos);
    }

    public CompletableFuture<ResultadoOperacion> consultarParametros() {
        return enviarGet(destino);
    }

    public CompletableFuture<ResultadoOperacion> consultarHistorial() {
        return enviarGet(URI.create(destino + "/historial"));
    }

    private CompletableFuture<ResultadoOperacion> enviarFormulario(Map<String, String> campos) {
        String cuerpo = campos.entrySet().stream()
                .map(campo -> codificar(campo.getKey()) + "=" + codificar(campo.getValue()))
                .collect(Collectors.joining("&"));
        HttpRequest peticion = basePeticion(destino)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8))
                .build();
        return ejecutar(peticion);
    }

    private CompletableFuture<ResultadoOperacion> enviarGet(URI uri) {
        return ejecutar(basePeticion(uri).GET().build());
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
            case 200, 201, 400, 401, 403, 404, 413 -> respuesta.body();
            default -> "El servidor no respondió correctamente (HTTP " + respuesta.statusCode() + ")";
        };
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
