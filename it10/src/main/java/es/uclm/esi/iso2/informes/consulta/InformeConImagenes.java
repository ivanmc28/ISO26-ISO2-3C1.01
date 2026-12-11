package es.uclm.esi.iso2.informes.consulta;

import es.uclm.esi.iso2.informes.InformePrueba;
import es.uclm.esi.iso2.integracion.ris.ImagenEstudio;
import java.util.List;
import java.util.Objects;

/**
 * Resultado de consultar una prueba: su informe finalizado junto con las imágenes asociadas.
 * Las imágenes pertenecen a la misma prueba que el informe ({@code idPrueba} igual al
 * identificador de la solicitud, D-027) y la lista no se puede modificar.
 */
public record InformeConImagenes(InformePrueba informe, List<ImagenEstudio> imagenes) {

    public InformeConImagenes {
        Objects.requireNonNull(informe, "El informe es obligatorio");
        Objects.requireNonNull(imagenes, "La lista de imágenes es obligatoria");
        if (informe.estado() != InformePrueba.Estado.FINALIZADO) {
            throw new IllegalArgumentException("Solo se puede consultar un informe finalizado");
        }
        imagenes = List.copyOf(imagenes);
        String idPrueba = idPrueba(informe.idSolicitud());
        for (ImagenEstudio imagen : imagenes) {
            if (!imagen.idPrueba().equals(idPrueba)) {
                throw new IllegalArgumentException("La imagen no pertenece a la prueba " + idPrueba);
            }
        }
    }

    /** Identificador con el que RIS/PACS guarda las imágenes de una solicitud (D-027). */
    static String idPrueba(long idSolicitud) {
        return String.valueOf(idSolicitud);
    }
}
