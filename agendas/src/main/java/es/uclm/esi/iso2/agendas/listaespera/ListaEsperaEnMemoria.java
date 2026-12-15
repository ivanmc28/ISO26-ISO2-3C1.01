package es.uclm.esi.iso2.agendas.listaespera;

import es.uclm.esi.iso2.agendas.comun.Permisos;
import es.uclm.esi.iso2.integracion.admision.ServicioAdmision;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

public class ListaEsperaEnMemoria implements ServicioListaEspera {
    private final ServicioAdmision admision;
    private final List<EntradaEspera> entradas = new ArrayList<>();
    private boolean actualizandoSolicitud;

    public ListaEsperaEnMemoria(ServicioAdmision admision) {
        this.admision = Objects.requireNonNull(admision, "admision");
    }

    private boolean existe(String idPaciente, String idPrueba) {
        return entradas.stream()
                .anyMatch(e -> e.idPaciente().equals(idPaciente) && e.idPrueba().equals(idPrueba));
    }

    @Override
    public synchronized void anadir(UsuarioAutenticado solicitante, EntradaEspera entrada) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        exigirMutacionPermitida();
        if (entrada == null) {
            throw new IllegalArgumentException("Entrada nula");
        }
        if (admision.buscar(solicitante, entrada.idPaciente()).isEmpty()) {
            throw new IllegalArgumentException("Paciente no registrado");
        }
        if (existe(entrada.idPaciente(), entrada.idPrueba())) {
            throw new IllegalStateException("El paciente ya está en la lista de espera de esa prueba");
        }
        entradas.add(entrada);
    }

    @Override
    public synchronized boolean retirar(UsuarioAutenticado solicitante, String idPaciente, String idPrueba) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        exigirMutacionPermitida();
        validarIdentificadores(idPaciente, idPrueba);
        return entradas.removeIf(e -> e.idPaciente().equals(idPaciente) && e.idPrueba().equals(idPrueba));
    }

    @Override
    public synchronized <T> T retirarAlConfirmar(UsuarioAutenticado solicitante, String idPaciente,
            String idPrueba, Supplier<T> confirmar) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        exigirMutacionPermitida();
        validarIdentificadores(idPaciente, idPrueba);
        Objects.requireNonNull(confirmar, "confirmar");

        EntradaEspera entrada = entradas.stream()
                .filter(e -> e.idPaciente().equals(idPaciente) && e.idPrueba().equals(idPrueba))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("La entrada de espera ya no existe"));
        int indice = entradas.indexOf(entrada);
        actualizandoSolicitud = true;
        try {
            T resultado = confirmar.get();
            entradas.remove(indice);
            return resultado;
        } finally {
            actualizandoSolicitud = false;
        }
    }

    @Override
    public synchronized EntradaEspera cambiarPrioridad(UsuarioAutenticado solicitante, EntradaEspera vinculada,
            Prioridad prioridad, Runnable actualizarSolicitud) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        exigirMutacionPermitida();
        int indice = entradas.indexOf(vinculada);
        if (indice < 0 || entradas.get(indice) != vinculada) {
            throw new IllegalStateException("La entrada vinculada ya no está en la lista de espera");
        }
        EntradaEspera actualizada = prioridad == vinculada.prioridad() ? vinculada
                : new EntradaEspera(vinculada.idPaciente(), vinculada.idPrueba(), prioridad, vinculada.fechaSolicitud());
        actualizandoSolicitud = true;
        try {
            actualizarSolicitud.run();
            entradas.set(indice, actualizada);
            return actualizada;
        } finally {
            actualizandoSolicitud = false;
        }
    }

    private void exigirMutacionPermitida() {
        if (actualizandoSolicitud) {
            throw new IllegalStateException("La lista no se puede modificar durante una actualización coordinada");
        }
    }

    private static void validarIdentificadores(String idPaciente, String idPrueba) {
        if (idPaciente == null || idPaciente.isBlank() || idPrueba == null || idPrueba.isBlank()) {
            throw new IllegalArgumentException("Identificadores vacíos");
        }
    }

    @Override
    public synchronized List<EntradaEspera> listar(UsuarioAutenticado solicitante) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        return entradas.stream()
                .sorted(Comparator.comparing(EntradaEspera::prioridad)
                        .thenComparing(EntradaEspera::fechaSolicitud)
                        .thenComparing(EntradaEspera::idPaciente)
                        .thenComparing(EntradaEspera::idPrueba))
                .toList();
    }
}
