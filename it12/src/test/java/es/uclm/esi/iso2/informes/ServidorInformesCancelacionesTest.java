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
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class ServidorInformesCancelacionesTest {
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
        List<Cancelacion> cancelaciones = List.of(
                new Cancelacion("C-1", LocalDate.of(2027, 1, 9), "Duplicada", "Personal"),
                new Cancelacion("C-2", LocalDate.of(2027, 1, 10), "Avería; sala 2", "Personal"),
                new Cancelacion("C-3", LocalDate.of(2027, 1, 11), " Petición del paciente ", "Paciente"),
                new Cancelacion("C-4", LocalDate.of(2027, 1, 11), "Petición del paciente", "Paciente"),
                new Cancelacion("C-5", LocalDate.of(2027, 1, 12), "Duplicada", "Personal"));
        servidor = ServidorInformes.iniciar(0, new InformeOcupacion(List::of), new InformeTiemposEspera(List::of),
                new InformeCancelaciones(() -> cancelaciones), sso);
        base = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/informes/cancelaciones";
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

    @Test
    @DisplayName("CP32-20 devuelve las cancelaciones del periodo por motivo, límites incluidos")
    void cancelacionesDelPeriodo() throws Exception {
        HttpResponse<String> r = enviar("GET", base + PERIODO, "Bearer ADMINISTRATIVO");

        assertEquals(200, r.statusCode());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("text/plain"));
        assertEquals(List.of(
                "motivo=Aver%C3%ADa%3B+sala+2&cancelaciones=1&porcentaje=33.33",
                "motivo=Petici%C3%B3n+del+paciente&cancelaciones=2&porcentaje=66.67"), r.body().lines().toList());
    }

    @Test
    @DisplayName("CP32-21 periodo sin cancelaciones")
    void periodoVacio() throws Exception {
        HttpResponse<String> r = enviar("GET", base + "?desde=2027-02-01&hasta=2027-02-28", "Bearer ADMINISTRATIVO");

        assertEquals(200, r.statusCode());
        assertEquals("", r.body());
    }

    @Test
    @DisplayName("CP32-22 exporta el mismo informe en CSV para descargarlo")
    void exportaCsv() throws Exception {
        HttpResponse<String> r = enviar("GET", base + PERIODO + "&formato=csv", "Bearer ADMINISTRATIVO");

        assertEquals(200, r.statusCode());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("text/csv"));
        assertTrue(r.headers().firstValue("Content-Disposition").orElse("").contains("cancelaciones.csv"));
        assertEquals("motivo;cancelaciones;porcentaje\n\"Avería; sala 2\";1;33.33\n"
                + "Petición del paciente;2;66.67\nTOTAL;3;100.00\n", r.body());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "?hasta=2027-01-11 | El periodo es obligatorio",
        "?desde=10/01/2027&hasta=2027-01-11 | La fecha inicial no es válida (AAAA-MM-DD)",
        "?desde=2027-01-10&hasta=2027-02-30 | La fecha final no es válida (AAAA-MM-DD)",
        "?desde=2027-01-12&hasta=2027-01-11 | La fecha inicial no puede ser posterior a la final",
        "?desde=2027-01-10&hasta=2027-01-11&formato=pdf | El formato no es válido"})
    @DisplayName("CP32-23 periodo o formato no válidos")
    void periodoNoValido(String consulta, String mensaje) throws Exception {
        HttpResponse<String> r = enviar("GET", base + consulta, "Bearer ADMINISTRATIVO");

        assertEquals(400, r.statusCode());
        assertEquals(mensaje, r.body());
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, mode = EnumSource.Mode.EXCLUDE, names = "ADMINISTRATIVO")
    @DisplayName("CP32-24 solo el personal administrativo")
    void soloAdministrativos(Rol rol) throws Exception {
        HttpResponse<String> r = enviar("GET", base + PERIODO, "Bearer " + rol.name());

        assertEquals(403, r.statusCode());
        assertEquals("Solo el personal administrativo puede generar informes de cancelaciones", r.body());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Bearer otro"})
    @DisplayName("CP32-25 sesión obligatoria")
    void sesionObligatoria(String autorizacion) throws Exception {
        HttpResponse<String> r = enviar("GET", base + PERIODO, autorizacion.isEmpty() ? null : autorizacion);

        assertEquals(401, r.statusCode());
    }

    @Test
    @DisplayName("CP32-26 método y ruta")
    void metodoYRuta() throws Exception {
        assertEquals(405, enviar("POST", base + PERIODO, "Bearer ADMINISTRATIVO").statusCode());
        assertEquals(404, enviar("GET", base + "/otra", "Bearer ADMINISTRATIVO").statusCode());
    }

    @Test
    @DisplayName("CP32-27 los datos de demostración reparten las cancelaciones del último mes en cuatro motivos")
    void datosDeDemostracion() {
        LocalDate hoy = LocalDate.of(2027, 1, 31);
        ResumenCancelaciones r = new InformeCancelaciones(() -> ServidorInformes.cancelacionesDemostracion(hoy))
                .generar(hoy.minusDays(30), hoy);

        assertEquals(24, r.total());
        assertEquals(4, r.porMotivo().size());
        assertEquals(12, r.porMotivo().get("Petición del paciente"));
    }
}
