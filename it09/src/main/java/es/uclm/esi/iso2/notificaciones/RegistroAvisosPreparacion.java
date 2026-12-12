package es.uclm.esi.iso2.notificaciones;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class RegistroAvisosPreparacion {

    private record Clave(long idSolicitud, LocalDateTime fechaHoraCita) {}

    private final Map<Clave, AvisoPreparacion> avisos = new HashMap<>();

    public synchronized boolean registrarSiNuevo(AvisoPreparacion aviso) {
        Objects.requireNonNull(aviso, "aviso");
        Clave clave = new Clave(aviso.idSolicitud(),
                LocalDateTime.of(aviso.fecha(), aviso.hora()));
        return avisos.putIfAbsent(clave, aviso) == null;
    }

    public synchronized List<AvisoPreparacion> dePaciente(String dniPaciente) {
        if (dniPaciente == null || dniPaciente.isBlank()) {
            throw new IllegalArgumentException("El DNI del paciente es obligatorio");
        }
        String dniNormalizado = dniPaciente.strip().toUpperCase(Locale.ROOT);
        return avisos.values().stream()
                .filter(aviso -> aviso.dniPaciente().equals(dniNormalizado))
                .sorted(Comparator.comparing(AvisoPreparacion::fecha)
                        .thenComparing(AvisoPreparacion::hora)
                        .thenComparingLong(AvisoPreparacion::idSolicitud))
                .toList();
    }
}
