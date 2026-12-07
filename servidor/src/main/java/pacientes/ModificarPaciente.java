package pacientes;

import java.util.List;
import java.util.Objects;

public class ModificarPaciente {
    private final RegistroPacientes registro;

    public ModificarPaciente(RegistroPacientes registro) {
        this.registro = Objects.requireNonNull(registro, "El registro de pacientes es obligatorio");
    }

    public void modificar(String dniActual, Paciente nuevosDatos, String idUsuario) {
        registro.modificar(dniActual, nuevosDatos, idUsuario);
    }

    public List<CambioPaciente> consultarCambios() {
        return registro.consultarCambios();
    }
}
