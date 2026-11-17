package es.uclm.esi.iso2.integracion.sso;

public interface ServicioSso {
    /** Devuelve el usuario asociado al token o lanza AutenticacionException. */
    UsuarioAutenticado autenticar(String token);

    boolean esValido(String token);
}