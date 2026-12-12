package es.uclm.esi.iso2.notificaciones;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Locale;
import java.util.Objects;

public record AvisoPreparacion(
        long idSolicitud,
        String dniPaciente,
        String prueba,
        LocalDate fecha,
        LocalTime hora,
        String instrucciones) {

    public AvisoPreparacion {
        dniPaciente = exigirTexto(dniPaciente, "El DNI del paciente es obligatorio")
                .toUpperCase(Locale.ROOT);
        prueba = exigirTexto(prueba, "La prueba es obligatoria");
        Objects.requireNonNull(fecha, "fecha");
        Objects.requireNonNull(hora, "hora");
        instrucciones = exigirTexto(instrucciones, "Las instrucciones son obligatorias");
    }

    private static String exigirTexto(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(mensaje);
        }
        return valor.strip();
    }
}
