package es.uclm.esi.iso2.informes.consulta;

import auditoria.ServicioAuditoriaAccesos;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.informes.AccesoAsistencial;
import es.uclm.esi.iso2.informes.InformePrueba;
import es.uclm.esi.iso2.informes.ServicioInformes;
import es.uclm.esi.iso2.integracion.ris.ImagenEstudio;
import es.uclm.esi.iso2.integracion.ris.RisPacsSimulado;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Operación HTTP de CU16: {@code GET /informes?paciente=DNI} o {@code GET /informes?solicitud=N}.
 * La respuesta tiene un informe por línea, con los campos codificados como formulario y un campo
 * {@code imagen} por imagen («modalidad referencia»).
 */
public final class ServidorInformes {
    private static final String RUTA = "/informes";

    private final ConsultaInformes consulta;

    private ServidorInformes(ConsultaInformes consulta) {
        this.consulta = Objects.requireNonNull(consulta);
    }

    public static void main(String[] args) throws IOException {
        // Datos de demostración: SSO, RIS/PACS y relación asistencial simulados.
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("medico-demo", new UsuarioAutenticado("medico-01", "Médico", Rol.MEDICO));
        AccesoAsistencial acceso = (medico, dni) -> "medico-01".equals(medico) && "12345678Z".equals(dni);
        SolicitudPruebas solicitudes = new SolicitudPruebas(Set.of("12345678Z")::contains);
        ServicioInformes informes = new ServicioInformes(sso, acceso, solicitudes);
        RisPacsSimulado ris = new RisPacsSimulado();
        long id = solicitudes.solicitar("medico-01", "12345678Z", "Radiografía de tórax", "Tos persistente",
                "Descartar neumonía", Prioridad.ORDINARIO).getId();
        solicitudes.marcarCitada(id);
        solicitudes.marcarRealizada(id);
        informes.guardarBorrador("medico-demo", id, "Sin condensaciones ni derrame pleural.");
        informes.finalizarInforme("medico-demo", id);
        ris.almacenar(new ImagenEstudio(String.valueOf(id), "RX", "pacs://estudios/" + id + "/pa"));
        ris.almacenar(new ImagenEstudio(String.valueOf(id), "RX", "pacs://estudios/" + id + "/lateral"));
        ConsultaInformes consulta = new ConsultaInformes(sso, acceso, solicitudes, informes, ris,
                new ServicioAuditoriaAccesos());
        HttpServer servidor = iniciar(8086, consulta);
        System.out.println("Consulta de informes: http://127.0.0.1:" + servidor.getAddress().getPort() + RUTA);
    }

    static HttpServer iniciar(int puerto, ConsultaInformes consulta) throws IOException {
        ServidorInformes web = new ServidorInformes(consulta);
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext(RUTA, web::atender);
        servidor.start();
        return servidor;
    }

    private void atender(HttpExchange intercambio) throws IOException {
        try (intercambio) {
            try {
                if (!RUTA.equals(intercambio.getRequestURI().getPath())) {
                    responder(intercambio, 404, "Página no encontrada");
                    return;
                }
                if (!"GET".equals(intercambio.getRequestMethod())) {
                    intercambio.getResponseHeaders().set("Allow", "GET");
                    responder(intercambio, 405, "Método no permitido");
                    return;
                }
                responder(intercambio, 200, consultar(intercambio).stream()
                        .map(ServidorInformes::linea)
                        .collect(Collectors.joining("\n")));
            } catch (AutenticacionException error) {
                intercambio.getResponseHeaders().set("WWW-Authenticate", "Bearer");
                responder(intercambio, 401, error.getMessage());
            } catch (AccesoDenegadoException error) {
                responder(intercambio, 403, error.getMessage());
            } catch (NoSuchElementException error) {
                responder(intercambio, 404, error.getMessage());
            } catch (IllegalArgumentException error) {
                responder(intercambio, 400, error.getMessage());
            }
        }
    }

    private List<InformeConImagenes> consultar(HttpExchange intercambio) {
        String token = token(intercambio);
        String consultaHttp = intercambio.getRequestURI().getRawQuery();
        String paciente = valor(consultaHttp, "paciente");
        String solicitud = valor(consultaHttp, "solicitud");
        if ((paciente == null) == (solicitud == null)) {
            throw new IllegalArgumentException("Indique el paciente o la solicitud, solo uno de los dos");
        }
        if (paciente != null) {
            return consulta.consultarPorPaciente(token, paciente);
        }
        long id;
        try {
            id = Long.parseLong(solicitud);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("El identificador de la solicitud no es válido");
        }
        return List.of(consulta.consultar(token, id));
    }

    /** Token de la cabecera Bearer; si falta, el SSO lo rechazará como ausente. */
    private static String token(HttpExchange intercambio) {
        String cabecera = intercambio.getRequestHeaders().getFirst("Authorization");
        if (cabecera == null || !cabecera.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new AutenticacionException("Token ausente o formato no válido");
        }
        return cabecera.substring(7).strip();
    }

    private static String linea(InformeConImagenes resultado) {
        InformePrueba informe = resultado.informe();
        StringBuilder linea = new StringBuilder()
                .append("solicitud=").append(informe.idSolicitud())
                .append("&autor=").append(codificar(informe.idAutor()))
                .append("&finalizador=").append(codificar(informe.idFinalizador()))
                .append("&fecha=").append(codificar(informe.fechaFinalizacion().toString()))
                .append("&contenido=").append(codificar(informe.contenido()));
        for (ImagenEstudio imagen : resultado.imagenes()) {
            linea.append("&imagen=").append(codificar(imagen.modalidad() + " " + imagen.referencia()));
        }
        return linea.toString();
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

    private static void responder(HttpExchange intercambio, int estado, String mensaje) throws IOException {
        byte[] cuerpo = mensaje.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        intercambio.sendResponseHeaders(estado, cuerpo.length == 0 ? -1 : cuerpo.length);
        if (cuerpo.length > 0) {
            intercambio.getResponseBody().write(cuerpo);
        }
    }
}
