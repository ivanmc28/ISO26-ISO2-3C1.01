package es.uclm.esi.iso2.informes.consulta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import auditoria.RegistroAccesoClinico;
import auditoria.ServicioAuditoriaAccesos;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.informes.AccesoAsistencial;
import es.uclm.esi.iso2.informes.ServicioInformes;
import es.uclm.esi.iso2.integracion.ris.ImagenEstudio;
import es.uclm.esi.iso2.integracion.ris.RisPacsSimulado;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Pruebas de la operación HTTP de CU16. Paciente A ({@code 11111111A}) con las solicitudes 1 y 2
 * finalizadas y la 3 realizada sin informe; paciente C ({@code 33333333C}) sin informes.
 * {@code med-1} tiene relación asistencial con A y C, pero no con B ({@code 22222222B}).
 */
class ServidorInformesTest {
    private static final String DNI_A = "11111111A";
    private static final String DNI_C = "33333333C";
    private static final Instant AHORA = Instant.parse("2026-12-08T09:00:00Z");
    private static final String CONTENIDO_ESPECIAL = "Nódulo & quiste = 4 mm\nSegunda línea +";

    private final HttpClient http = HttpClient.newHttpClient();
    private ServicioAuditoriaAccesos auditoria;
    private HttpServer servidor;
    private String base;

    @BeforeEach
    void arrancar() throws Exception {
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("t-med1", new UsuarioAutenticado("med-1", "Médica Uno", Rol.MEDICO));
        sso.registrar("t-adtvo", new UsuarioAutenticado("adtvo-1", "Administrativo", Rol.ADMINISTRATIVO));
        Set<String> relaciones = Set.of("med-1|" + DNI_A, "med-1|" + DNI_C);
        AccesoAsistencial acceso = (medico, dni) -> relaciones.contains(medico + "|" + dni);
        SolicitudPruebas solicitudes = new SolicitudPruebas(Set.of(DNI_A, "22222222B", DNI_C)::contains);
        ServicioInformes informes = new ServicioInformes(sso, acceso, solicitudes,
                Clock.fixed(AHORA, ZoneOffset.UTC));
        RisPacsSimulado ris = new RisPacsSimulado();

        finalizada(solicitudes, informes, "Sin hallazgos");
        finalizada(solicitudes, informes, CONTENIDO_ESPECIAL);
        realizada(solicitudes, DNI_A);
        realizada(solicitudes, DNI_C);
        ris.almacenar(new ImagenEstudio("1", "RX", "pacs://1/pa"));
        ris.almacenar(new ImagenEstudio("1", "RX", "pacs://1/lateral"));

        auditoria = new ServicioAuditoriaAccesos(Clock.fixed(AHORA, ZoneOffset.UTC));
        ConsultaInformes consulta = new ConsultaInformes(sso, acceso, solicitudes, informes, ris, auditoria);
        servidor = ServidorInformes.iniciar(0, consulta);
        base = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/informes";
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
        http.close();
    }

    @Test
    @DisplayName("CP-CU16-22 · consulta por paciente: un informe por línea con sus imágenes")
    void consultaPorPaciente() throws Exception {
        HttpResponse<String> respuesta = enviar("GET", base + "?paciente=11111111A", "Bearer t-med1");

        assertEquals(200, respuesta.statusCode());
        List<String> lineas = respuesta.body().lines().toList();
        assertEquals(2, lineas.size());
        assertEquals("solicitud=1&autor=med-1&finalizador=med-1&fecha=2026-12-08T09%3A00%3A00Z"
                + "&contenido=Sin+hallazgos&imagen=RX+pacs%3A%2F%2F1%2Fpa&imagen=RX+pacs%3A%2F%2F1%2Flateral",
                lineas.get(0));
        assertTrue(lineas.get(1).startsWith("solicitud=2&"));
        assertFalse(lineas.get(1).contains("imagen="));
        assertEquals(1, auditoria.obtenerTodos().size());
    }

    @Test
    @DisplayName("CP-CU16-23 · consulta por solicitud con un contenido que incluye separadores")
    void consultaPorSolicitudCodificaElContenido() throws Exception {
        HttpResponse<String> respuesta = enviar("GET", base + "?solicitud=2", "Bearer t-med1");

        assertEquals(200, respuesta.statusCode());
        assertEquals(1, respuesta.body().lines().count());
        assertEquals(CONTENIDO_ESPECIAL, campo(respuesta.body(), "contenido"));
    }

    @Test
    @DisplayName("CP-CU16-24 · paciente sin informes finalizados: 200 con cuerpo vacío")
    void pacienteSinInformes() throws Exception {
        HttpResponse<String> respuesta = enviar("GET", base + "?paciente=" + DNI_C, "Bearer t-med1");

        assertEquals(200, respuesta.statusCode());
        assertEquals("", respuesta.body());
    }

    @ParameterizedTest(name = "CP-CU16-25 · cabecera «{0}» → 401")
    @ValueSource(strings = {"SIN_CABECERA", "Bearer desconocido", "Basic dDptZWQx"})
    void exigeSesion(String autorizacion) throws Exception {
        HttpResponse<String> respuesta = enviar("GET", base + "?solicitud=1",
                "SIN_CABECERA".equals(autorizacion) ? null : autorizacion);

        assertEquals(401, respuesta.statusCode());
        assertEquals("Bearer", respuesta.headers().firstValue("WWW-Authenticate").orElseThrow());
        assertTrue(auditoria.obtenerTodos().isEmpty());
    }

    @ParameterizedTest(name = "CP-CU16-26 · {0} sobre {1} → 403")
    @CsvSource({"t-adtvo, paciente=11111111A", "t-med1, paciente=22222222B", "t-adtvo, solicitud=1"})
    void deniegaElAcceso(String token, String parametro) throws Exception {
        HttpResponse<String> respuesta = enviar("GET", base + "?" + parametro, "Bearer " + token);

        assertEquals(403, respuesta.statusCode());
        assertFalse(respuesta.body().contains("solicitud="));
        List<RegistroAccesoClinico> registros = auditoria.obtenerTodos();
        assertEquals(1, registros.size());
        assertFalse(registros.get(0).autorizado());
    }

    @ParameterizedTest(name = "CP-CU16-27 · solicitud {0} → 404 «{1}»")
    @CsvSource({"99, Solicitud inexistente", "3, La prueba no tiene un informe finalizado"})
    void informeNoEncontrado(String solicitud, String mensaje) throws Exception {
        HttpResponse<String> respuesta = enviar("GET", base + "?solicitud=" + solicitud, "Bearer t-med1");

        assertEquals(404, respuesta.statusCode());
        assertEquals(mensaje, respuesta.body());
    }

    @ParameterizedTest(name = "CP-CU16-28 · consulta «{0}» → 400")
    @ValueSource(strings = {"", "?paciente=", "?paciente=11111111A&solicitud=1", "?solicitud=abc",
        "?solicitud=0", "?solicitud=-1", "?otro=1"})
    void rechazaParametrosNoValidos(String consulta) throws Exception {
        HttpResponse<String> respuesta = enviar("GET", base + consulta, "Bearer t-med1");

        assertEquals(400, respuesta.statusCode());
        assertTrue(auditoria.obtenerTodos().isEmpty());
    }

    @Test
    @DisplayName("CP-CU16-29 · método y ruta no válidos")
    void metodoYRuta() throws Exception {
        for (String metodo : List.of("POST", "DELETE", "PUT")) {
            HttpResponse<String> respuesta = enviar(metodo, base + "?solicitud=1", "Bearer t-med1");
            assertEquals(405, respuesta.statusCode());
            assertEquals("GET", respuesta.headers().firstValue("Allow").orElseThrow());
        }
        assertEquals(404, enviar("GET", base + "/1", "Bearer t-med1").statusCode());
        assertTrue(auditoria.obtenerTodos().isEmpty());
    }

    private HttpResponse<String> enviar(String metodo, String url, String autorizacion) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(URI.create(url))
                .method(metodo, HttpRequest.BodyPublishers.noBody());
        if (autorizacion != null) {
            peticion.header("Authorization", autorizacion);
        }
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String campo(String linea, String nombre) {
        List<String> valores = new ArrayList<>();
        for (String par : linea.split("&")) {
            String[] partes = par.split("=", 2);
            if (partes[0].equals(nombre)) {
                valores.add(URLDecoder.decode(partes[1], StandardCharsets.UTF_8));
            }
        }
        assertEquals(1, valores.size());
        return valores.get(0);
    }

    private static long realizada(SolicitudPruebas solicitudes, String dni) {
        long id = solicitudes.solicitar("med-1", dni, "Radiografía de tórax", "Tos", "Descartar neumonía",
                Prioridad.ORDINARIO).getId();
        solicitudes.marcarCitada(id);
        solicitudes.marcarRealizada(id);
        return id;
    }

    private static void finalizada(SolicitudPruebas solicitudes, ServicioInformes informes, String contenido) {
        long id = realizada(solicitudes, DNI_A);
        informes.guardarBorrador("t-med1", id, contenido);
        informes.finalizarInforme("t-med1", id);
    }
}
