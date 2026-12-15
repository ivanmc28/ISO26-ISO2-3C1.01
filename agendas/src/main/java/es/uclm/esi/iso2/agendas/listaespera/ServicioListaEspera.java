package es.uclm.esi.iso2.agendas.listaespera;

import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Supplier;

/** CU27: gestionar las listas de espera. Solo personal administrativo. */
public interface ServicioListaEspera {
    /** Añade una entrada. El paciente debe existir en admisión y no estar ya en espera para esa prueba. */
    void anadir(UsuarioAutenticado solicitante, EntradaEspera entrada);

    /** Devuelve true si la entrada existía. */
    boolean retirar(UsuarioAutenticado solicitante, String idPaciente, String idPrueba);

    /**
     * Confirma la cita y retira su entrada bajo el mismo bloqueo de lista.
     * Si confirmar falla, conserva la entrada. La función debe terminar al confirmar
     * la cita y no puede modificar la lista de espera.
     */
    default <T> T retirarAlConfirmar(UsuarioAutenticado solicitante, String idPaciente,
            String idPrueba, Supplier<T> confirmar) {
        throw new UnsupportedOperationException("La lista no admite retirada coordinada con citas");
    }

    /**
     * Cambia la prioridad de la entrada vinculada tras actualizar su solicitud.
     * Si la entrada ya no es la misma o falla la actualización, la lista conserva su estado.
     */
    default EntradaEspera cambiarPrioridad(UsuarioAutenticado solicitante, EntradaEspera vinculada,
            Prioridad prioridad, Runnable actualizarSolicitud) {
        throw new UnsupportedOperationException("La lista no admite cambios coordinados de prioridad");
    }

    /** Ordenada por prioridad, luego por fecha de solicitud (más antigua primero). */
    List<EntradaEspera> listar(UsuarioAutenticado solicitante);

    /** Como {@link #listar}, con los días de espera de cada entrada a la fecha de consulta. */
    default List<EntradaConEspera> listarConEspera(UsuarioAutenticado solicitante, LocalDate fechaConsulta) {
        List<EntradaEspera> entradas = listar(solicitante);
        if (fechaConsulta == null) {
            throw new IllegalArgumentException("Fecha de consulta nula");
        }
        return entradas.stream().map(e -> new EntradaConEspera(e, e.diasEspera(fechaConsulta))).toList();
    }
}
