package es.uclm.esi.iso2.agendas.consulta;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.agendas.jornadas.JornadasEnMemoria;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConsultaAgendasImplTest {
    private static final LocalDate DIA = LocalDate.of(2026, 12, 1);
    private final UsuarioAutenticado adm = new UsuarioAutenticado("a1", "Admisión", Rol.ADMINISTRATIVO);
    private final UsuarioAutenticado medico = new UsuarioAutenticado("m1", "Dra. Pérez", Rol.MEDICO);
    private final UsuarioAutenticado pac = new UsuarioAutenticado("p1", "Ana", Rol.PACIENTE);
    private JornadasEnMemoria jornadas;
    private HuecosLibresSimulado huecos;
    private ConsultaAgendasImpl consulta;

    private static Hueco hueco(String id, int horaIni, int horaFin) {
        return new Hueco(id, "m1", DIA, LocalTime.of(horaIni, 0), LocalTime.of(horaFin, 0));
    }

    @BeforeEach
    void preparar() {
        jornadas = new JornadasEnMemoria();
        jornadas.definir(adm, new Jornada("m1", DIA, LocalTime.of(9, 0), LocalTime.of(14, 0)));
        huecos = new HuecosLibresSimulado();
        consulta = new ConsultaAgendasImpl(jornadas, huecos);
    }

    @Test
    void devuelveHuecosDentroDeLaJornadaOrdenados() {
        huecos.agregar(hueco("tarde", 12, 13));
        huecos.agregar(hueco("temprano", 9, 10));
        List<String> ids = consulta.consultarDisponibles(medico, "m1", DIA).stream().map(Hueco::id).toList();
        assertEquals(List.of("temprano", "tarde"), ids);
    }

    @Test
    void excluyeHuecosFueraDeLaJornada() {
        huecos.agregar(hueco("antes", 8, 10));
        huecos.agregar(hueco("despues", 13, 15));
        huecos.agregar(hueco("dentro", 10, 11));
        List<String> ids = consulta.consultarDisponibles(adm, "m1", DIA).stream().map(Hueco::id).toList();
        assertEquals(List.of("dentro"), ids);
    }

    @Test
    void incluyeHuecosQueTocanLosLimites() {
        huecos.agregar(hueco("justo", 9, 14));
        assertEquals(1, consulta.consultarDisponibles(adm, "m1", DIA).size());
    }

    @Test
    void sinJornadaDevuelveVacio() {
        huecos.agregar(hueco("h1", 9, 10));
        assertTrue(consulta.consultarDisponibles(adm, "m1", DIA.plusDays(1)).isEmpty());
    }

    @Test
    void pacienteYNuloDenegados() {
        assertThrows(AccesoDenegadoException.class, () -> consulta.consultarDisponibles(pac, "m1", DIA));
        assertThrows(AccesoDenegadoException.class, () -> consulta.consultarDisponibles(null, "m1", DIA));
    }

    @Test
    void argumentosInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> consulta.consultarDisponibles(adm, " ", DIA));
        assertThrows(IllegalArgumentException.class, () -> consulta.consultarDisponibles(adm, null, DIA));
        assertThrows(IllegalArgumentException.class, () -> consulta.consultarDisponibles(adm, "m1", null));
    }

    @Test
    void constructorNoAdmiteNulos() {
        assertThrows(NullPointerException.class, () -> new ConsultaAgendasImpl(null, huecos));
        assertThrows(NullPointerException.class, () -> new ConsultaAgendasImpl(jornadas, null));
    }

    // ---- Issue #86 · CU14: huecos libres por tipo de prueba y fecha ----

    private static Hueco hueco(String id, String medico, LocalDate dia, int horaIni, int horaFin) {
        return new Hueco(id, medico, dia, LocalTime.of(horaIni, 0), LocalTime.of(horaFin, 0));
    }

    private void prepararTipos() {
        jornadas.definir(adm, new Jornada("m2", DIA, LocalTime.of(8, 0), LocalTime.of(12, 0)));
        huecos.agregar(hueco("rm-m1", "m1", DIA, 11, 12), "Resonancia");
        huecos.agregar(hueco("rm-m2", "m2", DIA, 9, 10), "Resonancia");
        huecos.agregar(hueco("tac-m1", "m1", DIA, 9, 10), "TAC");
    }

    private List<String> idsPorTipo(String tipo, LocalDate fecha) {
        return consulta.consultarDisponiblesPorTipo(adm, tipo, fecha).stream().map(Hueco::id).toList();
    }

    @Test
    @DisplayName("CP86-10 una fecha con tipos distintos devuelve solo los huecos del tipo pedido")
    void cp86_10FiltraPorTipoEnLaMismaFecha() {
        prepararTipos();

        assertEquals(List.of("rm-m2", "rm-m1"), idsPorTipo("Resonancia", DIA));
        assertEquals(List.of("tac-m1"), idsPorTipo("TAC", DIA));
    }

    @Test
    @DisplayName("CP86-11 una combinación de tipo y fecha sin huecos devuelve una lista vacía")
    void cp86_11CombinacionSinResultados() {
        prepararTipos();
        jornadas.definir(adm, new Jornada("m1", DIA.plusDays(1), LocalTime.of(9, 0), LocalTime.of(14, 0)));
        huecos.agregar(hueco("rm-m1-manana", "m1", DIA.plusDays(1), 9, 10), "Resonancia");

        assertTrue(idsPorTipo("TAC", DIA.plusDays(1)).isEmpty());
        assertTrue(idsPorTipo("Ecografía", DIA).isEmpty());
        assertEquals(List.of("rm-m1-manana"), idsPorTipo("Resonancia", DIA.plusDays(1)));
    }

    @Test
    @DisplayName("CP86-12 se excluyen los huecos del tipo fuera de jornada o sin jornada")
    void cp86_12ExcluyeHuecosFueraDeJornada() {
        huecos.agregar(hueco("fuera", "m1", DIA, 15, 16), "Resonancia");
        huecos.agregar(hueco("sin-jornada", "m3", DIA, 9, 10), "Resonancia");
        huecos.agregar(hueco("dentro", "m1", DIA, 10, 11), "Resonancia");

        assertEquals(List.of("dentro"), idsPorTipo("Resonancia", DIA));
    }

    @Test
    @DisplayName("CP86-13 el tipo consultado admite espacios en los extremos")
    void cp86_13TipoConEspacios() {
        prepararTipos();

        assertEquals(List.of("tac-m1"), idsPorTipo(" TAC ", DIA));
    }

    @Test
    @DisplayName("CP86-14 la consulta por tipo rechaza entradas inválidas y pacientes")
    void cp86_14ConsultaPorTipoInvalida() {
        assertThrows(IllegalArgumentException.class, () -> consulta.consultarDisponiblesPorTipo(adm, " ", DIA));
        assertThrows(IllegalArgumentException.class, () -> consulta.consultarDisponiblesPorTipo(adm, null, DIA));
        assertThrows(IllegalArgumentException.class, () -> consulta.consultarDisponiblesPorTipo(adm, "TAC", null));
        assertThrows(AccesoDenegadoException.class, () -> consulta.consultarDisponiblesPorTipo(pac, "TAC", DIA));
    }
}
