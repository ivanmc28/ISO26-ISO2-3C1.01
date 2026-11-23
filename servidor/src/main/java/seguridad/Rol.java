package seguridad;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class Rol {
    private final String nombre;
    private final Set<String> permisos;

    public Rol(String nombre, Set<String> permisos) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del rol es obligatorio");
        }
        this.nombre = nombre.strip().toUpperCase(Locale.ROOT);
        this.permisos = new HashSet<>();
        if (permisos != null) {
            for (String p : permisos) {
                if (p != null && !p.isBlank()) {
                    this.permisos.add(p.strip().toUpperCase(Locale.ROOT));
                }
            }
        }
    }

    public String getNombre() {
        return nombre;
    }

    public Set<String> getPermisos() {
        return Collections.unmodifiableSet(permisos);
    }

    public boolean tienePermiso(String permiso) {
        if (permiso == null || permiso.isBlank()) {
            return false;
        }
        return permisos.contains(permiso.strip().toUpperCase(Locale.ROOT));
    }
}