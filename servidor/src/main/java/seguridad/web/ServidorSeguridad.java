package seguridad.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import seguridad.GestionRolesPermisos;

public final class ServidorSeguridad {
    private static final int MAX_BYTES_FORMULARIO = 4096;
    private static final String RUTA = "/roles";
    private static final String MARCADOR_RESULTADO = "<!-- resultado de la operacion -->";

    private ServidorSeguridad() {
    }

    public static void main(String[] args) throws IOException {
        HttpServer servidor = iniciar(8081, new GestionRolesPermisos());
        System.out.println("Gestión de roles: http://127.0.0.1:" + servidor.getAddress().getPort() + RUTA);
    }

    static HttpServer iniciar(int puerto, GestionRolesPermisos gestion) throws IOException {
        String formulario = cargarFormulario();
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext(RUTA, intercambio -> atender(intercambio, formulario, gestion));
        servidor.start();
        return servidor;
    }

    private static String cargarFormulario() throws IOException {
        try (var recurso = ServidorSeguridad.class.getResourceAsStream("/seguridad/roles-permisos.html")) {
            if (recurso != null) {
                return new String(recurso.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
        Path rutaDesdeModulo = Path.of("..", "cliente", "src", "main", "resources", "seguridad", "roles-permisos.html");
        if (Files.exists(rutaDesdeModulo)) {
            return Files.readString(rutaDesdeModulo, StandardCharsets.UTF_8);
        }
        Path rutaDesdeRaiz = Path.of("cliente", "src", "main", "resources", "seguridad", "roles-permisos.html");
        if (Files.exists(rutaDesdeRaiz)) {
            return Files.readString(rutaDesdeRaiz, StandardCharsets.UTF_8);
        }
        throw new IllegalStateException("Falta el formulario de roles");
    }

    private static void atender(HttpExchange intercambio, String formulario, GestionRolesPermisos gestion)
            throws IOException {
        try (intercambio) {
            if (!RUTA.equals(intercambio.getRequestURI().getPath())) {
                responder(intercambio, 404, formulario, "Página no encontrada");
                return;
            }
            switch (intercambio.getRequestMethod()) {
                case "GET" -> responder(intercambio, 200, formulario, "");
                case "POST" -> procesarPeticion(intercambio, formulario, gestion);
                default -> {
                    intercambio.getResponseHeaders().set("Allow", "GET, POST");
                    responder(intercambio, 405, formulario, "Método no permitido");
                }
            }
        }
    }

    private static void procesarPeticion(HttpExchange intercambio, String formulario, GestionRolesPermisos gestion)
            throws IOException {
        byte[] cuerpo = intercambio.getRequestBody().readNBytes(MAX_BYTES_FORMULARIO + 1);
        if (cuerpo.length > MAX_BYTES_FORMULARIO) {
            responder(intercambio, 413, formulario, "El formulario supera el tamaño permitido");
            return;
        }
        try {
            Map<String, String> campos = leerCampos(new String(cuerpo, StandardCharsets.UTF_8));
            String accion = campos.get("accion");
            if ("guardarRol".equals(accion)) {
                Set<String> permisos = parsearPermisos(campos.get("permisos"));
                gestion.guardarRol(campos.get("rol"), permisos);
                responder(intercambio, 201, formulario, "Rol guardado correctamente");
            } else if ("asignarRol".equals(accion)) {
                gestion.asignarRolAUsuario(campos.get("usuario"), campos.get("rolAsignado"));
                responder(intercambio, 201, formulario, "Rol asignado al usuario correctamente");
            } else {
                responder(intercambio, 400, formulario, "Acción no válida");
            }
        } catch (IllegalArgumentException excepcion) {
            responder(intercambio, 400, formulario, excepcion.getMessage());
        } catch (IllegalStateException excepcion) {
            responder(intercambio, 409, formulario, excepcion.getMessage());
        }
    }

    private static Set<String> parsearPermisos(String textoPermisos) {
        if (textoPermisos == null || textoPermisos.isBlank()) {
            return Set.of();
        }
        return new HashSet<>(Arrays.asList(textoPermisos.split(",")));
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

    private static void responder(HttpExchange intercambio, int estado, String formulario, String mensaje)
            throws IOException {
        String mensajeSeguro = mensaje.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        byte[] html = formulario.replace(MARCADOR_RESULTADO, mensajeSeguro).getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        intercambio.sendResponseHeaders(estado, html.length);
        intercambio.getResponseBody().write(html);
    }
}