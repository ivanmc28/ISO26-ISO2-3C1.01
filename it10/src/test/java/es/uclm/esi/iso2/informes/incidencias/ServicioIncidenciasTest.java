package es.uclm.esi.iso2.informes.incidencias;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Pruebas de {@link ServicioIncidencias} (bloques 2 y 3 del diseño de CU18 en la wiki). El
 * paciente A tiene las solicitudes 1 (PENDIENTE), 2 (CITADA), 3 (REALIZADA) y 4 (CON_INFORME);
 * B tiene la 5 (CITADA). {@code med-1} tiene relación asistencial con A; {@code med-2}, con A y
 * B; {@code med-3}, solo con B. El almacén se inyecta para comprobar su contenido tras un error
 * sin pasar por las reglas de acceso del servicio.
 */
class ServicioIncidenciasTest {

    private static final String DNI_A = "11111111A";
    private static final String DNI_B = "22222222B";

    private static final long PENDIENTE = 1;
    private static final long CITADA = 2;
    private static final long REALIZADA = 3;
    private static final long CON_INFORME = 4;
    private static final long INEXISTENTE = 999;

    private static final Map<String, UsuarioAutenticado> SESIONES = Map.of(
            "t-med1", new UsuarioAutenticado("med-1", "Médica Uno", Rol.MEDICO),
            "t-med2", new UsuarioAutenticado("med-2", "Médico Dos", Rol.MEDICO),
            "t-med3", new UsuarioAutenticado("med-3", "Médica Tres", Rol.MEDICO),
            "t-pac", new UsuarioAutenticado("pac-1", "Paciente Uno", Rol.PACIENTE),
            "t-adtvo", new UsuarioAutenticado("adtvo-1", "Administrativo Uno", Rol.ADMINISTRATIVO),
            "t-admin", new UsuarioAutenticado("adm-1", "Administrador Uno", Rol.ADMINISTRADOR));

    private static final Set<String> RELACIONES = Set.of(
            relacion("med-1", DNI_A), relacion("med-2", DNI_A), relacion("med-2", DNI_B),
            relacion("med-3", DNI_B));

    private SolicitudPruebas solicitudes;
    private IncidenciasEnMemoria almacen;
    private ServicioIncidencias servicio;

    @BeforeEach
    void prepararEscenario() {
        SsoSimulado sso = new SsoSimulado();
        SESIONES.forEach(sso::registrar);
        Set<String> pacientes = Set.of(DNI_A, DNI_B);
        solicitudes = new SolicitudPruebas(pacientes::contains);
        solicitar(DNI_A);
        long citada = solicitar(DNI_A);
        solicitudes.marcarCitada(citada);
        long realizada = solicitar(DNI_A);
        solicitudes.marcarCitada(realizada);
        solicitudes.marcarRealizada(realizada);
        long conInforme = solicitar(DNI_A);
        solicitudes.marcarCitada(conInforme);
        solicitudes.marcarRealizada(conInforme);
        solicitudes.marcarConInforme(conInforme);
        long deB = solicitar(DNI_B);
        solicitudes.marcarCitada(deB);

        almacen = new IncidenciasEnMemoria();
        servicio = new ServicioIncidencias(sso, (medico, dni) -> RELACIONES.contains(relacion(medico, dni)),
                solicitudes, almacen);
    }

    // ---------- Bloque 2 · registrar ----------

    @ParameterizedTest(name = "CP18-06/07/08/16 · solicitud {0} en {1}: «{2}»")
    @CsvSource(delimiter = '|', ignoreLeadingAndTrailingWhitespace = false, value = {
        "2|CITADA|Paciente se mueve durante la adquisición",
        "3|REALIZADA|a",
        "4|CON_INFORME|  Paciente se mueve  "})
    @DisplayName("CP18-06 · Alta válida en cada estado admitido, sin cambiar el estado")
    void registraEnEstadoAdmitido(long idSolicitud, EstadoSolicitud estado, String descripcion) {
        IncidenciaPrueba registrada = servicio.registrar("t-med1", idSolicitud, descripcion);

        assertEquals(new IncidenciaPrueba(idSolicitud, descripcion, "med-1"), registrada);
        assertEquals(List.of(registrada), servicio.consultar("t-med1", idSolicitud));
        assertEquals(estado, solicitudes.buscarPorId(idSolicitud).getEstado());
    }

    @Test
    @DisplayName("CP18-08 · La descripción se guarda sin recortar los espacios")
    void guardaDescripcionSinRecortar() {
        IncidenciaPrueba registrada = servicio.registrar("t-med1", CON_INFORME, "  Paciente se mueve  ");

        assertEquals("  Paciente se mueve  ", registrada.descripcion());
        assertEquals("  Paciente se mueve  ", almacen.listarPorSolicitud(CON_INFORME).get(0).descripcion());
    }

    @ParameterizedTest(name = "CP18-09 · descripción inválida [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void rechazaDescripcionSinTexto(String descripcion) {
        IncidenciaPrueba previa = servicio.registrar("t-med1", REALIZADA, "Incidencia previa");

        assertThrows(IllegalArgumentException.class,
                () -> servicio.registrar("t-med1", REALIZADA, descripcion));
        assertEquals(List.of(previa), almacen.listarPorSolicitud(REALIZADA));
    }

    @ParameterizedTest(name = "CP18-10 · registrar con ID no positivo {0}")
    @ValueSource(longs = {0, -1, Long.MIN_VALUE})
    void rechazaIdNoPositivoAlRegistrar(long idSolicitud) {
        assertThrows(IllegalArgumentException.class,
                () -> servicio.registrar("t-med1", idSolicitud, "Paciente se mueve"));
        assertTrue(almacen.listarPorSolicitud(idSolicitud).isEmpty());
    }

    @Test
    @DisplayName("CP18-11 · Registrar en una solicitud inexistente")
    void rechazaSolicitudInexistenteAlRegistrar() {
        assertThrows(NoSuchElementException.class,
                () -> servicio.registrar("t-med1", INEXISTENTE, "Paciente se mueve"));
        assertTrue(almacen.listarPorSolicitud(INEXISTENTE).isEmpty());
    }

    @Test
    @DisplayName("CP18-12 · No se registra en una solicitud PENDIENTE y sigue PENDIENTE")
    void rechazaSolicitudPendiente() {
        assertThrows(IllegalStateException.class,
                () -> servicio.registrar("t-med1", PENDIENTE, "Paciente se mueve"));
        assertTrue(almacen.listarPorSolicitud(PENDIENTE).isEmpty());
        assertEquals(EstadoSolicitud.PENDIENTE, solicitudes.buscarPorId(PENDIENTE).getEstado());
    }

    @ParameterizedTest(name = "CP18-13 · registrar con token [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {" ", "t-caducado"})
    void rechazaSesionInvalidaAlRegistrar(String token) {
        IncidenciaPrueba previa = servicio.registrar("t-med1", REALIZADA, "Incidencia previa");

        assertThrows(AutenticacionException.class,
                () -> servicio.registrar(token, REALIZADA, "Paciente se mueve"));
        assertEquals(List.of(previa), almacen.listarPorSolicitud(REALIZADA));
    }

    @ParameterizedTest(name = "CP18-14 · registrar con la sesión {0}")
    @ValueSource(strings = {"t-pac", "t-adtvo", "t-admin"})
    void rechazaRolDistintoDeMedicoAlRegistrar(String token) {
        IncidenciaPrueba previa = servicio.registrar("t-med1", REALIZADA, "Incidencia previa");

        assertThrows(AccesoDenegadoException.class,
                () -> servicio.registrar(token, REALIZADA, "Paciente se mueve"));
        assertEquals(List.of(previa), almacen.listarPorSolicitud(REALIZADA));
    }

    @Test
    @DisplayName("CP18-15 · Un médico sin relación asistencial no registra")
    void rechazaMedicoSinRelacionAlRegistrar() {
        IncidenciaPrueba previa = servicio.registrar("t-med1", REALIZADA, "Incidencia previa");

        assertThrows(AccesoDenegadoException.class,
                () -> servicio.registrar("t-med3", REALIZADA, "Paciente se mueve"));
        assertEquals(List.of(previa), almacen.listarPorSolicitud(REALIZADA));
    }

    @Test
    @DisplayName("CP18-17 · Varias incidencias de distintos médicos conservan su autor y su orden")
    void variasIncidenciasYAutores() {
        IncidenciaPrueba deMed1 = servicio.registrar("t-med1", REALIZADA, "Paciente se mueve");
        IncidenciaPrueba deMed2 = servicio.registrar("t-med2", REALIZADA, "Reacción al contraste");

        assertEquals("med-1", deMed1.idAutor());
        assertEquals("med-2", deMed2.idAutor());
        assertEquals(List.of(deMed1, deMed2), servicio.consultar("t-med1", REALIZADA));
    }

    @Test
    @DisplayName("CP18-18 · Con varios datos inválidos manda el orden de comprobación")
    void precedenciaDeErrores() {
        assertThrows(AutenticacionException.class,
                () -> servicio.registrar("t-caducado", 0, "Paciente se mueve"));
        assertThrows(AccesoDenegadoException.class,
                () -> servicio.registrar("t-pac", INEXISTENTE, "Paciente se mueve"));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.registrar("t-med1", 0, " "));
    }

    // ---------- Bloque 3 · consultar ----------

    @ParameterizedTest(name = "CP18-19 · consultar la solicitud {0} sin incidencias")
    @ValueSource(longs = {PENDIENTE, CITADA, REALIZADA, CON_INFORME})
    void consultaSinIncidenciasEnCualquierEstado(long idSolicitud) {
        List<IncidenciaPrueba> resultado = servicio.consultar("t-med1", idSolicitud);

        assertTrue(resultado.isEmpty());
    }

    @Test
    @DisplayName("CP18-20 · La consulta devuelve las incidencias en orden de registro")
    void consultaTrasRegistrar() {
        IncidenciaPrueba primera = servicio.registrar("t-med1", REALIZADA, "Paciente se mueve");
        IncidenciaPrueba segunda = servicio.registrar("t-med1", REALIZADA, "Se repite la serie");

        List<IncidenciaPrueba> resultado = servicio.consultar("t-med1", REALIZADA);

        assertEquals(List.of(primera, segunda), resultado);
    }

    @Test
    @DisplayName("CP18-21 · La lista consultada es inmutable y no cambia con registros posteriores")
    void listaConsultadaInmutable() {
        IncidenciaPrueba primera = servicio.registrar("t-med1", REALIZADA, "Paciente se mueve");
        List<IncidenciaPrueba> consultada = servicio.consultar("t-med1", REALIZADA);
        IncidenciaPrueba intrusa = new IncidenciaPrueba(REALIZADA, "Intrusa", "med-9");

        assertThrows(UnsupportedOperationException.class, () -> consultada.add(intrusa));
        servicio.registrar("t-med1", REALIZADA, "Se repite la serie");
        assertEquals(List.of(primera), consultada);
    }

    @ParameterizedTest(name = "CP18-22 · consultar con token [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {" ", "t-caducado"})
    void rechazaSesionInvalidaAlConsultar(String token) {
        assertThrows(AutenticacionException.class, () -> servicio.consultar(token, REALIZADA));
    }

    @ParameterizedTest(name = "CP18-22 · consultar con la sesión {0}")
    @ValueSource(strings = {"t-pac", "t-adtvo", "t-admin", "t-med3"})
    void rechazaAccesoNoAutorizadoAlConsultar(String token) {
        assertThrows(AccesoDenegadoException.class, () -> servicio.consultar(token, REALIZADA));
    }

    @ParameterizedTest(name = "CP18-22 · consultar con ID no positivo {0}")
    @ValueSource(longs = {0, -1})
    void rechazaIdNoPositivoAlConsultar(long idSolicitud) {
        assertThrows(IllegalArgumentException.class, () -> servicio.consultar("t-med1", idSolicitud));
    }

    @Test
    @DisplayName("CP18-22 · Consultar una solicitud inexistente")
    void rechazaSolicitudInexistenteAlConsultar() {
        assertThrows(NoSuchElementException.class, () -> servicio.consultar("t-med1", INEXISTENTE));
    }

    @Test
    @DisplayName("CP18-23 · Otro médico con relación asistencial ve las incidencias y su autor")
    void otroMedicoConRelacionConsulta() {
        IncidenciaPrueba deMed1 = servicio.registrar("t-med1", REALIZADA, "Paciente se mueve");

        List<IncidenciaPrueba> vistaPorMed2 = servicio.consultar("t-med2", REALIZADA);

        assertEquals(List.of(deMed1), vistaPorMed2);
        assertEquals("med-1", vistaPorMed2.get(0).idAutor());
    }

    private long solicitar(String dni) {
        return solicitudes.solicitar("med-1", dni, "Radiografía de tórax", "Tos persistente",
                "Descartar neumonía", Prioridad.ORDINARIO).getId();
    }

    private static String relacion(String medico, String dni) {
        return medico + "|" + dni;
    }
}
