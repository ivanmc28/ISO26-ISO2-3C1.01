public class SolicitudPrueba {
    private final int prioridad; // 1 (urgente) a 5
    private Estado estado = Estado.PENDIENTE;
    private String informe; // null hasta que se informe

    public SolicitudPrueba(int prioridad) {
        if (prioridad < 1 || prioridad > 5)
            throw new IllegalArgumentException("Prioridad fuera de rango");
        this.prioridad = prioridad;
    }

    public void registrarRealizacion() {
        if (estado != Estado.PENDIENTE)
            throw new IllegalStateException("Ya realizada");
        estado = Estado.REALIZADA;
    }

    public int getPrioridad() {
        return prioridad;
    }

    public Estado getEstado() {
        return estado;
    }

    public String getInforme() {
        return informe;
    }
}
