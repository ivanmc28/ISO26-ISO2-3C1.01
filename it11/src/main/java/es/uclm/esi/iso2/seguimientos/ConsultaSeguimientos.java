package es.uclm.esi.iso2.seguimientos;

import es.uclm.esi.iso2.paciente.IdentidadPaciente;
import es.uclm.esi.iso2.solicitudes.PrescripcionSeguimientos;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

public final class ConsultaSeguimientos {
    private final IdentidadPaciente identidad;
    private final PrescripcionSeguimientos prescripcion;

    public ConsultaSeguimientos(IdentidadPaciente identidad, PrescripcionSeguimientos prescripcion) {
        this.identidad = Objects.requireNonNull(identidad);
        this.prescripcion = Objects.requireNonNull(prescripcion);
    }

    public List<Seguimiento> consultar(String token) {
        return prescripcion.activosConProximaRevision(identidad.dniAutenticado(token)).stream()
                .map(activo -> {
                    var plan = activo.seguimiento();
                    var proxima = activo.proximaRevision();
                    var revisiones = IntStream.range(0, plan.totalRevisiones())
                            .mapToObj(plan::fechaRevision)
                            .dropWhile(fecha -> fecha.isBefore(proxima))
                            .toList();
                    return new Seguimiento(plan.dniPaciente(), plan.tipoPrueba(), plan.periodicidad(), proxima,
                            revisiones);
                })
                .toList();
    }
}
