package es.uclm.esi.iso2.opiniones;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

/** POST /opiniones con tipo=incidencia|encuesta, texto y, en las encuestas, puntuacion. */
public final class ServidorOpiniones {
    private final RegistroOpiniones registro;
    private final ServicioSso sso;

    private ServidorOpiniones(RegistroOpiniones registro, ServicioSso sso) {
        this.registro = registro;
        this.sso = sso;
    }

    public static void main(String[] args) throws IOException {
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("paciente-demo", new UsuarioAutenticado("12345678Z", "Paciente", Rol.PACIENTE));
        HttpServer servidor = iniciar(8091, new RegistroOpiniones(Clock.systemDefaultZone()), sso);
        System.out.println("Opiniones: http://127.0.0.1:" + servidor.getAddress().getPort() + "/opiniones");
    }

    static HttpServer iniciar(int puerto, RegistroOpiniones registro, ServicioSso sso) throws IOException {
        ServidorOpiniones web = new ServidorOpiniones(registro, sso);
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext("/opiniones", web::atender);
        servidor.start();
        return servidor;
    }

    private void atender(HttpExchange peticion) throws IOException {
        try (peticion) {
            try {
                if (!"/opiniones".equals(peticion.getRequestURI().getPath())) {
                    responder(peticion, 404, "Página no encontrada");
                } else if (!"POST".equals(peticion.getRequestMethod())) {
                    peticion.getResponseHeaders().set("Allow", "POST");
                    responder(peticion, 405, "Método no permitido");
                } else {
                    responder(peticion, 201, registrar(peticion));
                }
            } catch (AutenticacionException e) {
                responder(peticion, 401, e.getMessage());
            } catch (AccesoDenegadoException e) {
                responder(peticion, 403, e.getMessage());
            } catch (IllegalArgumentException e) {
                responder(peticion, 400, e.getMessage());
            }
        }
    }

    private String registrar(HttpExchange peticion) throws IOException {
        String cabecera = peticion.getRequestHeaders().getFirst("Authorization");
        if (cabecera == null || !cabecera.startsWith("Bearer ")) {
            throw new AutenticacionException("Token ausente o formato no válido");
        }
        UsuarioAutenticado usuario = sso.autenticar(cabecera.substring(7).strip());
        Map<String, String> campos = new HashMap<>();
        String formulario = new String(peticion.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        for (String campo : formulario.split("&")) {
            String[] par = campo.split("=", 2);
            if (par.length == 2) {
                campos.put(par[0], URLDecoder.decode(par[1], StandardCharsets.UTF_8));
            }
        }
        switch (campos.getOrDefault("tipo", "")) {
            case "incidencia" -> {
                return "Incidencia registrada con el número "
                        + registro.comunicarIncidencia(usuario, campos.get("texto")).id();
            }
            case "encuesta" -> {
                int puntuacion;
                try {
                    puntuacion = Integer.parseInt(campos.getOrDefault("puntuacion", ""));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Elija una puntuación de 1 a 5");
                }
                registro.responderEncuesta(usuario, puntuacion, campos.get("texto"));
                return "Encuesta registrada. Gracias";
            }
            default -> throw new IllegalArgumentException("El tipo de envío no es válido");
        }
    }

    private static void responder(HttpExchange peticion, int estado, String texto) throws IOException {
        byte[] cuerpo = texto.getBytes(StandardCharsets.UTF_8);
        peticion.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        peticion.sendResponseHeaders(estado, cuerpo.length);
        peticion.getResponseBody().write(cuerpo);
    }
}
