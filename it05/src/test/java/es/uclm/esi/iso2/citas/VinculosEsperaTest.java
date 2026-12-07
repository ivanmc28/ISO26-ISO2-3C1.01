package es.uclm.esi.iso2.citas;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.agendas.listaespera.EntradaEspera;
import es.uclm.esi.iso2.agendas.listaespera.ListaEsperaEnMemoria;
import es.uclm.esi.iso2.agendas.listaespera.Prioridad;
import es.uclm.esi.iso2.integracion.admision.AdmisionSimulada;
import es.uclm.esi.iso2.integracion.admision.DatosPaciente;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;

import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VinculosEsperaTest {

    private final UsuarioAutenticado adm =
            new UsuarioAutenticado(
                    "a1", "Admision", Rol.ADMINISTRATIVO);

    private AdmisionSimulada admision;
    private ListaEsperaEnMemoria lista;
    private SolicitudPruebas solicitudes;
    private VinculosEspera vinculos;

    @BeforeEach
    void preparar() {
        admision = new AdmisionSimulada();

        admision.registrar(adm, new DatosPaciente(
                "p1", "Ana", "12345678Z"));

        admision.registrar(adm, new DatosPaciente(
                "p2", "Luis", "87654321X"));

        lista = new ListaEsperaEnMemoria(admision);

        lista.anadir(adm, new EntradaEspera(
                "p1", "t1", Prioridad.URGENTE,
                LocalDate.of(2026, 12, 1)));

        lista.anadir(adm, new EntradaEspera(
                "p1", "t2", Prioridad.ORDINARIO,
                LocalDate.of(2026, 12, 2)));

        lista.anadir(adm, new EntradaEspera(
                "p2", "t1", Prioridad.URGENTE,
                LocalDate.of(2026, 12, 3)));

        solicitudes = new SolicitudPruebas(dni -> true);

        vinculos = new VinculosEspera(
                solicitudes, admision, lista);
    }

    private SolicitudPrueba nuevaSolicitud() {
        return solicitudes.solicitar(
                "12345678Z",
                "Resonancia",
                "Indicacion",
                "Justificacion",
                es.uclm.esi.iso2.solicitudes.Prioridad.values()[0]);
    }

    @Test
    void vinculaSolicitudConSuEntradaCorrecta() {
        SolicitudPrueba solicitud = nuevaSolicitud();

        var vinculo = vinculos.vincular(
                adm, solicitud.getId(), "p1", "t1");

        assertEquals(solicitud.getId(), vinculo.idSolicitud());
        assertEquals("p1", vinculo.idPaciente());
        assertEquals("t1", vinculo.idPrueba());

        assertEquals(vinculo,
                vinculos.buscar(solicitud.getId()).orElseThrow());

        assertEquals(3, lista.listar(adm).size());
    }

    @Test
    void rechazaPacienteConDniDistinto() {
        SolicitudPrueba solicitud = nuevaSolicitud();

        assertThrows(IllegalArgumentException.class, () ->
                vinculos.vincular(
                        adm, solicitud.getId(), "p2", "t1"));

        assertTrue(vinculos.buscar(solicitud.getId()).isEmpty());
        assertEquals(3, lista.listar(adm).size());
    }

    @Test
    void rechazaEntradaInexistente() {
        SolicitudPrueba solicitud = nuevaSolicitud();

        assertThrows(IllegalArgumentException.class, () ->
                vinculos.vincular(
                        adm, solicitud.getId(), "p1", "t99"));

        assertTrue(vinculos.buscar(solicitud.getId()).isEmpty());
    }

    @Test
    void noPermiteVincularLaMismaEntradaDosVeces() {
        SolicitudPrueba primera = nuevaSolicitud();
        SolicitudPrueba segunda = nuevaSolicitud();

        vinculos.vincular(
                adm, primera.getId(), "p1", "t1");

        assertThrows(IllegalStateException.class, () ->
                vinculos.vincular(
                        adm, segunda.getId(), "p1", "t1"));

        assertTrue(vinculos.buscar(segunda.getId()).isEmpty());
        assertEquals(3, lista.listar(adm).size());
    }
}