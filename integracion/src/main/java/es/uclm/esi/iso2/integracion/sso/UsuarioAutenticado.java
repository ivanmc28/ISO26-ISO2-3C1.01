package es.uclm.esi.iso2.integracion.sso;

import java.util.Objects;

public record UsuarioAutenticado(String id, String nombre, Rol rol) {
    public UsuarioAutenticado {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(nombre, "nombre");
        Objects.requireNonNull(rol, "rol");
    }
}