package es.uclm.esi.iso2.informes;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.citas.RegistroCitasEnMemoria;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Informes de gestión para el personal administrativo: ocupación de agendas (CU30), tiempos de espera
 * (CU31) y cancelaciones (CU32).
 */
public final class ServidorInformes {
    private static final String RUTA = "/informes/ocupacion";
    private static final String RUTA_ESPERAS = "/informes/esperas";
    private static final String RUTA_CANCELACIONES = "/informes/cancelaciones";

    /** Genera la respuesta de un informe a partir de la consulta de la petición. */
    private interface Generador {
        Respuesta generar(String consulta);
    }

    private record Respuesta(String tipo, String cuerpo, String fichero) {
    }

    private final ServicioSso sso;

    private ServidorInformes(ServicioSso sso) {
        this.sso = Objects.requireNonNull(sso);
    }

    public static void main(String[] args) throws IOException {
        // Agendas de demostración: las reales llegan con la integración de agendas (iteración 8).
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("administrativo-demo",
                new UsuarioAutenticado("adm-01", "Personal administrativo", Rol.ADMINISTRATIVO));
        LocalDate hoy = LocalDate.now();
        List<DatosAgenda> agendas = demostracion(hoy);
        FuenteEsperas solicitudes = registrosDemostracion(hoy);
        List<Cancelacion> cancelaciones = cancelacionesDemostracion(hoy);
        HttpServer servidor = iniciar(8085, new InformeOcupacion(() -> agendas),
                new InformeTiemposEspera(solicitudes), new InformeCancelaciones(() -> cancelaciones), sso);
        String base = "http://127.0.0.1:" + servidor.getAddress().getPort();
        System.out.println("Informe de ocupación: " + base + RUTA);
        System.out.println("Informe de tiempos de espera: " + base + RUTA_ESPERAS);
        System.out.println("Informe de cancelaciones: " + base + RUTA_CANCELACIONES);
    }

    /** Cancelaciones de demostración del último mes con cuatro motivos distintos. */
    static List<Cancelacion> cancelacionesDemostracion(LocalDate hoy) {
        String[] motivos = {"Petición del paciente", "Petición del paciente", "Equipo averiado",
            "Paciente no apto", "Petición del paciente", "Duplicada"};
        List<Cancelacion> cancelaciones = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            String motivo = motivos[i % motivos.length];
            cancelaciones.add(new Cancelacion("C-" + (i + 1), hoy.minusDays(30L - i), motivo,
                    motivo.startsWith("Petición") ? "Paciente" : "Personal administrativo"));
        }
        return List.copyOf(cancelaciones);
    }

    /**
     * Registros de demostración del último mes: 30 solicitudes en {@link SolicitudPruebas} y una cita en
     * {@link RegistroCitasEnMemoria} para tres de cada cuatro. El informe los lee con
     * {@link FuenteEsperasRegistros}.
     */
    static FuenteEsperas registrosDemostracion(LocalDate hoy) {
        String[] tipos = {"TAC", "Resonancia", "Ecografía"};
        String dni = "12345678Z";
        ZoneId zona = ZoneId.systemDefault();
        Instant[] ahora = {Instant.EPOCH};
        Clock reloj = new Clock() {
            @Override
            public ZoneId getZone() {
                return zona;
            }

            @Override
            public Clock withZone(ZoneId otra) {
                throw new UnsupportedOperationException();
            }

            @Override
            public Instant instant() {
                return ahora[0];
            }
        };
        SolicitudPruebas solicitudes = new SolicitudPruebas(dni::equals, reloj);
        RegistroCitasEnMemoria citas = new RegistroCitasEnMemoria();
        for (int i = 0; i < 30; i++) {
            LocalDate pedida = hoy.minusDays(30L - i);
            ahora[0] = pedida.atTime(10, 0).atZone(zona).toInstant();
            long id = solicitudes.solicitar(dni, tipos[i % tipos.length], "Demostración", "Demostración",
                    Prioridad.ORDINARIO).getId();
            if (i % 4 != 3) {
                LocalDate fecha = pedida.plusDays(3L + (i * 7L) % 12);
                String medico = "med-" + i;
                Hueco hueco = new Hueco("H-" + i, medico, fecha, LocalTime.of(9, 0), LocalTime.of(9, 30));
                citas.asignarDesdeSolicitud(solicitudes, id, hueco,
                        new Jornada(medico, fecha, LocalTime.of(8, 0), LocalTime.of(15, 0)), List.of(hueco));
            }
        }
        return new FuenteEsperasRegistros(solicitudes, citas);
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
        return iniciar(puerto, informe, new InformeTiemposEspera(List::of), new InformeCancelaciones(List::of), sso);
    }

    static HttpServer iniciar(int puerto, InformeOcupacion ocupacion, InformeTiemposEspera esperas,
            InformeCancelaciones cancelaciones, ServicioSso sso) throws IOException {
        Objects.requireNonNull(ocupacion);
        Objects.requireNonNull(esperas);
        Objects.requireNonNull(cancelaciones);
        ServidorInformes web = new ServidorInformes(sso);
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext(RUTA, i -> web.atender(i, RUTA, "informes de ocupación",
                consulta -> ocupacion(ocupacion, consulta)));
        servidor.createContext(RUTA_ESPERAS, i -> web.atender(i, RUTA_ESPERAS, "informes de tiempos de espera",
                consulta -> esperas(esperas, consulta)));
        servidor.createContext(RUTA_CANCELACIONES, i -> web.atender(i, RUTA_CANCELACIONES,
                "informes de cancelaciones", consulta -> cancelaciones(cancelaciones, consulta)));
        servidor.start();
        return servidor;
    }

    private void atender(HttpExchange intercambio, String ruta, String informe, Generador generador)
            throws IOException {
        try (intercambio) {
            try {
                if (!ruta.equals(intercambio.getRequestURI().getPath())) {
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
                            "Solo el personal administrativo puede generar " + informe);
                    return;
                }
                Respuesta respuesta = generador.generar(intercambio.getRequestURI().getRawQuery());
                if (respuesta.fichero() != null) {
                    intercambio.getResponseHeaders().set("Content-Disposition",
                            "attachment; filename=\"" + respuesta.fichero() + "\"");
                }
                responder(intercambio, 200, respuesta.tipo(), respuesta.cuerpo());
            } catch (AutenticacionException error) {
                intercambio.getResponseHeaders().set("WWW-Authenticate", "Bearer");
                responder(intercambio, 401, "text/plain", error.getMessage());
            } catch (IllegalArgumentException error) {
                responder(intercambio, 400, "text/plain", error.getMessage());
            }
        }
    }

    private static Respuesta ocupacion(InformeOcupacion informe, String consulta) {
        boolean csv = csv(consulta);
        List<OcupacionAgenda> filas = informe.generar(fecha(valor(consulta, "desde"), "inicial"),
                fecha(valor(consulta, "hasta"), "final"));
        if (csv) {
            return new Respuesta("text/csv", informe.exportarCsv(filas), "ocupacion-agendas.csv");
        }
        String cuerpo = filas.stream()
                .map(o -> "id=" + codificar(o.id()) + "&nombre=" + codificar(o.nombre())
                        + "&franjas=" + o.franjasTotales() + "&ocupadas=" + o.franjasOcupadas()
                        + "&porcentaje=" + String.format(Locale.ROOT, "%.2f", o.porcentaje()))
                .collect(Collectors.joining("\n"));
        return new Respuesta("text/plain", cuerpo, null);
    }

    private static Respuesta esperas(InformeTiemposEspera informe, String consulta) {
        boolean csv = csv(consulta);
        ResultadoEsperas r = informe.generar(fecha(valor(consulta, "desde"), "inicial"),
                fecha(valor(consulta, "hasta"), "final"), valor(consulta, "tipo"));
        if (csv) {
            return new Respuesta("text/csv", informe.exportarCsv(r), "tiempos-espera.csv");
        }
        return new Respuesta("text/plain", "solicitudes=" + r.solicitudes() + "&conCita=" + r.conCita()
                + "&medio=" + String.format(Locale.ROOT, "%.2f", r.medioDias()) + "&maximo=" + r.maximoDias(),
                null);
    }

    private static Respuesta cancelaciones(InformeCancelaciones informe, String consulta) {
        boolean csv = csv(consulta);
        ResumenCancelaciones r = informe.generar(fecha(valor(consulta, "desde"), "inicial"),
                fecha(valor(consulta, "hasta"), "final"));
        if (csv) {
            return new Respuesta("text/csv", informe.exportarCsv(r), "cancelaciones.csv");
        }
        String cuerpo = new TreeMap<>(r.porMotivo()).entrySet().stream()
                .map(e -> "motivo=" + codificar(e.getKey()) + "&cancelaciones=" + e.getValue() + "&porcentaje="
                        + String.format(Locale.ROOT, "%.2f", r.porcentajes().get(e.getKey())))
                .collect(Collectors.joining("\n"));
        return new Respuesta("text/plain", cuerpo, null);
    }

    /** {@code true} si se pide el CSV; cualquier otro formato es un error. */
    private static boolean csv(String consulta) {
        String formato = valor(consulta, "formato");
        if (formato != null && !"csv".equals(formato)) {
            throw new IllegalArgumentException("El formato no es válido");
        }
        return formato != null;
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
