package configuracion;

import java.time.LocalTime;
import java.util.Set;

/**
 * Parámetro inmutable de horario operativo y capacidad por franja del servicio.
 */
public record Horario(
        String codigo,
        String diaSemana,
        LocalTime horaInicio,
        LocalTime horaFin,
        int capacidadPorFranja) {

    private static final Set<String> DIAS_VALIDOS = Set.of(
            "LUNES", "MARTES", "MIERCOLES", "JUEVES", "VIERNES", "SABADO", "DOMINGO");

    public Horario {
        codigo = ValidacionesConfiguracion.normalizarClave(codigo, "El código del horario es obligatorio");
        diaSemana = normalizarDia(diaSemana);
        horaInicio = ValidacionesConfiguracion.exigirNoNulo(horaInicio, "La hora de inicio es obligatoria");
        horaFin = ValidacionesConfiguracion.exigirNoNulo(horaFin, "La hora de fin es obligatoria");
        if (!horaFin.isAfter(horaInicio)) {
            throw new IllegalArgumentException("La hora de fin debe ser posterior a la hora de inicio");
        }
        capacidadPorFranja = ValidacionesConfiguracion.exigirRango(
                capacidadPorFranja, 1, 100, "La capacidad por franja debe estar entre 1 y 100");
    }

    private static String normalizarDia(String dia) {
        String normalizado = ValidacionesConfiguracion.normalizarClave(dia, "El día de la semana es obligatorio")
                .replace('Á', 'A')
                .replace('É', 'E');
        if (!DIAS_VALIDOS.contains(normalizado)) {
            throw new IllegalArgumentException("El día de la semana no es válido");
        }
        return normalizado;
    }

    public String resumen() {
        return diaSemana + " " + horaInicio + "-" + horaFin + " | capacidad=" + capacidadPorFranja;
    }
}
