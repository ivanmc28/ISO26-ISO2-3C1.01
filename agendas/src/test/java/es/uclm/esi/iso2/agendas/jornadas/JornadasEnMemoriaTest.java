package es.uclm.esi.iso2.agendas.jornadas;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;
import java.time.LocalTime;
import es.uclm.esi.iso2.agendas.comun.Hueco;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class JornadasEnMemoriaTest {
    private static final LocalDate DIA = LocalDate.of(2026, 12, 1);
    private JornadasEnMemoria jornadas;
    private final UsuarioAutenticado adm = new UsuarioAutenticado("a1", "Admisión", Rol.ADMINISTRATIVO);
    private final UsuarioAutenticado medico = new UsuarioAutenticado("m1", "Dra. Pérez", Rol.MEDICO);
    private final UsuarioAutenticado pac = new UsuarioAutenticado("p1", "Ana", Rol.PACIENTE);
    private final Jornada manana = new Jornada("m1", DIA, LocalTime.of(9, 0), LocalTime.of(14, 0));

    @BeforeEach
    void preparar() {
        jornadas = new JornadasEnMemoria();
        jornadas.definir(adm, manana);
    }

    @Test
    void definirYConsultar() {
        assertEquals(manana, jornadas.consultar(adm, "m1", DIA).orElseThrow());
    }

    @Test
    void definirReemplazaLaExistente() {
        Jornada tarde = new Jornada("m1", DIA, LocalTime.of(15, 0), LocalTime.of(20, 0));
        jornadas.definir(adm, tarde);
        assertEquals(tarde, jornadas.consultar(adm, "m1", DIA).orElseThrow());
    }

    @Test
    void medicoConsultaPeroNoGestiona() {
        assertTrue(jornadas.consultar(medico, "m1", DIA).isPresent());
        assertThrows(AccesoDenegadoException.class, () -> jornadas.definir(medico, manana));
        assertThrows(AccesoDenegadoException.class, () -> jornadas.eliminar(medico, "m1", DIA));
    }

    @Test
    void pacienteYNuloDenegados() {
        assertThrows(AccesoDenegadoException.class, () -> jornadas.consultar(pac, "m1", DIA));
        assertThrows(AccesoDenegadoException.class, () -> jornadas.consultar(null, "m1", DIA));
        assertThrows(AccesoDenegadoException.class, () -> jornadas.jornadasDelDia(medico, DIA));
    }

    @Test
    void consultarSinJornadaDevuelveVacio() {
        assertTrue(jornadas.consultar(adm, "m2", DIA).isEmpty());
    }

    @Test
    void eliminarDevuelveSiExistia() {
        assertTrue(jornadas.eliminar(adm, "m1", DIA));
        assertTrue(jornadas.consultar(adm, "m1", DIA).isEmpty());
        assertFalse(jornadas.eliminar(adm, "m1", DIA));
    }

    @Test
    void jornadaNulaInvalida() {
        assertThrows(IllegalArgumentException.class, () -> jornadas.definir(adm, null));
    }

    @Test
    void argumentosInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> jornadas.consultar(adm, " ", DIA));
        assertThrows(IllegalArgumentException.class, () -> jornadas.consultar(adm, null, DIA));
        assertThrows(IllegalArgumentException.class, () -> jornadas.consultar(adm, "m1", null));
        assertThrows(IllegalArgumentException.class, () -> jornadas.eliminar(adm, " ", DIA));
        assertThrows(IllegalArgumentException.class, () -> jornadas.jornadasDelDia(adm, null));
    }

    @Test
    void jornadasDelDiaOrdenadasYFiltradas() {
        jornadas.definir(adm, new Jornada("m2", DIA, LocalTime.of(8, 0), LocalTime.of(12, 0)));
        jornadas.definir(adm, new Jornada("m3", DIA, LocalTime.of(9, 0), LocalTime.of(13, 0)));
        jornadas.definir(adm, new Jornada("m4", DIA.plusDays(1), LocalTime.of(8, 0), LocalTime.of(12, 0)));
        List<String> ids = jornadas.jornadasDelDia(adm, DIA).stream().map(Jornada::idMedico).toList();
        assertEquals(List.of("m2", "m1", "m3"), ids);
    }

    // ---- Issue #86 · CU26: jornadas con citas activas (D-020) ----

    private final List<Hueco> citasActivas = new ArrayList<>();

    private JornadasEnMemoria conCitas() {
        JornadasEnMemoria conCitas = new JornadasEnMemoria((idMedico, fecha) -> citasActivas.stream()
                .filter(c -> c.idMedico().equals(idMedico) && c.fecha().equals(fecha))
                .toList());
        conCitas.definir(adm, manana);
        return conCitas;
    }

    private static Hueco cita(String id, String medico, LocalDate dia, LocalTime inicio, LocalTime fin) {
        return new Hueco(id, medico, dia, inicio, fin);
    }

    private static Hueco citaDiezAOnce() {
        return cita("c1", "m1", DIA, LocalTime.of(10, 0), LocalTime.of(11, 0));
    }

    @ParameterizedTest(name = "CP86-01 jornada {0}-{1} con cita 10:00-11:00: aceptada={2}")
    @CsvSource({
        "09:59, 10:59, false",
        "09:59, 11:00, true",
        "09:59, 11:01, true",
        "10:00, 10:59, false",
        "10:00, 11:00, true",
        "10:00, 11:01, true",
        "10:01, 10:59, false",
        "10:01, 11:00, false",
        "10:01, 11:01, false"
    })
    void cp86_01LimitesDeLaJornadaRespectoALaCita(LocalTime inicio, LocalTime fin, boolean aceptada) {
        citasActivas.add(citaDiezAOnce());
        JornadasEnMemoria conCitas = conCitas();
        Jornada nueva = new Jornada("m1", DIA, inicio, fin);

        if (aceptada) {
            assertDoesNotThrow(() -> conCitas.definir(adm, nueva));
            assertEquals(nueva, conCitas.consultar(adm, "m1", DIA).orElseThrow());
        } else {
            assertThrows(IllegalStateException.class, () -> conCitas.definir(adm, nueva));
            assertEquals(manana, conCitas.consultar(adm, "m1", DIA).orElseThrow());
        }
    }

    @Test
    @DisplayName("CP86-02 un cambio que contiene la cita activa se guarda")
    void cp86_02CambioValido() {
        citasActivas.add(citaDiezAOnce());
        JornadasEnMemoria conCitas = conCitas();
        Jornada amplia = new Jornada("m1", DIA, LocalTime.of(8, 0), LocalTime.of(15, 0));

        conCitas.definir(adm, amplia);

        assertEquals(amplia, conCitas.consultar(adm, "m1", DIA).orElseThrow());
    }

    @Test
    @DisplayName("CP86-03 un cambio que deja la cita fuera se rechaza y conserva la jornada")
    void cp86_03CambioInvalidoConservaLaJornada() {
        citasActivas.add(citaDiezAOnce());
        JornadasEnMemoria conCitas = conCitas();
        Jornada tarde = new Jornada("m1", DIA, LocalTime.of(15, 0), LocalTime.of(20, 0));

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> conCitas.definir(adm, tarde));

        assertEquals("La jornada deja citas activas fuera del horario", error.getMessage());
        assertEquals(manana, conCitas.consultar(adm, "m1", DIA).orElseThrow());
        assertEquals(List.of(manana), conCitas.jornadasDelDia(adm, DIA));
    }

    @Test
    @DisplayName("CP86-04 basta una cita fuera para rechazar el cambio")
    void cp86_04SeCompruebanTodasLasCitas() {
        citasActivas.add(cita("c1", "m1", DIA, LocalTime.of(9, 0), LocalTime.of(10, 0)));
        citasActivas.add(cita("c2", "m1", DIA, LocalTime.of(13, 0), LocalTime.of(14, 0)));
        JornadasEnMemoria conCitas = conCitas();
        Jornada recortada = new Jornada("m1", DIA, LocalTime.of(9, 0), LocalTime.of(13, 30));

        assertThrows(IllegalStateException.class, () -> conCitas.definir(adm, recortada));

        assertEquals(manana, conCitas.consultar(adm, "m1", DIA).orElseThrow());
    }

    @Test
    @DisplayName("CP86-05 una jornada nueva tampoco puede dejar citas activas fuera")
    void cp86_05JornadaNuevaSinPreviaSeValida() {
        citasActivas.add(cita("c1", "m2", DIA, LocalTime.of(10, 0), LocalTime.of(11, 0)));
        JornadasEnMemoria conCitas = conCitas();
        Jornada nueva = new Jornada("m2", DIA, LocalTime.of(12, 0), LocalTime.of(14, 0));

        assertThrows(IllegalStateException.class, () -> conCitas.definir(adm, nueva));

        assertTrue(conCitas.consultar(adm, "m2", DIA).isEmpty());
    }

    @Test
    @DisplayName("CP86-06 las citas de otro médico u otro día no bloquean el cambio")
    void cp86_06CitasDeOtroMedicoUOtroDiaNoBloquean() {
        citasActivas.add(cita("c1", "m2", DIA, LocalTime.of(10, 0), LocalTime.of(11, 0)));
        citasActivas.add(cita("c2", "m1", DIA.plusDays(1), LocalTime.of(10, 0), LocalTime.of(11, 0)));
        JornadasEnMemoria conCitas = conCitas();
        Jornada tarde = new Jornada("m1", DIA, LocalTime.of(12, 0), LocalTime.of(14, 0));

        conCitas.definir(adm, tarde);

        assertEquals(tarde, conCitas.consultar(adm, "m1", DIA).orElseThrow());
    }

    @Test
    @DisplayName("CP86-07 no se elimina una jornada con citas activas")
    void cp86_07EliminarConCitasSeRechaza() {
        citasActivas.add(citaDiezAOnce());
        JornadasEnMemoria conCitas = conCitas();

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> conCitas.eliminar(adm, "m1", DIA));

        assertEquals("La jornada tiene citas activas", error.getMessage());
        assertEquals(manana, conCitas.consultar(adm, "m1", DIA).orElseThrow());
    }

    @Test
    @DisplayName("CP86-08 se elimina una jornada sin citas activas propias")
    void cp86_08EliminarSinCitasPropias() {
        citasActivas.add(cita("c1", "m2", DIA, LocalTime.of(10, 0), LocalTime.of(11, 0)));
        JornadasEnMemoria conCitas = conCitas();

        assertTrue(conCitas.eliminar(adm, "m1", DIA));

        assertTrue(conCitas.consultar(adm, "m1", DIA).isEmpty());
    }

    @Test
    @DisplayName("CP86-09 el puerto de citas es obligatorio")
    void cp86_09PuertoDeCitasObligatorio() {
        assertThrows(NullPointerException.class, () -> new JornadasEnMemoria(null));
    }
}
