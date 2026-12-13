package es.uclm.esi.iso2.citas;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.agendas.consulta.HuecosLibresSimulado;
import es.uclm.esi.iso2.agendas.jornadas.JornadasEnMemoria;
import es.uclm.esi.iso2.agendas.listaespera.EntradaEspera;
import es.uclm.esi.iso2.agendas.listaespera.ListaEsperaEnMemoria;
import es.uclm.esi.iso2.integracion.admision.AdmisionSimulada;
import es.uclm.esi.iso2.integracion.admision.DatosPaciente;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas.CambioPrioridad;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pacientes.RegistroPacientes;

class CambioPrioridadTest {
    private static final LocalDate DIA = LocalDate.of(2026, 12, 8);
    private final UsuarioAutenticado adm = new UsuarioAutenticado("adm1", "Admisión", Rol.ADMINISTRATIVO);
    private final AdmisionSimulada admision = new AdmisionSimulada();
    private final ListaEsperaEnMemoria lista = new ListaEsperaEnMemoria(admision);
    private final SolicitudPruebas solicitudes = new SolicitudPruebas(dni -> true);
    private final ServiciosCitas citas = ServiciosCitas.conListaEspera(new RegistroPacientes(), solicitudes,
            new JornadasEnMemoria(), new HuecosLibresSimulado(), admision, lista);
    private final long ana = solicitudes.solicitar("12345678Z", "RX", "Indicación", "Justificación",
            Prioridad.ORDINARIO).getId();
    private final long luis = solicitudes.solicitar("87654321X", "RX", "Indicación", "Justificación",
            Prioridad.ORDINARIO).getId();

    @BeforeEach
    void prepararLista() {
        admision.registrar(adm, new DatosPaciente("p1", "Ana", "12345678Z"));
        admision.registrar(adm, new DatosPaciente("p2", "Luis", "87654321X"));
        lista.anadir(adm, entrada("p1", Prioridad.ORDINARIO, DIA));
        lista.anadir(adm, entrada("p2", Prioridad.ORDINARIO, DIA.minusDays(1)));
    }

    @Test
    void cambiaSoloLaSolicitudVinculadaYConservaAntiguedadYAutores() {
        citas.vinculosEspera().vincular(adm, ana, "p1", "RX");
        assertEquals("p2", lista.listar(adm).getFirst().idPaciente());

        citas.cambiarPrioridad(adm, ana, Prioridad.PREFERENTE);

        assertEquals(List.of(entrada("p1", Prioridad.PREFERENTE, DIA),
                entrada("p2", Prioridad.ORDINARIO, DIA.minusDays(1))), lista.listar(adm));
        assertEquals(Prioridad.PREFERENTE, solicitudes.buscarPorId(ana).getPrioridad());
        assertEquals(Prioridad.ORDINARIO, solicitudes.buscarPorId(luis).getPrioridad());

        var otro = new UsuarioAutenticado("adm2", "Admisión", Rol.ADMINISTRATIVO);
        citas.cambiarPrioridad(otro, ana, Prioridad.URGENTE);
        citas.cambiarPrioridad(adm, ana, Prioridad.ORDINARIO);
        assertEquals("p2", lista.listar(adm).getFirst().idPaciente());
        assertEquals(List.of(new CambioPrioridad(Prioridad.ORDINARIO, Prioridad.PREFERENTE, "adm1"),
                new CambioPrioridad(Prioridad.PREFERENTE, Prioridad.URGENTE, "adm2"),
                new CambioPrioridad(Prioridad.URGENTE, Prioridad.ORDINARIO, "adm1")),
                solicitudes.historialPrioridad(adm, ana));
        assertTrue(solicitudes.historialPrioridad(adm, luis).isEmpty());
    }

    @Test
    void rechazaPrioridadAusenteSolicitudInexistenteYPermisosInsuficientes() {
        citas.vinculosEspera().vincular(adm, ana, "p1", "RX");
        var antes = lista.listar(adm);
        var medico = new UsuarioAutenticado("m1", "Médico", Rol.MEDICO);
        var anonimo = new UsuarioAutenticado(" ", "Admisión", Rol.ADMINISTRATIVO);

        assertThrows(IllegalArgumentException.class, () -> citas.cambiarPrioridad(adm, ana, null));
        assertThrows(IllegalArgumentException.class, () -> citas.cambiarPrioridad(adm, 999, Prioridad.URGENTE));
        assertThrows(AccesoDenegadoException.class, () -> citas.cambiarPrioridad(null, ana, Prioridad.URGENTE));
        assertThrows(AccesoDenegadoException.class, () -> citas.cambiarPrioridad(medico, ana, Prioridad.URGENTE));
        assertThrows(AccesoDenegadoException.class, () -> citas.cambiarPrioridad(anonimo, ana, Prioridad.URGENTE));
        assertThrows(AccesoDenegadoException.class, () -> solicitudes.historialPrioridad(medico, ana));
        assertSinCambio(antes);
    }

    @Test
    void rechazaEntradaSinVincularOVinculadaAOtraSolicitudDelMismoPaciente() {
        var antes = lista.listar(adm);
        assertThrows(IllegalArgumentException.class, () -> citas.vinculosEspera().vincular(adm, ana, "p2", "RX"));
        assertThrows(IllegalStateException.class, () -> citas.cambiarPrioridad(adm, ana, Prioridad.URGENTE));
        long otra = solicitudes.solicitar("12345678Z", "RX", "Indicación", "Otra", Prioridad.ORDINARIO).getId();
        citas.vinculosEspera().vincular(adm, otra, "p1", "RX");
        assertThrows(IllegalStateException.class, () -> citas.cambiarPrioridad(adm, ana, Prioridad.URGENTE));
        assertSinCambio(antes);
    }

    @Test
    void rechazaUnaEntradaRecreadaHastaValidarElVinculoDeNuevo() {
        citas.vinculosEspera().vincular(adm, ana, "p1", "RX");
        lista.retirar(adm, "p1", "RX");
        lista.anadir(adm, entrada("p1", Prioridad.ORDINARIO, DIA));
        var antes = lista.listar(adm);

        assertThrows(IllegalStateException.class, () -> citas.cambiarPrioridad(adm, ana, Prioridad.URGENTE));
        assertSinCambio(antes);
        citas.vinculosEspera().vincular(adm, ana, "p1", "RX");
        citas.cambiarPrioridad(adm, ana, Prioridad.URGENTE);
        assertEquals(entrada("p1", Prioridad.URGENTE, DIA), lista.listar(adm).getFirst());
    }

    @Test
    void siLaSolicitudDejaDeEstarPendienteNoCambiaLaListaNiLaAuditoria() {
        citas.vinculosEspera().vincular(adm, ana, "p1", "RX");
        solicitudes.marcarCitada(ana);
        var antes = lista.listar(adm);

        assertThrows(IllegalStateException.class, () -> citas.cambiarPrioridad(adm, ana, Prioridad.URGENTE));

        assertSinCambio(antes);
        lista.retirar(adm, "p1", "RX");
        assertEquals(1, lista.listar(adm).size());
    }

    @Test
    void actualizaLaSolicitudSinEntradaAunqueElPacienteEspereOtraPrueba() {
        long tac = solicitudes.solicitar("12345678Z", "TAC", "Indicación", "Justificación",
                Prioridad.ORDINARIO).getId();
        var antes = lista.listar(adm);

        citas.cambiarPrioridad(adm, tac, Prioridad.PREFERENTE);

        assertEquals(Prioridad.PREFERENTE, solicitudes.buscarPorId(tac).getPrioridad());
        assertEquals(antes, lista.listar(adm));
        assertEquals("adm1", solicitudes.historialPrioridad(adm, tac).getFirst().idUsuario());
    }

    private void assertSinCambio(List<EntradaEspera> antes) {
        assertEquals(antes, lista.listar(adm));
        assertEquals(Prioridad.ORDINARIO, solicitudes.buscarPorId(ana).getPrioridad());
        assertTrue(solicitudes.historialPrioridad(adm, ana).isEmpty());
    }

    private static EntradaEspera entrada(String paciente, Prioridad prioridad, LocalDate dia) {
        return new EntradaEspera(paciente, "RX",
                es.uclm.esi.iso2.agendas.listaespera.Prioridad.valueOf(prioridad.name()), dia);
    }
}
