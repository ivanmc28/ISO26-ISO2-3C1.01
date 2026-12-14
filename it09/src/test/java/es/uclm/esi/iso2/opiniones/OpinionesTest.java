package es.uclm.esi.iso2.opiniones;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.sso.*;
import java.net.URI;
import java.net.http.*;
import java.time.Clock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class OpinionesTest {
    private final UsuarioAutenticado paciente = new UsuarioAutenticado("12345678Z", "Ana", Rol.PACIENTE);
    private final RegistroOpiniones registro = new RegistroOpiniones(Clock.systemUTC());

    @Test
    @DisplayName("CU09-P01 se registran una incidencia y una encuesta")
    void registra() {
        registro.comunicarIncidencia(paciente, " La sala estaba cerrada ");
        registro.responderEncuesta(paciente, 4, null);
        assertEquals(2, registro.listar().size());
        assertEquals("La sala estaba cerrada", registro.listar().get(0).texto());
        assertEquals(4, registro.listar().get(1).puntuacion());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 5})
    @DisplayName("CU09-P02 puntuaciones en el límite válidas")
    void limitesValidos(int puntuacion) {
        assertEquals(puntuacion, registro.responderEncuesta(paciente, puntuacion, "x".repeat(500)).puntuacion());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6})
    @DisplayName("CU09-P03 puntuaciones fuera de rango")
    void limitesNoValidos(int puntuacion) {
        assertThrows(IllegalArgumentException.class, () -> registro.responderEncuesta(paciente, puntuacion, ""));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("CU09-P04 la incidencia necesita descripción")
    void sinDescripcion(String texto) {
        assertThrows(IllegalArgumentException.class, () -> registro.comunicarIncidencia(paciente, texto));
    }

    @Test
    @DisplayName("CU09-P05 texto demasiado largo u otro rol")
    void rechazos() {
        UsuarioAutenticado medico = new UsuarioAutenticado("m", "M", Rol.MEDICO);
        assertThrows(IllegalArgumentException.class,
                () -> registro.comunicarIncidencia(paciente, "x".repeat(501)));
        assertThrows(AccesoDenegadoException.class, () -> registro.comunicarIncidencia(medico, "x"));
        assertThrows(AccesoDenegadoException.class, () -> registro.responderEncuesta(null, 3, ""));
        assertTrue(registro.listar().isEmpty());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "POST|p|tipo=incidencia&texto=Fallo|201", "POST|p|tipo=encuesta&puntuacion=3&texto=|201",
        "POST|p|tipo=encuesta&puntuacion=&texto=|400", "POST|p|tipo=otro|400", "POST|x|tipo=otro|401",
        "POST|m|tipo=incidencia&texto=Fallo|403", "GET|p|''|405"
    })
    void api(String metodo, String token, String cuerpo, int esperado) throws Exception {
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("p", paciente);
        sso.registrar("m", new UsuarioAutenticado("m", "M", Rol.MEDICO));
        HttpServer servidor = ServidorOpiniones.iniciar(0, registro, sso);
        URI uri = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/opiniones");
        try (HttpClient cliente = HttpClient.newHttpClient()) {
            HttpRequest peticion = HttpRequest.newBuilder(uri).header("Authorization", "Bearer " + token)
                    .method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo)).build();
            assertEquals(esperado, cliente.send(peticion, HttpResponse.BodyHandlers.ofString()).statusCode());
        } finally {
            servidor.stop(0);
        }
    }
}
