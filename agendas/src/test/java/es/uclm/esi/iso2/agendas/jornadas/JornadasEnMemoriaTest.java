package es.uclm.esi.iso2.agendas.jornadas;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
}