package es.uclm.esi.iso2.informes;

import es.uclm.esi.iso2.citas.Cita;
import es.uclm.esi.iso2.citas.RegistroCitasEnMemoria;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CU31: solicitudes de la aplicación ({@link SolicitudPruebas}) con la fecha de su cita
 * ({@link RegistroCitasEnMemoria}). Lee los registros en cada consulta; una solicitud sin cita lleva
 * {@code fechaCita} nula.
 */
public final class FuenteEsperasRegistros implements FuenteEsperas {
    private final SolicitudPruebas solicitudes;
    private final RegistroCitasEnMemoria citas;

    public FuenteEsperasRegistros(SolicitudPruebas solicitudes, RegistroCitasEnMemoria citas) {
        if (solicitudes == null) {
            throw new IllegalArgumentException("El registro de solicitudes es obligatorio");
        }
        if (citas == null) {
            throw new IllegalArgumentException("El registro de citas es obligatorio");
        }
        this.solicitudes = solicitudes;
        this.citas = citas;
    }

    @Override
    public List<SolicitudEspera> solicitudes() {
        Map<Long, LocalDate> fechasCita = new HashMap<>();
        for (Cita cita : citas.listar()) {
            fechasCita.put(cita.solicitud().getId(), cita.hueco().fecha());
        }
        return solicitudes.listar().stream()
                .map(s -> new SolicitudEspera(String.valueOf(s.getId()), s.getTipoPrueba(),
                        s.getFecha().toLocalDate(), fechasCita.get(s.getId())))
                .toList();
    }
}
