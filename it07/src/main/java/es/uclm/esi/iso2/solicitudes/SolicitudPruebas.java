package es.uclm.esi.iso2.solicitudes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SolicitudPruebas {
    private final ServicioPacientes servicioPacientes;
    private final Map<Long, SolicitudPrueba> solicitudesPorId = new HashMap<>();
    private long siguienteId = 1;

    public SolicitudPruebas(ServicioPacientes servicioPacientes) {
        if (servicioPacientes == null) {
            throw new IllegalArgumentException("El servicio de pacientes es obligatorio");
        }
        this.servicioPacientes = servicioPacientes;
    }

    public SolicitudPrueba solicitar(String dniPaciente, String tipoPrueba, String indicacionClinica,
            String justificacion, Prioridad prioridad) {
        exigirTexto(dniPaciente, "El DNI del paciente");
        exigirTexto(tipoPrueba, "El tipo de prueba");
        exigirTexto(indicacionClinica, "La indicación clínica");
        exigirTexto(justificacion, "La justificación");
        if (prioridad == null) {
            throw new IllegalArgumentException("La prioridad es obligatoria");
        }

        String dni = dniPaciente.strip().toUpperCase(Locale.ROOT);
        if (!servicioPacientes.existePaciente(dni)) {
            throw new IllegalStateException("El paciente no está dado de alta");
        }

        SolicitudPrueba solicitud = new SolicitudPrueba(siguienteId++, dni, tipoPrueba.strip(),
                indicacionClinica.strip(), justificacion.strip(), prioridad, EstadoSolicitud.PENDIENTE,
                LocalDateTime.now());
        solicitudesPorId.put(solicitud.getId(), solicitud);
        return solicitud;
    }

    public synchronized SolicitudPrueba marcarCitada(long id) {
        SolicitudPrueba actual = solicitudesPorId.get(id);

        if (actual == null) {
            throw new IllegalArgumentException("Solicitud inexistente");
        }

        if (actual.getEstado() != EstadoSolicitud.PENDIENTE) {
            throw new IllegalStateException("La solicitud no esta pendiente");
        }

        SolicitudPrueba citada = new SolicitudPrueba(
                actual.getId(),
                actual.getDniPaciente(),
                actual.getTipoPrueba(),
                actual.getIndicacionClinica(),
                actual.getJustificacion(),
                actual.getPrioridad(),
                EstadoSolicitud.CITADA,
                actual.getFecha()
        );

        solicitudesPorId.put(id, citada);
        return citada;
    }
    public SolicitudPrueba buscarPorId(long id) {
        return solicitudesPorId.get(id);
    }

    public List<SolicitudPrueba> solicitudesDe(String dniPaciente) {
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

    private static void exigirTexto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " es obligatorio");
        }
    }
}
