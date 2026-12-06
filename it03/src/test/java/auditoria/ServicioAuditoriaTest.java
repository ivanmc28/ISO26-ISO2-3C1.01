package auditoria;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.*;

class ServicioAuditoriaTest {

    private ServicioAuditoria servicio;

    @BeforeEach
    void setup() {
        servicio = new ServicioAuditoria();
    }

    @Test
    @DisplayName("Registra correctamente usuario, acción y fecha")
    void registraUsuarioAccionYFecha() {
        // Preparar
        LocalDateTime momento = LocalDateTime.of(2026, 11, 25, 10, 30);

        // Ejecutar
        RegistroActividad creado = servicio.registrar("med01", "CONSULTA_HISTORIAL", momento);
        RegistroActividad conFechaAuto = servicio.registrar("admin01", "CAMBIO_PERMISOS");

        // Comprobar
        assertAll(
            () -> assertEquals("med01", creado.usuario()),
            () -> assertEquals("CONSULTA_HISTORIAL", creado.accion()),
            () -> assertEquals(momento, creado.fechaHora()),
            () -> assertNotNull(conFechaAuto.fechaHora()),
            () -> assertEquals(2, servicio.obtenerTodos().size())
        );
    }

    @Test
    @DisplayName("Rechaza registros sin usuario, sin acción o sin fecha")
    void rechazaDatosObligatoriosInvalidos() {
        LocalDateTime ahora = LocalDateTime.now();
        assertAll(
            () -> assertThrows(IllegalArgumentException.class, () -> servicio.registrar(null, "LOGIN", ahora)),
            () -> assertThrows(IllegalArgumentException.class, () -> servicio.registrar("   ", "LOGIN", ahora)),
            () -> assertThrows(IllegalArgumentException.class, () -> servicio.registrar("med01", null, ahora)),
            () -> assertThrows(IllegalArgumentException.class, () -> servicio.registrar("med01", " ", ahora)),
            () -> assertThrows(NullPointerException.class, () -> servicio.registrar("med01", "LOGIN", null))
        );
    }

    @Test
    @DisplayName("El historial de registros es inmutable y no se puede modificar")
    void garantizaInmutabilidadDelHistorial() {
        // Preparar
        LocalDateTime momento = LocalDateTime.of(2026, 11, 25, 11, 0);
        servicio.registrar("med01", "ALTA_PACIENTE", momento);
        List<RegistroActividad> historial = servicio.obtenerTodos();

        // Ejecutar y comprobar
        assertAll(
            () -> assertThrows(UnsupportedOperationException.class, historial::clear),
            () -> assertThrows(UnsupportedOperationException.class,
                    () -> historial.add(new RegistroActividad("otro", "HACK", momento)))
        );
    }

    @Test
    @DisplayName("Filtra registros por usuario, acción y fecha de forma individual y combinada")
    void filtraPorUsuarioAccionYFecha() {
        // Preparar
        LocalDate dia24 = LocalDate.of(2026, 11, 24);
        LocalDate dia25 = LocalDate.of(2026, 11, 25);
        servicio.registrar("med01", "ALTA_PACIENTE", dia24.atTime(9, 0));
        servicio.registrar("med01", "CONSULTA_ESTUDIO", dia25.atTime(10, 0));
        servicio.registrar("admin01", "ALTA_PACIENTE", dia25.atTime(12, 0));

        // Ejecutar
        List<RegistroActividad> porUsuario = servicio.consultar("med01", null, null);
        List<RegistroActividad> porAccion = servicio.consultar(null, "ALTA", null);
        List<RegistroActividad> porFecha = servicio.consultar(null, null, dia25);
        List<RegistroActividad> combinado = servicio.consultar("med01", "CONSULTA", dia25);

        // Comprobar
        assertAll(
            () -> assertEquals(2, porUsuario.size()),
            () -> assertEquals(2, porAccion.size()),
            () -> assertEquals(2, porFecha.size()),
            () -> assertEquals(1, combinado.size()),
            () -> assertEquals("CONSULTA_ESTUDIO", combinado.getFirst().accion())
        );
    }
}