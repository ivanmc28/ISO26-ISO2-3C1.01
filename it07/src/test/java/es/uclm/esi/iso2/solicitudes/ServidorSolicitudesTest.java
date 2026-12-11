package es.uclm.esi.iso2.solicitudes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class ServidorSolicitudesTest {
    private static final String DNI = "12345678Z";

    private final HttpClient http = HttpClient.newHttpClient();
    private final SsoSimulado sso = new SsoSimulado();
    private SolicitudPruebas solicitudes;
    private HttpServer servidor;
    private String base;

    @BeforeEach
    void arrancar() throws IOException {
        solicitudes = new SolicitudPruebas(Set.of(DNI)::contains);
        for (Rol rol : Rol.values()) {
            sso.registrar(rol.name(), new UsuarioAutenticado(rol.name(), rol.name(), rol));
        }
        sso.registrar("OTRO", new UsuarioAutenticado("medico-02", "Otro médico", Rol.MEDICO));
        servidor = ServidorSolicitudes.iniciar(0, solicitudes, sso);
        base = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/solicitudes";
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
        http.close();
    }

    private HttpResponse<String> enviar(String metodo, String url, String autorizacion) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(URI.create(url))
                .method(metodo, HttpRequest.BodyPublishers.noBody());
        if (autorizacion != null) {
            peticion.header("Authorization", autorizacion);
        }
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    private SolicitudPrueba solicitar(String medico, String tipo) {
        return solicitudes.solicitar(medico, DNI, tipo, "Indicación", "Justificación", Prioridad.URGENTE);
    }

    private List<String> lineas(HttpResponse<String> respuesta) {
        return respuesta.body().lines().toList();
    }

    @Test
    @DisplayName("CP13-11 lista las solicitudes propias con su estado")
    void listaPropias() throws Exception {
        SolicitudPrueba a = solicitar("MEDICO", "TAC de tórax");
        solicitar("medico-02", "RM");
        SolicitudPrueba c = solicitar("MEDICO", "Eco");
        solicitudes.marcarCitada(c.getId());

        HttpResponse<String> r = enviar("GET", base, "Bearer MEDICO");

        assertEquals(200, r.statusCode());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("text/plain"));
        List<String> filas = lineas(r);
        assertEquals(2, filas.size());
        assertTrue(filas.get(0).startsWith("id=" + a.getId() + "&dni=" + DNI + "&tipoPrueba=TAC+de+t%C3%B3rax"
                + "&prioridad=URGENTE&estado=PENDIENTE&fecha="), filas.get(0));
        assertTrue(filas.get(1).contains("&estado=CITADA&"), filas.get(1));
    }

    @Test
    @DisplayName("CP13-12 cada médico solo ve las suyas")
    void soloLasPropias() throws Exception {
        solicitar("MEDICO", "TAC");
        solicitar("medico-02", "RM");

        List<String> otro = lineas(enviar("GET", base, "Bearer OTRO"));

        assertEquals(1, otro.size());
        assertTrue(otro.get(0).contains("tipoPrueba=RM"));
    }

    @ParameterizedTest
    @EnumSource(EstadoSolicitud.class)
    @DisplayName("CP13-13 filtra por estado")
    void filtraPorEstado(EstadoSolicitud estado) throws Exception {
        SolicitudPrueba citada = solicitar("MEDICO", "A");
        SolicitudPrueba realizada = solicitar("MEDICO", "B");
        SolicitudPrueba informada = solicitar("MEDICO", "C");
        SolicitudPrueba cancelada = solicitar("MEDICO", "D");
        solicitar("MEDICO", "E");
        solicitudes.marcarCitada(citada.getId());
        solicitudes.marcarCitada(realizada.getId());
        solicitudes.marcarRealizada(realizada.getId());
        solicitudes.marcarCitada(informada.getId());
        solicitudes.marcarRealizada(informada.getId());
        solicitudes.marcarConInforme(informada.getId());
        solicitudes.marcarCitada(cancelada.getId());
        solicitudes.marcarCancelada(cancelada.getId());

        List<String> filas = lineas(enviar("GET", base + "?estado=" + estado.name(), "Bearer MEDICO"));

        assertEquals(1, filas.size());
        assertTrue(filas.get(0).contains("&estado=" + estado.name() + "&"));
    }

    @Test
    @DisplayName("CP13-14 estado vacío o ausente equivale a todas, y sin resultados el cuerpo es vacío")
    void sinFiltroYSinResultados() throws Exception {
        assertEquals("", enviar("GET", base, "Bearer MEDICO").body());
        solicitar("MEDICO", "TAC");

        assertEquals(1, lineas(enviar("GET", base + "?estado=", "Bearer MEDICO")).size());
        assertEquals(1, lineas(enviar("GET", base + "?otro=1&estado=PENDIENTE", "Bearer MEDICO")).size());
        HttpResponse<String> vacia = enviar("GET", base + "?estado=CITADA", "Bearer MEDICO");
        assertEquals(200, vacia.statusCode());
        assertEquals("", vacia.body());
    }

    @ParameterizedTest
    @ValueSource(strings = {"HECHA", "pendiente", "CON%20INFORME", "TODOS"})
    @DisplayName("CP13-15 estado no válido")
    void estadoNoValido(String estado) throws Exception {
        solicitar("MEDICO", "TAC");

        assertEquals(400, enviar("GET", base + "?estado=" + estado, "Bearer MEDICO").statusCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Bearer otro", "Basic MEDICO"})
    @DisplayName("CP13-16 sesión obligatoria")
    void sesionObligatoria(String autorizacion) throws Exception {
        HttpResponse<String> r = enviar("GET", base, autorizacion.isEmpty() ? null : autorizacion);

        assertEquals(401, r.statusCode());
        assertEquals("Bearer", r.headers().firstValue("WWW-Authenticate").orElse(""));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, mode = EnumSource.Mode.EXCLUDE, names = "MEDICO")
    @DisplayName("CP13-17 solo médicos")
    void soloMedicos(Rol rol) throws Exception {
        solicitar("MEDICO", "TAC");

        HttpResponse<String> r = enviar("GET", base, "Bearer " + rol.name());

        assertEquals(403, r.statusCode());
        assertFalse(r.body().contains("TAC"));
    }

    @Test
    @DisplayName("CP13-18 método y ruta")
    void metodoYRuta() throws Exception {
        HttpResponse<String> metodo = enviar("PUT", base, "Bearer MEDICO");
        assertEquals(405, metodo.statusCode());
        assertEquals("GET, POST", metodo.headers().firstValue("Allow").orElse(""));
        assertEquals(405, enviar("DELETE", base, "Bearer MEDICO").statusCode());
        assertEquals(404, enviar("GET", base + "/otra", "Bearer MEDICO").statusCode());
    }

    private static final String FORMULARIO = "dni=12345678z&tipoPrueba=TAC+de+t%C3%B3rax"
            + "&indicacion=Dolor+tor%C3%A1cico&justificacion=Descartar+embolia&prioridad=PREFERENTE";

    private HttpResponse<String> solicitarPorWeb(String formulario, String autorizacion) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(URI.create(base))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formulario));
        if (autorizacion != null) {
            peticion.header("Authorization", autorizacion);
        }
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    @DisplayName("CP11-10 el médico registra una solicitud preferente a su nombre")
    void registraSolicitud() throws Exception {
        HttpResponse<String> r = solicitarPorWeb(FORMULARIO, "Bearer MEDICO");

        assertEquals(201, r.statusCode());
        assertEquals("id=1&estado=PENDIENTE", r.body());
        SolicitudPrueba guardada = solicitudes.buscarPorId(1);
        assertEquals("MEDICO", guardada.getIdMedico());
        assertEquals(DNI, guardada.getDniPaciente());
        assertEquals("TAC de tórax", guardada.getTipoPrueba());
        assertEquals("Dolor torácico", guardada.getIndicacionClinica());
        assertEquals("Descartar embolia", guardada.getJustificacion());
        assertEquals(Prioridad.PREFERENTE, guardada.getPrioridad());
        assertEquals(1, lineas(enviar("GET", base, "Bearer MEDICO")).size());
    }

    @ParameterizedTest
    @CsvSource({
        "dni, El DNI del paciente es obligatorio",
        "tipoPrueba, El tipo de prueba es obligatorio",
        "indicacion, La indicación clínica es obligatoria",
        "justificacion, La justificación es obligatoria",
        "prioridad, La prioridad es obligatoria"})
    @DisplayName("CP11-11 cada campo es obligatorio y no se registra nada")
    void camposObligatorios(String campo, String mensaje) throws Exception {
        String formulario = FORMULARIO.replaceAll(campo + "=[^&]*", campo + "=");

        HttpResponse<String> r = solicitarPorWeb(formulario, "Bearer MEDICO");

        assertEquals(400, r.statusCode());
        assertEquals(mensaje, r.body());
        assertEquals(List.of(), solicitudes.solicitudesDe(DNI));
    }

    @Test
    @DisplayName("CP11-12 prioridad no válida y paciente que no está de alta")
    void prioridadYPaciente() throws Exception {
        HttpResponse<String> prioridad = solicitarPorWeb(FORMULARIO.replace("PREFERENTE", "ALTA"), "Bearer MEDICO");
        assertEquals(400, prioridad.statusCode());
        assertEquals("La prioridad no es válida", prioridad.body());

        HttpResponse<String> paciente = solicitarPorWeb(FORMULARIO.replace("12345678z", "00000000T"),
                "Bearer MEDICO");
        assertEquals(409, paciente.statusCode());
        assertEquals("El paciente no está dado de alta", paciente.body());
        assertEquals(List.of(), solicitudes.solicitudesDe(DNI));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, mode = EnumSource.Mode.EXCLUDE, names = "MEDICO")
    @DisplayName("CP11-13 solo un médico con sesión puede solicitar pruebas")
    void soloMedicosSolicitan(Rol rol) throws Exception {
        HttpResponse<String> r = solicitarPorWeb(FORMULARIO, "Bearer " + rol.name());
        assertEquals(403, r.statusCode());
        assertEquals("Solo un médico puede solicitar pruebas", r.body());

        assertEquals(401, solicitarPorWeb(FORMULARIO, null).statusCode());
        assertEquals(List.of(), solicitudes.solicitudesDe(DNI));
    }
}
