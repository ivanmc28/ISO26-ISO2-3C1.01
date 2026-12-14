package es.uclm.esi.iso2.solicitudes;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;

public class SolicitudPruebas {
    private final ServicioPacientes servicioPacientes;
    private final Clock reloj;
    private final Map<Long, SolicitudPrueba> solicitudesPorId = new HashMap<>();
    private final Map<Long, List<CambioPrioridad>> cambiosPrioridad = new HashMap<>();
    private long siguienteId = 1;

    public record CambioPrioridad(Prioridad anterior, Prioridad nueva, String idUsuario) { }

    public SolicitudPruebas(ServicioPacientes servicioPacientes) {
        this(servicioPacientes, Clock.systemDefaultZone());
    }

    /** Usa {@code reloj} para fechar las solicitudes, de modo que las pruebas puedan fijar la fecha. */
    public SolicitudPruebas(ServicioPacientes servicioPacientes, Clock reloj) {
        if (servicioPacientes == null) {
            throw new IllegalArgumentException("El servicio de pacientes es obligatorio");
        }
        if (reloj == null) {
            throw new IllegalArgumentException("El reloj es obligatorio");
        }
        this.servicioPacientes = servicioPacientes;
        this.reloj = reloj;
    }

    public SolicitudPrueba solicitar(String dniPaciente, String tipoPrueba, String indicacionClinica,
            String justificacion, Prioridad prioridad) {
        return solicitar(null, dniPaciente, tipoPrueba, indicacionClinica, justificacion, prioridad);
    }

    /** Registra una solicitud pendiente a nombre del médico indicado ({@code null} si no tiene médico). */
    public synchronized SolicitudPrueba solicitar(String idMedico, String dniPaciente, String tipoPrueba,
            String indicacionClinica, String justificacion, Prioridad prioridad) {
        exigirTexto(dniPaciente, "El DNI del paciente es obligatorio");
        exigirTexto(tipoPrueba, "El tipo de prueba es obligatorio");
        exigirTexto(indicacionClinica, "La indicación clínica es obligatoria");
        exigirTexto(justificacion, "La justificación es obligatoria");
        if (prioridad == null) {
            throw new IllegalArgumentException("La prioridad es obligatoria");
        }

        String dni = dniPaciente.strip().toUpperCase(Locale.ROOT);
        if (!servicioPacientes.existePaciente(dni)) {
            throw new IllegalStateException("El paciente no está dado de alta");
        }

        SolicitudPrueba solicitud = new SolicitudPrueba(siguienteId++, idMedico, dni, tipoPrueba.strip(),
                indicacionClinica.strip(), justificacion.strip(), prioridad, EstadoSolicitud.PENDIENTE,
                LocalDateTime.now(reloj));
        solicitudesPorId.put(solicitud.getId(), solicitud);
        return solicitud;
    }

    public synchronized SolicitudPrueba buscarPorId(long id) {
        return solicitudesPorId.get(id);
    }

    /** Actualiza la solicitud pendiente y registra el cambio. La lista se coordina desde VinculosEspera. */
    public synchronized void cambiarPrioridad(UsuarioAutenticado usuario, long id, Prioridad prioridad) {
        exigirAdministrativo(usuario);
        if (prioridad == null) {
            throw new IllegalArgumentException("La prioridad es obligatoria");
        }
        SolicitudPrueba solicitud = solicitudesPorId.get(id);
        if (solicitud == null) {
            throw new IllegalArgumentException("La solicitud no existe");
        }
        if (solicitud.getEstado() != EstadoSolicitud.PENDIENTE) {
            throw new IllegalStateException("La solicitud no está en estado PENDIENTE");
        }
        var cambio = new CambioPrioridad(solicitud.getPrioridad(), prioridad, usuario.id());
        cambiosPrioridad.computeIfAbsent(id, clave -> new ArrayList<>()).add(cambio);
        solicitud.cambiarPrioridad(prioridad);
    }

    public synchronized List<CambioPrioridad> historialPrioridad(UsuarioAutenticado usuario, long id) {
        exigirAdministrativo(usuario);
        return List.copyOf(cambiosPrioridad.getOrDefault(id, List.of()));
    }

    private static void exigirAdministrativo(UsuarioAutenticado usuario) {
        if (usuario == null || usuario.rol() != Rol.ADMINISTRATIVO || usuario.id().isBlank()) {
            throw new AccesoDenegadoException("Solo el personal de Admisión identificado puede gestionar prioridades");
        }
    }

    /** Todas las solicitudes registradas, en orden de alta. */
    public synchronized List<SolicitudPrueba> listar() {
        List<SolicitudPrueba> resultado = new ArrayList<>(solicitudesPorId.values());
        resultado.sort((a, b) -> Long.compare(a.getId(), b.getId()));
        return resultado;
    }

    public synchronized List<SolicitudPrueba> solicitudesDe(String dniPaciente) {
        List<SolicitudPrueba> resultado = new ArrayList<>();
        if (dniPaciente == null) {
            return resultado;
        }
        String dni = dniPaciente.strip().toUpperCase(Locale.ROOT);
        for (SolicitudPrueba solicitud : solicitudesPorId.values()) {
            if (solicitud.getDniPaciente().equals(dni)) {
                resultado.add(solicitud);
            }
        }
        resultado.sort((a, b) -> Long.compare(a.getId(), b.getId()));
        return resultado;
    }

    /**
     * Solicitudes del médico indicado, en orden de alta. Con {@code estado} nulo se devuelven todas;
     * con un estado, solo las que están en él. Un médico nulo o en blanco no tiene solicitudes.
     */
    public synchronized List<SolicitudPrueba> solicitudesDeMedico(String idMedico, EstadoSolicitud estado) {
        List<SolicitudPrueba> resultado = new ArrayList<>();
        if (idMedico == null || idMedico.isBlank()) {
            return resultado;
        }
        for (SolicitudPrueba solicitud : solicitudesPorId.values()) {
            if (idMedico.equals(solicitud.getIdMedico())
                    && (estado == null || solicitud.getEstado() == estado)) {
                resultado.add(solicitud);
            }
        }
        resultado.sort((a, b) -> Long.compare(a.getId(), b.getId()));
        return resultado;
    }

    /** PENDIENTE a CITADA: lo invocará la asignación de citas (CU23). */
    public synchronized SolicitudPrueba marcarCitada(long id) {
        return transitar(id, EstadoSolicitud.PENDIENTE, EstadoSolicitud.CITADA);
    }

    /** CITADA a PENDIENTE: lo invoca la cancelación de la cita (CU25). */
    public synchronized SolicitudPrueba devolverAPendiente(long id) {
        transitar(id, EstadoSolicitud.CITADA, EstadoSolicitud.PENDIENTE);
        return solicitudesPorId.get(id);
    }

    /** CITADA a REALIZADA con la fecha y hora actuales. */
    public synchronized SolicitudPrueba marcarRealizada(long id) {
        return registrarRealizacion(id, reloj.instant());
    }

    /** CITADA a REALIZADA, registrando el instante en que se realizó la prueba (CU17). */
    public synchronized SolicitudPrueba registrarRealizacion(long id, Instant fechaRealizacion) {
        SolicitudPrueba solicitud = obtenerSolicitud(id);
        solicitud.registrarRealizacion(fechaRealizacion);
        return solicitud;
    }

    /** REALIZADA a CON_INFORME: lo invoca la finalización del informe (CU15). */
    public synchronized SolicitudPrueba marcarConInforme(long id) {
        return transitar(id, EstadoSolicitud.REALIZADA, EstadoSolicitud.CON_INFORME);
    }

    private SolicitudPrueba transitar(long id, EstadoSolicitud esperado, EstadoSolicitud nuevo) {
        SolicitudPrueba solicitud = solicitudesPorId.get(id);
        if (solicitud == null) {
            throw new IllegalArgumentException("La solicitud no existe");
        }
        if (solicitud.getEstado() != esperado) {
            throw new IllegalStateException("La solicitud no está en estado " + esperado);
        }
        solicitud.cambiarEstado(nuevo);
        return solicitud;
    }

    private SolicitudPrueba obtenerSolicitud(long id) {
        if (id <= 0) {
            throw new IllegalArgumentException("El identificador de la solicitud debe ser positivo");
        }
        SolicitudPrueba solicitud = solicitudesPorId.get(id);
        if (solicitud == null) {
            throw new NoSuchElementException("Solicitud inexistente");
        }
        return solicitud;
    }

    private static void exigirTexto(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(mensaje);
        }
    }
}
