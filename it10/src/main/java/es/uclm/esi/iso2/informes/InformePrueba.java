package es.uclm.esi.iso2.informes;

import java.time.Instant;
import java.util.Objects;

public record InformePrueba(long idSolicitud, String contenido, String idAutor,
        String idFinalizador, Instant fechaFinalizacion) {
    public enum Estado {
        BORRADOR,
        FINALIZADO
    }

    public InformePrueba(long idSolicitud, String contenido, String idAutor) {
        this(idSolicitud, contenido, idAutor, null, null);
    }

    public Estado estado() {
        return fechaFinalizacion == null ? Estado.BORRADOR : Estado.FINALIZADO;
    }

    InformePrueba finalizar(String idMedico, Instant instante) {
        if (estado() == Estado.FINALIZADO) {
            throw new IllegalStateException("El informe ya está finalizado");
        }
        if (contenido.isBlank()) {
            throw new IllegalStateException("El informe debe contener texto clínico para finalizarse");
        }
        return new InformePrueba(idSolicitud, contenido, idAutor, idMedico, Objects.requireNonNull(instante));
    }
}
