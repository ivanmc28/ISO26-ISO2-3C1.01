package es.uclm.esi.iso2.solicitudes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ConsultaSolicitudesMedicoTest {
    private static final String DNI = "12345678Z";
    private SolicitudPruebas solicitudes;

    @BeforeEach
    void preparar() {
        Set<String> altas = Set.of(DNI);
        solicitudes = new SolicitudPruebas(altas::contains);
    }

    private SolicitudPrueba solicitar(String medico, String tipo) {
        return solicitudes.solicitar(medico, DNI, tipo, "Indicación", "Justificación", Prioridad.ORDINARIO);
    }

    private static List<Long> ids(List<SolicitudPrueba> lista) {
        return lista.stream().map(SolicitudPrueba::getId).toList();
    }

    @Test
    @DisplayName("CP13-01 guarda el médico que solicita")
    void guardaElMedico() {
        SolicitudPrueba s = solicitar("medico-01", "TAC");

        assertEquals("medico-01", s.getIdMedico());
        assertEquals(EstadoSolicitud.PENDIENTE, s.getEstado());
    }

    @Test
    @DisplayName("CP13-01 la solicitud sin médico no tiene propietario")
    void sinMedico() {
        SolicitudPrueba s = solicitudes.solicitar(DNI, "TAC", "I", "J", Prioridad.URGENTE);

        assertNull(s.getIdMedico());
        assertTrue(solicitudes.solicitudesDeMedico("medico-01", null).isEmpty());
    }

    @Test
    @DisplayName("CP13-02 solo las propias, en orden de alta")
    void soloLasPropias() {
        SolicitudPrueba a = solicitar("medico-01", "TAC");
        solicitar("medico-02", "RM");
        SolicitudPrueba c = solicitar("medico-01", "Eco");

        assertEquals(List.of(a.getId(), c.getId()), ids(solicitudes.solicitudesDeMedico("medico-01", null)));
        assertEquals(1, solicitudes.solicitudesDeMedico("medico-02", null).size());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "medico-99", "MEDICO-01"})
    @DisplayName("CP13-03 médico sin solicitudes")
    void medicoSinSolicitudes(String medico) {
        solicitar("medico-01", "TAC");

        assertTrue(solicitudes.solicitudesDeMedico(medico, null).isEmpty());
    }

    @Test
    @DisplayName("CP13-04 y CP13-05 cada solicitud muestra su estado y el filtro devuelve solo ese estado")
    void filtraPorEstado() {
        SolicitudPrueba pendiente = solicitar("medico-01", "A");
        SolicitudPrueba citada = solicitar("medico-01", "B");
        SolicitudPrueba realizada = solicitar("medico-01", "C");
        SolicitudPrueba informada = solicitar("medico-01", "D");
        solicitudes.marcarCitada(citada.getId());
        solicitudes.marcarCitada(realizada.getId());
        solicitudes.marcarRealizada(realizada.getId());
        solicitudes.marcarCitada(informada.getId());
        solicitudes.marcarRealizada(informada.getId());
        solicitudes.marcarConInforme(informada.getId());

        assertEquals(List.of(EstadoSolicitud.PENDIENTE, EstadoSolicitud.CITADA, EstadoSolicitud.REALIZADA,
                EstadoSolicitud.CON_INFORME),
                solicitudes.solicitudesDeMedico("medico-01", null).stream().map(SolicitudPrueba::getEstado)
                        .toList());
        assertEquals(List.of(pendiente.getId()),
                ids(solicitudes.solicitudesDeMedico("medico-01", EstadoSolicitud.PENDIENTE)));
        assertEquals(List.of(citada.getId()),
                ids(solicitudes.solicitudesDeMedico("medico-01", EstadoSolicitud.CITADA)));
        assertEquals(List.of(realizada.getId()),
                ids(solicitudes.solicitudesDeMedico("medico-01", EstadoSolicitud.REALIZADA)));
        assertEquals(List.of(informada.getId()),
                ids(solicitudes.solicitudesDeMedico("medico-01", EstadoSolicitud.CON_INFORME)));
    }

    @ParameterizedTest
    @EnumSource(EstadoSolicitud.class)
    @DisplayName("CP13-06 el filtro no mezcla médicos ni devuelve nada si no hay en ese estado")
    void filtroDeOtroMedicoOVacio(EstadoSolicitud estado) {
        solicitar("medico-02", "TAC");
        solicitar("medico-01", "RM");

        List<SolicitudPrueba> propias = solicitudes.solicitudesDeMedico("medico-01", estado);

        assertEquals(estado == EstadoSolicitud.PENDIENTE ? 1 : 0, propias.size());
        propias.forEach(s -> assertEquals("medico-01", s.getIdMedico()));
    }

    @Test
    @DisplayName("CP13-07 transiciones en orden")
    void transicionesEnOrden() {
        SolicitudPrueba s = solicitar("medico-01", "TAC");

        solicitudes.marcarCitada(s.getId());
        assertEquals(EstadoSolicitud.CITADA, s.getEstado());
        solicitudes.marcarRealizada(s.getId());
        assertEquals(EstadoSolicitud.REALIZADA, s.getEstado());
        solicitudes.marcarConInforme(s.getId());
        assertEquals(EstadoSolicitud.CON_INFORME, s.getEstado());
    }

    @Test
    @DisplayName("CP13-08 transiciones fuera de orden")
    void transicionesFueraDeOrden() {
        SolicitudPrueba s = solicitar("medico-01", "TAC");
        long id = s.getId();

        assertThrows(IllegalStateException.class, () -> solicitudes.marcarRealizada(id));
        assertThrows(IllegalStateException.class, () -> solicitudes.marcarConInforme(id));
        solicitudes.marcarCitada(id);
        assertThrows(IllegalStateException.class, () -> solicitudes.marcarCitada(id));
        assertThrows(IllegalStateException.class, () -> solicitudes.marcarConInforme(id));
        assertEquals(EstadoSolicitud.CITADA, s.getEstado());
    }

    @Test
    @DisplayName("CP13-09 solicitud inexistente")
    void solicitudInexistente() {
        assertThrows(IllegalArgumentException.class, () -> solicitudes.marcarCitada(99));
    }

    @Test
    @DisplayName("CP13-10 los datos inválidos no registran la solicitud del médico")
    void datosInvalidos() {
        assertThrows(IllegalArgumentException.class,
                () -> solicitudes.solicitar("medico-01", DNI, "TAC", " ", "J", Prioridad.URGENTE));
        assertTrue(solicitudes.solicitudesDeMedico("medico-01", null).isEmpty());
    }
}
