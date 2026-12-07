package pacientes;

import java.util.Objects;

public class BajaPaciente {
    private final RegistroPacientes registro;

    public BajaPaciente(RegistroPacientes registro) {
        this.registro = Objects.requireNonNull(registro, "El registro de pacientes es obligatorio");
    }

    public void darDeBaja(String dni) {
        registro.darDeBaja(dni);
    }
}
