package es.uclm.esi.iso2.citas.paciente;

import es.uclm.esi.iso2.citas.Cita;
import java.util.List;

/** Origen de las citas vigentes; en la aplicación lo cumple {@code RegistroCitasEnMemoria::listar}. */
@FunctionalInterface
public interface CitasProgramadas {
    List<Cita> listar();
}
