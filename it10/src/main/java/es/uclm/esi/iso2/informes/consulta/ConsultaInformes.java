package es.uclm.esi.iso2.informes.consulta;

import auditoria.AuditoriaAccesosClinicos;
import es.uclm.esi.iso2.informes.AccesoAsistencial;
import es.uclm.esi.iso2.informes.InformePrueba;
import es.uclm.esi.iso2.informes.ServicioInformes;
import es.uclm.esi.iso2.integracion.ris.ServicioRisPacs;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.ServicioSso;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

/**
 * CU16: el médico consulta los informes finalizados de las pruebas de sus pacientes junto con
 * sus imágenes. Solo accede a pacientes con los que tiene relación asistencial, y cada acceso
 * con usuario y paciente identificados deja un único registro en la auditoría (D-027).
 */
public final class ConsultaInformes {
    /** Tipo de dato clínico con el que se registran los accesos en la auditoría. */
    public static final String TIPO_DATO = "INFORME_PRUEBA";

    private final ServicioSso sso;
    private final AccesoAsistencial accesoAsistencial;
    private final SolicitudPruebas solicitudes;
    private final ServicioInformes informes;
    private final ServicioRisPacs risPacs;
    private final AuditoriaAccesosClinicos auditoria;

    public ConsultaInformes(ServicioSso sso, AccesoAsistencial accesoAsistencial,
            SolicitudPruebas solicitudes, ServicioInformes informes, ServicioRisPacs risPacs,
            AuditoriaAccesosClinicos auditoria) {
        this.sso = Objects.requireNonNull(sso);
        this.accesoAsistencial = Objects.requireNonNull(accesoAsistencial);
        this.solicitudes = Objects.requireNonNull(solicitudes);
        this.informes = Objects.requireNonNull(informes);
        this.risPacs = Objects.requireNonNull(risPacs);
        this.auditoria = Objects.requireNonNull(auditoria);
    }

    /** Informe finalizado de una prueba junto con sus imágenes asociadas. */
    public InformeConImagenes consultar(String token, long idSolicitud) {
        UsuarioAutenticado usuario = sso.autenticar(token);
        if (idSolicitud <= 0) {
            throw new IllegalArgumentException("El identificador de la solicitud debe ser positivo");
        }
        SolicitudPrueba solicitud = solicitudes.buscarPorId(idSolicitud);
        if (solicitud == null) {
            throw new NoSuchElementException("Solicitud inexistente");
        }
        autorizar(usuario, solicitud.getDniPaciente(),
                "Consulta del informe y las imágenes de la prueba " + idSolicitud);
        return conImagenes(token, usuario, idSolicitud)
                .orElseThrow(() -> new NoSuchElementException("La prueba no tiene un informe finalizado"));
    }

    /** Informes finalizados, con sus imágenes, de las pruebas de un paciente, en orden de solicitud. */
    public List<InformeConImagenes> consultarPorPaciente(String token, String dniPaciente) {
        UsuarioAutenticado usuario = sso.autenticar(token);
        if (dniPaciente == null || dniPaciente.isBlank()) {
            throw new IllegalArgumentException("El DNI del paciente es obligatorio");
        }
        String dni = dniPaciente.strip().toUpperCase(Locale.ROOT);
        autorizar(usuario, dni, "Consulta de los informes y las imágenes del paciente");
        List<InformeConImagenes> resultado = new ArrayList<>();
        for (SolicitudPrueba solicitud : solicitudes.solicitudesDe(dni)) {
            conImagenes(token, usuario, solicitud.getId()).ifPresent(resultado::add);
        }
        return List.copyOf(resultado);
    }

    /**
     * Comprueba el rol y la relación asistencial y registra el acceso como autorizado o denegado.
     * El registro se hace antes de leer ningún dato clínico.
     */
    private void autorizar(UsuarioAutenticado usuario, String dniPaciente, String motivo) {
        String denegacion = null;
        if (usuario.rol() != Rol.MEDICO) {
            denegacion = "Solo un médico puede consultar informes e imágenes";
        } else if (!accesoAsistencial.tieneAcceso(usuario.id(), dniPaciente)) {
            denegacion = "El médico no tiene relación asistencial con el paciente";
        }
        if (denegacion != null) {
            auditoria.registrarAcceso(usuario.id(), dniPaciente, TIPO_DATO,
                    "Acceso denegado: " + denegacion, false);
            throw new AccesoDenegadoException(denegacion);
        }
        auditoria.registrarAcceso(usuario.id(), dniPaciente, TIPO_DATO, motivo, true);
    }

    private Optional<InformeConImagenes> conImagenes(String token, UsuarioAutenticado usuario,
            long idSolicitud) {
        Optional<InformePrueba> informe = informes.buscarInformeFinalizado(token, idSolicitud);
        return informe.map(finalizado -> new InformeConImagenes(finalizado,
                risPacs.recopilarImagenes(usuario, InformeConImagenes.idPrueba(idSolicitud))));
    }
}
