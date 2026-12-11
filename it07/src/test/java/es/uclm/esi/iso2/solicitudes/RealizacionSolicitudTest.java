package es.uclm.esi.iso2.solicitudes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

class RealizacionSolicitudTest {
    @Test
    @DisplayName("CP-CU17-05 · Segundo intento cuando ya existe un informe")
    void unaSolicitudConInformeConservaSuFechaDeRealizacion() {
        Instant fechaRealizacion = Instant.parse("2026-12-07T10:15:00Z");
        SolicitudPruebas solicitudes = new SolicitudPruebas("12345678Z"::equals);
        long id = solicitudes.solicitar("12345678Z", "TAC", "Control", "Seguimiento", Prioridad.ORDINARIO)
                .getId();
        solicitudes.marcarCitada(id);
        solicitudes.registrarRealizacion(id, fechaRealizacion);
        SolicitudPrueba conInforme = solicitudes.marcarConInforme(id);
        Instant nuevoIntento = fechaRealizacion.plusSeconds(60);

        assertThrows(IllegalStateException.class, () -> solicitudes.registrarRealizacion(id, nuevoIntento));

        assertEquals(EstadoSolicitud.CON_INFORME, conInforme.getEstado());
        assertEquals(fechaRealizacion, conInforme.getFechaRealizacion());
    }
}
