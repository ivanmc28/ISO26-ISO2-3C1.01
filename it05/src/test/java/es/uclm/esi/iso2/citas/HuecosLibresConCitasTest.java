package es.uclm.esi.iso2.citas;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.consulta.HuecosLibresSimulado;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.solicitudes.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

class HuecosLibresConCitasTest {

    private static final LocalDate DIA =
            LocalDate.of(2026, 12, 10);

    private Hueco hueco(
            String id, String medico,
            int horaInicio, int minutoInicio,
            int horaFin, int minutoFin) {

        return new Hueco(id, medico, DIA,
                LocalTime.of(horaInicio, minutoInicio),
                LocalTime.of(horaFin, minutoFin));
    }

    private Jornada jornada() {
        return new Jornada("m1", DIA,
                LocalTime.of(8, 0),
                LocalTime.of(15, 0));
    }

    private SolicitudPrueba solicitud(EstadoSolicitud estado) {
        return new SolicitudPrueba(
                1L, null, "12345678Z", "Resonancia",
                "Indicacion", "Justificacion",
                Prioridad.values()[0], estado,
                LocalDateTime.of(2026, 12, 1, 10, 0));
    }

    @Test
    void ocultaHuecosOcupadosYSolapados() {
        HuecosLibresSimulado origen =
                new HuecosLibresSimulado();

        RegistroCitasEnMemoria registro =
                new RegistroCitasEnMemoria();

        Hueco ocupado = hueco(
                "h1", "m1", 10, 0, 11, 0);

        Hueco solapado = hueco(
                "h2", "m1", 10, 30, 11, 30);

        Hueco consecutivo = hueco(
                "h3", "m1", 11, 0, 12, 0);

        Hueco otroMedico = hueco(
                "h4", "m2", 10, 0, 11, 0);

        origen.agregar(ocupado);
        origen.agregar(solapado);
        origen.agregar(consecutivo);
        origen.agregar(otroMedico);

        HuecosLibresConCitas vista =
                new HuecosLibresConCitas(origen, registro);

        assertEquals(3,
                vista.huecosLibres("m1", DIA).size());

        registro.registrar(
                solicitud(EstadoSolicitud.PENDIENTE),
                ocupado, jornada(),
                origen.huecosLibres("m1", DIA));

        assertEquals(
                List.of(consecutivo),
                vista.huecosLibres("m1", DIA));

        assertEquals(
                List.of(otroMedico),
                vista.huecosLibres("m2", DIA));
    }

    @Test
    void unRegistroFallidoNoOcupaElHueco() {
        HuecosLibresSimulado origen =
                new HuecosLibresSimulado();

        RegistroCitasEnMemoria registro =
                new RegistroCitasEnMemoria();

        Hueco libre = hueco(
                "h1", "m1", 10, 0, 11, 0);

        origen.agregar(libre);

        HuecosLibresConCitas vista =
                new HuecosLibresConCitas(origen, registro);

        assertThrows(IllegalStateException.class, () ->
                registro.registrar(
                        solicitud(EstadoSolicitud.CITADA),
                        libre, jornada(), List.of(libre)));

        assertEquals(
                List.of(libre),
                vista.huecosLibres("m1", DIA));

        assertTrue(registro.listar().isEmpty());
    }
}