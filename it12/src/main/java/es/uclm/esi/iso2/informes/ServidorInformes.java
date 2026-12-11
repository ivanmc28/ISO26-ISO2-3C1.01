package es.uclm.esi.iso2.informes;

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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/** CU30: informe de ocupación de agendas para el personal administrativo. */
public final class ServidorInformes {
    private static final String RUTA = "/informes/ocupacion";

    private final InformeOcupacion informe;
    private final ServicioSso sso;

    private ServidorInformes(InformeOcupacion informe, ServicioSso sso) {
        this.informe = Objects.requireNonNull(informe);
        this.sso = Objects.requireNonNull(sso);
    }

    public static void main(String[] args) throws IOException {
        // Agendas de demostración: las reales llegan con la integración de agendas (iteración 8).
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("administrativo-demo",
                new UsuarioAutenticado("adm-01", "Personal administrativo", Rol.ADMINISTRATIVO));
        List<DatosAgenda> agendas = demostracion(LocalDate.now());
        HttpServer servidor = iniciar(8085, new InformeOcupacion(() -> agendas), sso);
        System.out.println("Informe de ocupación: http://127.0.0.1:" + servidor.getAddress().getPort() + RUTA);
    }

    /** Tres agendas con franjas de 30 minutos durante las dos semanas anteriores y posteriores a {@code hoy}. */
    static List<DatosAgenda> demostracion(LocalDate hoy) {
        return List.of(agenda("TAC-1", "TAC sala 1", hoy, 3), agenda("RM-1", "Resonancia sala 1", hoy, 2),
                agenda("ECO-1", "Ecografía", hoy, 5));
    }

    private static DatosAgenda agenda(String id, String nombre, LocalDate hoy, int cadaCuantasLibre) {
        List<Franja> franjas = new ArrayList<>();
        int n = 0;
        for (LocalDate dia = hoy.minusDays(14); !dia.isAfter(hoy.plusDays(14)); dia = dia.plusDays(1)) {
            for (int media = 0; media < 8; media++) {
                LocalDateTime inicio = dia.atTime(9, 0).plusMinutes(30L * media);
                franjas.add(new Franja(inicio, ++n % cadaCuantasLibre != 0));
            }
        }
        return new DatosAgenda(id, nombre, franjas);
    }

    static HttpServer iniciar(int puerto, InformeOcupacion informe, ServicioSso sso) throws IOException {
        ServidorInformes web = new ServidorInformes(informe, sso);
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext(RUTA, web::atender);
        servidor.start();
        return servidor;
    }

    private void atender(HttpExchange intercambio) throws IOException {
        try (intercambio) {
            try {
                if (!RUTA.equals(intercambio.getRequestURI().getPath())) {
                    responder(intercambio, 404, "text/plain", "Página no encontrada");
                    return;
                }
                if (!"GET".equals(intercambio.getRequestMethod())) {
                    intercambio.getResponseHeaders().set("Allow", "GET");
                    responder(intercambio, 405, "text/plain", "Método no permitido");
                    return;
                }
                UsuarioAutenticado usuario = autenticar(intercambio);
                if (usuario.rol() != Rol.ADMINISTRATIVO) {
                    responder(intercambio, 403, "text/plain",
                            "Solo el personal administrativo puede generar informes de ocupación");
                    return;
                }
                generar(intercambio);
            } catch (AutenticacionException error) {
                intercambio.getResponseHeaders().set("WWW-Authenticate", "Bearer");
                responder(intercambio, 401, "text/plain", error.getMessage());
            } catch (IllegalArgumentException error) {
                responder(intercambio, 400, "text/plain", error.getMessage());
            }
        }
    }

    private void generar(HttpExchange intercambio) throws IOException {
        String consulta = intercambio.getRequestURI().getRawQuery();
        String formato = valor(consulta, "formato");
        if (formato != null && !"csv".equals(formato)) {
            throw new IllegalArgumentException("El formato no es válido");
        }
        List<OcupacionAgenda> filas = informe.generar(fecha(valor(consulta, "desde"), "inicial"),
                fecha(valor(consulta, "hasta"), "final"));
        if ("csv".equals(formato)) {
            intercambio.getResponseHeaders().set("Content-Disposition",
                    "attachment; filename=\"ocupacion-agendas.csv\"");
            responder(intercambio, 200, "text/csv", informe.exportarCsv(filas));
            return;
        }
        String cuerpo = filas.stream()
                .map(o -> "id=" + codificar(o.id()) + "&nombre=" + codificar(o.nombre())
                        + "&franjas=" + o.franjasTotales() + "&ocupadas=" + o.franjasOcupadas()
                        + "&porcentaje=" + String.format(Locale.ROOT, "%.2f", o.porcentaje()))
                .collect(Collectors.joining("\n"));
        responder(intercambio, 200, "text/plain", cuerpo);
    }

    private static LocalDate fecha(String valor, String cual) {
        if (valor == null) {
            return null;
        }
        try {
            return LocalDate.parse(valor);
        } catch (DateTimeParseException error) {
            throw new IllegalArgumentException("La fecha " + cual + " no es válida (AAAA-MM-DD)");
        }
    }

    private UsuarioAutenticado autenticar(HttpExchange intercambio) {
        String cabecera = intercambio.getRequestHeaders().getFirst("Authorization");
        if (cabecera == null || !cabecera.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new AutenticacionException("Token ausente o formato no válido");
        }
        return sso.autenticar(cabecera.substring(7).strip());
    }

    /** Valor de un parámetro de la consulta; un parámetro vacío cuenta como ausente. */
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

    private static void responder(HttpExchange intercambio, int estado, String tipo, String mensaje)
            throws IOException {
        byte[] cuerpo = mensaje.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", tipo + "; charset=utf-8");
        intercambio.sendResponseHeaders(estado, cuerpo.length == 0 ? -1 : cuerpo.length);
        if (cuerpo.length > 0) {
            intercambio.getResponseBody().write(cuerpo);
        }
    }
}
