package es.uclm.esi.iso2.agendas.comun;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;

public final class Permisos {
    private Permisos() { }

    public static void exigir(UsuarioAutenticado usuario, Rol... permitidos) {
        if (usuario != null) {
            for (Rol rol : permitidos) {
                if (usuario.rol() == rol) {
                    return;
                }
            }
        }
        throw new AccesoDenegadoException("Sin permiso para esta operación");
    }
}