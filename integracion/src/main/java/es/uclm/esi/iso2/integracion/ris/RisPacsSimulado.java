package es.uclm.esi.iso2.integracion.ris;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RisPacsSimulado implements ServicioRisPacs {
    private final Map<String, List<ImagenEstudio>> estudios = new HashMap<>();

    public void almacenar(ImagenEstudio imagen) {
        estudios.computeIfAbsent(imagen.idPrueba(), k -> new ArrayList<>()).add(imagen);
    }

    @Override
    public List<ImagenEstudio> recopilarImagenes(UsuarioAutenticado solicitante, String idPrueba) {
        if (solicitante == null
                || (solicitante.rol() != Rol.MEDICO && solicitante.rol() != Rol.ADMINISTRADOR)) {
            throw new AccesoDenegadoException("Sin permiso sobre RIS/PACS");
        }
        if (idPrueba == null || idPrueba.isBlank()) {
            throw new IllegalArgumentException("Identificador de prueba vacío");
        }
        return List.copyOf(estudios.getOrDefault(idPrueba, List.of()));
    }
}