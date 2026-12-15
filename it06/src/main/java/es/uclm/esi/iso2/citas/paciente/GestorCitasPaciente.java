package es.uclm.esi.iso2.citas.paciente;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.comun.Permisos;
import es.uclm.esi.iso2.citas.Cita;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Reglas de CU01 a CU04. El identificador del usuario paciente es su DNI.
 * Las confirmaciones y peticiones quedan ligadas al hueco: si la cita se reprograma, dejan de valer.
 */
public final class GestorCitasPaciente implements ServicioCitasPaciente {
    private record Clave(long idSolicitud, Hueco hueco) {
    }

    private final CitasProgramadas citas;
    private final Clock reloj;
    private final Map<Clave, Boolean> confirmadas = new HashMap<>();
    private final Map<Clave, Map<Peticion.Tipo, Peticion>> peticiones = new HashMap<>();

    public GestorCitasPaciente(CitasProgramadas citas, Clock reloj) {
        this.citas = Objects.requireNonNull(citas, "citas");
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    @Override
    public synchronized List<CitaPaciente> consultar(UsuarioAutenticado paciente) {
        Permisos.exigir(paciente, Rol.PACIENTE);
        return propias(paciente).stream()
                .sorted(Comparator.comparing(GestorCitasPaciente::momento))
                .map(this::vista)
                .toList();
    }

    @Override
    public synchronized void confirmar(UsuarioAutenticado paciente, long idSolicitud) {
        Clave clave = clave(buscar(paciente, idSolicitud));
        if (pedida(clave, Peticion.Tipo.CANCELACION)) {
            throw new IllegalStateException("Ha solicitado cancelar esta cita");
        }
        if (confirmadas.putIfAbsent(clave, true) != null) {
            throw new IllegalStateException("La cita ya está confirmada");
        }
    }

    @Override
    public synchronized void solicitarCambio(UsuarioAutenticado paciente, long idSolicitud, String motivo) {
        pedir(paciente, idSolicitud, Peticion.Tipo.CAMBIO, motivo);
    }

    @Override
    public synchronized void solicitarCancelacion(UsuarioAutenticado paciente, long idSolicitud, String motivo) {
        pedir(paciente, idSolicitud, Peticion.Tipo.CANCELACION, motivo);
    }

    /** Peticiones de citas que siguen vigentes, para que Admisión las tramite. */
    public synchronized List<Peticion> peticionesPendientes(UsuarioAutenticado administrativo) {
        Permisos.exigir(administrativo, Rol.ADMINISTRATIVO);
        List<Peticion> pendientes = new ArrayList<>();
        for (Cita cita : citas.listar()) {
            pendientes.addAll(peticiones.getOrDefault(clave(cita), Map.of()).values());
        }
        return List.copyOf(pendientes);
    }

    private void pedir(UsuarioAutenticado paciente, long idSolicitud, Peticion.Tipo tipo, String motivo) {
        Cita cita = buscar(paciente, idSolicitud);
        if (motivo == null || motivo.isBlank()) {
            throw new IllegalArgumentException("Indique el motivo");
        }
        Peticion nueva = new Peticion(idSolicitud, paciente.id(), tipo, motivo.strip());
        if (peticiones.computeIfAbsent(clave(cita), c -> new HashMap<>()).putIfAbsent(tipo, nueva) != null) {
            throw new IllegalStateException("Ya hay una solicitud de ese tipo para esta cita");
        }
    }

    private List<Cita> propias(UsuarioAutenticado paciente) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        return citas.listar().stream()
                .filter(c -> c.solicitud().getDniPaciente().equals(paciente.id()))
                .filter(c -> momento(c).isAfter(ahora))
                .toList();
    }

    /** Una cita ajena se trata como inexistente para no revelar que existe. */
    private Cita buscar(UsuarioAutenticado paciente, long idSolicitud) {
        Permisos.exigir(paciente, Rol.PACIENTE);
        return propias(paciente).stream()
                .filter(c -> c.solicitud().getId() == idSolicitud)
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("Cita no encontrada"));
    }

    private CitaPaciente vista(Cita cita) {
        Clave clave = clave(cita);
        return new CitaPaciente(clave.idSolicitud(), cita.solicitud().getTipoPrueba(), cita.hueco().fecha(),
                cita.hueco().inicio(), confirmadas.containsKey(clave),
                pedida(clave, Peticion.Tipo.CAMBIO), pedida(clave, Peticion.Tipo.CANCELACION));
    }

    private boolean pedida(Clave clave, Peticion.Tipo tipo) {
        return peticiones.getOrDefault(clave, Map.of()).containsKey(tipo);
    }

    private static Clave clave(Cita cita) {
        return new Clave(cita.solicitud().getId(), cita.hueco());
    }

    private static LocalDateTime momento(Cita cita) {
        return LocalDateTime.of(cita.hueco().fecha(), cita.hueco().inicio());
    }
}
