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
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Alta (CU11) y consulta del estado (CU13) de las solicitudes de pruebas del médico autenticado. */
public final class ServidorSolicitudes {
    private static final String RUTA = "/solicitudes";

    private final SolicitudPruebas solicitudes;
    private final ServicioSso sso;

    private ServidorSolicitudes(SolicitudPruebas solicitudes, ServicioSso sso) {
        this.solicitudes = Objects.requireNonNull(solicitudes);
        this.sso = Objects.requireNonNull(sso);
    }

    public static void main(String[] args) throws IOException {
        // Datos de demostración: el alta de pacientes aún no está integrada con Admisión.
        ServicioPacientes pacientes = Set.of("12345678Z")::contains;
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("medico-demo", new UsuarioAutenticado("medico-01", "Médico", Rol.MEDICO));
        SolicitudPruebas solicitudes = new SolicitudPruebas(pacientes);
        solicitudes.solicitar("medico-01", "12345678Z", "TAC", "Dolor torácico", "Descartar embolia",
                Prioridad.URGENTE);
        long citada = solicitudes.solicitar("medico-01", "12345678Z", "Radiografía", "Tos", "Valorar neumonía",
                Prioridad.ORDINARIO).getId();
        solicitudes.marcarCitada(citada);
        HttpServer servidor = iniciar(8087, solicitudes, sso);
        System.out.println("Servicio de solicitudes: http://127.0.0.1:" + servidor.getAddress().getPort() + RUTA);
    }

    static HttpServer iniciar(int puerto, SolicitudPruebas solicitudes, ServicioSso sso) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        montarEn(servidor, solicitudes, sso);
        servidor.start();
        return servidor;
    }

    public static void montarEn(HttpServer servidor, SolicitudPruebas solicitudes, ServicioSso sso) {
        ServidorSolicitudes web = new ServidorSolicitudes(solicitudes, sso);
        servidor.createContext(RUTA, web::atender);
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
                UsuarioAutenticado usuario = autenticar(intercambio);
                if (usuario.rol() != Rol.MEDICO) {
                    responder(intercambio, 403, "GET".equals(metodo)
                            ? "Solo un médico puede consultar sus solicitudes"
                            : "Solo un médico puede solicitar pruebas");
                    return;
                }
                if ("GET".equals(metodo)) {
                    listar(intercambio, usuario);
                } else {
                    registrar(intercambio, usuario);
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

    private void listar(HttpExchange intercambio, UsuarioAutenticado medico) throws IOException {
        EstadoSolicitud estado = estado(valor(intercambio.getRequestURI().getRawQuery(), "estado"));
        String cuerpo = solicitudes.solicitudesDeMedico(medico.id(), estado).stream()
                .map(s -> "id=" + s.getId()
                        + "&dni=" + codificar(s.getDniPaciente())
                        + "&tipoPrueba=" + codificar(s.getTipoPrueba())
                        + "&prioridad=" + s.getPrioridad()
                        + "&estado=" + s.getEstado()
                        + "&fecha=" + codificar(s.getFecha().toString()))
                .collect(Collectors.joining("\n"));
        responder(intercambio, 200, cuerpo);
    }

    /** CU11: registra la solicitud enviada en un formulario {@code application/x-www-form-urlencoded}. */
    private void registrar(HttpExchange intercambio, UsuarioAutenticado medico) throws IOException {
        String formulario = new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        SolicitudPrueba solicitud = solicitudes.solicitar(medico.id(), valor(formulario, "dni"),
                valor(formulario, "tipoPrueba"), valor(formulario, "indicacion"),
                valor(formulario, "justificacion"), prioridad(valor(formulario, "prioridad")));
        responder(intercambio, 201, "id=" + solicitud.getId() + "&estado=" + solicitud.getEstado());
    }

    private static Prioridad prioridad(String valor) {
        if (valor == null) {
            return null;
        }
        for (Prioridad p : Prioridad.values()) {
            if (p.name().equals(valor)) {
                return p;
            }
        }
        throw new IllegalArgumentException("La prioridad no es válida");
    }

    private static EstadoSolicitud estado(String valor) {
        if (valor == null) {
            return null;
        }
        for (EstadoSolicitud e : EstadoSolicitud.values()) {
            if (e.name().equals(valor)) {
                return e;
            }
        }
        throw new IllegalArgumentException("El estado no es válido");
    }

    /** Valor de un parámetro de la consulta o del formulario; un parámetro vacío cuenta como ausente. */
    private static String valor(String consulta, String nombre) {
        if (consulta == null) {
            return null;
        }
        for (String campo : consulta.split("&")) {
            String[] par = campo.split("=", 2);
            if (par.length == 2 && !par[1].isEmpty()
                    && URLDecoder.decode(par[0], StandardCharsets.UTF_8).equals(nombre)) {
                return URLDecoder.decode(par[1], StandardCharsets.UTF_8);
            }
        }
        return null;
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
