package es.uclm.esi.iso2.citas;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;

public class RegistroCitasEnMemoria {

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
    public synchronized Optional<Cita> buscar(long idSolicitud) {
        return Optional.ofNullable(citas.get(idSolicitud));
    }

    public synchronized List<Cita> listar() {
        return List.copyOf(citas.values());
    }
}