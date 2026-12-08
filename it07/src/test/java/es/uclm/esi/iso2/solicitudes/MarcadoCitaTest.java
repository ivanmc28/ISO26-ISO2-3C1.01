package es.uclm.esi.iso2.solicitudes;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MarcadoCitaTest {

    private SolicitudPruebas crearServicio() {
        return new SolicitudPruebas(dni -> true);
    }

    private SolicitudPrueba crearSolicitud(SolicitudPruebas servicio) {
        return servicio.solicitar(
                "12345678Z",
                "Resonancia",
                "Dolor persistente",
                "Se requiere prueba",
                Prioridad.values()[0]
        );
    }

    @Test
    void cambiaSolicitudPendienteACitada() {
        SolicitudPruebas servicio = crearServicio();
        SolicitudPrueba pendiente = crearSolicitud(servicio);

        servicio.marcarCitada(pendiente.getId());
        SolicitudPrueba citada = servicio.buscarPorId(pendiente.getId());

        assertEquals(EstadoSolicitud.CITADA, citada.getEstado());

        assertEquals(
                EstadoSolicitud.CITADA,
                servicio.buscarPorId(pendiente.getId()).getEstado()
        );

        assertEquals(
                pendiente.getDniPaciente(),
                citada.getDniPaciente()
        );

        assertEquals(
                pendiente.getTipoPrueba(),
                citada.getTipoPrueba()
        );

        assertEquals(
                pendiente.getFecha(),
                citada.getFecha()
        );
    }

    @Test
    void impideCitarDosVecesLaMismaSolicitud() {
        SolicitudPruebas servicio = crearServicio();
        SolicitudPrueba pendiente = crearSolicitud(servicio);

        servicio.marcarCitada(pendiente.getId());

        assertThrows(IllegalStateException.class, () ->
                servicio.marcarCitada(pendiente.getId()));

        assertEquals(
                EstadoSolicitud.CITADA,
                servicio.buscarPorId(pendiente.getId()).getEstado()
        );
    }

    @Test
    void rechazaSolicitudInexistenteSinModificarDatos() {
        SolicitudPruebas servicio = crearServicio();
        SolicitudPrueba pendiente = crearSolicitud(servicio);

        assertThrows(IllegalArgumentException.class, () ->
                servicio.marcarCitada(99999L));

        assertEquals(
                EstadoSolicitud.PENDIENTE,
                servicio.buscarPorId(pendiente.getId()).getEstado()
        );
    }
}