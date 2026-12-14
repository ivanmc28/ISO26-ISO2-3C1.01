package es.uclm.esi.iso2.citas;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.agendas.comun.Permisos;
import es.uclm.esi.iso2.agendas.consulta.HuecosLibresSimulado;
import es.uclm.esi.iso2.agendas.jornadas.JornadasEnMemoria;
import es.uclm.esi.iso2.agendas.listaespera.ListaEsperaEnMemoria;
import es.uclm.esi.iso2.integracion.admision.AdmisionSimulada;
import es.uclm.esi.iso2.integracion.admision.DatosPaciente;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.ServidorSolicitudes;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;
import pacientes.Paciente;
import pacientes.RegistroPacientes;

public final class ServidorPrioridades {
    private static final String RUTA = "/prioridades";
    private static final int MAX_BYTES_PRIORIDAD = 32;

    private ServidorPrioridades() { }

    public static void registrar(HttpServer servidor, ServicioSso sso, ServiciosCitas citas) {
        servidor.createContext(RUTA, intercambio -> {
            try (intercambio) {
                try {
                    atender(intercambio, sso, citas);
                } catch (AutenticacionException error) {
                    intercambio.getResponseHeaders().set("WWW-Authenticate", "Bearer");
                    responder(intercambio, 401, error.getMessage());
                } catch (AccesoDenegadoException error) {
                    responder(intercambio, 403, error.getMessage());
                } catch (IllegalArgumentException error) {
                    responder(intercambio, 400, error.getMessage());
                } catch (IllegalStateException error) {
                    responder(intercambio, 409, error.getMessage());
                }
            }
        });
    }

    private static void atender(HttpExchange intercambio, ServicioSso sso, ServiciosCitas citas) throws IOException {
        var uri = intercambio.getRequestURI();
        String ruta = uri.getPath();
        boolean coleccion = RUTA.equals(ruta);
        if (!coleccion && !ruta.startsWith(RUTA + "/")) {
            responder(intercambio, 404, "Página no encontrada");
            return;
        }
        String metodo = coleccion ? "GET" : "POST";
        if (!metodo.equals(intercambio.getRequestMethod())) {
            intercambio.getResponseHeaders().set("Allow", metodo);
            responder(intercambio, 405, "Método no permitido");
            return;
        }
        String cabecera = intercambio.getRequestHeaders().getFirst("Authorization");
        if (cabecera == null || !cabecera.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new AutenticacionException("Token ausente o formato no válido");
        }
        UsuarioAutenticado usuario = sso.autenticar(cabecera.substring(7).strip());
        Permisos.exigir(usuario, Rol.ADMINISTRATIVO);
        if (uri.getRawQuery() != null) {
            throw new IllegalArgumentException("La ruta no admite parámetros");
        }
        if (coleccion) {
            responder(intercambio, 200, listarPendientes(citas, usuario));
            return;
        }
        long id = Long.parseLong(ruta.substring(RUTA.length() + 1));
        byte[] cuerpo = intercambio.getRequestBody().readNBytes(MAX_BYTES_PRIORIDAD + 1);
        if (cuerpo.length > MAX_BYTES_PRIORIDAD) {
            responder(intercambio, 413, "El valor de prioridad supera el tamaño permitido");
            return;
        }
        Prioridad prioridad;
        try {
            prioridad = Prioridad.valueOf(new String(cuerpo, StandardCharsets.UTF_8).strip());
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("Prioridad no definida");
        }
        citas.cambiarPrioridad(usuario, id, prioridad);
        responder(intercambio, 200, "Prioridad guardada");
    }

    private static String listarPendientes(ServiciosCitas citas, UsuarioAutenticado usuario) {
        String niveles = Arrays.stream(Prioridad.values()).map(Prioridad::name).collect(Collectors.joining("\t"));
        return citas.consultarPrioridades(usuario).stream()
                .map(s -> s.id() + "\t" + codificar(s.dniPaciente()) + "\t" + codificar(s.tipoPrueba())
                        + "\t" + s.prioridad())
                .collect(Collectors.joining("\n", niveles + "\n", ""));
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    private static void responder(HttpExchange intercambio, int estado, String mensaje) throws IOException {
        byte[] bytes = mensaje.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        intercambio.getResponseHeaders().set("Cache-Control", "no-store");
        intercambio.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        intercambio.sendResponseHeaders(estado, bytes.length);
        intercambio.getResponseBody().write(bytes);
    }

    public static void main(String[] args) throws IOException {
        var administrativo = new UsuarioAutenticado("admision-01", "Admisión", Rol.ADMINISTRATIVO);
        var sso = new SsoSimulado();
        sso.registrar("admision-demo", administrativo);
        sso.registrar("medico-demo", new UsuarioAutenticado("medico-01", "Médico", Rol.MEDICO));
        var pacientes = new RegistroPacientes();
        pacientes.darDeAlta(new Paciente("12345678Z", "Paciente", "De prueba", 30, "600000001"));
        var admision = new AdmisionSimulada();
        admision.registrar(administrativo, new DatosPaciente("p1", "Paciente de prueba", "12345678Z"));
        var solicitudes = new SolicitudPruebas(pacientes::puedePedirCitas);
        var registroCitas = new RegistroCitasEnMemoria();
        var citas = ServiciosCitas.conListaEspera(pacientes, solicitudes, new JornadasEnMemoria(registroCitas),
                new HuecosLibresSimulado(), admision, new ListaEsperaEnMemoria(admision), registroCitas);
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 8087), 0);
        ServidorSolicitudes.montarEn(servidor, solicitudes, sso);
        registrar(servidor, sso, citas);
        servidor.start();
    }
}
