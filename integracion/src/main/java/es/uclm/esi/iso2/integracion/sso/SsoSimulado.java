package es.uclm.esi.iso2.integracion.sso;

import java.util.HashMap;
import java.util.Map;

public class SsoSimulado implements ServicioSso {
    private final Map<String, UsuarioAutenticado> sesiones = new HashMap<>();

    public void registrar(String token, UsuarioAutenticado usuario) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Token vacío");
        }
        sesiones.put(token, usuario);
    }

    public void revocar(String token) { sesiones.remove(token); }

    @Override
    public UsuarioAutenticado autenticar(String token) {
        if (token == null || token.isBlank()) {
            throw new AutenticacionException("Token ausente");
        }
        UsuarioAutenticado u = sesiones.get(token);
        if (u == null) {
            throw new AutenticacionException("Token no válido");
        }
        return u;
    }

    @Override
    public boolean esValido(String token) {
        return token != null && sesiones.containsKey(token);
    }
}