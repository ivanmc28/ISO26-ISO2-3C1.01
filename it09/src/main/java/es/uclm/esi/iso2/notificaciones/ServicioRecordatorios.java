package es.uclm.esi.iso2.notificaciones;

import es.uclm.esi.iso2.citas.Cita;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class ServicioRecordatorios {

    private final RegistroRecordatorios registro;

    public ServicioRecordatorios(RegistroRecordatorios registro) {
        this.registro = Objects.requireNonNull(registro, "registro");
    }

    public List<RecordatorioCita> generar(
            List<Cita> citas, LocalDateTime ahora, Duration antelacion) {
        Objects.requireNonNull(citas, "citas");
        Objects.requireNonNull(ahora, "ahora");
        Objects.requireNonNull(antelacion, "antelacion");
        if (antelacion.isZero() || antelacion.isNegative()) {
            throw new IllegalArgumentException("La antelación debe ser positiva");
        }

        LocalDateTime limite = ahora.plus(antelacion);
        List<Cita> ordenadas = new ArrayList<>(citas);
        ordenadas.forEach(cita -> Objects.requireNonNull(cita, "cita"));
        ordenadas.sort(Comparator
                .comparing((Cita cita) -> cita.hueco().fecha())
                .thenComparing(cita -> cita.hueco().inicio())
                .thenComparingLong(cita -> cita.solicitud().getId()));

        List<RecordatorioCita> generados = new ArrayList<>();
        for (Cita cita : ordenadas) {
            if (cita.solicitud().getEstado() != EstadoSolicitud.CITADA) {
                continue;
            }

            LocalDateTime fechaHoraCita = LocalDateTime.of(
                    cita.hueco().fecha(), cita.hueco().inicio());
            if (!fechaHoraCita.isAfter(ahora) || fechaHoraCita.isAfter(limite)) {
                continue;
            }

            RecordatorioCita recordatorio = new RecordatorioCita(
                    cita.solicitud().getId(),
                    cita.solicitud().getDniPaciente(),
                    cita.hueco().fecha(),
                    cita.hueco().inicio(),
                    cita.solicitud().getTipoPrueba());
            if (registro.registrarSiNuevo(recordatorio)) {
                generados.add(recordatorio);
            }
        }
        return List.copyOf(generados);
    }
}
