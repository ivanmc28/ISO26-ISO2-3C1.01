package es.uclm.esi.iso2.solicitudes;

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
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public final class ServidorSeguimientos {
    private static final String RUTA = "/seguimientos";
    private static final int MAX_BYTES_FORMULARIO = 4096;
    private static final int MAX_CADA = 1000;

    private final PrescripcionSeguimientos seguimientos;
    private final ServicioSso sso;
    private final Clock reloj;

    private ServidorSeguimientos(PrescripcionSeguimientos seguimientos, ServicioSso sso, Clock reloj) {
        this.seguimientos = Objects.requireNonNull(seguimientos);
        this.sso = Objects.requireNonNull(sso);
        this.reloj = Objects.requireNonNull(reloj);
    }

    public static void main(String[] args) throws IOException {
        // Datos de demostración: el alta de pacientes aún no está integrada con Admisión.
        ServicioPacientes pacientes = Set.of("12345678Z")::contains;
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("medico-demo", new UsuarioAutenticado("medico-01", "Médico", Rol.MEDICO));
        PrescripcionSeguimientos seguimientos =
                new PrescripcionSeguimientos(pacientes, new SolicitudPruebas(pacientes));
        Clock reloj = Clock.systemDefaultZone();
        HttpServer servidor = iniciar(8088, seguimientos, sso, reloj);
        programarGeneracion(seguimientos, reloj);
        System.out.println("Servicio de seguimientos: http://127.0.0.1:" + servidor.getAddress().getPort() + RUTA);
    }

    static HttpServer iniciar(int puerto, PrescripcionSeguimientos seguimientos, ServicioSso sso, Clock reloj)
            throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        registrar(servidor, seguimientos, sso, reloj);
        servidor.start();
        return servidor;
    }

    public static void registrar(HttpServer servidor, PrescripcionSeguimientos seguimientos, ServicioSso sso,
            Clock reloj) {
        ServidorSeguimientos web = new ServidorSeguimientos(seguimientos, sso, reloj);
        servidor.createContext(RUTA, web::atender);
    }

    public static void programarGeneracion(PrescripcionSeguimientos seguimientos, Clock reloj) {
        Executors.newSingleThreadScheduledExecutor()
                .scheduleAtFixedRate(() -> seguimientos.generarNecesidades(LocalDate.now(reloj)), 1, 1, TimeUnit.DAYS);
    }

    private void atender(HttpExchange intercambio) throws IOException {
        try (intercambio) {
            try {
                if (!RUTA.equals(intercambio.getRequestURI().getPath())) {
                    responder(intercambio, 404, "Página no encontrada");
                    return;
                }
                String metodo = intercambio.getRequestMethod();
                if (!"GET".equals(metodo) && !"POST".equals(metodo)) {
                    intercambio.getResponseHeaders().set("Allow", "GET, POST");
                    responder(intercambio, 405, "Método no permitido");
                    return;
                }
                if (autenticar(intercambio).rol() != Rol.MEDICO) {
                    responder(intercambio, 403, "Solo un médico puede gestionar seguimientos");
                } else if ("GET".equals(metodo)) {
                    listar(intercambio);
                } else {
                    prescribir(intercambio);
                }
            } catch (AutenticacionException error) {
                intercambio.getResponseHeaders().set("WWW-Authenticate", "Bearer");
                responder(intercambio, 401, error.getMessage());
            } catch (IllegalArgumentException error) {
                responder(intercambio, 400, error.getMessage());
            } catch (IllegalStateException error) {
                responder(intercambio, 409, error.getMessage());
            }
        }
    }

    private UsuarioAutenticado autenticar(HttpExchange intercambio) {
        String cabecera = intercambio.getRequestHeaders().getFirst("Authorization");
        if (cabecera == null || !cabecera.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new AutenticacionException("Token ausente o formato no válido");
        }
        return sso.autenticar(cabecera.substring(7).strip());
    }

    private void listar(HttpExchange intercambio) throws IOException {
        String consulta = intercambio.getRequestURI().getRawQuery();
        String dni = leerCampos(consulta == null ? "" : consulta).get("dni");
        if (dni == null || dni.isBlank()) {
            throw new IllegalArgumentException("El DNI es obligatorio");
        }
        String cuerpo = seguimientos.activosConProximaRevision(dni).stream()
                .map(a -> "tipoPrueba=" + codificar(a.seguimiento().tipoPrueba())
                        + "&prioridad=" + a.seguimiento().prioridad()
                        + "&proxima=" + a.proximaRevision())
                .collect(Collectors.joining("\n"));
        responder(intercambio, 200, cuerpo);
    }

    private void prescribir(HttpExchange intercambio) throws IOException {
        byte[] cuerpo = intercambio.getRequestBody().readNBytes(MAX_BYTES_FORMULARIO + 1);
        if (cuerpo.length > MAX_BYTES_FORMULARIO) {
            responder(intercambio, 413, "El formulario supera el tamaño permitido");
            return;
        }
        Map<String, String> campos = leerCampos(new String(cuerpo, StandardCharsets.UTF_8));
        LocalDate hoy = LocalDate.now(reloj);
        LocalDate primera = fecha(campos.get("primeraRevision"), "La primera revisión");
        if (primera.isBefore(hoy)) {
            throw new IllegalArgumentException("La primera revisión no puede estar en el pasado");
        }
        Period periodo = periodo(campos.get("cada"), campos.get("unidad"));
        Prioridad prioridad = prioridad(campos.get("prioridad"));
        String revisiones = campos.get("revisiones");
        String fin = campos.get("fin");
        if ((revisiones == null) == (fin == null)) {
            throw new IllegalArgumentException("Indica el número de revisiones o la fecha de fin, solo uno");
        }
        if (revisiones != null) {
            seguimientos.prescribir(campos.get("dni"), campos.get("tipoPrueba"), campos.get("indicacion"),
                    campos.get("justificacion"), prioridad, primera, periodo,
                    entero(revisiones, "El número de revisiones"));
        } else {
            seguimientos.prescribirHasta(campos.get("dni"), campos.get("tipoPrueba"), campos.get("indicacion"),
                    campos.get("justificacion"), prioridad, primera, periodo, fecha(fin, "La fecha de fin"));
        }
        seguimientos.generarNecesidades(hoy);
        responder(intercambio, 201, "Seguimiento registrado correctamente");
    }

    private static LocalDate fecha(String valor, String campo) {
        try {
            return LocalDate.parse(valor == null ? "" : valor.strip());
        } catch (DateTimeParseException error) {
            throw new IllegalArgumentException(campo + " debe tener el formato AAAA-MM-DD", error);
        }
    }

    private static int entero(String valor, String campo) {
        try {
            return Integer.parseInt(valor == null ? "" : valor.strip());
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException(campo + " debe ser un número entero", error);
        }
    }

    private static Period periodo(String cada, String unidad) {
        int cantidad = entero(cada, "La periodicidad");
        if (cantidad < 1 || cantidad > MAX_CADA) {
            throw new IllegalArgumentException("La periodicidad debe estar entre 1 y " + MAX_CADA);
        }
        return switch (unidad == null ? "" : unidad) {
            case "DIAS" -> Period.ofDays(cantidad);
            case "SEMANAS" -> Period.ofWeeks(cantidad);
            case "MESES" -> Period.ofMonths(cantidad);
            case "ANOS" -> Period.ofYears(cantidad);
            default -> throw new IllegalArgumentException("La unidad de la periodicidad no es válida");
        };
    }

    private static Prioridad prioridad(String valor) {
        for (Prioridad p : Prioridad.values()) {
            if (p.name().equals(valor)) {
                return p;
            }
        }
        throw new IllegalArgumentException("La prioridad no es válida");
    }

    private static Map<String, String> leerCampos(String cuerpo) {
        Map<String, String> campos = new HashMap<>();
        for (String campo : cuerpo.split("&")) {
            String[] par = campo.split("=", 2);
            if (par.length == 2 && !par[1].isEmpty()) {
                campos.put(URLDecoder.decode(par[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(par[1], StandardCharsets.UTF_8));
            }
        }
        return campos;
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    private static void responder(HttpExchange intercambio, int estado, String mensaje) throws IOException {
        byte[] cuerpo = mensaje.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        intercambio.sendResponseHeaders(estado, cuerpo.length == 0 ? -1 : cuerpo.length);
        if (cuerpo.length > 0) {
            intercambio.getResponseBody().write(cuerpo);
        }
    }
}
