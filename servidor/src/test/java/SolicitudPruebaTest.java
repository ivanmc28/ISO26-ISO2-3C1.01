import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

public class SolicitudPruebaTest {
    @Test
    @DisplayName("Registrar la realización cambia el estado")
    void registrarRealizacionCambiaElEstado() {
        // Preparar
        SolicitudPrueba s = new SolicitudPrueba(1);
        // Ejecutar
        s.registrarRealizacion();
        // Comprobar
        assertEquals(Estado.REALIZADA, s.getEstado());
    }

    @Test
    @DisplayName("Una solicitud nueva todavía no tiene informe")
    void solicitudNuevaNoTieneInforme() {
        SolicitudPrueba solicitud = new SolicitudPrueba(1);

        assertNotNull(solicitud);
        assertNull(solicitud.getInforme());
    }

    @Test
    @DisplayName("Dos solicitudes con la misma prioridad son objetos distintos")
    void solicitudesConMismaPrioridadNoSonElMismoObjeto() {
        SolicitudPrueba primera = new SolicitudPrueba(1);
        SolicitudPrueba referencia = primera;
        SolicitudPrueba segunda = new SolicitudPrueba(1);

        assertSame(primera, referencia);
        assertNotSame(primera, segunda);
    }

    @Test
    @DisplayName("Registrar la realización conserva la prioridad")
    void registrarRealizacionConservaLaPrioridad() {
        SolicitudPrueba solicitud = new SolicitudPrueba(1);

        solicitud.registrarRealizacion();

        assertAll(
                () -> assertEquals(Estado.REALIZADA, solicitud.getEstado()),
                () -> assertEquals(1, solicitud.getPrioridad()));
    }

}
