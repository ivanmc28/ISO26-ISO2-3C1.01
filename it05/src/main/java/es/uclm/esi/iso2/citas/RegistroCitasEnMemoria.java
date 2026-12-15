package es.uclm.esi.iso2.citas;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.jornadas.CitasActivas;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;
import java.util.function.Function;

public class RegistroCitasEnMemoria implements CitasActivas {

    private final Map<Long, Cita> citas = new HashMap<>();

    public synchronized Cita registrar(
            SolicitudPrueba solicitud,
            Hueco hueco,
            Jornada jornada,
            List<Hueco> huecosDisponibles) {

        Objects.requireNonNull(solicitud, "solicitud");

        if (citas.containsKey(solicitud.getId())) {
            throw new IllegalStateException(
                    "La solicitud ya tiene una cita registrada");
        }

        ReglasAsignacion.comprobar(
                solicitud,
                hueco,
                jornada,
                huecosDisponibles,
                new ArrayList<>(citas.values())
        );

        Cita nueva = new Cita(solicitud, hueco);
        citas.put(solicitud.getId(), nueva);

        return nueva;
    }

    public synchronized Cita asignarDesdeSolicitud(
            SolicitudPruebas solicitudes,
            long idSolicitud,
            Hueco hueco,
            Jornada jornada,
            List<Hueco> huecosDisponibles) {

        Objects.requireNonNull(solicitudes, "solicitudes");

        synchronized (solicitudes) {
            SolicitudPrueba solicitud = solicitudes.buscarPorId(idSolicitud);

            if (solicitud == null) {
                throw new IllegalArgumentException("Solicitud inexistente");
            }

            if (citas.containsKey(idSolicitud)) {
                throw new IllegalStateException("La solicitud ya tiene una cita");
            }

            ReglasAsignacion.comprobar(
                    solicitud, hueco, jornada,
                    huecosDisponibles, new ArrayList<>(citas.values()));

            solicitudes.marcarCitada(idSolicitud);
            SolicitudPrueba citada = solicitudes.buscarPorId(idSolicitud);
            Cita nueva = new Cita(citada, hueco);
            citas.put(idSolicitud, nueva);

            return nueva;
        }
    }
    public record Cancelacion(Cita cita, String motivo) {}

    private final List<Cancelacion> cancelaciones = new ArrayList<>();

    public synchronized List<Cancelacion> cancelaciones() {
        return List.copyOf(cancelaciones);
    }

    synchronized void cancelar(SolicitudPruebas solicitudes, long idSolicitud, String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw new IllegalArgumentException("Indique el motivo de la cancelación");
        }
        Cita cita = buscar(idSolicitud).orElseThrow(() -> new IllegalStateException("Cita inexistente"));
        synchronized (solicitudes) {
            solicitudes.devolverAPendiente(idSolicitud);
            cancelaciones.add(new Cancelacion(cita, motivo.strip()));
            citas.remove(idSolicitud);
        }
    }

    public record AvisoCambio(long idSolicitud, Hueco anterior, Hueco nuevo) {}

    private final Map<String, List<AvisoCambio>> avisos = new HashMap<>();

    public synchronized List<AvisoCambio> avisosDe(String dniPaciente) {
        return List.copyOf(avisos.getOrDefault(dniPaciente, List.of()));
    }

    synchronized Cita reprogramar(long idSolicitud, Hueco destino, Jornada jornada,
            List<Hueco> disponibles) {
        Cita anterior = buscar(idSolicitud).orElseThrow(
                () -> new IllegalStateException("Cita inexistente"));
        ReglasAsignacion.comprobarDestino(destino, jornada, disponibles, listar());
        Cita nueva = new Cita(anterior.solicitud(), destino);
        citas.put(idSolicitud, nueva);
        avisos.computeIfAbsent(nueva.solicitud().getDniPaciente(), dni -> new ArrayList<>())
                .add(new AvisoCambio(idSolicitud, anterior.hueco(), destino));
        return nueva;
    }

    public synchronized Optional<Cita> buscar(long idSolicitud) {
        return Optional.ofNullable(citas.get(idSolicitud));
    }

    public synchronized List<Cita> listar() {
        return List.copyOf(citas.values());
    }

    /** Las citas canceladas se retiran del registro: las que quedan son las activas (CU26, D-020). */
    @Override
    public synchronized List<Hueco> de(String idMedico, LocalDate fecha) {
        return citas.values().stream().map(Cita::hueco)
                .filter(h -> h.idMedico().equals(idMedico) && h.fecha().equals(fecha))
                .toList();
    }

    @Override
    public synchronized <T> T conCitas(String idMedico, LocalDate fecha, Function<List<Hueco>, T> operacion) {
        return operacion.apply(de(idMedico, fecha));
    }
}
