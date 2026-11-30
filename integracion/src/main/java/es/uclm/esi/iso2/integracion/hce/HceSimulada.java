package es.uclm.esi.iso2.integracion.hce;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HceSimulada implements ServicioHce {
    private final Map<String, List<EntradaHistorial>> historiales = new HashMap<>();

    public void agregar(EntradaHistorial entrada) {
        historiales.computeIfAbsent(entrada.idPaciente(), k -> new ArrayList<>()).add(entrada);
    }

    @Override
    public List<EntradaHistorial> consultarHistorial(UsuarioAutenticado solicitante, String idPaciente) {
        if (solicitante == null) {
            throw new AccesoDenegadoException("Usuario no autenticado");
        }
        if (idPaciente == null || idPaciente.isBlank()) {
            throw new IllegalArgumentException("Identificador de paciente vacío");
        }
        boolean propio = solicitante.rol() == Rol.PACIENTE && solicitante.id().equals(idPaciente);
        if (solicitante.rol() != Rol.MEDICO && !propio) {
            throw new AccesoDenegadoException("Sin permiso para consultar este historial");
        }
        return List.copyOf(historiales.getOrDefault(idPaciente, List.of()));
    }
}