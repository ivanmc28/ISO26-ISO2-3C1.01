package pacientes.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import pacientes.AltaPaciente;
import pacientes.Paciente;

public final class ServidorAdmision {
    private static final int MAX_BYTES_FORMULARIO = 4096;
    private static final String RUTA = "/pacientes";

    private ServidorAdmision() {
    }

    public static void main(String[] args) throws IOException {
        HttpServer servidor = iniciar(8080, new AltaPaciente());
        System.out.println("Servicio de alta: http://127.0.0.1:" + servidor.getAddress().getPort() + RUTA);
    }

    static HttpServer iniciar(int puerto, AltaPaciente altaPaciente) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext(RUTA, intercambio -> atender(intercambio, altaPaciente));
        servidor.start();
        return servidor;
    }

    private static void atender(HttpExchange intercambio, AltaPaciente altaPaciente)
            throws IOException {
        try (intercambio) {
            if (!RUTA.equals(intercambio.getRequestURI().getPath())) {
                responder(intercambio, 404, "Página no encontrada");
                return;
            }
            switch (intercambio.getRequestMethod()) {
                case "POST" -> procesarAlta(intercambio, altaPaciente);
                default -> {
                    intercambio.getResponseHeaders().set("Allow", "POST");
                    responder(intercambio, 405, "Método no permitido");
                }
            }
        }
    }

    private static void procesarAlta(HttpExchange intercambio, AltaPaciente altaPaciente)
            throws IOException {
        byte[] cuerpo = intercambio.getRequestBody().readNBytes(MAX_BYTES_FORMULARIO + 1);
        if (cuerpo.length > MAX_BYTES_FORMULARIO) {
            responder(intercambio, 413, "El formulario supera el tamaño permitido");
            return;
        }
        try {
            Map<String, String> campos = leerCampos(new String(cuerpo, StandardCharsets.UTF_8));
            altaPaciente.darDeAlta(new Paciente(campos.get("dni"), campos.get("nombre"),
                    campos.get("apellido"), leerEdad(campos.get("edad")), campos.get("telefono")));
        } catch (IllegalArgumentException excepcion) {
            responder(intercambio, 400, excepcion.getMessage());
            return;
        } catch (IllegalStateException excepcion) {
            responder(intercambio, 409, excepcion.getMessage());
            return;
        }
        responder(intercambio, 201, "Paciente dado de alta correctamente");
    }

    private static Map<String, String> leerCampos(String cuerpo) {
        Map<String, String> campos = new HashMap<>();
        for (String campo : cuerpo.split("&")) {
            String[] par = campo.split("=", 2);
            if (par.length != 2) {
                continue;
            }
            try {
                String nombre = URLDecoder.decode(par[0], StandardCharsets.UTF_8);
                String valor = URLDecoder.decode(par[1], StandardCharsets.UTF_8);
                campos.put(nombre, valor);
            } catch (IllegalArgumentException excepcion) {
                throw new IllegalArgumentException("El formulario contiene datos mal codificados", excepcion);
            }
        }
        return campos;
    }

    private static Integer leerEdad(String edad) {
        if (edad == null || edad.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(edad.strip());
        } catch (NumberFormatException excepcion) {
            throw new IllegalArgumentException("La edad debe ser un número entero", excepcion);
        }
    }

    private static void responder(HttpExchange intercambio, int estado, String mensaje) throws IOException {
        byte[] cuerpo = mensaje.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        intercambio.sendResponseHeaders(estado, cuerpo.length);
        intercambio.getResponseBody().write(cuerpo);
    }
}
