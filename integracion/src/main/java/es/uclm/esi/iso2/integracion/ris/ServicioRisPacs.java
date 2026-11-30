package es.uclm.esi.iso2.integracion.ris;

import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.util.List;

public interface ServicioRisPacs {
    /** Solo médicos y administradores. */
    List<ImagenEstudio> recopilarImagenes(UsuarioAutenticado solicitante, String idPrueba);
}