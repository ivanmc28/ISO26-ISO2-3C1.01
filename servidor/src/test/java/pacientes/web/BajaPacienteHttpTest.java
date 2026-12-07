package pacientes.web;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import pacientes.CambioPaciente;
import pacientes.Paciente;
import pacientes.RegistroPacientes;

class BajaPacienteHttpTest {
    private static final String DNI = "12345678Z";
    private static final String RUTA_BAJA = "/pacientes/baja";
    private static final String SESION_ADMISION = "Bearer sesion-admision";
    private static final Instant HORA = Instant.parse("2026-12-03T17:00:00Z");
    private static final List<CambioPaciente> HISTORIAL = List.of(new CambioPaciente(DNI, DNI, "admision-01", HORA));

    private RegistroPacientes registro;
    private SsoSimulado sso;
    private HttpServer servidor;
    private HttpClient cliente;

    @BeforeEach
    void prepararServidorYFicha() throws Exception {
        registro = new RegistroPacientes(Clock.fixed(HORA, ZoneOffset.UTC));
        registro.darDeAlta(new Paciente(DNI, "Ana", "López", 32, "600000000"));
        registro.modificar(DNI, new Paciente(DNI, "Ana", "López", 32, "600000001"), "admision-01");
        sso = new SsoSimulado();
        sso.registrar("sesion-admision", new UsuarioAutenticado("admision-01", "Admisión", Rol.ADMINISTRATIVO));
        servidor = ServidorAdmision.iniciar(0, registro, sso);
        cliente = HttpClient.newHttpClient();
    }

    @AfterEach
    void cerrarServidorYCliente() {
        if (servidor != null) {
            servidor.stop(0);
        }
        if (cliente != null) {
            cliente.close();
        }
    }

    @Test
    @DisplayName("CP22-10 · La baja por HTTP conserva una ficha consultable")
    void daDeBajaPorDniCodificadoConSesionDeAdmision() throws Exception {
        var respuesta = enviar("POST", RUTA_BAJA + "?dni=%2012345678z%20", SESION_ADMISION);
        var consulta = enviar("GET", "/pacientes?dni=" + DNI, SESION_ADMISION);

        assertEquals(200, respuesta.statusCode());
        assertEquals("Paciente dado de baja correctamente", respuesta.body());
        assertEquals("text/plain; charset=utf-8", respuesta.headers().firstValue("Content-Type").orElseThrow());
        assertEquals(200, consulta.statusCode());
        assertEquals("dni=12345678Z&nombre=Ana&apellido=L%C3%B3pez&edad=32&telefono=600000001", consulta.body());
        comprobarFichaEHistorial(false);
    }

    @ParameterizedTest(name = "CP22-11 · DNI ausente en [{0}] devuelve 400")
    @ValueSource(strings = {RUTA_BAJA, RUTA_BAJA + "?dni=", RUTA_BAJA + "?dni=%20"})
    void rechazaDniAusenteSinCambios(String ruta) throws Exception {
        var respuesta = enviar("POST", ruta, SESION_ADMISION);

        assertEquals(400, respuesta.statusCode());
        assertEquals("El DNI actual es obligatorio", respuesta.body());
        comprobarFichaEHistorial(true);
    }

    @Test
    @DisplayName("CP22-12 · Un DNI inexistente devuelve 404")
    void rechazaLaBajaDeUnPacienteInexistente() throws Exception {
        String dniInexistente = "00000000T";

        var respuesta = enviar("POST", RUTA_BAJA + "?dni=" + dniInexistente, SESION_ADMISION);

        assertEquals(404, respuesta.statusCode());
        assertEquals("El paciente no existe", respuesta.body());
        assertNull(registro.buscarPorDni(dniInexistente));
        comprobarFichaEHistorial(true);
    }

    @Test
    @DisplayName("CP22-13 · Una segunda baja devuelve 409")
    void rechazaLaBajaRepetida() throws Exception {
        registro.darDeBaja(DNI);

        var respuesta = enviar("POST", RUTA_BAJA + "?dni=" + DNI, SESION_ADMISION);

        assertEquals(409, respuesta.statusCode());
        assertEquals("El paciente ya está de baja", respuesta.body());
        comprobarFichaEHistorial(false);
    }

    @ParameterizedTest(name = "CP22-14 · Credencial [{0}] devuelve 401")
    @NullSource
    @ValueSource(strings = {"Bearer token-invalido", "Basic sesion-admision"})
    void exigeUnaSesionBearerValida(String cabecera) throws Exception {
        var respuesta = enviar("POST", RUTA_BAJA + "?dni=" + DNI, cabecera);

        assertEquals(401, respuesta.statusCode());
        assertEquals("Bearer", respuesta.headers().firstValue("WWW-Authenticate").orElseThrow());
        comprobarFichaEHistorial(true);
    }

    @ParameterizedTest(name = "CP22-15 · Una sesión con rol {0} devuelve 403")
    @EnumSource(value = Rol.class, names = "ADMINISTRATIVO", mode = EnumSource.Mode.EXCLUDE)
    void exigeElRolDeAdmision(Rol rol) throws Exception {
        sso.registrar("otra-sesion", new UsuarioAutenticado("otro-usuario", "Otro usuario", rol));

        var respuesta = enviar("POST", RUTA_BAJA + "?dni=" + DNI, "Bearer otra-sesion");

        assertEquals(403, respuesta.statusCode());
        assertEquals("Solo el personal de Admisión puede dar de baja pacientes", respuesta.body());
        comprobarFichaEHistorial(true);
    }

    @Test
    @DisplayName("CP22-23 · GET devuelve 405 y no ejecuta la baja")
    void laRutaDeBajaSoloAdmitePost() throws Exception {
        var respuesta = enviar("GET", RUTA_BAJA + "?dni=" + DNI, SESION_ADMISION);

        assertEquals(405, respuesta.statusCode());
        assertEquals("POST", respuesta.headers().firstValue("Allow").orElseThrow());
        comprobarFichaEHistorial(true);
    }

    @Test
    @DisplayName("CP22-24 · Un DNI registrado de un carácter se admite por HTTP")
    void permiteLaBajaConUnDniRegistradoDeUnCaracter() throws Exception {
        registro.darDeAlta(new Paciente("Z", "Luis", "Ruiz", 40, "600000002"));

        var respuesta = enviar("POST", RUTA_BAJA + "?dni=Z", SESION_ADMISION);

        assertEquals(200, respuesta.statusCode());
        assertFalse(registro.buscarPorDni("Z").estaActivo());
        comprobarFichaEHistorial(true);
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String cabecera) throws Exception {
        URI destino = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + ruta);
        var peticion = HttpRequest.newBuilder(destino).timeout(Duration.ofSeconds(5))
                .method(metodo, HttpRequest.BodyPublishers.noBody());
        if (cabecera != null) {
            peticion.header("Authorization", cabecera);
        }
        return cliente.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    private void comprobarFichaEHistorial(boolean activa) {
        Paciente ficha = registro.buscarPorDni(DNI);
        assertAll(
                () -> assertEquals(DNI, ficha.getDni()),
                () -> assertEquals("Ana", ficha.getNombre()),
                () -> assertEquals("López", ficha.getApellido()),
                () -> assertEquals(32, ficha.getEdad()),
                () -> assertEquals("600000001", ficha.getTelefono()),
                () -> assertEquals(activa, ficha.estaActivo()),
                () -> assertEquals(HISTORIAL, registro.consultarCambios()));
    }
}
