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

class ServidorInformesEsperasTest {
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
        List<SolicitudEspera> solicitudes = List.of(
                new SolicitudEspera("S-1", "TAC", LocalDate.of(2027, 1, 9), LocalDate.of(2027, 1, 30)),
                new SolicitudEspera("S-2", "TAC", LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 14)),
                new SolicitudEspera("S-3", "Resonancia", LocalDate.of(2027, 1, 11), LocalDate.of(2027, 1, 21)),
                new SolicitudEspera("S-4", "TAC", LocalDate.of(2027, 1, 11), null),
                new SolicitudEspera("S-5", "TAC", LocalDate.of(2027, 1, 12), LocalDate.of(2027, 1, 13)));
        servidor = ServidorInformes.iniciar(0, new InformeOcupacion(List::of),
                new InformeTiemposEspera(() -> solicitudes), new InformeCancelaciones(List::of), sso);
        base = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/informes/esperas";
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
    @DisplayName("CP31-20 devuelve los tiempos de espera del periodo, límites incluidos")
    void tiemposDelPeriodo() throws Exception {
        HttpResponse<String> r = enviar("GET", base + PERIODO, "Bearer ADMINISTRATIVO");

        assertEquals(200, r.statusCode());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("text/plain"));
        assertEquals("solicitudes=3&conCita=2&medio=7.00&maximo=10", r.body());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "&tipo=tac | solicitudes=2&conCita=1&medio=4.00&maximo=4",
        "&tipo=Resonancia | solicitudes=1&conCita=1&medio=10.00&maximo=10",
        "&tipo=Ecografía | solicitudes=0&conCita=0&medio=0.00&maximo=0",
        "&tipo= | solicitudes=3&conCita=2&medio=7.00&maximo=10"})
    @DisplayName("CP31-21 filtra por tipo de prueba; sin tipo cuenta todas")
    void filtraPorTipo(String tipo, String esperado) throws Exception {
        HttpResponse<String> r = enviar("GET", base + PERIODO + tipo.replace("í", "%C3%AD"), "Bearer ADMINISTRATIVO");

        assertEquals(200, r.statusCode());
        assertEquals(esperado, r.body());
    }

    @Test
    @DisplayName("CP31-22 exporta el mismo informe en CSV para descargarlo")
    void exportaCsv() throws Exception {
        HttpResponse<String> r = enviar("GET", base + PERIODO + "&tipo=TAC&formato=csv", "Bearer ADMINISTRATIVO");

        assertEquals(200, r.statusCode());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("text/csv"));
        assertTrue(r.headers().firstValue("Content-Disposition").orElse("").contains("tiempos-espera.csv"));
        assertEquals("desde,hasta,tipoPrueba,solicitudes,conCita,medioDias,maximoDias\n"
                + "2027-01-10,2027-01-11,TAC,2,1,4.00,4" + System.lineSeparator(), r.body());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "?hasta=2027-01-11 | El periodo es obligatorio",
        "?desde=2027-01-10&hasta= | El periodo es obligatorio",
        "?desde=10/01/2027&hasta=2027-01-11 | La fecha inicial no es válida (AAAA-MM-DD)",
        "?desde=2027-01-10&hasta=2027-02-30 | La fecha final no es válida (AAAA-MM-DD)",
        "?desde=2027-01-12&hasta=2027-01-11 | El fin del periodo no puede ser anterior al inicio",
        "?desde=2027-01-10&hasta=2027-01-11&formato=pdf | El formato no es válido"})
    @DisplayName("CP31-23 periodo o formato no válidos")
    void periodoNoValido(String consulta, String mensaje) throws Exception {
        HttpResponse<String> r = enviar("GET", base + consulta, "Bearer ADMINISTRATIVO");

        assertEquals(400, r.statusCode());
        assertEquals(mensaje, r.body());
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, mode = EnumSource.Mode.EXCLUDE, names = "ADMINISTRATIVO")
    @DisplayName("CP31-24 solo el personal administrativo")
    void soloAdministrativos(Rol rol) throws Exception {
        HttpResponse<String> r = enviar("GET", base + PERIODO, "Bearer " + rol.name());

        assertEquals(403, r.statusCode());
        assertEquals("Solo el personal administrativo puede generar informes de tiempos de espera", r.body());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Bearer otro"})
    @DisplayName("CP31-25 sesión obligatoria")
    void sesionObligatoria(String autorizacion) throws Exception {
        HttpResponse<String> r = enviar("GET", base + PERIODO, autorizacion.isEmpty() ? null : autorizacion);

        assertEquals(401, r.statusCode());
    }

    @Test
    @DisplayName("CP31-26 método y ruta")
    void metodoYRuta() throws Exception {
        assertEquals(405, enviar("POST", base + PERIODO, "Bearer ADMINISTRATIVO").statusCode());
        assertEquals(404, enviar("GET", base + "/otra", "Bearer ADMINISTRATIVO").statusCode());
    }

    @Test
    @DisplayName("CP31-27 los datos de demostración tienen solicitudes con y sin cita de los tres tipos")
    void datosDeDemostracion() {
        LocalDate hoy = LocalDate.of(2027, 1, 31);
        InformeTiemposEspera informe = new InformeTiemposEspera(() -> ServidorInformes.solicitudesDemostracion(hoy));

        ResultadoEsperas todas = informe.generar(hoy.minusDays(30), hoy, null);
        assertEquals(30, todas.solicitudes());
        assertTrue(todas.conCita() > 0 && todas.conCita() < 30, todas.toString());
        for (String tipo : List.of("TAC", "Resonancia", "Ecografía")) {
            assertEquals(10, informe.generar(hoy.minusDays(30), hoy, tipo).solicitudes());
        }
    }
}
