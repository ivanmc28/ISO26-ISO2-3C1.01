package es.uclm.esi.iso2.citas;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import java.time.LocalDate;
import java.time.LocalTime;

class ValidadorHuecosTest {

    private final LocalDate fecha = LocalDate.of(2026, 12, 10);

    private Hueco hueco(String id, String medico, int inicio, int fin) {
        return new Hueco(id, medico, fecha,
                LocalTime.of(inicio, 0), LocalTime.of(fin, 0));
    }

    @Test
    void aceptaHuecoDentroDeJornada() {
        Jornada jornada = new Jornada("m1", fecha,
                LocalTime.of(8, 0), LocalTime.of(15, 0));

        assertTrue(ValidadorHuecos.dentroDeJornada(
                hueco("h1", "m1", 10, 11), jornada));
    }

    @Test
    void rechazaHuecoFueraDeJornada() {
        Jornada jornada = new Jornada("m1", fecha,
                LocalTime.of(8, 0), LocalTime.of(15, 0));

        assertFalse(ValidadorHuecos.dentroDeJornada(
                hueco("h1", "m1", 14, 16), jornada));
    }

    @Test
    void detectaCitasSolapadas() {
        assertTrue(ValidadorHuecos.seSolapan(
                hueco("h1", "m1", 10, 12),
                hueco("h2", "m1", 11, 13)));
    }

    @Test
    void permiteCitasConsecutivas() {
        assertFalse(ValidadorHuecos.seSolapan(
                hueco("h1", "m1", 10, 11),
                hueco("h2", "m1", 11, 12)));
    }

    @Test
    void permiteMismoHorarioConMedicosDistintos() {
        assertFalse(ValidadorHuecos.seSolapan(
                hueco("h1", "m1", 10, 11),
                hueco("h2", "m2", 10, 11)));
    }
}