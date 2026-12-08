package es.uclm.esi.iso2.solicitudes;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class ServidorSeguimientosTest {
    private static final String DNI = "12345678Z";
    private static final Clock HOY = Clock.fixed(Instant.parse("2027-01-15T10:00:00Z"), ZoneOffset.UTC);

    private final HttpClient http = HttpClient.newHttpClient();
    private final SsoSimulado sso = new SsoSimulado();
    private SolicitudPruebas solicitudes;
    private PrescripcionSeguimientos seguimientos;
    private HttpServer servidor;
    private String base;

    @BeforeEach
    void arrancar() throws IOException {
        ServicioPacientes pacientes = Set.of(DNI)::contains;
        solicitudes = new SolicitudPruebas(pacientes);
        seguimientos = new PrescripcionSeguimientos(pacientes, solicitudes);
        for (Rol rol : Rol.values()) {
            sso.registrar(rol.name(), new UsuarioAutenticado(rol.name(), rol.name(), rol));
        }
        servidor = ServidorSeguimientos.iniciar(0, seguimientos, sso, HOY);
        base = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/seguimientos";
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
        http.close();
    }

    private static Map<String, String> validos() {
        return new LinkedHashMap<>(Map.of("dni", DNI, "tipoPrueba", "TAC", "indicacion", "Nodulo",
                "justificacion", "Control", "prioridad", "PREFERENTE", "primeraRevision", "2027-02-01",
                "cada", "6", "unidad", "MESES", "revisiones", "3"));
    }

    private HttpResponse<String> enviar(String metodo, String url, String autorizacion, String cuerpo)
            throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(URI.create(url))
                .method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo));
        if (autorizacion != null) {
            peticion.header("Authorization", autorizacion);
        }
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> prescribir(Map<String, String> campos) throws Exception {
        String cuerpo = campos.entrySet().stream().map(c -> c.getKey() + "=" + c.getValue())
                .collect(Collectors.joining("&"));
        return enviar("POST", base, "Bearer MEDICO", cuerpo);
    }

    @ParameterizedTest
    @ValueSource(strings = {"DIAS", "SEMANAS", "MESES", "ANOS"})
    @DisplayName("CP12-19 prescripción autorizada y consulta")
    void prescripcionAutorizada(String unidad) throws Exception {
        Map<String, String> campos = validos();
        campos.put("unidad", unidad);

        assertEquals(201, prescribir(campos).statusCode());

        HttpResponse<String> lista = enviar("GET", base + "?dni=" + DNI, "Bearer MEDICO", "");
        assertEquals(200, lista.statusCode());
        assertEquals("tipoPrueba=TAC&prioridad=PREFERENTE&proxima=2027-02-01", lista.body());
        assertTrue(solicitudes.solicitudesDe(DNI).isEmpty());
    }

    @Test
    @DisplayName("CP12-19 prescripción hasta una fecha")
    void prescripcionHastaFecha() throws Exception {
        Map<String, String> campos = validos();
        campos.remove("revisiones");
        campos.put("fin", "2027-08-01");

        assertEquals(201, prescribir(campos).statusCode());
        assertEquals(2, seguimientos.activosDe(DNI).get(0).totalRevisiones());
    }

    @Test
    @DisplayName("CP12-32 la consulta no falla cuando el seguimiento termina su última revisión")
    void consultaTrasUltimaRevision() throws Exception {
        Map<String, String> campos = validos();
        campos.put("revisiones", "1");
        assertEquals(201, prescribir(campos).statusCode());
        seguimientos.generarNecesidades(LocalDate.of(2027, 2, 1));

        HttpResponse<String> lista = enviar("GET", base + "?dni=" + DNI, "Bearer MEDICO", "");

        assertEquals(200, lista.statusCode());
        assertEquals("", lista.body());
    }

    @Test
    @DisplayName("CP12-20 genera la solicitud si la revisión es hoy")
    void revisionHoy() throws Exception {
        Map<String, String> campos = validos();
        campos.put("primeraRevision", "2027-01-15");

        assertEquals(201, prescribir(campos).statusCode());
        assertEquals(1, solicitudes.solicitudesDe(DNI).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Bearer otro", "Basic MEDICO"})
    @DisplayName("CP12-21 sesión obligatoria")
    void sesionObligatoria(String autorizacion) throws Exception {
        HttpResponse<String> r = enviar("POST", base, autorizacion.isEmpty() ? null : autorizacion, "");

        assertEquals(401, r.statusCode());
        assertEquals("Bearer", r.headers().firstValue("WWW-Authenticate").orElse(""));
        assertTrue(seguimientos.activosDe(DNI).isEmpty());
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, mode = EnumSource.Mode.EXCLUDE, names = "MEDICO")
    @DisplayName("CP12-22 solo médicos")
    void soloMedicos(Rol rol) throws Exception {
        assertEquals(403, enviar("GET", base + "?dni=" + DNI, "Bearer " + rol.name(), "").statusCode());
    }

    @ParameterizedTest
    @CsvSource({"primeraRevision,2027-01-14", "primeraRevision,15/01/2027", "primeraRevision,''",
        "cada,0", "cada,1001", "cada,seis", "unidad,HORAS", "unidad,''", "prioridad,ALTA",
        "revisiones,''", "revisiones,tres", "fin,2027-08-01", "dni,''"})
    @DisplayName("CP12-23 datos no válidos")
    void datosNoValidos(String campo, String valor) throws Exception {
        Map<String, String> campos = validos();
        campos.put(campo, valor);

        assertEquals(400, prescribir(campos).statusCode());
        assertTrue(seguimientos.activosDe(DNI).isEmpty());
    }

    @Test
    @DisplayName("CP12-23 consulta sin DNI y sin resultados")
    void consultas() throws Exception {
        assertEquals(400, enviar("GET", base, "Bearer MEDICO", "").statusCode());
        HttpResponse<String> vacia = enviar("GET", base + "?dni=" + DNI, "Bearer MEDICO", "");
        assertEquals(200, vacia.statusCode());
        assertEquals("", vacia.body());
    }

    @Test
    @DisplayName("CP12-24 paciente no dado de alta")
    void pacienteDesconocido() throws Exception {
        Map<String, String> campos = validos();
        campos.put("dni", "00000000T");

        assertEquals(409, prescribir(campos).statusCode());
    }

    @Test
    @DisplayName("CP12-25 método, ruta y tamaño")
    void metodoRutaYTamano() throws Exception {
        assertEquals(405, enviar("DELETE", base, "Bearer MEDICO", "").statusCode());
        assertEquals(404, enviar("GET", base + "/otra", "Bearer MEDICO", "").statusCode());
        assertEquals(413, enviar("POST", base, "Bearer MEDICO", "x".repeat(4097)).statusCode());
    }
}
