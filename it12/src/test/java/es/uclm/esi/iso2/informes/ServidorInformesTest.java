package es.uclm.esi.iso2.informes;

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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class ServidorInformesTest {
    private static final String PERIODO = "?desde=2027-01-10&hasta=2027-01-11";

    private final HttpClient http = HttpClient.newHttpClient();
    private final SsoSimulado sso = new SsoSimulado();
    private HttpServer servidor;
    private String base;

    @BeforeEach
    void arrancar() throws IOException {
        for (Rol rol : Rol.values()) {
            sso.registrar(rol.name(), new UsuarioAutenticado(rol.name(), rol.name(), rol));
        }
        List<DatosAgenda> agendas = List.of(
                new DatosAgenda("TAC-1", "TAC; sala 1", List.of(
                        franja("2027-01-09T09:00", true),
                        franja("2027-01-10T09:00", true),
                        franja("2027-01-10T09:30", false),
                        franja("2027-01-11T09:00", true),
                        franja("2027-01-11T09:30", true),
                        franja("2027-01-12T09:00", true))),
                new DatosAgenda("RM-1", "Resonancia", List.of()));
        servidor = ServidorInformes.iniciar(0, new InformeOcupacion(() -> agendas), sso);
        base = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/informes/ocupacion";
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
        http.close();
    }

    private static Franja franja(String inicio, boolean ocupada) {
        return new Franja(LocalDateTime.parse(inicio), ocupada);
    }

    private HttpResponse<String> enviar(String metodo, String url, String autorizacion) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(URI.create(url))
                .method(metodo, HttpRequest.BodyPublishers.noBody());
        if (autorizacion != null) {
            peticion.header("Authorization", autorizacion);
        }
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    @DisplayName("CP30-20 devuelve la ocupación de cada agenda en el periodo, límites incluidos")
    void ocupacionDelPeriodo() throws Exception {
        HttpResponse<String> r = enviar("GET", base + PERIODO, "Bearer ADMINISTRATIVO");

        assertEquals(200, r.statusCode());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("text/plain"));
        assertEquals(List.of(
                "id=TAC-1&nombre=TAC%3B+sala+1&franjas=4&ocupadas=3&porcentaje=75.00",
                "id=RM-1&nombre=Resonancia&franjas=0&ocupadas=0&porcentaje=0.00"), r.body().lines().toList());
    }

    @Test
    @DisplayName("CP30-21 exporta el mismo informe en CSV para descargarlo")
    void exportaCsv() throws Exception {
        HttpResponse<String> r = enviar("GET", base + PERIODO + "&formato=csv", "Bearer ADMINISTRATIVO");

        assertEquals(200, r.statusCode());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("text/csv"));
        assertTrue(r.headers().firstValue("Content-Disposition").orElse("").contains("ocupacion-agendas.csv"));
        assertEquals("id;nombre;franjas;ocupadas;porcentaje\nTAC-1;\"TAC; sala 1\";4;3;75.00\n"
                + "RM-1;Resonancia;0;0;0.00\n", r.body());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "?hasta=2027-01-11 | El periodo es obligatorio",
        "?desde=2027-01-10&hasta= | El periodo es obligatorio",
        "?desde=10/01/2027&hasta=2027-01-11 | La fecha inicial no es válida (AAAA-MM-DD)",
        "?desde=2027-01-10&hasta=2027-02-30 | La fecha final no es válida (AAAA-MM-DD)",
        "?desde=2027-01-12&hasta=2027-01-11 | La fecha inicial no puede ser posterior a la final",
        "?desde=2027-01-10&hasta=2027-01-11&formato=pdf | El formato no es válido"})
    @DisplayName("CP30-22 periodo o formato no válidos")
    void periodoNoValido(String consulta, String mensaje) throws Exception {
        HttpResponse<String> r = enviar("GET", base + consulta, "Bearer ADMINISTRATIVO");

        assertEquals(400, r.statusCode());
        assertEquals(mensaje, r.body());
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, mode = EnumSource.Mode.EXCLUDE, names = "ADMINISTRATIVO")
    @DisplayName("CP30-23 solo el personal administrativo")
    void soloAdministrativos(Rol rol) throws Exception {
        HttpResponse<String> r = enviar("GET", base + PERIODO, "Bearer " + rol.name());

        assertEquals(403, r.statusCode());
        assertEquals("Solo el personal administrativo puede generar informes de ocupación", r.body());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Bearer otro", "Basic ADMINISTRATIVO"})
    @DisplayName("CP30-24 sesión obligatoria")
    void sesionObligatoria(String autorizacion) throws Exception {
        HttpResponse<String> r = enviar("GET", base + PERIODO, autorizacion.isEmpty() ? null : autorizacion);

        assertEquals(401, r.statusCode());
        assertEquals("Bearer", r.headers().firstValue("WWW-Authenticate").orElse(""));
    }

    @Test
    @DisplayName("CP30-25 método y ruta")
    void metodoYRuta() throws Exception {
        HttpResponse<String> metodo = enviar("POST", base + PERIODO, "Bearer ADMINISTRATIVO");
        assertEquals(405, metodo.statusCode());
        assertEquals("GET", metodo.headers().firstValue("Allow").orElse(""));
        assertEquals(404, enviar("GET", base + "/otra", "Bearer ADMINISTRATIVO").statusCode());
    }

    @Test
    @DisplayName("CP30-26 los datos de demostración cubren el periodo con agendas parcialmente ocupadas")
    void datosDeDemostracion() {
        LocalDate hoy = LocalDate.of(2027, 1, 15);
        List<OcupacionAgenda> informe = new InformeOcupacion(() -> ServidorInformes.demostracion(hoy))
                .generar(hoy, hoy);

        assertEquals(3, informe.size());
        for (OcupacionAgenda o : informe) {
            assertEquals(8, o.franjasTotales());
            assertTrue(o.porcentaje() > 0 && o.porcentaje() < 100, o.toString());
        }
    }
}
