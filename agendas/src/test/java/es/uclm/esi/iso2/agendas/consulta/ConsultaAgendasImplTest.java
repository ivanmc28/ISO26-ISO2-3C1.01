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
}