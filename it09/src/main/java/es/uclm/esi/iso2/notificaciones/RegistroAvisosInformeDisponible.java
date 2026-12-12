package es.uclm.esi.iso2.notificaciones;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class RegistroAvisosInformeDisponible {

    private record Registro(String dniPaciente, AvisoInformeDisponible aviso) {
    }

    private final Map<Long, Registro> avisosPorSolicitud = new HashMap<>();

    synchronized AvisoInformeDisponible registrarSiNuevo(
            String dniPaciente, AvisoInformeDisponible aviso) {
        String dni = normalizarDni(dniPaciente);
        Objects.requireNonNull(aviso, "aviso");
        Registro nuevo = new Registro(dni, aviso);
        Registro existente = avisosPorSolicitud.putIfAbsent(aviso.idSolicitud(), nuevo);
        if (existente != null && !existente.dniPaciente().equals(dni)) {
            throw new IllegalStateException("La solicitud ya tiene un aviso para otro paciente");
        }
        return existente == null ? aviso : existente.aviso();
    }

    synchronized List<AvisoInformeDisponible> dePaciente(String dniPaciente) {
        String dni = normalizarDni(dniPaciente);
        return avisosPorSolicitud.values().stream()
                .filter(registro -> registro.dniPaciente().equals(dni))
                .map(Registro::aviso)
                .sorted(Comparator.comparing(AvisoInformeDisponible::fechaDisponible)
                        .thenComparingLong(AvisoInformeDisponible::idSolicitud))
                .toList();
    }

    private static String normalizarDni(String dniPaciente) {
        if (dniPaciente == null || dniPaciente.isBlank()) {
            throw new IllegalArgumentException("El DNI del paciente es obligatorio");
        }
        return dniPaciente.strip().toUpperCase(Locale.ROOT);
    }
}
