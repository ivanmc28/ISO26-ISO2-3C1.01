package pacientes;

import java.util.Objects;

public class ModificarPaciente {
    private final RegistroPacientes registro;

    public ModificarPaciente(RegistroPacientes registro) {
        this.registro = Objects.requireNonNull(registro, "El registro de pacientes es obligatorio");
    }

    public void modificar(String dniActual, Paciente nuevosDatos) {
        registro.modificar(dniActual, nuevosDatos);
    }
}
