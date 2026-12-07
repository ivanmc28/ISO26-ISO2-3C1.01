package auditoria;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class ServidorAuditoria {

    private static final int MAX_BYTES = 4096;
    private static final String RUTA = "/auditoria";

    private ServidorAuditoria() {
    }

    public static void main(String[] args) throws IOException {
        HttpServer servidor = iniciar(8083, new ServicioAuditoria());
        System.out.println("Servicio de auditoría: http://127.0.0.1:" + servidor.getAddress().getPort() + RUTA);
    }

    public static HttpServer iniciar(int puerto, ServicioAuditoria servicio) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext(RUTA, intercambio -> atender(intercambio, servicio));
        servidor.start();
        return servidor;
    }

    private static void atender(HttpExchange intercambio, ServicioAuditoria servicio) throws IOException {
        try (intercambio) {
            if (!RUTA.equals(intercambio.getRequestURI().getPath())) {
                responder(intercambio, 404, "Ruta no encontrada");
                return;
            }
            switch (intercambio.getRequestMethod()) {
                case "GET" -> procesarConsulta(intercambio, servicio);
                case "POST" -> procesarRegistro(intercambio, servicio);
                default -> {
                    intercambio.getResponseHeaders().set("Allow", "GET, POST");
                    responder(intercambio, 405, "Operación no permitida: el registro de auditoría es inmutable");
                }
            }
        }
    }

    private static void procesarRegistro(HttpExchange intercambio, ServicioAuditoria servicio) throws IOException {
        byte[] cuerpo = intercambio.getRequestBody().readNBytes(MAX_BYTES + 1);
        if (cuerpo.length > MAX_BYTES) {
            responder(intercambio, 413, "Petición demasiado grande");
            return;
        }
        try {
            Map<String, String> campos = parsearParametros(new String(cuerpo, StandardCharsets.UTF_8));
            String usuario = campos.get("usuario");
            String accion = campos.get("accion");
            String fechaTexto = campos.get("fechaHora");

            RegistroActividad creado = (fechaTexto == null || fechaTexto.isBlank())
                    ? servicio.registrar(usuario, accion)
                    : servicio.registrar(usuario, accion, LocalDateTime.parse(fechaTexto.strip()));

            responder(intercambio, 201, formatearRegistro(creado));
        } catch (IllegalArgumentException | DateTimeParseException ex) {
            responder(intercambio, 400, ex.getMessage());
        }
    }

    private static void procesarConsulta(HttpExchange intercambio, ServicioAuditoria servicio) throws IOException {
        try {
            Map<String, String> filtros = parsearParametros(intercambio.getRequestURI().getRawQuery());
            String usuario = filtros.get("usuario");
            String accion = filtros.get("accion");
            String fechaTexto = filtros.get("fecha");
            LocalDate fecha = (fechaTexto == null || fechaTexto.isBlank()) ? null : LocalDate.parse(fechaTexto.strip());

            List<RegistroActividad> resultados = servicio.consultar(usuario, accion, fecha);
            if (resultados.isEmpty()) {
                responder(intercambio, 200, "Sin registros");
                return;
            }
            String salida = resultados.stream()
                    .map(ServidorAuditoria::formatearRegistro)
                    .collect(Collectors.joining("\n"));
            responder(intercambio, 200, salida);
        } catch (IllegalArgumentException | DateTimeParseException ex) {
            responder(intercambio, 400, "Parámetros de consulta no válidos");
        }
    }

    private static String formatearRegistro(RegistroActividad registro) {
        return registro.fechaHora() + " | " + registro.usuario() + " | " + registro.accion();
    }

    private static Map<String, String> parsearParametros(String cadena) {
        Map<String, String> mapa = new HashMap<>();
        if (cadena == null || cadena.isBlank()) {
            return mapa;
        }
        for (String par : cadena.split("&")) {
            String[] claveValor = par.split("=", 2);
            if (claveValor.length == 2) {
                String clave = URLDecoder.decode(claveValor[0], StandardCharsets.UTF_8);
                String valor = URLDecoder.decode(claveValor[1], StandardCharsets.UTF_8);
                mapa.put(clave, valor);
            }
        }
        return mapa;
    }

    private static void responder(HttpExchange intercambio, int estado, String texto) throws IOException {
        byte[] bytes = texto.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        intercambio.sendResponseHeaders(estado, bytes.length);
        intercambio.getResponseBody().write(bytes);
    }
}