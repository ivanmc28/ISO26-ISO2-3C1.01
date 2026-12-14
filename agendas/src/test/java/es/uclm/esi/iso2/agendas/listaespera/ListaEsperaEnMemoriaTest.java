package es.uclm.esi.iso2.agendas.listaespera;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.integracion.admision.AdmisionSimulada;
import es.uclm.esi.iso2.integracion.admision.DatosPaciente;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ListaEsperaEnMemoriaTest {
    private static final LocalDate DIA = LocalDate.of(2026, 12, 1);
    private final UsuarioAutenticado adm = new UsuarioAutenticado("a1", "Admisión", Rol.ADMINISTRATIVO);
    private final UsuarioAutenticado medico = new UsuarioAutenticado("m1", "Dra. Pérez", Rol.MEDICO);
    private ListaEsperaEnMemoria lista;

    private EntradaEspera entrada(String paciente, Prioridad prioridad, int dia) {
        return new EntradaEspera(paciente, "t1", prioridad, DIA.plusDays(dia));
    }

    @BeforeEach
    void preparar() {
        AdmisionSimulada admision = new AdmisionSimulada();
        for (String id : List.of("p1", "p2", "p3", "p4")) {
            admision.registrar(adm, new DatosPaciente(id, "Paciente " + id, "DNI" + id));
        }
        lista = new ListaEsperaEnMemoria(admision);
    }

    @Test
    void laEntradaSiguePresenteHastaConfirmarYUnaExcepcionNoRequiereRestaurarla() {
        var entrada = entrada("p1", Prioridad.ORDINARIO, 0);
        lista.anadir(adm, entrada);

        assertThrows(IllegalStateException.class, () -> lista.retirarAlConfirmar(adm, "p1", "t1", () -> {
            assertEquals(List.of(entrada), lista.listar(adm));
            return lista.retirar(adm, "p1", "t1");
        }));
        assertEquals(List.of(entrada), lista.listar(adm));
        assertEquals("cita", lista.retirarAlConfirmar(adm, "p1", "t1", () -> "cita"));
        assertTrue(lista.listar(adm).isEmpty());

        assertThrows(IllegalStateException.class, () -> lista.retirarAlConfirmar(adm, "p1", "t1",
                () -> fail("No se debe asignar sin la entrada")));
    }

    @Test
    void anadirYListar() {
        lista.anadir(adm, entrada("p1", Prioridad.ORDINARIO, 0));
        assertEquals(1, lista.listar(adm).size());
    }

    @Test
    void ordenaPorPrioridadYLuegoPorAntiguedad() {
        lista.anadir(adm, entrada("p1", Prioridad.ORDINARIO, 1));
        lista.anadir(adm, entrada("p2", Prioridad.URGENTE, 5));
        lista.anadir(adm, entrada("p3", Prioridad.PREFERENTE, 2));
        lista.anadir(adm, entrada("p4", Prioridad.URGENTE, 3));
        List<String> ids = lista.listar(adm).stream().map(EntradaEspera::idPaciente).toList();
        assertEquals(List.of("p4", "p2", "p3", "p1"), ids);
    }

    @Test
    void pacienteNoRegistradoRechazado() {
        assertThrows(IllegalArgumentException.class,
                () -> lista.anadir(adm, entrada("zz", Prioridad.URGENTE, 0)));
    }

    @Test
    void duplicadoRechazado() {
        lista.anadir(adm, entrada("p1", Prioridad.URGENTE, 0));
        assertThrows(IllegalStateException.class,
                () -> lista.anadir(adm, entrada("p1", Prioridad.ORDINARIO, 1)));
    }

    @Test
    void mismoPacienteEnOtraPruebaPermitido() {
        lista.anadir(adm, entrada("p1", Prioridad.URGENTE, 0));
        lista.anadir(adm, new EntradaEspera("p1", "t2", Prioridad.URGENTE, DIA));
        assertEquals(2, lista.listar(adm).size());
    }

    @Test
    void retirarDevuelveSiExistia() {
        lista.anadir(adm, entrada("p1", Prioridad.URGENTE, 0));
        assertTrue(lista.retirar(adm, "p1", "t1"));
        assertFalse(lista.retirar(adm, "p1", "t1"));
        assertTrue(lista.listar(adm).isEmpty());
    }

    @Test
    void entradaNulaInvalida() {
        assertThrows(IllegalArgumentException.class, () -> lista.anadir(adm, null));
    }

    @Test
    void retirarConIdentificadoresInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> lista.retirar(adm, " ", "t1"));
        assertThrows(IllegalArgumentException.class, () -> lista.retirar(adm, null, "t1"));
        assertThrows(IllegalArgumentException.class, () -> lista.retirar(adm, "p1", " "));
        assertThrows(IllegalArgumentException.class, () -> lista.retirar(adm, "p1", null));
    }

    @Test
    void soloAdministrativosGestionan() {
        EntradaEspera e = entrada("p1", Prioridad.URGENTE, 0);
        assertThrows(AccesoDenegadoException.class, () -> lista.anadir(medico, e));
        assertThrows(AccesoDenegadoException.class, () -> lista.retirar(medico, "p1", "t1"));
        assertThrows(AccesoDenegadoException.class, () -> lista.listar(medico));
        assertThrows(AccesoDenegadoException.class, () -> lista.listar(null));
    }

    @Test
    void constructorNoAdmiteNulo() {
        assertThrows(NullPointerException.class, () -> new ListaEsperaEnMemoria(null));
    }

    // ---- Issue #86 · CU27: días de espera ----

    @Test
    @DisplayName("CP86-17 cada entrada muestra sus días de espera en el orden de la lista")
    void cp86_17ListarConDiasDeEspera() {
        LocalDate hoy = DIA.plusDays(10);
        EntradaEspera reciente = new EntradaEspera("p1", "t1", Prioridad.URGENTE, hoy);
        EntradaEspera antigua = new EntradaEspera("p2", "t1", Prioridad.ORDINARIO, DIA);
        lista.anadir(adm, antigua);
        lista.anadir(adm, reciente);

        List<EntradaConEspera> resultado = lista.listarConEspera(adm, hoy);

        assertEquals(List.of(new EntradaConEspera(reciente, 0), new EntradaConEspera(antigua, 10)), resultado);
        assertEquals(lista.listar(adm), resultado.stream().map(EntradaConEspera::entrada).toList());
    }

    @Test
    @DisplayName("CP86-18 la consulta de días de espera exige administrativo y fecha")
    void cp86_18ListarConEsperaInvalido() {
        lista.anadir(adm, entrada("p1", Prioridad.URGENTE, 0));

        assertThrows(AccesoDenegadoException.class, () -> lista.listarConEspera(medico, DIA));
        assertThrows(IllegalArgumentException.class, () -> lista.listarConEspera(adm, null));
        assertEquals(1, lista.listar(adm).size());
    }
}
