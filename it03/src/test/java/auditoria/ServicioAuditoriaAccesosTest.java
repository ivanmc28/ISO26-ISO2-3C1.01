package auditoria;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ServicioAuditoriaAccesosTest {

    private AtomicReference<Instant> relojActual;
    private ServicioAuditoriaAccesos servicio;

    @BeforeEach
    void setup() {
        relojActual = new AtomicReference<>(Instant.parse("2026-12-07T09:00:00Z"));
        Clock relojVariable = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return relojActual.get();
            }
        };
        servicio = new ServicioAuditoriaAccesos(relojVariable);
    }

    @Test
    @DisplayName("Registra accesos clínicos con identificador secuencial, normalización y fecha")
    void registraAccesosClinicos() {
        // Ejecutar
        RegistroAccesoClinico r1 = servicio.registrarAcceso(
                " med01 ", " 12345678z ", "historial_hce", "Revisión diagnóstica", true);
        relojActual.set(Instant.parse("2026-12-07T10:00:00Z"));
        RegistroAccesoClinico r2 = servicio.registrarAcceso(
                "adm01", "12345678Z", "informe", "Intento sin permiso", false);

        // Comprobar
        assertAll(
                () -> assertEquals(1L, r1.id()),
                () -> assertEquals("med01", r1.idUsuario()),
                () -> assertEquals("12345678Z", r1.idPaciente()),
                () -> assertEquals("HISTORIAL_HCE", r1.tipoDatoClinico()),
                () -> assertTrue(r1.autorizado()),
                () -> assertEquals(2L, r2.id()),
                () -> assertFalse(r2.autorizado()),
                () -> assertEquals(2, servicio.obtenerTodos().size()));
    }

    @Test
    @DisplayName("Consulta por paciente, por usuario y por rango temporal inclusivo")
    void consultaPorPacienteUsuarioYRango() {
        // Preparar
        Instant t1 = Instant.parse("2026-12-07T08:00:00Z");
        Instant t2 = Instant.parse("2026-12-07T10:00:00Z");
        Instant t3 = Instant.parse("2026-12-07T12:00:00Z");

        relojActual.set(t1);
        servicio.registrarAcceso("med01", "11111111H", "HISTORIAL_HCE", "Consulta 1", true);
        relojActual.set(t2);
        servicio.registrarAcceso("med02", "11111111H", "INFORME", "Consulta 2", true);
        relojActual.set(t3);
        servicio.registrarAcceso("med01", "22222222J", "IMAGEN_DICOM", "Consulta 3", true);

        // Ejecutar
        List<RegistroAccesoClinico> porPaciente = servicio.consultarPorPaciente(" 11111111h ");
        List<RegistroAccesoClinico> porUsuario = servicio.consultarPorUsuario(" MED01 ");
        List<RegistroAccesoClinico> combinado = servicio.consultar("11111111H", "med01", t1, t2);
        List<RegistroAccesoClinico> enLimite = servicio.consultar(null, null, t2, t2);

        // Comprobar
        assertAll(
                () -> assertEquals(2, porPaciente.size()),
                () -> assertEquals(2, porUsuario.size()),
                () -> assertEquals(1, combinado.size()),
                () -> assertEquals(1L, combinado.getFirst().id()),
                () -> assertEquals(1, enLimite.size()),
                () -> assertEquals(2L, enLimite.getFirst().id()));
    }

    @Test
    @DisplayName("Los registros devueltos son inmutables y no se pueden borrar ni alterar")
    void registrosSonInmutablesYNoSePuedenBorrar() {
        // Preparar
        servicio.registrarAcceso("med01", "12345678Z", "HISTORIAL_HCE", "Consulta", true);
        List<RegistroAccesoClinico> todos = servicio.obtenerTodos();
        List<RegistroAccesoClinico> porPaciente = servicio.consultarPorPaciente("12345678Z");
        List<RegistroAccesoClinico> porUsuario = servicio.consultarPorUsuario("med01");

        // Ejecutar y comprobar
        assertAll(
                () -> assertThrows(UnsupportedOperationException.class, todos::clear),
                () -> assertThrows(UnsupportedOperationException.class, () -> todos.remove(0)),
                () -> assertThrows(UnsupportedOperationException.class, porPaciente::clear),
                () -> assertThrows(UnsupportedOperationException.class, porUsuario::clear));
    }

    @ParameterizedTest(name = "Rechaza registro inválido: usuario={0}, paciente={1}, dato={2}, motivo={3}")
    @CsvSource({
        ", 12345678Z, HISTORIAL_HCE, Motivo, El identificador de usuario es obligatorio",
        "' ', 12345678Z, HISTORIAL_HCE, Motivo, El identificador de usuario es obligatorio",
        "med01, , HISTORIAL_HCE, Motivo, El identificador del paciente es obligatorio",
        "med01, ' ', HISTORIAL_HCE, Motivo, El identificador del paciente es obligatorio",
        "med01, 12345678Z, , Motivo, El tipo de dato clínico es obligatorio",
        "med01, 12345678Z, HISTORIAL_HCE, , El motivo del acceso es obligatorio"
    })
    @DisplayName("Rechaza campos obligatorios nulos o en blanco sin alterar el historial")
    void rechazaDatosObligatoriosInvalidos(
            String usuario, String paciente, String tipoDato, String motivo, String mensajeEsperado) {
        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> servicio.registrarAcceso(usuario, paciente, tipoDato, motivo, true));
        assertEquals(mensajeEsperado, error.getMessage());
        assertTrue(servicio.obtenerTodos().isEmpty());
    }

    @Test
    @DisplayName("Valida límites de RegistroAccesoClinico, rangos de consulta y fallos del reloj")
    void validaLimitesYRangos() {
        Instant t1 = Instant.parse("2026-12-07T10:00:00Z");
        Instant t0 = Instant.parse("2026-12-07T09:00:00Z");

        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new RegistroAccesoClinico(0, "u", "p", "d", "m", true, t1)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new RegistroAccesoClinico(1, "u", "p", "d", "m", true, null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.consultar(null, null, t1, t0)));

        Clock relojConFallo = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                throw new IllegalStateException("Reloj caído");
            }
        };
        ServicioAuditoriaAccesos servicioFallo = new ServicioAuditoriaAccesos(relojConFallo);
        assertThrows(IllegalStateException.class,
                () -> servicioFallo.registrarAcceso("med01", "12345678Z", "HCE", "Consulta", true));
        assertTrue(servicioFallo.obtenerTodos().isEmpty());
    }
}
