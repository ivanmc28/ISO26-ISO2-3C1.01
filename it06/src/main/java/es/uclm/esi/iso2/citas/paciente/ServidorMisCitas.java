package es.uclm.esi.iso2.citas.paciente;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.citas.Cita;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

/** API HTTP de CU01 a CU04: GET lista las citas y POST confirma o registra una petición. */
public final class ServidorMisCitas {
    static final String RUTA = "/mis-citas";
    private final ServicioCitasPaciente servicio;
    private final ServicioSso sso;

    private ServidorMisCitas(ServicioCitasPaciente servicio, ServicioSso sso) {
        this.servicio = servicio;
        this.sso = sso;
    }

    public static void main(String[] args) throws IOException {
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("paciente-demo", new UsuarioAutenticado("12345678Z", "Paciente", Rol.PACIENTE));
        List<Cita> demo = List.of(demo(1, "TAC", 3), demo(2, "Radiografía", 10));
        HttpServer servidor = iniciar(8089, new GestorCitasPaciente(() -> demo, Clock.systemDefaultZone()), sso);
        System.out.println("Servicio de citas del paciente: http://127.0.0.1:"
                + servidor.getAddress().getPort() + RUTA);
    }

    private static Cita demo(long id, String tipo, int dias) {
        SolicitudPrueba solicitud = new SolicitudPrueba(id, "medico-01", "12345678Z", tipo, "Demo", "Demo",
                Prioridad.ORDINARIO, EstadoSolicitud.CITADA, LocalDateTime.now());
        return new Cita(solicitud, new Hueco("h" + id, "medico-01", LocalDate.now().plusDays(dias),
                LocalTime.of(10, 0), LocalTime.of(10, 30)));
    }

    static HttpServer iniciar(int puerto, ServicioCitasPaciente servicio, ServicioSso sso) throws IOException {
        ServidorMisCitas web = new ServidorMisCitas(servicio, sso);
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext(RUTA, web::atender);
        servidor.start();
        return servidor;
    }

    private void atender(HttpExchange peticion) throws IOException {
        try (peticion) {
            try {
                if (!RUTA.equals(peticion.getRequestURI().getPath())) {
                    responder(peticion, 404, "Página no encontrada");
                } else if ("GET".equals(peticion.getRequestMethod())) {
                    responder(peticion, 200, listar(autenticar(peticion)));
                } else if ("POST".equals(peticion.getRequestMethod())) {
                    responder(peticion, 200, operar(autenticar(peticion),
                            new String(peticion.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
                } else {
                    peticion.getResponseHeaders().set("Allow", "GET, POST");
                    responder(peticion, 405, "Método no permitido");
                }
            } catch (AutenticacionException e) {
                responder(peticion, 401, e.getMessage());
            } catch (AccesoDenegadoException e) {
                responder(peticion, 403, e.getMessage());
            } catch (NoSuchElementException e) {
                responder(peticion, 404, e.getMessage());
            } catch (IllegalArgumentException e) {
                responder(peticion, 400, e.getMessage());
            } catch (IllegalStateException e) {
                responder(peticion, 409, e.getMessage());
            }
        }
    }

    private UsuarioAutenticado autenticar(HttpExchange peticion) {
        String cabecera = peticion.getRequestHeaders().getFirst("Authorization");
        if (cabecera == null || !cabecera.startsWith("Bearer ")) {
            throw new AutenticacionException("Token ausente o formato no válido");
        }
        return sso.autenticar(cabecera.substring(7).strip());
    }

    private String listar(UsuarioAutenticado paciente) {
        return servicio.consultar(paciente).stream()
                .map(c -> "id=" + c.idSolicitud()
                        + "&tipoPrueba=" + URLEncoder.encode(c.tipoPrueba(), StandardCharsets.UTF_8)
                        + "&fecha=" + c.fecha() + "&hora=" + c.inicio()
                        + "&confirmada=" + c.confirmada() + "&cambio=" + c.cambioSolicitado()
                        + "&cancelacion=" + c.cancelacionSolicitada())
                .collect(Collectors.joining("\n"));
    }

    private String operar(UsuarioAutenticado paciente, String formulario) {
        Map<String, String> campos = new HashMap<>();
        for (String campo : formulario.split("&")) {
            String[] par = campo.split("=", 2);
            if (par.length == 2) {
                campos.put(par[0], URLDecoder.decode(par[1], StandardCharsets.UTF_8));
            }
        }
        long id;
        try {
            id = Long.parseLong(campos.getOrDefault("id", ""));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("El identificador de la cita no es válido");
        }
        String motivo = campos.get("motivo");
        switch (campos.getOrDefault("accion", "")) {
            case "confirmar" -> {
                servicio.confirmar(paciente, id);
                return "Asistencia confirmada";
            }
            case "cambio" -> {
                servicio.solicitarCambio(paciente, id, motivo);
                return "Solicitud de cambio registrada";
            }
            case "cancelacion" -> {
                servicio.solicitarCancelacion(paciente, id, motivo);
                return "Solicitud de cancelación registrada";
            }
            default -> throw new IllegalArgumentException("La acción no es válida");
        }
    }

    private static void responder(HttpExchange peticion, int estado, String texto) throws IOException {
        byte[] cuerpo = texto.getBytes(StandardCharsets.UTF_8);
        peticion.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        peticion.sendResponseHeaders(estado, cuerpo.length == 0 ? -1 : cuerpo.length);
        if (cuerpo.length > 0) {
            peticion.getResponseBody().write(cuerpo);
        }
    }
}
