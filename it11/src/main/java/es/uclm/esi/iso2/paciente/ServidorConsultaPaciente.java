package es.uclm.esi.iso2.paciente;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.function.Function;

public final class ServidorConsultaPaciente {
    private ServidorConsultaPaciente() { }

    public static void registrar(HttpServer servidor, String ruta, Function<String, String> consulta) {
        servidor.createContext(ruta, intercambio -> {
            try (intercambio) {
                if (!ruta.equals(intercambio.getRequestURI().getPath())) {
                    responder(intercambio, 404, "Página no encontrada");
                } else if (!"GET".equals(intercambio.getRequestMethod())) {
                    intercambio.getResponseHeaders().set("Allow", "GET");
                    responder(intercambio, 405, "Método no permitido");
                } else if (intercambio.getRequestURI().getRawQuery() != null) {
                    responder(intercambio, 400, "Esta consulta no admite parámetros");
                } else {
                    consultar(intercambio, consulta);
                }
            }
        });
    }

    private static void consultar(HttpExchange intercambio, Function<String, String> consulta) throws IOException {
        String cabecera = intercambio.getRequestHeaders().getFirst("Authorization");
        try {
            if (cabecera == null || !cabecera.regionMatches(true, 0, "Bearer ", 0, 7)) {
                throw new AutenticacionException("Token ausente o formato no válido");
            }
            responder(intercambio, 200, consulta.apply(cabecera.substring(7).strip()));
        } catch (AutenticacionException error) {
            intercambio.getResponseHeaders().set("WWW-Authenticate", "Bearer");
            responder(intercambio, 401, error.getMessage());
        } catch (AccesoDenegadoException error) {
            responder(intercambio, 403, error.getMessage());
        }
    }

    private static void responder(HttpExchange intercambio, int codigo, String mensaje) throws IOException {
        byte[] cuerpo = mensaje.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        intercambio.getResponseHeaders().set("Cache-Control", "no-store");
        intercambio.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        intercambio.sendResponseHeaders(codigo, cuerpo.length);
        intercambio.getResponseBody().write(cuerpo);
    }
}
