package es.uclm.esi.iso2.citas;

import es.uclm.esi.iso2.agendas.listaespera.ServicioListaEspera;
import es.uclm.esi.iso2.integracion.admision.DatosPaciente;
import es.uclm.esi.iso2.integracion.admision.ServicioAdmision;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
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
    private final Map<Long, Vinculo> vinculos = new HashMap<>();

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

        boolean entradaExiste = listaEspera.listar(administrativo)
                .stream()
                .anyMatch(entrada ->
                        entrada.idPaciente().equals(idPaciente)
                        && entrada.idPrueba().equals(idPrueba));

        if (!entradaExiste) {
            throw new IllegalArgumentException(
                    "No existe la entrada de espera indicada");
        }

        if (vinculos.containsKey(idSolicitud)) {
            throw new IllegalStateException(
                    "La solicitud ya tiene una vinculacion");
        }

        boolean entradaYaVinculada = vinculos.values()
                .stream()
                .anyMatch(v ->
                        v.idPaciente().equals(idPaciente)
                        && v.idPrueba().equals(idPrueba));

        if (entradaYaVinculada) {
            throw new IllegalStateException(
                    "La entrada ya pertenece a otra solicitud");
        }

        vinculos.put(idSolicitud, vinculo);
        return vinculo;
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

        Vinculo vinculo = vinculos.get(idSolicitud);

        if (vinculo == null) {
            throw new IllegalStateException(
                    "La solicitud no tiene entrada de espera vinculada");
        }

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

            var entrada = listaEspera.listar(administrativo)
                    .stream()
                    .filter(e ->
                            e.idPaciente().equals(vinculo.idPaciente())
                            && e.idPrueba().equals(vinculo.idPrueba()))
                    .findFirst()
                    .orElseThrow(() ->
                            new IllegalStateException(
                                    "La entrada de espera ya no existe"));

            boolean retirada = listaEspera.retirar(
                    administrativo,
                    vinculo.idPaciente(),
                    vinculo.idPrueba());

            if (!retirada) {
                throw new IllegalStateException(
                        "No se pudo retirar la entrada de espera");
            }

            try {
                T resultado = operacion.get();
                vinculos.remove(idSolicitud);
                return resultado;

            } catch (RuntimeException | Error fallo) {
                try {
                    listaEspera.anadir(administrativo, entrada);
                } catch (RuntimeException | Error restauracion) {
                    fallo.addSuppressed(restauracion);
                }
                throw fallo;
            }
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
                .anyMatch(entrada ->
                        admision.buscar(
                                administrativo, entrada.idPaciente())
                                .map(paciente ->
                                        paciente.dni().strip()
                                                .equalsIgnoreCase(
                                                        solicitud.getDniPaciente().strip()))
                                .orElse(false));

        if (tieneEspera) {
            throw new IllegalStateException(
                    "El paciente tiene entradas de espera. Vincule la solicitud antes de asignar.");
        }
    }
    public synchronized Optional<Vinculo> buscar(
            long idSolicitud) {
        return Optional.ofNullable(vinculos.get(idSolicitud));
    }
}