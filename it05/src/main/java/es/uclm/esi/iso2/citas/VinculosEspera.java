package es.uclm.esi.iso2.citas;

import es.uclm.esi.iso2.agendas.comun.Permisos;
import es.uclm.esi.iso2.agendas.listaespera.EntradaEspera;
import es.uclm.esi.iso2.agendas.listaespera.ServicioListaEspera;
import es.uclm.esi.iso2.integracion.admision.DatosPaciente;
import es.uclm.esi.iso2.integracion.admision.ServicioAdmision;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class VinculosEspera {

    public record Vinculo(
            long idSolicitud,
            String idPaciente,
            String idPrueba) {

        public Vinculo {
            if (idSolicitud <= 0) {
                throw new IllegalArgumentException("Solicitud invalida");
            }
            if (idPaciente == null || idPaciente.isBlank()) {
                throw new IllegalArgumentException("Paciente invalido");
            }
            if (idPrueba == null || idPrueba.isBlank()) {
                throw new IllegalArgumentException("Prueba invalida");
            }
        }
    }

    private final SolicitudPruebas solicitudes;
    private final ServicioAdmision admision;
    private final ServicioListaEspera listaEspera;
    private record EntradaVinculada(Vinculo vinculo, EntradaEspera entrada) { }

    private final Map<Long, EntradaVinculada> vinculos = new HashMap<>();

    public VinculosEspera(
            SolicitudPruebas solicitudes,
            ServicioAdmision admision,
            ServicioListaEspera listaEspera) {

        this.solicitudes = Objects.requireNonNull(solicitudes);
        this.admision = Objects.requireNonNull(admision);
        this.listaEspera = Objects.requireNonNull(listaEspera);
    }

    public synchronized Vinculo vincular(
            UsuarioAutenticado administrativo,
            long idSolicitud,
            String idPaciente,
            String idPrueba) {

        Vinculo vinculo = new Vinculo(
                idSolicitud, idPaciente, idPrueba);

        SolicitudPrueba solicitud =
                solicitudes.buscarPorId(idSolicitud);

        if (solicitud == null) {
            throw new IllegalArgumentException(
                    "Solicitud inexistente");
        }

        if (solicitud.getEstado() != EstadoSolicitud.PENDIENTE) {
            throw new IllegalStateException(
                    "La solicitud no esta pendiente");
        }

        DatosPaciente paciente = admision.buscar(
                administrativo, idPaciente
        ).orElseThrow(() ->
                new IllegalArgumentException(
                        "Paciente inexistente en Admision"));

        if (!paciente.dni().strip().equalsIgnoreCase(
                solicitud.getDniPaciente().strip())) {
            throw new IllegalArgumentException(
                    "El paciente no corresponde a la solicitud");
        }

        if (!correspondeALaSolicitud(idPrueba, solicitud)) {
            throw new IllegalArgumentException(
                    "La entrada de espera no corresponde a la prueba de la solicitud");
        }

        var entradas = listaEspera.listar(administrativo);
        EntradaEspera entrada = entradas.stream()
                .filter(e -> e.idPaciente().equals(idPaciente) && e.idPrueba().equals(idPrueba))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No existe la entrada de espera indicada"));

        EntradaVinculada anterior = vinculos.get(idSolicitud);
        if (anterior != null && entradas.stream().anyMatch(e -> e == anterior.entrada())) {
            throw new IllegalStateException(
                    "La solicitud ya tiene una vinculacion");
        }

        boolean entradaYaVinculada = vinculos.values().stream().anyMatch(v -> v.entrada() == entrada);

        if (entradaYaVinculada) {
            throw new IllegalStateException(
                    "La entrada ya pertenece a otra solicitud");
        }

        vinculos.put(idSolicitud, new EntradaVinculada(vinculo, entrada));
        return vinculo;
    }

    /** Mantiene sincronizadas la solicitud pendiente y su entrada de CU27, si existe. */
    public synchronized void cambiarPrioridad(UsuarioAutenticado administrativo, long idSolicitud,
            Prioridad prioridad) {
        Permisos.exigir(administrativo, Rol.ADMINISTRATIVO);
        if (prioridad == null) {
            throw new IllegalArgumentException("La prioridad es obligatoria");
        }
        EntradaVinculada vinculada = vinculos.get(idSolicitud);
        synchronized (listaEspera) {
            synchronized (solicitudes) {
                SolicitudPrueba solicitud = solicitudes.buscarPorId(idSolicitud);
                if (solicitud == null) {
                    throw new IllegalArgumentException("Solicitud inexistente");
                }
                if (vinculada == null) {
                    boolean tieneEntrada = listaEspera.listar(administrativo).stream()
                            .anyMatch(entrada -> correspondeALaSolicitud(entrada.idPrueba(), solicitud)
                                    && correspondeAlPaciente(administrativo, entrada.idPaciente(), solicitud));
                    if (tieneEntrada) {
                        throw new IllegalStateException("Vincule la solicitud a su entrada de espera antes de cambiarla");
                    }
                    solicitudes.cambiarPrioridad(administrativo, idSolicitud, prioridad);
                    return;
                }
                Vinculo vinculo = vinculada.vinculo();
                if (!correspondeAlPaciente(administrativo, vinculo.idPaciente(), solicitud)) {
                    throw new IllegalStateException("Los datos del paciente no coinciden");
                }
                var prioridadEspera = es.uclm.esi.iso2.agendas.listaespera.Prioridad.valueOf(prioridad.name());
                var actualizada = listaEspera.cambiarPrioridad(administrativo, vinculada.entrada(), prioridadEspera,
                        () -> solicitudes.cambiarPrioridad(administrativo, idSolicitud, prioridad));
                vinculos.put(idSolicitud, new EntradaVinculada(vinculo, actualizada));
            }
        }
    }

    private boolean correspondeAlPaciente(UsuarioAutenticado administrativo, String idPaciente,
            SolicitudPrueba solicitud) {
        return admision.buscar(administrativo, idPaciente)
                .map(paciente -> paciente.dni().strip().equalsIgnoreCase(solicitud.getDniPaciente().strip()))
                .orElse(false);
    }

    /**
     * En CU27, el {@code idPrueba} de una entrada de espera es el tipo de prueba.
     * Una entrada solo corresponde a la solicitud si es del mismo tipo de prueba.
     */
    private static boolean correspondeALaSolicitud(
            String idPrueba,
            SolicitudPrueba solicitud) {

        String tipoPrueba = solicitud.getTipoPrueba();

        return tipoPrueba != null
                && idPrueba.strip().equalsIgnoreCase(tipoPrueba.strip());
    }

    public synchronized <T> T ejecutarAsignacion(
            UsuarioAutenticado administrativo,
            long idSolicitud,
            java.util.function.Supplier<T> operacion) {

        Objects.requireNonNull(operacion, "operacion");

        synchronized (listaEspera) {
            if (vinculos.containsKey(idSolicitud)) {
                return ejecutarRetirando(
                        administrativo, idSolicitud, operacion);
            }

            comprobarSinEntradaDeEspera(
                    administrativo, idSolicitud);

            return operacion.get();
        }
    }

    public synchronized <T> T ejecutarRetirando(
            UsuarioAutenticado administrativo,
            long idSolicitud,
            java.util.function.Supplier<T> operacion) {

        Objects.requireNonNull(operacion, "operacion");

        EntradaVinculada vinculada = vinculos.get(idSolicitud);

        if (vinculada == null) {
            throw new IllegalStateException(
                    "La solicitud no tiene entrada de espera vinculada");
        }
        Vinculo vinculo = vinculada.vinculo();

        SolicitudPrueba solicitud = solicitudes.buscarPorId(idSolicitud);

        if (solicitud == null ||
                solicitud.getEstado() != EstadoSolicitud.PENDIENTE) {
            throw new IllegalStateException(
                    "La solicitud no esta pendiente");
        }

        DatosPaciente paciente = admision.buscar(
                administrativo, vinculo.idPaciente()
        ).orElseThrow(() ->
                new IllegalStateException("Paciente no encontrado"));

        if (!paciente.dni().strip().equalsIgnoreCase(
                solicitud.getDniPaciente().strip())) {
            throw new IllegalStateException(
                    "Los datos del paciente no coinciden");
        }

        synchronized (listaEspera) {
            if (listaEspera.listar(administrativo).stream().noneMatch(e -> e == vinculada.entrada())) {
                throw new IllegalStateException("La entrada vinculada ya no está en la lista de espera");
            }
            T resultado = listaEspera.retirarAlConfirmar(
                    administrativo, vinculo.idPaciente(), vinculo.idPrueba(), operacion);
            vinculos.remove(idSolicitud);
            return resultado;
        }
    }
    public synchronized void comprobarSinEntradaDeEspera(
            UsuarioAutenticado administrativo,
            long idSolicitud) {

        SolicitudPrueba solicitud =
                solicitudes.buscarPorId(idSolicitud);

        if (solicitud == null || vinculos.containsKey(idSolicitud)) {
            return;
        }

        boolean tieneEspera = listaEspera.listar(administrativo)
                .stream()
                .anyMatch(entrada -> correspondeAlPaciente(administrativo, entrada.idPaciente(), solicitud));

        if (tieneEspera) {
            throw new IllegalStateException(
                    "El paciente tiene entradas de espera. Vincule la solicitud antes de asignar.");
        }
    }
    public synchronized Optional<Vinculo> buscar(
            long idSolicitud) {
        return Optional.ofNullable(vinculos.get(idSolicitud)).map(EntradaVinculada::vinculo);
    }
}
