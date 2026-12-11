package informes;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Cliente HTTP de la consulta de informes e imágenes de CU16 ({@code GET /informes}). */
public class ClienteInformes implements AutoCloseable {

    /** Informe finalizado de una prueba con sus imágenes («modalidad · referencia»). */
    public record Informe(long solicitud, String finalizador, String fecha, String contenido,
            List<String> imagenes) {
        public Informe {
            imagenes = List.copyOf(imagenes);
        }

        /** Texto con el que aparece el informe en la lista de la pantalla. */
        @Override
        public String toString() {
            return "Prueba " + solicitud + " · finalizado por " + finalizador + " · " + fecha + " · "
                    + (imagenes.size() == 1 ? "1 imagen" : imagenes.size() + " imágenes");
        }
    }

    public record Informes(int codigo, String mensaje, List<Informe> informes) {
    }

    private final URI destino;
    private final String token;
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ClienteInformes(URI destino, String token) {
        this.destino = destino;
        this.token = token;
    }

    /** Consulta los informes finalizados, con sus imágenes, del paciente indicado. */
    public CompletableFuture<Informes> consultarPaciente(String dni) {
        URI consulta = URI.create(destino + "?paciente=" + URLEncoder.encode(dni, StandardCharsets.UTF_8));
        HttpRequest peticion = HttpRequest.newBuilder(consulta).timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token).GET().build();
        return cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(r -> {
                    if (r.statusCode() != 200) {
                        return new Informes(r.statusCode(), r.body(), List.of());
                    }
                    List<Informe> informes = r.body().lines().filter(linea -> !linea.isBlank())
                            .map(ClienteInformes::interpretar).toList();
                    String mensaje = informes.isEmpty() ? "El paciente no tiene informes finalizados"
                            : "Informes: " + informes.size();
                    return new Informes(200, mensaje, informes);
                });
    }

    static Informe interpretar(String linea) {
        long solicitud = 0;
        String finalizador = "";
        String fecha = "";
        String contenido = "";
        List<String> imagenes = new ArrayList<>();
        for (String campo : linea.split("&")) {
            String[] par = campo.split("=", 2);
            if (par.length < 2) {
                continue;
            }
            String valor = URLDecoder.decode(par[1], StandardCharsets.UTF_8);
            switch (par[0]) {
                case "solicitud" -> solicitud = Long.parseLong(valor);
                case "finalizador" -> finalizador = valor;
                case "fecha" -> fecha = valor;
                case "contenido" -> contenido = valor;
                case "imagen" -> imagenes.add(valor.replaceFirst(" ", " · "));
                default -> {
                    // Campos que la pantalla no muestra, como el autor del borrador.
                }
            }
        }
        return new Informe(solicitud, finalizador, fecha, contenido, imagenes);
    }

    @Override
    public void close() {
        cliente.close();
    }
}
