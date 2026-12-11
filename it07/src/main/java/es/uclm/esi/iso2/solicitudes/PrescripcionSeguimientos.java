package es.uclm.esi.iso2.solicitudes;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public class PrescripcionSeguimientos {
    public static final int MAX_REVISIONES = 120;

    private final ServicioPacientes servicioPacientes;
    private final SolicitudPruebas solicitudes;
    private final Map<Long, Seguimiento> seguimientos = new LinkedHashMap<>();
    private final Map<Long, Integer> revisionesGeneradas = new LinkedHashMap<>();
    private long siguienteId = 1;

    public PrescripcionSeguimientos(ServicioPacientes servicioPacientes, SolicitudPruebas solicitudes) {
        if (servicioPacientes == null || solicitudes == null) {
            throw new IllegalArgumentException("Los servicios de pacientes y solicitudes son obligatorios");
        }
        this.servicioPacientes = servicioPacientes;
        this.solicitudes = solicitudes;
    }

    public synchronized Seguimiento prescribir(String dniPaciente, String tipoPrueba, String indicacionClinica,
            String justificacion, Prioridad prioridad, LocalDate primeraRevision, Period periodicidad,
            int totalRevisiones) {
        exigirCalendario(primeraRevision, periodicidad);
        if (totalRevisiones < 1 || totalRevisiones > MAX_REVISIONES) {
            throw new IllegalArgumentException("El número de revisiones debe estar entre 1 y " + MAX_REVISIONES);
        }
        exigirTexto(dniPaciente, "El DNI del paciente");
        exigirTexto(tipoPrueba, "El tipo de prueba");
        exigirTexto(indicacionClinica, "La indicación clínica");
        exigirTexto(justificacion, "La justificación");
        if (prioridad == null) {
            throw new IllegalArgumentException("La prioridad es obligatoria");
        }
        String dni = normalizar(dniPaciente);
        if (!servicioPacientes.existePaciente(dni)) {
            throw new IllegalStateException("El paciente no está dado de alta");
        }

        Seguimiento seguimiento = new Seguimiento(siguienteId++, dni, tipoPrueba.strip(),
                indicacionClinica.strip(), justificacion.strip(), prioridad, primeraRevision, periodicidad,
                totalRevisiones);
        seguimientos.put(seguimiento.id(), seguimiento);
        revisionesGeneradas.put(seguimiento.id(), 0);
        return seguimiento;
    }

    public Seguimiento prescribirHasta(String dniPaciente, String tipoPrueba, String indicacionClinica,
            String justificacion, Prioridad prioridad, LocalDate primeraRevision, Period periodicidad,
            LocalDate fin) {
        exigirCalendario(primeraRevision, periodicidad);
        if (fin == null || fin.isBefore(primeraRevision)) {
            throw new IllegalArgumentException("La fecha de fin no puede ser anterior a la primera revisión");
        }
        int total = 1;
        while (total <= MAX_REVISIONES && !primeraRevision.plus(periodicidad.multipliedBy(total)).isAfter(fin)) {
            total++;
        }
        return prescribir(dniPaciente, tipoPrueba, indicacionClinica, justificacion, prioridad, primeraRevision,
                periodicidad, total);
    }

    /** Crea una solicitud pendiente por cada revisión vencida que todavía no se haya generado. */
    public synchronized List<NecesidadCita> generarNecesidades(LocalDate hoy) {
        if (hoy == null) {
            throw new IllegalArgumentException("La fecha de consulta es obligatoria");
        }
        List<NecesidadCita> necesidades = new ArrayList<>();
        for (Seguimiento s : seguimientos.values()) {
            if (!servicioPacientes.existePaciente(s.dniPaciente())) {
                continue;
            }
            int generadas = revisionesGeneradas.get(s.id());
            while (generadas < s.totalRevisiones() && !s.fechaRevision(generadas).isAfter(hoy)) {
                SolicitudPrueba solicitud = solicitudes.solicitar(s.dniPaciente(), s.tipoPrueba(),
                        s.indicacionClinica(), s.justificacion(), s.prioridad());
                necesidades.add(new NecesidadCita(s.id(), s.fechaRevision(generadas), solicitud));
                generadas++;
            }
            revisionesGeneradas.put(s.id(), generadas);
        }
        return necesidades;
    }

    public synchronized List<Seguimiento> activosDe(String dniPaciente) {
        return activosConProximaRevision(dniPaciente).stream().map(SeguimientoActivo::seguimiento).toList();
    }

    /** Seguimientos activos del paciente con su próxima revisión, calculados en una única operación. */
    public synchronized List<SeguimientoActivo> activosConProximaRevision(String dniPaciente) {
        if (dniPaciente == null) {
            return List.of();
        }
        String dni = normalizar(dniPaciente);
        return seguimientos.values().stream()
                .filter(s -> s.dniPaciente().equals(dni))
                .flatMap(s -> proximaRevision(s.id()).map(proxima -> new SeguimientoActivo(s, proxima)).stream())
                .toList();
    }

    public synchronized Optional<LocalDate> proximaRevision(long idSeguimiento) {
        Seguimiento s = seguimientos.get(idSeguimiento);
        if (s == null || revisionesGeneradas.get(idSeguimiento) >= s.totalRevisiones()) {
            return Optional.empty();
        }
        return Optional.of(s.fechaRevision(revisionesGeneradas.get(idSeguimiento)));
    }

    private static void exigirCalendario(LocalDate primeraRevision, Period periodicidad) {
        if (primeraRevision == null) {
            throw new IllegalArgumentException("La fecha de la primera revisión es obligatoria");
        }
        if (periodicidad == null || periodicidad.isZero() || periodicidad.isNegative()) {
            throw new IllegalArgumentException("La periodicidad debe ser positiva");
        }
    }

    private static void exigirTexto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " es obligatorio");
        }
    }

    private static String normalizar(String dni) {
        return dni.strip().toUpperCase(Locale.ROOT);
    }
}
