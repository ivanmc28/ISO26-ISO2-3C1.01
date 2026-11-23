package seguridad;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class GestionRolesPermisos {

    private final Map<String, Set<String>> permisosPorRol = new HashMap<>();
    private final Map<String, String> rolPorUsuario = new HashMap<>();

    public void guardarRol(String nombreRol, Set<String> permisos) {
        String rolNormalizado = normalizar(nombreRol, "El nombre del rol");
        Set<String> permisosLimpios = new HashSet<>();
        if (permisos != null) {
            for (String permiso : permisos) {
                if (permiso != null && !permiso.isBlank()) {
                    permisosLimpios.add(permiso.strip().toUpperCase(Locale.ROOT));
                }
            }
        }
        permisosPorRol.put(rolNormalizado, permisosLimpios);
    }

    public Rol obtenerRol(String nombreRol) {
        if (nombreRol == null || nombreRol.isBlank()) {
            return null;
        }
        String rolNormalizado = nombreRol.strip().toUpperCase(Locale.ROOT);
        Set<String> permisos = permisosPorRol.get(rolNormalizado);
        return permisos == null ? null : new Rol(rolNormalizado, permisos);
    }

    public void asignarRolAUsuario(String idUsuario, String nombreRol) {
        String usuarioNormalizado = normalizar(idUsuario, "El identificador de usuario");
        String rolNormalizado = normalizar(nombreRol, "El nombre del rol");

        if (!permisosPorRol.containsKey(rolNormalizado)) {
            throw new IllegalStateException("El rol especificado no existe");
        }
        rolPorUsuario.put(usuarioNormalizado, rolNormalizado);
    }

    public String obtenerRolDeUsuario(String idUsuario) {
        if (idUsuario == null || idUsuario.isBlank()) {
            return null;
        }
        return rolPorUsuario.get(idUsuario.strip().toUpperCase(Locale.ROOT));
    }

    public boolean puedeRealizarAccion(String idUsuario, String permiso) {
        if (idUsuario == null || idUsuario.isBlank() || permiso == null || permiso.isBlank()) {
            return false;
        }
        String rolAsignado = rolPorUsuario.get(idUsuario.strip().toUpperCase(Locale.ROOT));
        if (rolAsignado == null) {
            return false;
        }
        Set<String> permisos = permisosPorRol.get(rolAsignado);
        return permisos != null && permisos.contains(permiso.strip().toUpperCase(Locale.ROOT));
    }

    private static String normalizar(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " es obligatorio");
        }
        return valor.strip().toUpperCase(Locale.ROOT);
    }
}