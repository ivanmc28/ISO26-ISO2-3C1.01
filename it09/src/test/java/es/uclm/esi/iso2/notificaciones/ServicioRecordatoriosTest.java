package es.uclm.esi.iso2.notificaciones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.citas.Cita;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class ServicioRecordatoriosTest {

    private final LocalDateTime ahora = LocalDateTime.of(2026, 12, 1, 10, 0);

    private Cita cita(long id, LocalDateTime fechaHora, EstadoSolicitud estado) {
        SolicitudPrueba solicitud = new SolicitudPrueba(
                id, "medico-1", "12345678Z", "Resonancia",
                "Indicacion", "Justificacion", Prioridad.ORDINARIO, estado, ahora);
        Hueco hueco = new Hueco("h" + id, "medico-1",
                fechaHora.toLocalDate(), fechaHora.toLocalTime(),
                fechaHora.toLocalTime().plusHours(1));
        return new Cita(solicitud, hueco);
    }

    @Test
    void generaAvisoConFechaHoraYPruebaParaCitasVigentesDentroDeLaAntelacion() {
        RegistroRecordatorios registro = new RegistroRecordatorios();
        ServicioRecordatorios servicio = new ServicioRecordatorios(registro);
        Cita proxima = cita(1, ahora.plusHours(12), EstadoSolicitud.CITADA);
        Cita posterior = cita(2, ahora.plusDays(2), EstadoSolicitud.CITADA);

        List<RecordatorioCita> generados = servicio.generar(
                List.of(proxima, posterior), ahora, Duration.ofDays(1));

        assertEquals(1, generados.size());
        RecordatorioCita recordatorio = generados.get(0);
        assertEquals(1, recordatorio.idSolicitud());
        assertEquals("12345678Z", recordatorio.dniPaciente());
        assertEquals(proxima.hueco().fecha(), recordatorio.fecha());
        assertEquals(proxima.hueco().inicio(), recordatorio.hora());
        assertEquals("Resonancia", recordatorio.prueba());
        assertEquals(List.of(recordatorio), registro.dePaciente("12345678Z"));
    }

    @Test
    void noGeneraAvisosParaCitasCanceladasDevueltasAPendientesNiOtrosEstados() {
        RegistroRecordatorios registro = new RegistroRecordatorios();
        ServicioRecordatorios servicio = new ServicioRecordatorios(registro);

        List<RecordatorioCita> generados = servicio.generar(List.of(
                cita(1, ahora.plusHours(1), EstadoSolicitud.PENDIENTE),
                cita(2, ahora.plusHours(2), EstadoSolicitud.PENDIENTE),
                cita(3, ahora.plusHours(3), EstadoSolicitud.REALIZADA)),
                ahora, Duration.ofDays(1));

        assertEquals(List.of(), generados);
        assertEquals(List.of(), registro.dePaciente("12345678Z"));
    }

    @Test
    void noDuplicaRecordatoriosEnEjecucionesRepetidas() {
        RegistroRecordatorios registro = new RegistroRecordatorios();
        ServicioRecordatorios servicio = new ServicioRecordatorios(registro);
        List<Cita> citas = List.of(cita(1, ahora.plusHours(1), EstadoSolicitud.CITADA));

        assertEquals(1, servicio.generar(citas, ahora, Duration.ofDays(1)).size());
        assertEquals(0, servicio.generar(citas, ahora, Duration.ofDays(1)).size());
        assertEquals(1, registro.dePaciente("12345678Z").size());
    }

    @Test
    void exigeUnaAntelacionPositiva() {
        ServicioRecordatorios servicio = new ServicioRecordatorios(
                new RegistroRecordatorios());

        assertThrows(IllegalArgumentException.class,
                () -> servicio.generar(List.of(), ahora, Duration.ZERO));
    }
}
