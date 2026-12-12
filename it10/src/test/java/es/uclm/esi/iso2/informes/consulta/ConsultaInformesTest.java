package es.uclm.esi.iso2.informes.consulta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import auditoria.RegistroAccesoClinico;
import auditoria.ServicioAuditoriaAccesos;
import es.uclm.esi.iso2.informes.InformePrueba;
import es.uclm.esi.iso2.informes.ServicioInformes;
import es.uclm.esi.iso2.integracion.ris.ImagenEstudio;
import es.uclm.esi.iso2.integracion.ris.RisPacsSimulado;
import es.uclm.esi.iso2.integracion.ris.ServicioRisPacs;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Pruebas de CU16 (diseño en la wiki, «Informes de pruebas»). Cada prueba prepara un escenario
 * nuevo: el paciente A tiene las solicitudes 1 (finalizada), 2 (finalizada y corregida),
 * 3 (realizada sin informe) y 4 (borrador); B tiene la 5 (finalizada) y C la 6 (borrador).
 * {@code med-1} tiene relación asistencial con A y C; {@code med-2}, con B. La auditoría empieza
 * vacía al crear la consulta, para que cada prueba compruebe solo los accesos que provoca.
 */
class ConsultaInformesTest {

    private static final String DNI_A = "11111111A";
    private static final String DNI_B = "22222222B";
    private static final String DNI_C = "33333333C";
    private static final String DNI_DESCONOCIDO = "99999999Z";
    private static final Instant AHORA = Instant.parse("2026-12-08T09:00:00Z");

    private static final long FINALIZADA_A = 1;
    private static final long CORREGIDA_A = 2;
    private static final long SIN_INFORME_A = 3;
    private static final long BORRADOR_A = 4;
    private static final long FINALIZADA_B = 5;

    private static final String CONTENIDO_FINAL = "Sin hallazgos patológicos";
    private static final String CONTENIDO_CORREGIDO = "Nódulo de 4 mm en el lóbulo superior derecho";

    private static final Map<String, UsuarioAutenticado> SESIONES = Map.of(
            "t-med1", new UsuarioAutenticado("med-1", "Médica Uno", Rol.MEDICO),
            "t-med2", new UsuarioAutenticado("med-2", "Médico Dos", Rol.MEDICO),
            "t-pac", new UsuarioAutenticado("pac-1", "Paciente Uno", Rol.PACIENTE),
            "t-adtvo", new UsuarioAutenticado("adtvo-1", "Administrativo Uno", Rol.ADMINISTRATIVO),
            "t-admin", new UsuarioAutenticado("adm-1", "Administrador Uno", Rol.ADMINISTRADOR));

    private SsoSimulado sso;
    private Set<String> relaciones;
    private SolicitudPruebas solicitudes;
    private ServicioInformes informes;
    private RisContador ris;
    private ServicioAuditoriaAccesos auditoria;
    private ConsultaInformes consulta;

    @BeforeEach
    void prepararEscenario() {
        sso = new SsoSimulado();
        SESIONES.forEach(sso::registrar);
        relaciones = new HashSet<>(Set.of(relacion("med-1", DNI_A), relacion("med-1", DNI_C),
                relacion("med-2", DNI_B)));
        Set<String> pacientes = Set.of(DNI_A, DNI_B, DNI_C);
        solicitudes = new SolicitudPruebas(pacientes::contains);
        informes = new ServicioInformes(sso, (medico, dni) -> relaciones.contains(relacion(medico, dni)),
                solicitudes, Clock.fixed(AHORA, ZoneOffset.UTC));
        ris = new RisContador();

        long finalizada = realizada(DNI_A);
        informes.guardarBorrador("t-med1", finalizada, CONTENIDO_FINAL);
        informes.finalizarInforme("t-med1", finalizada);
        long corregida = realizada(DNI_A);
        informes.guardarBorrador("t-med1", corregida, "Nódulo de 3 mm");
        informes.finalizarInforme("t-med1", corregida);
        informes.corregirInforme("t-med1", corregida, CONTENIDO_CORREGIDO, "Medida revisada");
        realizada(DNI_A);
        long borrador = realizada(DNI_A);
        informes.guardarBorrador("t-med1", borrador, "Texto provisional");
        long deB = realizada(DNI_B);
        informes.guardarBorrador("t-med2", deB, "Informe del paciente B");
        informes.finalizarInforme("t-med2", deB);
        long deC = realizada(DNI_C);
        informes.guardarBorrador("t-med1", deC, "Borrador del paciente C");

        auditoria = new ServicioAuditoriaAccesos(Clock.fixed(AHORA, ZoneOffset.UTC));
        consulta = new ConsultaInformes(sso, (medico, dni) -> relaciones.contains(relacion(medico, dni)),
                solicitudes, informes, ris, auditoria);
    }

    // ---------------------------------------------------------------- consultar · pairwise

    @ParameterizedTest(name = "{0} · {1}, relación {2}, informe {3}, {4} imágenes → {5}")
    @CsvSource({
        "C1,  t-med1,  true,  FINALIZADO,  3, AUTORIZADO",
        "C2,  t-med1,  true,  FINALIZADO,  0, AUTORIZADO",
        "C3,  t-med1,  true,  FINALIZADO,  1, AUTORIZADO",
        "C4,  t-med1,  true,  CORREGIDO,   0, AUTORIZADO",
        "C5,  t-med1,  true,  CORREGIDO,   1, AUTORIZADO",
        "C6,  t-med1,  true,  CORREGIDO,   3, AUTORIZADO",
        "C7,  t-med1,  true,  SIN_INFORME, 3, SIN_INFORME",
        "C8,  t-med1,  true,  BORRADOR,    1, SIN_INFORME",
        "C9,  t-med1,  false, FINALIZADO,  3, DENEGADO",
        "C10, t-pac,   true,  FINALIZADO,  3, DENEGADO",
        "C11, t-pac,   false, FINALIZADO,  3, DENEGADO",
        "C12, t-adtvo, true,  FINALIZADO,  3, DENEGADO",
        "C13, t-adtvo, false, FINALIZADO,  3, DENEGADO",
        "C14, t-admin, true,  FINALIZADO,  3, DENEGADO",
        "C15, t-admin, false, FINALIZADO,  3, DENEGADO"
    })
    void combinacionesDeRolRelacionInformeEImagenes(String combinacion, String token, boolean relacion,
            String informe, int cantidadImagenes, String esperado) {
        String usuario = SESIONES.get(token).id();
        if (relacion) {
            relaciones.add(relacion(usuario, DNI_A));
        } else {
            relaciones.remove(relacion(usuario, DNI_A));
        }
        long idSolicitud = switch (informe) {
            case "FINALIZADO" -> FINALIZADA_A;
            case "CORREGIDO" -> CORREGIDA_A;
            case "SIN_INFORME" -> SIN_INFORME_A;
            default -> BORRADOR_A;
        };
        List<ImagenEstudio> imagenes = guardarImagenes(idSolicitud, cantidadImagenes);

        switch (esperado) {
            case "AUTORIZADO" -> {
                InformeConImagenes resultado = consulta.consultar(token, idSolicitud);
                assertEquals(idSolicitud, resultado.informe().idSolicitud());
                assertEquals(InformePrueba.Estado.FINALIZADO, resultado.informe().estado());
                assertEquals(informe.equals("CORREGIDO") ? CONTENIDO_CORREGIDO : CONTENIDO_FINAL,
                        resultado.informe().contenido());
                assertEquals(imagenes, resultado.imagenes());
                assertEquals(1, ris.llamadas);
                assertRegistroUnico(usuario, DNI_A, true);
            }
            case "SIN_INFORME" -> {
                NoSuchElementException error = assertThrows(NoSuchElementException.class,
                        () -> consulta.consultar(token, idSolicitud));
                assertEquals("La prueba no tiene un informe finalizado", error.getMessage());
                assertEquals(0, ris.llamadas);
                assertRegistroUnico(usuario, DNI_A, true);
            }
            default -> {
                assertThrows(AccesoDenegadoException.class, () -> consulta.consultar(token, idSolicitud));
                assertEquals(0, ris.llamadas);
                assertRegistroUnico(usuario, DNI_A, false);
            }
        }
    }

    // ---------------------------------------------------------------- consultar · casos específicos

    @Test
    @DisplayName("CP-CU16-03 · un informe corregido conserva el autor y la fecha de finalización")
    void informeCorregidoMuestraLaVersionVigente() {
        InformePrueba informe = consulta.consultar("t-med1", CORREGIDA_A).informe();

        assertEquals(CONTENIDO_CORREGIDO, informe.contenido());
        assertEquals("med-1", informe.idAutor());
        assertEquals("med-1", informe.idFinalizador());
        assertEquals(AHORA, informe.fechaFinalizacion());
    }

    @Test
    @DisplayName("CP-CU16-04 · no mezcla imágenes de pruebas con identificadores parecidos")
    void noMezclaImagenesDeOtrasPruebas() {
        List<ImagenEstudio> propias = guardarImagenes(FINALIZADA_A, 2);
        ris.simulado.almacenar(new ImagenEstudio("11", "TC", "pacs://11/1"));
        ris.simulado.almacenar(new ImagenEstudio("01", "TC", "pacs://01/1"));

        InformeConImagenes resultado = consulta.consultar("t-med1", FINALIZADA_A);

        assertEquals(propias, resultado.imagenes());
    }

    @Test
    @DisplayName("CP-CU16-05 · consultar un borrador no lo modifica ni cambia la solicitud")
    void consultarUnBorradorNoLoModifica() {
        guardarImagenes(BORRADOR_A, 1);

        assertThrows(NoSuchElementException.class, () -> consulta.consultar("t-med1", BORRADOR_A));

        assertEquals("Texto provisional",
                informes.buscarBorrador("t-med1", BORRADOR_A).orElseThrow().contenido());
        assertEquals(EstadoSolicitud.REALIZADA, solicitudes.buscarPorId(BORRADOR_A).getEstado());
    }

    @ParameterizedTest(name = "CP-CU16-09 · token \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "desconocido"})
    void exigeUnaSesionValida(String token) {
        assertThrows(AutenticacionException.class, () -> consulta.consultar(token, FINALIZADA_A));
        assertEquals(0, ris.llamadas);
        assertTrue(auditoria.obtenerTodos().isEmpty());
    }

    @Test
    @DisplayName("CP-CU16-09 · una sesión revocada no puede consultar")
    void rechazaUnaSesionRevocada() {
        sso.revocar("t-med1");

        assertThrows(AutenticacionException.class, () -> consulta.consultar("t-med1", FINALIZADA_A));
        assertEquals(0, ris.llamadas);
        assertTrue(auditoria.obtenerTodos().isEmpty());
    }

    @ParameterizedTest(name = "CP-CU16-10 · identificador {0}")
    @ValueSource(longs = {0, -1, Long.MIN_VALUE})
    void rechazaIdentificadoresNoPositivos(long idSolicitud) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> consulta.consultar("t-med1", idSolicitud));

        assertEquals("El identificador de la solicitud debe ser positivo", error.getMessage());
        assertTrue(auditoria.obtenerTodos().isEmpty());
    }

    @Test
    @DisplayName("CP-CU16-11 · el identificador 1 es válido y uno inexistente se rechaza")
    void distingueSolicitudesExistentesEInexistentes() {
        assertEquals(FINALIZADA_A, consulta.consultar("t-med1", 1).informe().idSolicitud());
        assertRegistroUnico("med-1", DNI_A, true);

        NoSuchElementException error = assertThrows(NoSuchElementException.class,
                () -> consulta.consultar("t-med1", Long.MAX_VALUE));
        assertEquals("Solicitud inexistente", error.getMessage());
        assertEquals(1, auditoria.obtenerTodos().size());
    }

    @Test
    @DisplayName("CP-CU16-12 · consultar no cambia la solicitud ni el informe")
    void laConsultaNoTieneEfectos() {
        guardarImagenes(CORREGIDA_A, 2);
        int correcciones = informes.consultarHistorial("t-med1", CORREGIDA_A).size();

        InformeConImagenes primera = consulta.consultar("t-med1", CORREGIDA_A);
        InformeConImagenes segunda = consulta.consultar("t-med1", CORREGIDA_A);

        assertEquals(primera, segunda);
        assertEquals(EstadoSolicitud.CON_INFORME, solicitudes.buscarPorId(CORREGIDA_A).getEstado());
        assertEquals(primera.informe(), informes.buscarInformeFinalizado("t-med1", CORREGIDA_A).orElseThrow());
        assertEquals(correcciones, informes.consultarHistorial("t-med1", CORREGIDA_A).size());
        List<RegistroAccesoClinico> registros = auditoria.obtenerTodos();
        assertEquals(2, registros.size());
        assertTrue(registros.stream().allMatch(RegistroAccesoClinico::autorizado));
    }

    // ---------------------------------------------------------------- consultarPorPaciente · each use

    @ParameterizedTest(name = "CP-CU16-14/15 · DNI \"{0}\"")
    @ValueSource(strings = {DNI_A, " 11111111a "})
    void devuelveLosInformesFinalizadosDelPaciente(String dni) {
        List<ImagenEstudio> deLaFinalizada = guardarImagenes(FINALIZADA_A, 1);
        List<ImagenEstudio> deLaCorregida = guardarImagenes(CORREGIDA_A, 3);
        guardarImagenes(BORRADOR_A, 2);

        List<InformeConImagenes> resultado = consulta.consultarPorPaciente("t-med1", dni);

        assertEquals(List.of(FINALIZADA_A, CORREGIDA_A),
                resultado.stream().map(r -> r.informe().idSolicitud()).toList());
        assertEquals(deLaFinalizada, resultado.get(0).imagenes());
        assertEquals(deLaCorregida, resultado.get(1).imagenes());
        assertRegistroUnico("med-1", DNI_A, true);
    }

    @Test
    @DisplayName("CP-CU16-16 · un paciente sin informes finalizados devuelve una lista vacía")
    void pacienteSinInformesFinalizados() {
        List<InformeConImagenes> resultado = consulta.consultarPorPaciente("t-med1", DNI_C);

        assertTrue(resultado.isEmpty());
        assertEquals(0, ris.llamadas);
        assertRegistroUnico("med-1", DNI_C, true);
    }

    @ParameterizedTest(name = "CP-CU16-17/18 · paciente {0} sin relación asistencial")
    @ValueSource(strings = {DNI_B, DNI_DESCONOCIDO})
    void deniegaPacientesSinRelacion(String dni) {
        AccesoDenegadoException error = assertThrows(AccesoDenegadoException.class,
                () -> consulta.consultarPorPaciente("t-med1", dni));

        assertEquals("El médico no tiene relación asistencial con el paciente", error.getMessage());
        assertEquals(0, ris.llamadas);
        RegistroAccesoClinico registro = assertRegistroUnico("med-1", dni, false);
        assertEquals("Acceso denegado: El médico no tiene relación asistencial con el paciente",
                registro.motivoAcceso());
    }

    @ParameterizedTest(name = "CP-CU16-19 · DNI \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void exigeElDni(String dni) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> consulta.consultarPorPaciente("t-med1", dni));

        assertEquals("El DNI del paciente es obligatorio", error.getMessage());
        assertTrue(auditoria.obtenerTodos().isEmpty());
    }

    @Test
    @DisplayName("CP-CU16-20 · solo un médico con sesión válida consulta por paciente")
    void consultaPorPacienteExigeMedicoYSesion() {
        relaciones.add(relacion("pac-1", DNI_A));

        AccesoDenegadoException error = assertThrows(AccesoDenegadoException.class,
                () -> consulta.consultarPorPaciente("t-pac", DNI_A));
        assertEquals("Solo un médico puede consultar informes e imágenes", error.getMessage());
        assertRegistroUnico("pac-1", DNI_A, false);
        assertThrows(AutenticacionException.class, () -> consulta.consultarPorPaciente("desconocido", DNI_A));
        assertEquals(0, ris.llamadas);
        assertEquals(1, auditoria.obtenerTodos().size());
    }

    @Test
    @DisplayName("CP-CU16-21 · no mezcla informes de pacientes distintos")
    void noMezclaPacientes() {
        relaciones.add(relacion("med-1", DNI_B));

        List<InformeConImagenes> deA = consulta.consultarPorPaciente("t-med1", DNI_A);
        List<InformeConImagenes> deB = consulta.consultarPorPaciente("t-med1", DNI_B);

        assertEquals(List.of(FINALIZADA_A, CORREGIDA_A), deA.stream().map(r -> r.informe().idSolicitud()).toList());
        assertEquals(List.of(FINALIZADA_B), deB.stream().map(r -> r.informe().idSolicitud()).toList());
        assertEquals(List.of(DNI_A, DNI_B),
                auditoria.obtenerTodos().stream().map(RegistroAccesoClinico::idPaciente).toList());
    }

    // ---------------------------------------------------------------- utilidades

    private long realizada(String dni) {
        long id = solicitudes.solicitar("med-1", dni, "Radiografía de tórax", "Tos persistente",
                "Descartar neumonía", Prioridad.ORDINARIO).getId();
        solicitudes.marcarCitada(id);
        solicitudes.marcarRealizada(id);
        return id;
    }

    private List<ImagenEstudio> guardarImagenes(long idSolicitud, int cantidad) {
        List<ImagenEstudio> imagenes = IntStream.rangeClosed(1, cantidad)
                .mapToObj(n -> new ImagenEstudio(String.valueOf(idSolicitud), "RX",
                        "pacs://" + idSolicitud + "/" + n))
                .toList();
        imagenes.forEach(ris.simulado::almacenar);
        return imagenes;
    }

    /** Comprueba que hay exactamente un registro de auditoría y que describe el acceso esperado. */
    private RegistroAccesoClinico assertRegistroUnico(String usuario, String dni, boolean autorizado) {
        List<RegistroAccesoClinico> registros = auditoria.obtenerTodos();
        assertEquals(1, registros.size());
        RegistroAccesoClinico registro = registros.get(0);
        assertEquals(usuario, registro.idUsuario());
        assertEquals(dni, registro.idPaciente());
        assertEquals(ConsultaInformes.TIPO_DATO, registro.tipoDatoClinico());
        assertEquals(AHORA, registro.fechaHora());
        if (autorizado) {
            assertTrue(registro.autorizado());
            assertFalse(registro.motivoAcceso().startsWith("Acceso denegado"));
        } else {
            assertFalse(registro.autorizado());
            assertTrue(registro.motivoAcceso().startsWith("Acceso denegado: "));
        }
        return registro;
    }

    private static String relacion(String medico, String dni) {
        return medico + "|" + dni;
    }

    /** RIS/PACS simulado que cuenta las consultas recibidas. */
    private static final class RisContador implements ServicioRisPacs {
        private final RisPacsSimulado simulado = new RisPacsSimulado();
        private int llamadas;

        @Override
        public List<ImagenEstudio> recopilarImagenes(UsuarioAutenticado solicitante, String idPrueba) {
            llamadas++;
            return simulado.recopilarImagenes(solicitante, idPrueba);
        }
    }
}
