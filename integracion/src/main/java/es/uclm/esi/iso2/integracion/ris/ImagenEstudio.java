package es.uclm.esi.iso2.integracion.ris;

import java.util.Objects;

public record ImagenEstudio(String idPrueba, String modalidad, String referencia) {
    public ImagenEstudio {
        Objects.requireNonNull(idPrueba, "idPrueba");
        Objects.requireNonNull(modalidad, "modalidad");
        Objects.requireNonNull(referencia, "referencia");
    }
}