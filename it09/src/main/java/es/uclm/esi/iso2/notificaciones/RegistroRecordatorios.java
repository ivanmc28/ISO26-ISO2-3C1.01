package es.uclm.esi.iso2.notificaciones;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class RegistroRecordatorios {

    private record Clave(long idSolicitud, LocalDateTime fechaHoraCita) {}

    private final Map<Clave, RecordatorioCita> recordatorios = new HashMap<>();

    public synchronized boolean registrarSiNuevo(RecordatorioCita recordatorio) {
        Objects.requireNonNull(recordatorio, "recordatorio");
        Clave clave = new Clave(recordatorio.idSolicitud(),
                LocalDateTime.of(recordatorio.fecha(), recordatorio.hora()));
        return recordatorios.putIfAbsent(clave, recordatorio) == null;
    }

    public synchronized List<RecordatorioCita> dePaciente(String dniPaciente) {
        if (dniPaciente == null || dniPaciente.isBlank()) {
            throw new IllegalArgumentException("El DNI del paciente es obligatorio");
        }
        return recordatorios.values().stream()
                .filter(recordatorio -> recordatorio.dniPaciente().equals(dniPaciente))
                .sorted(Comparator.comparing(RecordatorioCita::fecha)
                        .thenComparing(RecordatorioCita::hora)
                        .thenComparingLong(RecordatorioCita::idSolicitud))
                .toList();
    }
}
