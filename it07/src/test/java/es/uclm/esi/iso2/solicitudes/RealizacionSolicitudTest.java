package es.uclm.esi.iso2.solicitudes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

class RealizacionSolicitudTest {
    @Test
    @DisplayName("CP-CU17-05 · Segundo intento cuando ya existe un informe")
    void unaSolicitudConInformeConservaSuFechaDeRealizacion() {
        Instant fechaRealizacion = Instant.parse("2026-12-07T10:15:00Z");
        SolicitudPrueba conInforme = new SolicitudPrueba(1, "12345678Z", "TAC", "Control", "Seguimiento",
                Prioridad.ORDINARIO, EstadoSolicitud.CON_INFORME, LocalDateTime.of(2026, 12, 6, 11, 0),
                fechaRealizacion);
        Instant nuevoIntento = fechaRealizacion.plusSeconds(60);

        assertThrows(IllegalStateException.class, () -> conInforme.registrarRealizacion(nuevoIntento));

        assertEquals(EstadoSolicitud.CON_INFORME, conInforme.getEstado());
        assertEquals(fechaRealizacion, conInforme.getFechaRealizacion());
    }
}
