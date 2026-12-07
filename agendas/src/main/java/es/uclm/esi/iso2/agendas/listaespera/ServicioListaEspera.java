package es.uclm.esi.iso2.agendas.listaespera;

import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.util.List;

/** CU27: gestionar las listas de espera. Solo personal administrativo. */
public interface ServicioListaEspera {
    /** Añade una entrada. El paciente debe existir en admisión y no estar ya en espera para esa prueba. */
    void anadir(UsuarioAutenticado solicitante, EntradaEspera entrada);

    /** Devuelve true si la entrada existía. */
    boolean retirar(UsuarioAutenticado solicitante, String idPaciente, String idPrueba);

    /** Ordenada por prioridad, luego por fecha de solicitud (más antigua primero). */
    List<EntradaEspera> listar(UsuarioAutenticado solicitante);
}