package es.uclm.esi.iso2.informes;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

public final class ServicioInformes {
    private final ServicioSso sso;
    private final AccesoAsistencial accesoAsistencial;
    private final SolicitudPruebas solicitudes;
    private final Clock reloj;
    private final Map<Long, RegistroInforme> informes = new HashMap<>();

    public ServicioInformes(ServicioSso sso, AccesoAsistencial accesoAsistencial,
            SolicitudPruebas solicitudes) {
        this(sso, accesoAsistencial, solicitudes, Clock.systemUTC());
    }

    public ServicioInformes(ServicioSso sso, AccesoAsistencial accesoAsistencial,
            SolicitudPruebas solicitudes, Clock reloj) {
        this.sso = Objects.requireNonNull(sso);
        this.accesoAsistencial = Objects.requireNonNull(accesoAsistencial);
        this.solicitudes = Objects.requireNonNull(solicitudes);
        this.reloj = Objects.requireNonNull(reloj);
    }

    public synchronized InformePrueba guardarBorrador(String token, long idSolicitud, String contenido) {
        UsuarioAutenticado medico = autenticarMedico(token);
        SolicitudPrueba solicitud = obtenerSolicitudAutorizada(medico, idSolicitud);
        if (solicitud.getEstado() != EstadoSolicitud.REALIZADA) {
            throw new IllegalStateException("Solo se puede guardar un borrador de una prueba realizada");
        }

        Objects.requireNonNull(contenido, "El contenido del borrador es obligatorio");
        RegistroInforme anterior = informes.get(idSolicitud);
        String autor = anterior == null ? medico.id() : anterior.vigente().idAutor();
        InformePrueba borrador = new InformePrueba(idSolicitud, contenido, autor);
        informes.put(idSolicitud, new RegistroInforme(borrador, List.of()));
        return borrador;
    }

    public synchronized Optional<InformePrueba> buscarBorrador(String token, long idSolicitud) {
        return buscarInforme(token, idSolicitud, InformePrueba.Estado.BORRADOR);
    }

    public synchronized Optional<InformePrueba> buscarInformeFinalizado(String token, long idSolicitud) {
        return buscarInforme(token, idSolicitud, InformePrueba.Estado.FINALIZADO);
    }

    public synchronized InformePrueba finalizarInforme(String token, long idSolicitud) {
        UsuarioAutenticado medico = autenticarMedico(token);
        obtenerSolicitudAutorizada(medico, idSolicitud);
        RegistroInforme registro = informes.get(idSolicitud);
        if (registro == null) {
            throw new IllegalStateException("La prueba no tiene un borrador de informe");
        }

        InformePrueba finalizado = registro.vigente().finalizar(medico.id(), reloj.instant());
        RegistroInforme finalizacion = new RegistroInforme(finalizado, List.of());
        // Las consultas de solicitudes deben esperar hasta que el informe también esté actualizado.
        synchronized (solicitudes) {
            solicitudes.marcarConInforme(idSolicitud);
            informes.put(idSolicitud, finalizacion);
        }
        return finalizado;
    }

    public synchronized InformePrueba corregirInforme(String token, long idSolicitud,
            String contenido, String motivo) {
        UsuarioAutenticado medico = autenticarMedico(token);
        obtenerSolicitudAutorizada(medico, idSolicitud);
        RegistroInforme registro = informes.get(idSolicitud);
        if (registro == null || registro.vigente().estado() != InformePrueba.Estado.FINALIZADO) {
            throw new IllegalStateException("Solo se puede corregir un informe finalizado");
        }
        exigirTexto(contenido, "El contenido de la corrección");
        exigirTexto(motivo, "El motivo de la corrección");

        InformePrueba anterior = registro.vigente();
        InformePrueba corregido = new InformePrueba(idSolicitud, contenido, anterior.idAutor(),
                anterior.idFinalizador(), anterior.fechaFinalizacion());
        List<CorreccionInforme> historial = new ArrayList<>(registro.historial());
        historial.add(new CorreccionInforme(anterior, contenido, medico.id(), reloj.instant(), motivo));
        informes.put(idSolicitud, new RegistroInforme(corregido, List.copyOf(historial)));
        return corregido;
    }

    public synchronized List<CorreccionInforme> consultarHistorial(String token, long idSolicitud) {
        UsuarioAutenticado medico = autenticarMedico(token);
        obtenerSolicitudAutorizada(medico, idSolicitud);
        RegistroInforme registro = informes.get(idSolicitud);
        return registro == null ? List.of() : registro.historial();
    }

    private Optional<InformePrueba> buscarInforme(String token, long idSolicitud, InformePrueba.Estado estado) {
        UsuarioAutenticado medico = autenticarMedico(token);
        obtenerSolicitudAutorizada(medico, idSolicitud);
        return Optional.ofNullable(informes.get(idSolicitud))
                .map(RegistroInforme::vigente)
                .filter(informe -> informe.estado() == estado);
    }

    private UsuarioAutenticado autenticarMedico(String token) {
        UsuarioAutenticado usuario = sso.autenticar(token);
        if (usuario.rol() != Rol.MEDICO) {
            throw new AccesoDenegadoException("Solo un médico puede acceder a los informes");
        }
        return usuario;
    }

    private SolicitudPrueba obtenerSolicitudAutorizada(UsuarioAutenticado medico, long idSolicitud) {
        if (idSolicitud <= 0) {
            throw new IllegalArgumentException("El identificador de la solicitud debe ser positivo");
        }
        SolicitudPrueba solicitud = solicitudes.buscarPorId(idSolicitud);
        if (solicitud == null) {
            throw new NoSuchElementException("Solicitud inexistente");
        }
        if (!accesoAsistencial.tieneAcceso(medico.id(), solicitud.getDniPaciente())) {
            throw new AccesoDenegadoException("El médico no tiene acceso asistencial al paciente");
        }
        return solicitud;
    }

    private static void exigirTexto(String texto, String campo) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException(campo + " es obligatorio");
        }
    }

    private record RegistroInforme(InformePrueba vigente, List<CorreccionInforme> historial) {
    }
}
