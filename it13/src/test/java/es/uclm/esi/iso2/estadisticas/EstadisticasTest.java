package es.uclm.esi.iso2.estadisticas;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.citas.Cita;
import es.uclm.esi.iso2.integracion.sso.*;
import es.uclm.esi.iso2.solicitudes.*;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EstadisticasTest {
    private static final LocalDate DIA = LocalDate.of(2026, 12, 1);
    private final UsuarioAutenticado medico = new UsuarioAutenticado("m1", "M", Rol.MEDICO);
    private final UsuarioAutenticado admin = new UsuarioAutenticado("a", "A", Rol.ADMINISTRADOR);
    private CalculadoraEstadisticas calculadora;

    @BeforeEach
    void preparar() {
        SolicitudPruebas solicitudes = new SolicitudPruebas(dni -> true,
                Clock.fixed(DIA.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
        SolicitudPrueba primera = solicitudes.solicitar("m1", "11111111H", "TAC", "i", "j", Prioridad.URGENTE);
        solicitudes.solicitar("m1", "11111111H", "RM", "i", "j", Prioridad.ORDINARIO);
        solicitudes.solicitar("m2", "22222222J", "TAC", "i", "j", Prioridad.ORDINARIO);
        Cita cita = new Cita(primera, new Hueco("h", "m9", DIA.plusDays(4), LocalTime.of(9, 0), LocalTime.of(10, 0)));
        calculadora = new CalculadoraEstadisticas(solicitudes::listar, () -> List.of(cita));
    }

    @Test
    @DisplayName("CU19-P01 solo cuentan las solicitudes del médico")
    void delMedico() {
        Estadisticas e = calculadora.deMedico(medico, DIA, DIA);
        assertEquals(2, e.solicitudes());
        assertEquals(Map.of("TAC", 1L, "RM", 1L), e.porTipo());
        assertEquals(1, e.citadas());
        assertEquals(4.0, e.esperaMediaDias());
    }

    @Test
    @DisplayName("CU41-P01 totales de todos los usuarios")
    void globales() {
        Estadisticas e = calculadora.globales(admin, DIA.minusDays(1), DIA.plusDays(1));
        assertEquals(3, e.solicitudes());
        assertEquals(2, e.medicos());
        assertEquals(2, e.pacientes());
        assertEquals(Map.of("URGENTE", 1L, "ORDINARIO", 2L), e.porPrioridad());
    }

    @ParameterizedTest
    @CsvSource({"2026-11-01,2026-11-30", "2026-12-02,2026-12-31"})
    @DisplayName("CU19-P02 fuera del periodo no hay datos")
    void fueraDelPeriodo(LocalDate desde, LocalDate hasta) {
        Estadisticas e = calculadora.globales(admin, desde, hasta);
        assertEquals(0, e.solicitudes());
        assertNull(e.esperaMediaDias());
    }

    @Test
    @DisplayName("CU19-P03 y CU41-P02 rol o periodo no válidos")
    void errores() {
        assertThrows(AccesoDenegadoException.class, () -> calculadora.globales(medico, DIA, DIA));
        assertThrows(AccesoDenegadoException.class, () -> calculadora.deMedico(admin, DIA, DIA));
        assertThrows(AccesoDenegadoException.class, () -> calculadora.deMedico(null, DIA, DIA));
        assertThrows(IllegalArgumentException.class, () -> calculadora.deMedico(medico, DIA, DIA.minusDays(1)));
        assertThrows(IllegalArgumentException.class, () -> calculadora.deMedico(medico, null, DIA));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "GET|m|mias?desde=2026-12-01&hasta=2026-12-01|200", "GET|a|globales?desde=2026-12-01&hasta=2026-12-01|200",
        "GET|a|globales?desde=2026-11-01&hasta=2026-11-02|200", "GET|x|mias|401",
        "GET|m|globales?desde=2026-12-01&hasta=2026-12-01|403", "GET|m|mias?desde=ayer|400",
        "GET|m|mias|400", "POST|m|mias|405", "GET|m|otra|404"
    })
    void api(String metodo, String token, String ruta, int esperado) throws Exception {
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("m", medico);
        sso.registrar("a", admin);
        HttpServer servidor = ServidorEstadisticas.iniciar(0, calculadora, sso);
        URI uri = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/estadisticas/" + ruta);
        try (HttpClient cliente = HttpClient.newHttpClient()) {
            HttpRequest peticion = HttpRequest.newBuilder(uri).header("Authorization", "Bearer " + token)
                    .method(metodo, HttpRequest.BodyPublishers.noBody()).build();
            assertEquals(esperado, cliente.send(peticion, HttpResponse.BodyHandlers.ofString()).statusCode());
        } finally {
            servidor.stop(0);
        }
    }
}
