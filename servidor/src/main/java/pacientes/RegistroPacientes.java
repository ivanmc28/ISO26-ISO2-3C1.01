package pacientes;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Supplier;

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
        Paciente ficha = copiarYValidar(paciente, true);
        String dni = normalizarDni(ficha.getDni());
        if (pacientesPorDni.putIfAbsent(dni, ficha) != null) {
            throw new IllegalStateException("Ya existe un paciente con ese DNI");
        }
    }

    public synchronized Paciente buscarPorDni(String dni) {
        Paciente ficha = localizarFicha(dni);
        return ficha == null ? null : copiarFicha(ficha, ficha.estaActivo());
    }

    public synchronized void darDeBaja(String dni) {
        exigirTexto(dni, "El DNI");
        String clave = normalizarDni(dni);
        Paciente ficha = pacientesPorDni.get(clave);
        if (ficha == null) {
            throw new NoSuchElementException("El paciente no existe");
        }
        if (!ficha.estaActivo()) {
            throw new IllegalStateException("El paciente ya está de baja");
        }

        pacientesPorDni.put(clave, copiarFicha(ficha, false));
    }

    public synchronized boolean puedePedirCitas(String dni) {
        Paciente ficha = localizarFicha(dni);
        return ficha != null && ficha.estaActivo();
    }

    /**
     * Comprueba la elegibilidad y ejecuta el registro de la cita sin que una baja
     * pueda intercalarse. La operación debe limitarse a los cambios de cita y hueco.
     *
     * @throws IllegalStateException si el DNI no corresponde a un paciente activo
     */
    public synchronized <T> T conPacienteAptoParaCita(String dni, Supplier<T> operacion) {
        if (!puedePedirCitas(dni)) {
            throw new IllegalStateException("El paciente no está habilitado para recibir nuevas citas");
        }
        return operacion.get();
    }

    private Paciente localizarFicha(String dni) {
        return dni == null ? null : pacientesPorDni.get(normalizarDni(dni));
    }

    public synchronized void modificar(String dniActual, Paciente nuevosDatos, String idUsuario) {
        exigirTexto(idUsuario, "El identificador de usuario");
        exigirTexto(dniActual, "El DNI actual");
        String claveActual = normalizarDni(dniActual);
        Paciente fichaActual = pacientesPorDni.get(claveActual);
        if (fichaActual == null) {
            throw new NoSuchElementException("El paciente no existe");
        }

        Paciente ficha = copiarYValidar(nuevosDatos, fichaActual.estaActivo());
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

    private static Paciente copiarYValidar(Paciente paciente, boolean activo) {
        if (paciente == null) {
            throw new IllegalArgumentException("El paciente es obligatorio");
        }
        Paciente ficha = copiarFicha(paciente, activo);
        exigirTexto(ficha.getDni(), "El DNI");
        exigirTexto(ficha.getNombre(), "El nombre");
        exigirTexto(ficha.getApellido(), "El apellido");
        exigirTexto(ficha.getTelefono(), "El teléfono");
        if (ficha.getEdad() == null || ficha.getEdad() < 0) {
            throw new IllegalArgumentException("La edad es obligatoria y debe ser mayor o igual a cero");
        }
        return ficha;
    }

    private static Paciente copiarFicha(Paciente paciente, boolean activo) {
        return new Paciente(paciente.getDni(), paciente.getNombre(), paciente.getApellido(), paciente.getEdad(),
                paciente.getTelefono(), activo);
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
