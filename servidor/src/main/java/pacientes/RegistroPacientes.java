package pacientes;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

public class RegistroPacientes {
    private final Map<String, Paciente> pacientesPorDni = new HashMap<>();
    private final List<CambioPaciente> cambios = new ArrayList<>();
    private final Clock reloj;

    public RegistroPacientes() {
        this(Clock.systemUTC());
    }

    public RegistroPacientes(Clock reloj) {
        this.reloj = Objects.requireNonNull(reloj, "El reloj del servidor es obligatorio");
    }

    public synchronized void darDeAlta(Paciente paciente) {
        Paciente ficha = copiarYValidar(paciente);
        String dni = normalizarDni(ficha.getDni());
        if (pacientesPorDni.putIfAbsent(dni, ficha) != null) {
            throw new IllegalStateException("Ya existe un paciente con ese DNI");
        }
    }

    public synchronized Paciente buscarPorDni(String dni) {
        Paciente ficha = dni == null ? null : pacientesPorDni.get(normalizarDni(dni));
        return ficha == null ? null : copiarFicha(ficha);
    }

    public synchronized void modificar(String dniActual, Paciente nuevosDatos, String idUsuario) {
        exigirTexto(idUsuario, "El identificador de usuario");
        exigirTexto(dniActual, "El DNI actual");
        String claveActual = normalizarDni(dniActual);
        if (!pacientesPorDni.containsKey(claveActual)) {
            throw new NoSuchElementException("El paciente no existe");
        }

        Paciente ficha = copiarYValidar(nuevosDatos);
        String claveNueva = normalizarDni(ficha.getDni());
        if (!claveActual.equals(claveNueva) && pacientesPorDni.containsKey(claveNueva)) {
            throw new IllegalStateException("Ya existe un paciente con ese DNI");
        }

        CambioPaciente cambio = new CambioPaciente(claveActual, claveNueva, idUsuario, reloj.instant());
        // Validación y obtención de la hora terminan antes de modificar el estado.
        pacientesPorDni.put(claveNueva, ficha);
        if (!claveActual.equals(claveNueva)) {
            pacientesPorDni.remove(claveActual);
        }
        cambios.add(cambio);
    }

    public synchronized List<CambioPaciente> consultarCambios() {
        return List.copyOf(cambios);
    }

    private static Paciente copiarYValidar(Paciente paciente) {
        if (paciente == null) {
            throw new IllegalArgumentException("El paciente es obligatorio");
        }
        Paciente ficha = copiarFicha(paciente);
        exigirTexto(ficha.getDni(), "El DNI");
        exigirTexto(ficha.getNombre(), "El nombre");
        exigirTexto(ficha.getApellido(), "El apellido");
        exigirTexto(ficha.getTelefono(), "El teléfono");
        if (ficha.getEdad() == null || ficha.getEdad() < 0) {
            throw new IllegalArgumentException("La edad es obligatoria y debe ser mayor o igual a cero");
        }
        return ficha;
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
