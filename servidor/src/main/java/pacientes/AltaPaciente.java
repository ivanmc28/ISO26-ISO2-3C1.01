package pacientes;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AltaPaciente {
    private final Map<String, Paciente> pacientesPorDni = new HashMap<>();

    public void darDeAlta(Paciente paciente) {
        if (paciente == null) {
            throw new IllegalArgumentException("El paciente es obligatorio");
        }

        exigirTexto(paciente.getDni(), "El DNI");
        exigirTexto(paciente.getNombre(), "El nombre");
        exigirTexto(paciente.getApellido(), "El apellido");
        exigirTexto(paciente.getTelefono(), "El teléfono");
        if (paciente.getEdad() == null || paciente.getEdad() < 0) {
            throw new IllegalArgumentException("La edad es obligatoria y debe ser mayor o igual a cero");
        }

        String dni = normalizarDni(paciente.getDni());
        if (pacientesPorDni.putIfAbsent(dni, copiarFicha(paciente)) != null) {
            throw new IllegalStateException("Ya existe un paciente con ese DNI");
        }
    }

    public Paciente buscarPorDni(String dni) {
        Paciente ficha = dni == null ? null : pacientesPorDni.get(normalizarDni(dni));
        return ficha == null ? null : copiarFicha(ficha);
    }

    private static Paciente copiarFicha(Paciente paciente) {
        return new Paciente(paciente.getDni(), paciente.getNombre(), paciente.getApellido(), paciente.getEdad(),
                paciente.getTelefono());
    }

    private static void exigirTexto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " es obligatorio");
        }
    }

    private static String normalizarDni(String dni) {
        return dni.strip().toUpperCase(Locale.ROOT);
    }
}
