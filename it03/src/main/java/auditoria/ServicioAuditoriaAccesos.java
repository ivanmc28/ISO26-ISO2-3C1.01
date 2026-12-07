package auditoria;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Servicio en memoria de solo inserción (append-only) para registrar y auditar accesos clínicos.
 * No expone operaciones de borrado ni modificación sobre los registros almacenados.
 */
public class ServicioAuditoriaAccesos implements AuditoriaAccesosClinicos {

    private final List<RegistroAccesoClinico> registros = new ArrayList<>();
    private final Clock reloj;
    private long siguienteId = 1;

    public ServicioAuditoriaAccesos() {
        this(Clock.systemUTC());
    }

    public ServicioAuditoriaAccesos(Clock reloj) {
        this.reloj = Objects.requireNonNull(reloj, "El reloj del servidor es obligatorio");
    }

    @Override
    public synchronized RegistroAccesoClinico registrarAcceso(
            String idUsuario,
            String idPaciente,
            String tipoDatoClinico,
            String motivoAcceso,
            boolean autorizado) {
        Instant instante = reloj.instant();
        RegistroAccesoClinico registro = new RegistroAccesoClinico(
                siguienteId,
                idUsuario,
                idPaciente,
                tipoDatoClinico,
                motivoAcceso,
                autorizado,
                instante);
        // La validación y lectura del reloj terminan antes de incrementar el secuencial o almacenar.
        siguienteId++;
        registros.add(registro);
        return registro;
    }

    @Override
    public synchronized List<RegistroAccesoClinico> obtenerTodos() {
        return List.copyOf(registros);
    }

    @Override
    public synchronized List<RegistroAccesoClinico> consultarPorPaciente(String idPaciente) {
        return consultar(idPaciente, null, null, null);
    }

    @Override
    public synchronized List<RegistroAccesoClinico> consultarPorUsuario(String idUsuario) {
        return consultar(null, idUsuario, null, null);
    }

    @Override
    public synchronized List<RegistroAccesoClinico> consultar(
            String idPaciente,
            String idUsuario,
            Instant desde,
            Instant hasta) {
        if (desde != null && hasta != null && hasta.isBefore(desde)) {
            throw new IllegalArgumentException("El instante final no puede ser anterior al inicial");
        }
        String filtroPaciente = normalizarFiltro(idPaciente);
        String filtroUsuario = normalizarFiltro(idUsuario);

        return registros.stream()
                .filter(r -> filtroPaciente == null || r.idPaciente().equalsIgnoreCase(filtroPaciente))
                .filter(r -> filtroUsuario == null || r.idUsuario().equalsIgnoreCase(filtroUsuario))
                .filter(r -> desde == null || !r.fechaHora().isBefore(desde))
                .filter(r -> hasta == null || !r.fechaHora().isAfter(hasta))
                .toList();
    }

    private static String normalizarFiltro(String valor) {
        return (valor == null || valor.isBlank()) ? null : valor.strip();
    }
}
