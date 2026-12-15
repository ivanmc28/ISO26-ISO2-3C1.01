package es.uclm.esi.iso2.citas;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.agendas.listaespera.EntradaEspera;
import es.uclm.esi.iso2.agendas.listaespera.ListaEsperaEnMemoria;
import es.uclm.esi.iso2.agendas.listaespera.Prioridad;
import es.uclm.esi.iso2.integracion.admision.AdmisionSimulada;
import es.uclm.esi.iso2.integracion.admision.DatosPaciente;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;

import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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
                "p1", "Resonancia", Prioridad.URGENTE,
                LocalDate.of(2026, 12, 1)));

        lista.anadir(adm, new EntradaEspera(
                "p1", "TAC", Prioridad.ORDINARIO,
                LocalDate.of(2026, 12, 2)));

        lista.anadir(adm, new EntradaEspera(
                "p2", "Resonancia", Prioridad.URGENTE,
                LocalDate.of(2026, 12, 3)));

        solicitudes = new SolicitudPruebas(dni -> true);

        vinculos = new VinculosEspera(
                solicitudes, admision, lista);
    }

    private SolicitudPrueba nuevaSolicitud() {
        return nuevaSolicitud("Resonancia");
    }

    private SolicitudPrueba nuevaSolicitud(String tipoPrueba) {
        return solicitudes.solicitar(
                "12345678Z",
                tipoPrueba,
                "Indicacion",
                "Justificacion",
                es.uclm.esi.iso2.solicitudes.Prioridad.values()[0]);
    }

    private EstadoSolicitud estado(SolicitudPrueba solicitud) {
        return solicitudes.buscarPorId(solicitud.getId()).getEstado();
    }

    @Test
    void vinculaSolicitudConSuEntradaCorrecta() {
        SolicitudPrueba solicitud = nuevaSolicitud();

        var vinculo = vinculos.vincular(
                adm, solicitud.getId(), "p1", "Resonancia");

        assertEquals(solicitud.getId(), vinculo.idSolicitud());
        assertEquals("p1", vinculo.idPaciente());
        assertEquals("Resonancia", vinculo.idPrueba());

        assertEquals(vinculo,
                vinculos.buscar(solicitud.getId()).orElseThrow());

        assertEquals(3, lista.listar(adm).size());
    }

    @Test
    void rechazaPacienteConDniDistinto() {
        SolicitudPrueba solicitud = nuevaSolicitud();

        assertThrows(IllegalArgumentException.class, () ->
                vinculos.vincular(
                        adm, solicitud.getId(), "p2", "Resonancia"));

        assertTrue(vinculos.buscar(solicitud.getId()).isEmpty());
        assertEquals(3, lista.listar(adm).size());
    }

    @Test
    void rechazaEntradaInexistente() {
        // El tipo coincide con la solicitud, pero p1 no tiene entrada de Ecografia.
        SolicitudPrueba solicitud = nuevaSolicitud("Ecografia");

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class, () ->
                        vinculos.vincular(
                                adm, solicitud.getId(), "p1", "Ecografia"));

        assertEquals("No existe la entrada de espera indicada",
                error.getMessage());
        assertTrue(vinculos.buscar(solicitud.getId()).isEmpty());
        assertEquals(3, lista.listar(adm).size());
    }

    // CP99-01: vinculo cruzado entre dos solicitudes del mismo paciente (issue #99).
    @Test
    void rechazaVinculoCruzadoConLaEntradaDeOtraSolicitud() {
        SolicitudPrueba solicitudA = nuevaSolicitud("Resonancia");
        SolicitudPrueba solicitudB = nuevaSolicitud("TAC");

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class, () ->
                        vinculos.vincular(
                                adm, solicitudA.getId(), "p1", "TAC"));

        assertEquals(
                "La entrada de espera no corresponde a la prueba de la solicitud",
                error.getMessage());
        assertTrue(vinculos.buscar(solicitudA.getId()).isEmpty());
        assertTrue(vinculos.buscar(solicitudB.getId()).isEmpty());
        assertEquals(EstadoSolicitud.PENDIENTE, estado(solicitudA));
        assertEquals(EstadoSolicitud.PENDIENTE, estado(solicitudB));
        assertEquals(3, lista.listar(adm).size());

        // La entrada de B sigue libre para su propia solicitud.
        assertEquals("TAC", vinculos.vincular(
                adm, solicitudB.getId(), "p1", "TAC").idPrueba());
    }

    // CP99-02: el tipo se compara sin distinguir mayusculas ni espacios exteriores.
    @ParameterizedTest(name = "tipo de la solicitud \"{0}\" corresponde a la entrada Resonancia")
    @ValueSource(strings = {"Resonancia", "resonancia", "RESONANCIA", "  Resonancia  "})
    void aceptaElMismoTipoConOtraEscritura(String tipoSolicitud) {
        SolicitudPrueba solicitud = nuevaSolicitud(tipoSolicitud);

        var vinculo = vinculos.vincular(
                adm, solicitud.getId(), "p1", "Resonancia");

        assertEquals("Resonancia", vinculo.idPrueba());
        assertEquals(vinculo,
                vinculos.buscar(solicitud.getId()).orElseThrow());
    }

    // CP99-03: tipos parecidos que no son el mismo no deben aceptarse.
    @ParameterizedTest(name = "tipo de la solicitud \"{0}\" no corresponde a la entrada Resonancia")
    @ValueSource(strings = {"Resonancia magnetica", "Resonanci", "TAC"})
    void rechazaTiposParecidosPeroDistintos(String tipoSolicitud) {
        SolicitudPrueba solicitud = nuevaSolicitud(tipoSolicitud);

        assertThrows(IllegalArgumentException.class, () ->
                vinculos.vincular(
                        adm, solicitud.getId(), "p1", "Resonancia"));

        assertTrue(vinculos.buscar(solicitud.getId()).isEmpty());
        assertEquals(EstadoSolicitud.PENDIENTE, estado(solicitud));
        assertEquals(3, lista.listar(adm).size());
    }

    @Test
    void noPermiteVincularLaMismaEntradaDosVeces() {
        SolicitudPrueba primera = nuevaSolicitud();
        SolicitudPrueba segunda = nuevaSolicitud();

        vinculos.vincular(
                adm, primera.getId(), "p1", "Resonancia");

        assertThrows(IllegalStateException.class, () ->
                vinculos.vincular(
                        adm, segunda.getId(), "p1", "Resonancia"));

        assertTrue(vinculos.buscar(segunda.getId()).isEmpty());
        assertEquals(3, lista.listar(adm).size());
    }
}