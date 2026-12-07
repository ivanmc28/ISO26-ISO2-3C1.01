package auditoria;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Servidor HTTP de solo inserción para registrar y auditar los accesos a datos clínicos (CU36).
 */
public final class ServidorAccesosClinicos {

    private static final int MAX_BYTES = 4096;
    private static final String RUTA = "/accesos-clinicos";

    private final AuditoriaAccesosClinicos servicio;
    private final ServicioSso sso;

    private ServidorAccesosClinicos(AuditoriaAccesosClinicos servicio, ServicioSso sso) {
        this.servicio = Objects.requireNonNull(servicio, "El servicio de auditoría es obligatorio");
        this.sso = Objects.requireNonNull(sso, "El servicio SSO es obligatorio");
    }

    public static void main(String[] args) throws IOException {
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("admin-demo", new UsuarioAutenticado("admin-01", "Administrador", Rol.ADMINISTRADOR));
        sso.registrar("medico-demo", new UsuarioAutenticado("med-01", "Médico", Rol.MEDICO));
        HttpServer servidor = iniciar(8084, new ServicioAuditoriaAccesos(), sso);
        System.out.println("Auditoría de accesos clínicos: http://127.0.0.1:"
                + servidor.getAddress().getPort() + RUTA);
    }

    public static HttpServer iniciar(int puerto, AuditoriaAccesosClinicos servicio, ServicioSso sso)
            throws IOException {
        ServidorAccesosClinicos controlador = new ServidorAccesosClinicos(servicio, sso);
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext(RUTA, controlador::atender);
        servidor.start();
        return servidor;
    }

    private void atender(HttpExchange intercambio) throws IOException {
        try (intercambio) {
            try {
                if (!RUTA.equals(intercambio.getRequestURI().getPath())) {
                    responder(intercambio, 404, "Ruta no encontrada");
                    return;
                }
                switch (intercambio.getRequestMethod()) {
                    case "GET" -> {
                        exigirAdministrador(intercambio);
                        procesarConsulta(intercambio);
                    }
                    case "POST" -> {
                        UsuarioAutenticado usuario = autenticar(intercambio);
                        procesarRegistro(intercambio, usuario.id());
                    }
                    default -> {
                        intercambio.getResponseHeaders().set("Allow", "GET, POST");
                        responder(intercambio, 405,
                                "Operación no permitida: los registros de acceso clínico no se pueden borrar ni modificar");
                    }
                }
            } catch (AutenticacionException error) {
                intercambio.getResponseHeaders().set("WWW-Authenticate", "Bearer");
                responder(intercambio, 401, error.getMessage());
            } catch (AccesoAdministradorException error) {
                responder(intercambio, 403, error.getMessage());
            } catch (IllegalArgumentException | DateTimeParseException error) {
                responder(intercambio, 400, error.getMessage());
            }
        }
    }

    private void procesarRegistro(HttpExchange intercambio, String idUsuario) throws IOException {
        byte[] cuerpo = intercambio.getRequestBody().readNBytes(MAX_BYTES + 1);
        if (cuerpo.length > MAX_BYTES) {
            responder(intercambio, 413, "Petición demasiado grande");
            return;
        }
        Map<String, String> campos = parsearParametros(new String(cuerpo, StandardCharsets.UTF_8));
        boolean autorizado = leerBooleano(campos.get("autorizado"), true);
        RegistroAccesoClinico creado = servicio.registrarAcceso(
                idUsuario,
                campos.get("paciente"),
                campos.get("tipoDato"),
                campos.get("motivo"),
                autorizado);
        responder(intercambio, 201, formatearRegistro(creado));
    }

    private void procesarConsulta(HttpExchange intercambio) throws IOException {
        Map<String, String> filtros = parsearParametros(intercambio.getRequestURI().getRawQuery());
        String paciente = filtros.get("paciente");
        String usuario = filtros.get("usuario");
        Instant desde = leerInstante(filtros.get("desde"));
        Instant hasta = leerInstante(filtros.get("hasta"));

        List<RegistroAccesoClinico> resultados = servicio.consultar(paciente, usuario, desde, hasta);
        if (resultados.isEmpty()) {
            responder(intercambio, 200, "Sin registros de acceso");
            return;
        }
        String salida = resultados.stream()
                .map(ServidorAccesosClinicos::formatearRegistro)
                .collect(Collectors.joining("\n"));
        responder(intercambio, 200, salida);
    }

    private UsuarioAutenticado autenticar(HttpExchange intercambio) {
        String cabecera = intercambio.getRequestHeaders().getFirst("Authorization");
        if (cabecera == null || !cabecera.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new AutenticacionException("Token ausente o formato no válido");
        }
        return sso.autenticar(cabecera.substring(7).strip());
    }

    private void exigirAdministrador(HttpExchange intercambio) {
        UsuarioAutenticado usuario = autenticar(intercambio);
        if (usuario.rol() != Rol.ADMINISTRADOR) {
            throw new AccesoAdministradorException(
                    "Solo el administrador puede auditar los accesos a datos clínicos");
        }
    }

    private static Instant leerInstante(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(texto.strip());
        } catch (DateTimeParseException error) {
            throw new IllegalArgumentException(
                    "Los parámetros de fecha deben tener formato ISO-8601 (ej. 2026-12-07T10:00:00Z)", error);
        }
    }

    private static boolean leerBooleano(String texto, boolean porDefecto) {
        if (texto == null || texto.isBlank()) {
            return porDefecto;
        }
        String normalizado = texto.strip().toLowerCase(Locale.ROOT);
        if ("true".equals(normalizado)) {
            return true;
        }
        if ("false".equals(normalizado)) {
            return false;
        }
        throw new IllegalArgumentException("El campo autorizado debe ser true o false");
    }

    private static String formatearRegistro(RegistroAccesoClinico registro) {
        return "#" + registro.id()
                + " | " + registro.fechaHora()
                + " | usuario=" + registro.idUsuario()
                + " | paciente=" + registro.idPaciente()
                + " | dato=" + registro.tipoDatoClinico()
                + " | autorizado=" + registro.autorizado()
                + " | motivo=" + registro.motivoAcceso();
    }

    private static Map<String, String> parsearParametros(String cadena) {
        Map<String, String> mapa = new HashMap<>();
        if (cadena == null || cadena.isBlank()) {
            return mapa;
        }
        for (String par : cadena.split("&")) {
            String[] claveValor = par.split("=", 2);
            if (claveValor.length != 2) {
                continue;
            }
            try {
                String clave = URLDecoder.decode(claveValor[0], StandardCharsets.UTF_8);
                String valor = URLDecoder.decode(claveValor[1], StandardCharsets.UTF_8);
                mapa.put(clave, valor);
            } catch (IllegalArgumentException error) {
                throw new IllegalArgumentException("La petición contiene datos mal codificados", error);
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

    private static final class AccesoAdministradorException extends RuntimeException {
        private AccesoAdministradorException(String mensaje) {
            super(mensaje);
        }
    }
}
