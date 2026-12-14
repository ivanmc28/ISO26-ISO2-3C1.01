package es.uclm.esi.iso2.estadisticas;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** GET /estadisticas/mias (CU19) y /estadisticas/globales (CU41), con ?desde=AAAA-MM-DD&amp;hasta=AAAA-MM-DD. */
public final class ServidorEstadisticas {
    private final ServicioEstadisticas servicio;
    private final ServicioSso sso;

    private ServidorEstadisticas(ServicioEstadisticas servicio, ServicioSso sso) {
        this.servicio = servicio;
        this.sso = sso;
    }

    public static void main(String[] args) throws IOException {
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("medico-demo", new UsuarioAutenticado("medico-01", "Médico", Rol.MEDICO));
        sso.registrar("admin-demo", new UsuarioAutenticado("admin-01", "Admin", Rol.ADMINISTRADOR));
        SolicitudPruebas solicitudes = new SolicitudPruebas(dni -> true);
        solicitudes.solicitar("medico-01", "12345678Z", "TAC", "Demo", "Demo", Prioridad.URGENTE);
        solicitudes.solicitar("medico-02", "00000000T", "Radiografía", "Demo", "Demo", Prioridad.ORDINARIO);
        HttpServer servidor = iniciar(8090, new CalculadoraEstadisticas(solicitudes::listar, List::of), sso);
        System.out.println("Estadísticas: http://127.0.0.1:" + servidor.getAddress().getPort() + "/estadisticas");
    }

    static HttpServer iniciar(int puerto, ServicioEstadisticas servicio, ServicioSso sso) throws IOException {
        ServidorEstadisticas web = new ServidorEstadisticas(servicio, sso);
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext("/estadisticas", web::atender);
        servidor.start();
        return servidor;
    }

    private void atender(HttpExchange peticion) throws IOException {
        try (peticion) {
            try {
                String ruta = peticion.getRequestURI().getPath();
                boolean globales = ruta.equals("/estadisticas/globales");
                if (!globales && !ruta.equals("/estadisticas/mias")) {
                    responder(peticion, 404, "Página no encontrada");
                    return;
                }
                if (!"GET".equals(peticion.getRequestMethod())) {
                    peticion.getResponseHeaders().set("Allow", "GET");
                    responder(peticion, 405, "Método no permitido");
                    return;
                }
                String cabecera = peticion.getRequestHeaders().getFirst("Authorization");
                if (cabecera == null || !cabecera.startsWith("Bearer ")) {
                    throw new AutenticacionException("Token ausente o formato no válido");
                }
                UsuarioAutenticado usuario = sso.autenticar(cabecera.substring(7).strip());
                String consulta = peticion.getRequestURI().getQuery();
                LocalDate desde = fecha(consulta, "desde");
                LocalDate hasta = fecha(consulta, "hasta");
                responder(peticion, 200, texto(globales
                        ? servicio.globales(usuario, desde, hasta)
                        : servicio.deMedico(usuario, desde, hasta), globales));
            } catch (AutenticacionException e) {
                responder(peticion, 401, e.getMessage());
            } catch (AccesoDenegadoException e) {
                responder(peticion, 403, e.getMessage());
            } catch (IllegalArgumentException e) {
                responder(peticion, 400, e.getMessage());
            }
        }
    }

    private static LocalDate fecha(String consulta, String nombre) {
        for (String campo : String.valueOf(consulta).split("&")) {
            if (campo.startsWith(nombre + "=")) {
                try {
                    return LocalDate.parse(campo.substring(nombre.length() + 1));
                } catch (DateTimeParseException e) {
                    throw new IllegalArgumentException("Fecha no válida (use AAAA-MM-DD)");
                }
            }
        }
        throw new IllegalArgumentException("Indique el periodo");
    }

    private static String texto(Estadisticas e, boolean globales) {
        StringBuilder texto = new StringBuilder("Solicitudes: " + e.solicitudes());
        seccion(texto, "Estado", e.porEstado());
        seccion(texto, "Prioridad", e.porPrioridad());
        seccion(texto, "Tipo de prueba", e.porTipo());
        texto.append("\nSolicitudes con cita: ").append(e.citadas());
        texto.append("\nEspera media (días): ").append(e.esperaMediaDias() == null ? "sin datos"
                : String.format(Locale.ROOT, "%.1f", e.esperaMediaDias()));
        if (globales) {
            texto.append("\nMédicos solicitantes: ").append(e.medicos());
            texto.append("\nPacientes atendidos: ").append(e.pacientes());
        }
        return texto.toString();
    }

    private static void seccion(StringBuilder texto, String titulo, Map<String, Long> datos) {
        datos.forEach((clave, total) -> texto.append('\n').append(titulo).append(' ')
                .append(clave).append(": ").append(total));
    }

    private static void responder(HttpExchange peticion, int estado, String texto) throws IOException {
        byte[] cuerpo = texto.getBytes(StandardCharsets.UTF_8);
        peticion.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        peticion.sendResponseHeaders(estado, cuerpo.length);
        peticion.getResponseBody().write(cuerpo);
    }
}
