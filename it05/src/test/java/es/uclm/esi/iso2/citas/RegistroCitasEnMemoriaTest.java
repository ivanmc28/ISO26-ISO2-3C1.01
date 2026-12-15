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

class RegistroCitasEnMemoriaTest {

    private final LocalDate fecha = LocalDate.of(2026, 12, 10);

    private SolicitudPrueba solicitud(long id) {
        return new SolicitudPrueba(
                id, null, "12345678Z", "Resonancia",
                "Indicacion", "Justificacion",
                Prioridad.values()[0],
                EstadoSolicitud.PENDIENTE,
                LocalDateTime.of(2026, 12, 1, 10, 0)
        );
    }

    private Hueco hueco(String id, int inicio, int fin) {
        return new Hueco(id, "m1", fecha,
                LocalTime.of(inicio, 0),
                LocalTime.of(fin, 0));
    }

    private Jornada jornada() {
        return new Jornada("m1", fecha,
                LocalTime.of(8, 0),
                LocalTime.of(15, 0));
    }

    @Test
    void registraUnaCita() {
        RegistroCitasEnMemoria registro = new RegistroCitasEnMemoria();
        Hueco h = hueco("h1", 10, 11);

        Cita cita = registro.registrar(
                solicitud(1), h, jornada(), List.of(h));

        assertEquals(1, registro.listar().size());
        assertEquals(cita, registro.buscar(1).orElseThrow());
    }

    @Test
    void impideOcuparDosVecesElMismoHueco() {
        RegistroCitasEnMemoria registro = new RegistroCitasEnMemoria();
        Hueco h = hueco("h1", 10, 11);

        registro.registrar(solicitud(1), h, jornada(), List.of(h));

        assertThrows(IllegalStateException.class, () ->
                registro.registrar(
                        solicitud(2), h, jornada(), List.of(h)));

        assertEquals(1, registro.listar().size());
        assertTrue(registro.buscar(2).isEmpty());
    }

    @Test
    void rechazaSolapamientoSinModificarLasCitas() {
        RegistroCitasEnMemoria registro = new RegistroCitasEnMemoria();
        Hueco primero = hueco("h1", 10, 12);
        Hueco segundo = hueco("h2", 11, 13);

        registro.registrar(
                solicitud(1), primero, jornada(), List.of(primero));

        assertThrows(IllegalStateException.class, () ->
                registro.registrar(
                        solicitud(2), segundo, jornada(),
                        List.of(segundo)));

        assertEquals(1, registro.listar().size());
        assertTrue(registro.buscar(1).isPresent());
        assertTrue(registro.buscar(2).isEmpty());
    }
}