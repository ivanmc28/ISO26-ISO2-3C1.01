package es.uclm.esi.iso2.citas.paciente;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ServidorMisCitasTest {
    private HttpServer servidor;

    @BeforeEach
    void arrancar() throws Exception {
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("p", new UsuarioAutenticado("12345678Z", "Ana", Rol.PACIENTE));
        sso.registrar("m", new UsuarioAutenticado("m1", "Med", Rol.MEDICO));
        servidor = ServidorMisCitas.iniciar(0,
                new GestorCitasPaciente(List::of, Clock.systemUTC()), sso);
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    @ParameterizedTest
    @CsvSource({
        "GET, p, '', 200", "GET, x, '', 401", "GET, m, '', 403", "PUT, p, '', 405",
        "POST, p, accion=confirmar&id=abc, 400", "POST, p, accion=borrar&id=1, 400",
        "POST, p, accion=confirmar&id=1, 404", "POST, p, accion=cambio&id=1&motivo=x, 404",
        "POST, p, accion=cancelacion&id=1&motivo=x, 404"
    })
    void codigos(String metodo, String token, String cuerpo, int esperado) throws Exception {
        URI uri = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/mis-citas");
        HttpRequest peticion = HttpRequest.newBuilder(uri).header("Authorization", "Bearer " + token)
                .method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo)).build();
        try (HttpClient cliente = HttpClient.newHttpClient()) {
            assertEquals(esperado, cliente.send(peticion, HttpResponse.BodyHandlers.ofString()).statusCode());
        }
    }
}
