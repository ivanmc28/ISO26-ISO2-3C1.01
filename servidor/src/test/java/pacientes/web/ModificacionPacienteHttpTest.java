package pacientes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import pacientes.AltaPaciente;
import pacientes.CambioPaciente;
import pacientes.Paciente;
import pacientes.RegistroPacientes;

class ModificacionPacienteHttpTest {
    private static final String DATOS = "dni=87654321X&nombre=Luis&apellido=L%C3%B3pez&edad=40&telefono=600000001";
    private static final Instant HORA = Instant.parse("2026-11-23T18:00:00Z");
    private static final String SESION = "Bearer sesion-pruebas";
    private RegistroPacientes registro;
    private AltaPaciente alta;
    private HttpServer servidor;
    private HttpClient cliente;
    private String base;
    private SsoSimulado sso;

    @BeforeEach
    void prepararServidorYFicha() throws Exception {
        registro = new RegistroPacientes(Clock.fixed(HORA, ZoneOffset.UTC));
        alta = new AltaPaciente(registro);
        alta.darDeAlta(new Paciente("12345678Z", "José & Luis", "Gómez", 32, "+34 600000000"));
        sso = new SsoSimulado();
        sso.registrar("sesion-pruebas", new UsuarioAutenticado("admision-01", "Admisión", Rol.ADMINISTRATIVO));
        servidor = ServidorAdmision.iniciar(0, registro, sso);
        base = "http://127.0.0.1:" + servidor.getAddress().getPort();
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
    void buscaLaFichaPorDniYConservaLosCaracteresEspeciales() throws Exception {
        // Ejecutar
        var respuesta = enviar("GET", "/pacientes?dni=%2012345678z%20", "", SESION);

        // Comprobar
        assertEquals(200, respuesta.statusCode());
        assertEquals("application/x-www-form-urlencoded; charset=utf-8",
                respuesta.headers().firstValue("Content-Type").orElseThrow());
        Map<String, String> ficha = new HashMap<>();
        for (String campo : respuesta.body().split("&")) {
            String[] par = campo.split("=", 2);
            ficha.put(par[0], URLDecoder.decode(par[1], StandardCharsets.UTF_8));
        }
        assertEquals(Map.of("dni", "12345678Z", "nombre", "José & Luis", "apellido", "Gómez",
                "edad", "32", "telefono", "+34 600000000"), ficha);
        assertTrue(registro.consultarCambios().isEmpty());
    }

    @Test
    void modificaPorHttpYRegistraLaIdentidadDeLaSesion() throws Exception {
        // Preparar
        String cuerpo = DATOS + "&idUsuario=usuario-falso&fechaHora=2000-01-01T00:00:00Z";

        // Ejecutar
        var respuesta = enviar("PUT", "/pacientes?dni=12345678Z", cuerpo, SESION);

        // Comprobar
        assertEquals(200, respuesta.statusCode());
        assertEquals("Paciente modificado correctamente", respuesta.body());
        Paciente ficha = alta.buscarPorDni("87654321X");
        assertEquals("Luis", ficha.getNombre());
        assertEquals("López", ficha.getApellido());
        assertEquals(40, ficha.getEdad());
        assertEquals("600000001", ficha.getTelefono());
        assertNull(alta.buscarPorDni("12345678Z"));
        assertEquals(java.util.List.of(new CambioPaciente("12345678Z", "87654321X", "admision-01", HORA)),
                registro.consultarCambios());
        assertEquals(404, enviar("GET", "/pacientes?dni=12345678Z", "", SESION).statusCode());
        assertEquals(200, enviar("GET", "/pacientes?dni=87654321X", "", SESION).statusCode());
    }

    @ParameterizedTest(name = "{0}: DNI inexistente produce 404")
    @ValueSource(strings = {"GET", "PUT"})
    void rechazaPacienteInexistente(String metodo) throws Exception {
        // Ejecutar
        var respuesta = enviar(metodo, "/pacientes?dni=00000000T", DATOS, SESION);

        // Comprobar
        assertEquals(404, respuesta.statusCode());
        assertEquals("El paciente no existe", respuesta.body());
        comprobarOriginalSinCambios();
    }

    @ParameterizedTest(name = "{0}, sesión [{1}]: HTTP 401")
    @CsvSource({"GET,", "PUT,", "GET, Bearer no-valido", "PUT, Bearer no-valido",
        "GET, Basic sesion-pruebas", "PUT, Basic sesion-pruebas"})
    void exigeUnaSesionValida(String metodo, String sesion) throws Exception {
        // Ejecutar
        var respuesta = enviar(metodo, "/pacientes?dni=12345678Z", DATOS, sesion);

        // Comprobar
        assertEquals(401, respuesta.statusCode());
        assertEquals("Bearer", respuesta.headers().firstValue("WWW-Authenticate").orElseThrow());
        comprobarOriginalSinCambios();
    }

    @Test
    void unaSesionRevocadaNoPuedeModificar() throws Exception {
        // Preparar
        sso.revocar("sesion-pruebas");

        // Ejecutar
        var respuesta = enviar("PUT", "/pacientes?dni=12345678Z", DATOS, SESION);

        // Comprobar
        assertEquals(401, respuesta.statusCode());
        comprobarOriginalSinCambios();
    }

    @Test
    void rechazaDuplicadoYConservaAmbasFichas() throws Exception {
        // Preparar
        alta.darDeAlta(new Paciente("87654321X", "Pedro", "Ruiz", 50, "600000002"));

        // Ejecutar
        var respuesta = enviar("PUT", "/pacientes?dni=12345678Z", DATOS, SESION);

        // Comprobar
        assertEquals(409, respuesta.statusCode());
        assertEquals("Ya existe un paciente con ese DNI", respuesta.body());
        assertEquals("José & Luis", alta.buscarPorDni("12345678Z").getNombre());
        assertEquals("Pedro", alta.buscarPorDni("87654321X").getNombre());
        assertTrue(registro.consultarCambios().isEmpty());
    }

    @ParameterizedTest(name = "PUT sin campo {0}: HTTP 400")
    @ValueSource(strings = {"dni", "nombre", "apellido", "edad", "telefono"})
    void validaTodosLosCamposObligatorios(String campo) throws Exception {
        // Preparar
        String cuerpo = DATOS.replaceAll("(^|&)" + campo + "=[^&]*", "");

        // Ejecutar
        var respuesta = enviar("PUT", "/pacientes?dni=12345678Z", cuerpo, SESION);

        // Comprobar
        assertEquals(400, respuesta.statusCode());
        comprobarOriginalSinCambios();
    }

    @ParameterizedTest(name = "PUT con edad [{0}]: HTTP 400")
    @ValueSource(strings = {"-1", "abc", "2.5"})
    void rechazaEdadInvalida(String edad) throws Exception {
        // Ejecutar
        var respuesta = enviar("PUT", "/pacientes?dni=12345678Z", DATOS.replace("edad=40", "edad=" + edad), SESION);

        // Comprobar
        assertEquals(400, respuesta.statusCode());
        comprobarOriginalSinCambios();
    }

    @ParameterizedTest(name = "{0} sin DNI [{1}]: HTTP 400")
    @CsvSource({"GET, /pacientes", "PUT, /pacientes", "GET, /pacientes?dni=", "PUT, /pacientes?dni=%20"})
    void exigeDniEnLaConsulta(String metodo, String ruta) throws Exception {
        // Ejecutar
        var respuesta = enviar(metodo, ruta, DATOS, SESION);

        // Comprobar
        assertEquals(400, respuesta.statusCode());
        assertEquals("El DNI actual es obligatorio", respuesta.body());
        comprobarOriginalSinCambios();
    }

    @Test
    void rechazaDatosMalCodificados() throws Exception {
        // Ejecutar
        var respuesta = enviar("PUT", "/pacientes?dni=12345678Z", DATOS + "&nombre=%ZZ", SESION);

        // Comprobar
        assertEquals(400, respuesta.statusCode());
        assertEquals("El formulario contiene datos mal codificados", respuesta.body());
        comprobarOriginalSinCambios();
    }

    @Test
    void rechazaCuerpoExcesivoSinModificar() throws Exception {
        // Preparar
        String cuerpo = "x".repeat(4097);

        // Ejecutar
        var respuesta = enviar("PUT", "/pacientes?dni=12345678Z", cuerpo, SESION);

        // Comprobar
        assertEquals(413, respuesta.statusCode());
        comprobarOriginalSinCambios();
    }

    @Test
    void rechazaUnaRutaDesconocida() throws Exception {
        // Ejecutar
        var respuesta = enviar("GET", "/pacientes/otra", "", SESION);

        // Comprobar
        assertEquals(404, respuesta.statusCode());
        comprobarOriginalSinCambios();
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String cuerpo, String sesion) throws Exception {
        var peticion = HttpRequest.newBuilder(URI.create(base + ruta)).timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo));
        if (sesion != null) {
            peticion.header("Authorization", sesion);
        }
        return cliente.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    private void comprobarOriginalSinCambios() {
        Paciente original = alta.buscarPorDni("12345678Z");
        assertEquals("12345678Z", original.getDni());
        assertEquals("José & Luis", original.getNombre());
        assertEquals("Gómez", original.getApellido());
        assertEquals(32, original.getEdad());
        assertEquals("+34 600000000", original.getTelefono());
        assertNull(alta.buscarPorDni("87654321X"));
        assertTrue(registro.consultarCambios().isEmpty());
    }
}
