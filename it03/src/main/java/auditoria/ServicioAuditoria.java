package auditoria;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ServicioAuditoria {

    private final List<RegistroActividad> registros = new ArrayList<>();

    public synchronized RegistroActividad registrar(String usuario, String accion) {
        return registrar(usuario, accion, LocalDateTime.now());
    }

    public synchronized RegistroActividad registrar(String usuario, String accion, LocalDateTime fechaHora) {
        RegistroActividad entrada = new RegistroActividad(usuario, accion, fechaHora);
        registros.add(entrada);
        return entrada;
    }

    public synchronized List<RegistroActividad> obtenerTodos() {
        return List.copyOf(registros);
    }

    public synchronized List<RegistroActividad> consultar(String usuario, String accion, LocalDate fecha) {
        String usuarioFiltro = (usuario == null || usuario.isBlank()) ? null : usuario.strip();
        String accionFiltro = (accion == null || accion.isBlank()) ? null : accion.strip().toLowerCase();

        return registros.stream()
                .filter(r -> usuarioFiltro == null || r.usuario().equalsIgnoreCase(usuarioFiltro))
                .filter(r -> accionFiltro == null || r.accion().toLowerCase().contains(accionFiltro))
                .filter(r -> fecha == null || r.fechaHora().toLocalDate().equals(fecha))
                .toList();
    }
}
