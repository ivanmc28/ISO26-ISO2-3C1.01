package pacientes.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.integracion.sso.Rol;
import pacientes.AltaPaciente;
import pacientes.BajaPaciente;
import pacientes.ModificarPaciente;
import pacientes.Paciente;
import pacientes.RegistroPacientes;

public final class ServidorAdmision {
    private static final int MAX_BYTES_FORMULARIO = 4096;
    private static final String RUTA = "/pacientes";
    private static final String RUTA_BAJA = RUTA + "/baja";

    private final AltaPaciente altaPaciente;
    private final BajaPaciente bajaPaciente;
    private final ModificarPaciente modificarPaciente;
    private final ServicioSso sso;

    private ServidorAdmision(RegistroPacientes registro, ServicioSso sso) {
        altaPaciente = new AltaPaciente(registro);
        bajaPaciente = new BajaPaciente(registro);
        modificarPaciente = new ModificarPaciente(registro);
        this.sso = Objects.requireNonNull(sso, "El servicio SSO es obligatorio");
    }

    public static void main(String[] args) throws IOException {
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("admision-demo", new UsuarioAutenticado("admision-01", "Admisión", Rol.ADMINISTRATIVO));
        HttpServer servidor = iniciar(8080, new RegistroPacientes(), sso);
        System.out.println("Servicio de pacientes: http://127.0.0.1:" + servidor.getAddress().getPort() + RUTA);
    }

    static HttpServer iniciar(int puerto, RegistroPacientes registro, ServicioSso sso) throws IOException {
        ServidorAdmision admision = new ServidorAdmision(registro, sso);
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext(RUTA, admision::atender);
        servidor.start();
        return servidor;
    }

    private void atender(HttpExchange intercambio) throws IOException {
        try (intercambio) {
            try {
                String ruta = intercambio.getRequestURI().getPath();
                if (RUTA_BAJA.equals(ruta)) {
                    atenderBaja(intercambio);
                    return;
                }
                if (!RUTA.equals(ruta)) {
                    responder(intercambio, 404, "Página no encontrada");
                    return;
                }
                switch (intercambio.getRequestMethod()) {
                    case "POST" -> guardarPaciente(intercambio, true, null);
                    case "GET" -> {
                        autenticar(intercambio);
                        buscarPaciente(intercambio);
                    }
                    case "PUT" -> guardarPaciente(intercambio, false, autenticar(intercambio).id());
                    default -> {
                        intercambio.getResponseHeaders().set("Allow", "GET, POST, PUT");
                        responder(intercambio, 405, "Método no permitido");
                    }
                }
            } catch (AutenticacionException error) {
                intercambio.getResponseHeaders().set("WWW-Authenticate", "Bearer");
                responder(intercambio, 401, error.getMessage());
            } catch (NoSuchElementException error) {
                responder(intercambio, 404, error.getMessage());
            } catch (IllegalArgumentException error) {
                responder(intercambio, 400, error.getMessage());
            } catch (IllegalStateException error) {
                responder(intercambio, 409, error.getMessage());
            }
        }
    }

    private void atenderBaja(HttpExchange intercambio) throws IOException {
        if (!"POST".equals(intercambio.getRequestMethod())) {
            intercambio.getResponseHeaders().set("Allow", "POST");
            responder(intercambio, 405, "Método no permitido");
            return;
        }
        UsuarioAutenticado usuario = autenticar(intercambio);
        if (usuario.rol() != Rol.ADMINISTRATIVO) {
            responder(intercambio, 403, "Solo el personal de Admisión puede dar de baja pacientes");
            return;
        }

        bajaPaciente.darDeBaja(dniActual(intercambio));
        responder(intercambio, 200, "Paciente dado de baja correctamente");
    }

    private void guardarPaciente(HttpExchange intercambio, boolean esAlta, String idUsuario) throws IOException {
        byte[] cuerpo = intercambio.getRequestBody().readNBytes(MAX_BYTES_FORMULARIO + 1);
        if (cuerpo.length > MAX_BYTES_FORMULARIO) {
            responder(intercambio, 413, "El formulario supera el tamaño permitido");
            return;
        }
        Map<String, String> campos = leerCampos(new String(cuerpo, StandardCharsets.UTF_8));
        Paciente paciente = new Paciente(campos.get("dni"), campos.get("nombre"),
                campos.get("apellido"), leerEdad(campos.get("edad")), campos.get("telefono"));
        if (esAlta) {
            altaPaciente.darDeAlta(paciente);
            responder(intercambio, 201, "Paciente dado de alta correctamente");
        } else {
            modificarPaciente.modificar(dniActual(intercambio), paciente, idUsuario);
            responder(intercambio, 200, "Paciente modificado correctamente");
        }
    }

    private UsuarioAutenticado autenticar(HttpExchange intercambio) {
        String cabecera = intercambio.getRequestHeaders().getFirst("Authorization");
        if (cabecera == null || !cabecera.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new AutenticacionException("Token ausente o formato no válido");
        }
        return sso.autenticar(cabecera.substring(7).strip());
    }

    private static String dniActual(HttpExchange intercambio) {
        String consulta = intercambio.getRequestURI().getRawQuery();
        String dni = leerCampos(consulta == null ? "" : consulta).get("dni");
        if (dni == null || dni.isBlank()) {
            throw new IllegalArgumentException("El DNI actual es obligatorio");
        }
        return dni;
    }

    private void buscarPaciente(HttpExchange intercambio) throws IOException {
        Paciente paciente = altaPaciente.buscarPorDni(dniActual(intercambio));
        if (paciente == null) {
            throw new NoSuchElementException("El paciente no existe");
        }
        String cuerpo = "dni=" + codificar(paciente.getDni())
                + "&nombre=" + codificar(paciente.getNombre())
                + "&apellido=" + codificar(paciente.getApellido())
                + "&edad=" + paciente.getEdad()
                + "&telefono=" + codificar(paciente.getTelefono());
        responder(intercambio, 200, cuerpo, "application/x-www-form-urlencoded; charset=utf-8");
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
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

    private static Integer leerEdad(String edad) {
        if (edad == null || edad.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(edad.strip());
        } catch (NumberFormatException excepcion) {
            throw new IllegalArgumentException("La edad debe ser un número entero", excepcion);
        }
    }

    private static void responder(HttpExchange intercambio, int estado, String mensaje) throws IOException {
        responder(intercambio, estado, mensaje, "text/plain; charset=utf-8");
    }

    private static void responder(HttpExchange intercambio, int estado, String mensaje, String tipo) throws IOException {
        byte[] cuerpo = mensaje.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", tipo);
        intercambio.sendResponseHeaders(estado, cuerpo.length);
        intercambio.getResponseBody().write(cuerpo);
    }
}
