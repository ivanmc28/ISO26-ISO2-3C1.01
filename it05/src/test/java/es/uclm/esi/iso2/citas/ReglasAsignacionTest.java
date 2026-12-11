package es.uclm.esi.iso2.citas;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReglasAsignacionTest {

    private final LocalDate fecha = LocalDate.of(2026, 12, 10);

    private SolicitudPrueba solicitud(EstadoSolicitud estado) {
        return new SolicitudPrueba(
                1L, null, "12345678Z", "Resonancia",
                "Indicacion clinica", "Justificacion",
                Prioridad.values()[0], estado,
                LocalDateTime.of(2026, 12, 1, 10, 0)
        );
    }

    private Hueco hueco(String id, int inicio, int fin) {
        return new Hueco(id, "m1", fecha,
                LocalTime.of(inicio, 0), LocalTime.of(fin, 0));
    }

    private Jornada jornada() {
        return new Jornada("m1", fecha,
                LocalTime.of(8, 0), LocalTime.of(15, 0));
    }

    @Test
    void aceptaSolicitudPendienteConHuecoLibre() {
        Hueco h = hueco("h1", 10, 11);

        assertDoesNotThrow(() ->
                ReglasAsignacion.comprobar(
                        solicitud(EstadoSolicitud.PENDIENTE),
                        h, jornada(), List.of(h), List.of()));
    }

    @Test
    void rechazaSolicitudYaCitada() {
        Hueco h = hueco("h1", 10, 11);

        assertThrows(IllegalStateException.class, () ->
                ReglasAsignacion.comprobar(
                        solicitud(EstadoSolicitud.CITADA),
                        h, jornada(), List.of(h), List.of()));
    }

    @Test
    void rechazaHuecoFueraDeJornada() {
        Hueco h = hueco("h1", 14, 16);

        assertThrows(IllegalArgumentException.class, () ->
                ReglasAsignacion.comprobar(
                        solicitud(EstadoSolicitud.PENDIENTE),
                        h, jornada(), List.of(h), List.of()));
    }

    @Test
    void rechazaHuecoNoDisponible() {
        Hueco h = hueco("h1", 10, 11);

        assertThrows(IllegalStateException.class, () ->
                ReglasAsignacion.comprobar(
                        solicitud(EstadoSolicitud.PENDIENTE),
                        h, jornada(), List.of(), List.of()));
    }

    @Test
    void rechazaSolapamientoConCitaExistente() {
        Hueco ocupado = hueco("h1", 10, 12);
        Hueco nuevo = hueco("h2", 11, 13);

        Cita citaAnterior = new Cita(
                solicitud(EstadoSolicitud.CITADA), ocupado);

        assertThrows(IllegalStateException.class, () ->
                ReglasAsignacion.comprobar(
                        solicitud(EstadoSolicitud.PENDIENTE),
                        nuevo, jornada(), List.of(nuevo),
                        List.of(citaAnterior)));
    }

    @Test
    void permiteCitasConsecutivas() {
        Hueco ocupado = hueco("h1", 10, 11);
        Hueco nuevo = hueco("h2", 11, 12);

        Cita citaAnterior = new Cita(
                solicitud(EstadoSolicitud.CITADA), ocupado);

        assertDoesNotThrow(() ->
                ReglasAsignacion.comprobar(
                        solicitud(EstadoSolicitud.PENDIENTE),
                        nuevo, jornada(), List.of(nuevo),
                        List.of(citaAnterior)));
    }
}