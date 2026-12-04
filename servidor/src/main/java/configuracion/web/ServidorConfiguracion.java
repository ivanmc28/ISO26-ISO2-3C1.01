package configuracion.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import configuracion.CambioParametro;
import configuracion.CategoriaParametro;
import configuracion.GestorParametrosSistema;
import configuracion.Horario;
import configuracion.InstantaneaParametros;
import configuracion.PoliticaCitacion;
import configuracion.PrioridadParametro;
import configuracion.Protocolo;
import configuracion.ServicioConfiguracion;
import configuracion.TipoPrueba;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Servidor HTTP para la configuración de parámetros del sistema (CU33) con control SSO de administrador.
 */
public final class ServidorConfiguracion {

    private static final int MAX_BYTES_FORMULARIO = 4096;
    private static final String RUTA = "/parametros";
    private static final String RUTA_HISTORIAL = RUTA + "/historial";

    private final ServicioConfiguracion servicio;
    private final ServicioSso sso;

    private ServidorConfiguracion(ServicioConfiguracion servicio, ServicioSso sso) {
        this.servicio = Objects.requireNonNull(servicio, "El servicio de configuración es obligatorio");
        this.sso = Objects.requireNonNull(sso, "El servicio SSO es obligatorio");
    }

    public static void main(String[] args) throws IOException {
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("admin-demo", new UsuarioAutenticado("admin-01", "Administrador", Rol.ADMINISTRADOR));
        HttpServer servidor = iniciar(8082, new GestorParametrosSistema(), sso);
        System.out.println("Configuración del sistema: http://127.0.0.1:" + servidor.getAddress().getPort() + RUTA);
    }

    public static HttpServer iniciar(int puerto, ServicioConfiguracion servicio, ServicioSso sso)
            throws IOException {
        ServidorConfiguracion controlador = new ServidorConfiguracion(servicio, sso);
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext(RUTA, controlador::atender);
        servidor.start();
        return servidor;
    }

    private void atender(HttpExchange intercambio) throws IOException {
        try (intercambio) {
            try {
                String ruta = intercambio.getRequestURI().getPath();
                if (RUTA_HISTORIAL.equals(ruta)) {
                    atenderHistorial(intercambio);
                    return;
                }
                if (!RUTA.equals(ruta)) {
                    responder(intercambio, 404, "Ruta no encontrada");
                    return;
                }
                switch (intercambio.getRequestMethod()) {
                    case "GET" -> {
                        exigirAdministrador(intercambio);
                        atenderConsulta(intercambio);
                    }
                    case "POST" -> {
                        UsuarioAutenticado admin = exigirAdministrador(intercambio);
                        atenderGuardado(intercambio, admin.id());
                    }
                    default -> {
                        intercambio.getResponseHeaders().set("Allow", "GET, POST");
                        responder(intercambio, 405, "Método no permitido");
                    }
                }
            } catch (AutenticacionException error) {
                intercambio.getResponseHeaders().set("WWW-Authenticate", "Bearer");
                responder(intercambio, 401, error.getMessage());
            } catch (AccesoAdministradorException error) {
                responder(intercambio, 403, error.getMessage());
            } catch (IllegalArgumentException error) {
                responder(intercambio, 400, error.getMessage());
            }
        }
    }

    private void atenderHistorial(HttpExchange intercambio) throws IOException {
        if (!"GET".equals(intercambio.getRequestMethod())) {
            intercambio.getResponseHeaders().set("Allow", "GET");
            responder(intercambio, 405, "Método no permitido");
            return;
        }
        exigirAdministrador(intercambio);
        List<CambioParametro> cambios = servicio.consultarHistorialCambios();
        if (cambios.isEmpty()) {
            responder(intercambio, 200, "Sin cambios registrados");
            return;
        }
        String texto = cambios.stream()
                .map(c -> "v" + c.version()
                        + " | " + c.fechaHora()
                        + " | " + c.idUsuario()
                        + " | " + c.categoria()
                        + " | " + c.clave()
                        + " | " + (c.valorAnterior() == null ? "(nuevo)" : c.valorAnterior())
                        + " -> " + c.valorNuevo())
                .collect(Collectors.joining("\n"));
        responder(intercambio, 200, texto);
    }

    private void atenderConsulta(HttpExchange intercambio) throws IOException {
        Map<String, String> filtros = leerCampos(intercambio.getRequestURI().getRawQuery());
        String categoriaFiltro = filtros.get("categoria");
        CategoriaParametro categoria = (categoriaFiltro == null || categoriaFiltro.isBlank())
                ? null
                : parsearCategoria(categoriaFiltro);

        InstantaneaParametros instantanea = servicio.obtenerInstantaneaActual();
        List<String> lineas = new ArrayList<>();
        lineas.add("Versión vigente: " + instantanea.version());
        if (categoria == null || categoria == CategoriaParametro.TIPO_PRUEBA) {
            instantanea.tiposPrueba().forEach((k, v) -> lineas.add("TIPO_PRUEBA | " + k + " | " + v.resumen()));
        }
        if (categoria == null || categoria == CategoriaParametro.PROTOCOLO) {
            instantanea.protocolos().forEach((k, v) -> lineas.add("PROTOCOLO | " + k + " | " + v.resumen()));
        }
        if (categoria == null || categoria == CategoriaParametro.HORARIO) {
            instantanea.horarios().forEach((k, v) -> lineas.add("HORARIO | " + k + " | " + v.resumen()));
        }
        if (categoria == null || categoria == CategoriaParametro.POLITICA_CITACION) {
            instantanea.politicasCitacion().forEach((k, v) -> lineas.add("POLITICA_CITACION | " + k + " | " + v.resumen()));
        }
        if (categoria == null || categoria == CategoriaParametro.PRIORIDAD) {
            instantanea.prioridades().forEach((k, v) -> lineas.add("PRIORIDAD | " + k + " | " + v.resumen()));
        }
        responder(intercambio, 200, String.join("\n", lineas));
    }

    private void atenderGuardado(HttpExchange intercambio, String idUsuario) throws IOException {
        byte[] cuerpo = intercambio.getRequestBody().readNBytes(MAX_BYTES_FORMULARIO + 1);
        if (cuerpo.length > MAX_BYTES_FORMULARIO) {
            responder(intercambio, 413, "El formulario supera el tamaño permitido");
            return;
        }
        Map<String, String> campos = leerCampos(new String(cuerpo, StandardCharsets.UTF_8));
        CategoriaParametro categoria = parsearCategoria(campos.get("categoria"));
        switch (categoria) {
            case TIPO_PRUEBA -> servicio.configurarTipoPrueba(construirTipoPrueba(campos), idUsuario);
            case PROTOCOLO -> servicio.configurarProtocolo(construirProtocolo(campos), idUsuario);
            case HORARIO -> servicio.configurarHorario(construirHorario(campos), idUsuario);
            case POLITICA_CITACION -> servicio.configurarPoliticaCitacion(construirPolitica(campos), idUsuario);
            case PRIORIDAD -> servicio.configurarPrioridad(construirPrioridad(campos), idUsuario);
        }
        long version = servicio.obtenerInstantaneaActual().version();
        responder(intercambio, 201, "Parámetro guardado correctamente (versión " + version + ")");
    }

    private static TipoPrueba construirTipoPrueba(Map<String, String> campos) {
        return new TipoPrueba(
                campos.get("codigo"),
                campos.get("modalidad"),
                campos.get("equipoSala"),
                leerEntero(campos.get("duracionMinutos"), "La duración estimada"),
                campos.get("preparacionPrevia"),
                leerBooleano(campos.get("requiereContraste")),
                leerBooleano(campos.get("requiereConsentimiento")),
                leerBooleano(campos.get("permiteSeguimiento")));
    }

    private static Protocolo construirProtocolo(Map<String, String> campos) {
        return new Protocolo(
                campos.get("codigo"),
                campos.get("nombre"),
                campos.get("modalidad"),
                campos.get("pasos"),
                leerBooleano(campos.get("requiereAyuno")));
    }

    private static Horario construirHorario(Map<String, String> campos) {
        return new Horario(
                campos.get("codigo"),
                campos.get("diaSemana"),
                leerHora(campos.get("horaInicio"), "La hora de inicio"),
                leerHora(campos.get("horaFin"), "La hora de fin"),
                leerEntero(campos.get("capacidadPorFranja"), "La capacidad por franja"));
    }

    private static PoliticaCitacion construirPolitica(Map<String, String> campos) {
        return new PoliticaCitacion(
                campos.get("codigo"),
                leerEntero(campos.get("antelacionMinimaHoras"), "La antelación mínima en horas"),
                leerEntero(campos.get("antelacionMaximaDias"), "La antelación máxima en días"),
                leerEntero(campos.get("maxReprogramaciones"), "El máximo de reprogramaciones"),
                leerBooleano(campos.get("permiteAutocancelacion")));
    }

    private static PrioridadParametro construirPrioridad(Map<String, String> campos) {
        return new PrioridadParametro(
                campos.get("codigo"),
                leerEntero(campos.get("nivel"), "El nivel de prioridad"),
                leerEntero(campos.get("plazoMaximoDias"), "El plazo máximo en días"),
                campos.get("descripcion"));
    }

    private UsuarioAutenticado exigirAdministrador(HttpExchange intercambio) {
        String cabecera = intercambio.getRequestHeaders().getFirst("Authorization");
        if (cabecera == null || !cabecera.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new AutenticacionException("Token ausente o formato no válido");
        }
        UsuarioAutenticado usuario = sso.autenticar(cabecera.substring(7).strip());
        if (usuario.rol() != Rol.ADMINISTRADOR) {
            throw new AccesoAdministradorException("Solo el administrador puede configurar los parámetros del sistema");
        }
        return usuario;
    }

    private static CategoriaParametro parsearCategoria(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException("La categoría de parámetro es obligatoria");
        }
        try {
            return CategoriaParametro.valueOf(texto.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException excepcion) {
            throw new IllegalArgumentException("La categoría de parámetro no es válida", excepcion);
        }
    }

    private static int leerEntero(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " es obligatoria y debe ser un número entero");
        }
        try {
            return Integer.parseInt(valor.strip());
        } catch (NumberFormatException excepcion) {
            throw new IllegalArgumentException(campo + " debe ser un número entero", excepcion);
        }
    }

    private static LocalTime leerHora(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " es obligatoria");
        }
        try {
            return LocalTime.parse(valor.strip());
        } catch (DateTimeParseException excepcion) {
            throw new IllegalArgumentException(campo + " debe tener formato HH:mm", excepcion);
        }
    }

    private static boolean leerBooleano(String valor) {
        if (valor == null || valor.isBlank()) {
            return false;
        }
        String normalizado = valor.strip().toLowerCase(Locale.ROOT);
        if ("true".equals(normalizado)) {
            return true;
        }
        if ("false".equals(normalizado)) {
            return false;
        }
        throw new IllegalArgumentException("El valor booleano debe ser true o false");
    }

    private static Map<String, String> leerCampos(String cuerpo) {
        Map<String, String> campos = new HashMap<>();
        if (cuerpo == null || cuerpo.isBlank()) {
            return campos;
        }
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
                throw new IllegalArgumentException("La petición contiene datos mal codificados", excepcion);
            }
        }
        return campos;
    }

    private static void responder(HttpExchange intercambio, int estado, String mensaje) throws IOException {
        byte[] cuerpo = mensaje.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        intercambio.sendResponseHeaders(estado, cuerpo.length);
        intercambio.getResponseBody().write(cuerpo);
    }

    private static final class AccesoAdministradorException extends RuntimeException {
        private AccesoAdministradorException(String mensaje) {
            super(mensaje);
        }
    }
}
