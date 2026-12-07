package pacientes;

import java.util.Objects;

public class AltaPaciente {
    private final RegistroPacientes registro;

    public AltaPaciente() {
        this(new RegistroPacientes());
    }

    public AltaPaciente(RegistroPacientes registro) {
        this.registro = Objects.requireNonNull(registro, "El registro de pacientes es obligatorio");
    }

    public void darDeAlta(Paciente paciente) {
        registro.darDeAlta(paciente);
    }

    public Paciente buscarPorDni(String dni) {
        return registro.buscarPorDni(dni);
    }
}
