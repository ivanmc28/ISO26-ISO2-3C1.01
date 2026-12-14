package es.uclm.esi.iso2.opiniones;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** CU09: registra en memoria las incidencias y encuestas de los pacientes. */
public final class RegistroOpiniones {
    static final int MAXIMO_TEXTO = 500;
    private final Clock reloj;
    private final List<Envio> envios = new ArrayList<>();

    public RegistroOpiniones(Clock reloj) {
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    /** La descripción de la incidencia es obligatoria. */
    public Envio comunicarIncidencia(UsuarioAutenticado paciente, String descripcion) {
        String texto = limpiar(descripcion);
        if (texto.isEmpty()) {
            throw new IllegalArgumentException("Describa la incidencia");
        }
        return guardar(paciente, Envio.Tipo.INCIDENCIA, null, texto);
    }

    /** La puntuación va de 1 a 5; el comentario es opcional. */
    public Envio responderEncuesta(UsuarioAutenticado paciente, int puntuacion, String comentario) {
        if (puntuacion < 1 || puntuacion > 5) {
            throw new IllegalArgumentException("La puntuación debe estar entre 1 y 5");
        }
        return guardar(paciente, Envio.Tipo.ENCUESTA, puntuacion, limpiar(comentario));
    }

    public synchronized List<Envio> listar() {
        return List.copyOf(envios);
    }

    private static String limpiar(String texto) {
        String limpio = texto == null ? "" : texto.strip();
        if (limpio.length() > MAXIMO_TEXTO) {
            throw new IllegalArgumentException("El texto no puede superar " + MAXIMO_TEXTO + " caracteres");
        }
        return limpio;
    }

    private synchronized Envio guardar(UsuarioAutenticado paciente, Envio.Tipo tipo, Integer puntuacion,
            String texto) {
        if (paciente == null || paciente.rol() != Rol.PACIENTE) {
            throw new AccesoDenegadoException("Solo un paciente puede enviar el formulario");
        }
        Envio envio = new Envio(envios.size() + 1L, paciente.id(), tipo, puntuacion, texto,
                LocalDateTime.now(reloj));
        envios.add(envio);
        return envio;
    }
}
