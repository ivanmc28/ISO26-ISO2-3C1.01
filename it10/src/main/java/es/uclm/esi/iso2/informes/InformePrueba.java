package es.uclm.esi.iso2.informes;

public record InformePrueba(long idSolicitud, String contenido, String idAutor) {
    public enum Estado {
        BORRADOR
    }

    public Estado estado() {
        return Estado.BORRADOR;
    }
}
