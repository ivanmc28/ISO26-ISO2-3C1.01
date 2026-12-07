package es.uclm.esi.iso2.informes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.AutenticacionException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ServicioInformesTest {
    private static final String DNI = "12345678Z";
    private static final String MEDICO = "medico";
    private static final long ID = 1L;
    private static final Instant REALIZACION = Instant.parse("2026-12-07T10:15:00Z");
    private static final Instant FINALIZACION = Instant.parse("2026-12-07T11:30:00Z");
    private SolicitudPruebas solicitudes;
    private ServicioInformes informes;

    @BeforeEach
    void preparar() {
        solicitudes = new SolicitudPruebas(DNI::equals);
        solicitudes.solicitar(DNI, "TAC", "Control", "Seguimiento", Prioridad.ORDINARIO);

        SsoSimulado sso = new SsoSimulado();
        sso.registrar(MEDICO, new UsuarioAutenticado("M01", "Médico", Rol.MEDICO));
        sso.registrar("otro-medico", new UsuarioAutenticado("M02", "Otro médico", Rol.MEDICO));
        sso.registrar("administrativo", new UsuarioAutenticado("A01", "Administrativo", Rol.ADMINISTRATIVO));
        sso.registrar("sin-acceso", new UsuarioAutenticado("M03", "Médico sin acceso", Rol.MEDICO));
        informes = new ServicioInformes(sso,
                (medico, paciente) -> ("M01".equals(medico) || "M02".equals(medico)) && DNI.equals(paciente),
                solicitudes, Clock.fixed(FINALIZACION, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("CP-CU15-01 · Guardar, recuperar y editar un borrador")
    void guardaYEditaElBorradorDeLaMismaSolicitud() {
        SolicitudPrueba realizada = realizarPrueba();

        InformePrueba inicial = informes.guardarBorrador(MEDICO, ID, "Texto parcial");
        assertEquals(ID, inicial.idSolicitud());
        assertEquals("Texto parcial", inicial.contenido());
        assertEquals("M01", inicial.idAutor());
        assertEquals(InformePrueba.Estado.BORRADOR, inicial.estado());
        assertEquals(inicial, informes.buscarBorrador(MEDICO, ID).orElseThrow());

        InformePrueba editado = informes.guardarBorrador("otro-medico", ID, "Hallazgos revisados");

        assertEquals(ID, editado.idSolicitud());
        assertEquals("Hallazgos revisados", editado.contenido());
        assertEquals("M01", editado.idAutor());
        assertEquals(InformePrueba.Estado.BORRADOR, editado.estado());
        assertEquals(editado, informes.buscarBorrador(MEDICO, ID).orElseThrow());
        assertSame(realizada, solicitudes.buscarPorId(ID));
        assertEquals(EstadoSolicitud.REALIZADA, realizada.getEstado());
        assertEquals(REALIZACION, realizada.getFechaRealizacion());
    }

    @ParameterizedTest(name = "CP-CU15-02 · Contenido sin texto clínico [{0}]")
    @EmptySource
    @ValueSource(strings = "   ")
    void admiteUnBorradorVacioOEnBlanco(String contenido) {
        SolicitudPrueba realizada = realizarPrueba();

        InformePrueba guardado = informes.guardarBorrador(MEDICO, ID, contenido);

        assertEquals(contenido, guardado.contenido());
        assertEquals(InformePrueba.Estado.BORRADOR, guardado.estado());
        assertEquals(guardado, informes.buscarBorrador(MEDICO, ID).orElseThrow());
        assertSame(realizada, solicitudes.buscarPorId(ID));
    }

    @ParameterizedTest(name = "CP-CU15-03 · ID fuera del límite {0}")
    @ValueSource(longs = {-1L, 0L})
    void rechazaIdentificadoresNoPositivos(long id) {
        SolicitudPrueba realizada = realizarPrueba();

        assertThrows(IllegalArgumentException.class, () -> informes.guardarBorrador(MEDICO, id, "Texto parcial"));

        assertSame(realizada, solicitudes.buscarPorId(ID));
        assertTrue(informes.buscarBorrador(MEDICO, ID).isEmpty());
    }

    @Test
    @DisplayName("CP-CU15-04 · Solicitud inexistente")
    void rechazaUnaSolicitudInexistente() {
        SolicitudPrueba realizada = realizarPrueba();
        long inexistente = 99L;

        assertThrows(NoSuchElementException.class,
                () -> informes.guardarBorrador(MEDICO, inexistente, "Texto parcial"));

        assertNull(solicitudes.buscarPorId(inexistente));
        assertSame(realizada, solicitudes.buscarPorId(ID));
        assertTrue(informes.buscarBorrador(MEDICO, ID).isEmpty());
    }

    @ParameterizedTest(name = "CP-CU15-05 · Prueba sin realizar en estado {0}")
    @EnumSource(value = EstadoSolicitud.class, names = {"PENDIENTE", "CITADA"})
    void rechazaUnaPruebaSinRealizacionRegistrada(EstadoSolicitud estado) {
        if (estado == EstadoSolicitud.CITADA) {
            solicitudes.marcarCitada(ID);
        }
        SolicitudPrueba previa = solicitudes.buscarPorId(ID);

        assertThrows(IllegalStateException.class, () -> informes.guardarBorrador(MEDICO, ID, "Texto parcial"));

        assertSame(previa, solicitudes.buscarPorId(ID));
        assertEquals(estado, previa.getEstado());
        assertNull(previa.getFechaRealizacion());
        assertTrue(informes.buscarBorrador(MEDICO, ID).isEmpty());
    }

    @ParameterizedTest(name = "CP-CU15-06 · Sesión ausente o inválida [{0}]")
    @NullSource
    @ValueSource(strings = "sesion-inexistente")
    void exigeUnaSesionValidaParaGuardarYRecuperar(String token) {
        SolicitudPrueba realizada = realizarPrueba();

        assertThrows(AutenticacionException.class, () -> informes.guardarBorrador(token, ID, "Texto parcial"));
        assertThrows(AutenticacionException.class, () -> informes.buscarBorrador(token, ID));

        assertSame(realizada, solicitudes.buscarPorId(ID));
        assertTrue(informes.buscarBorrador(MEDICO, ID).isEmpty());

        InformePrueba borrador = informes.guardarBorrador(MEDICO, ID, "Texto inicial");

        assertThrows(AutenticacionException.class, () -> informes.finalizarInforme(token, ID));
        assertThrows(AutenticacionException.class, () -> informes.buscarInformeFinalizado(token, ID));

        assertSame(realizada, solicitudes.buscarPorId(ID));
        assertEquals(borrador, informes.buscarBorrador(MEDICO, ID).orElseThrow());
        assertTrue(informes.buscarInformeFinalizado(MEDICO, ID).isEmpty());
    }

    @ParameterizedTest(name = "CP-CU15-06 · Actor sin autorización [{0}]")
    @ValueSource(strings = {"administrativo", "sin-acceso"})
    void exigeRolMedicoYAccesoAlPacienteParaEditarYRecuperar(String token) {
        SolicitudPrueba realizada = realizarPrueba();
        InformePrueba previo = informes.guardarBorrador(MEDICO, ID, "Texto inicial");

        assertThrows(AccesoDenegadoException.class, () -> informes.guardarBorrador(token, ID, "Otro texto"));
        assertThrows(AccesoDenegadoException.class, () -> informes.buscarBorrador(token, ID));
        assertThrows(AccesoDenegadoException.class, () -> informes.finalizarInforme(token, ID));
        assertThrows(AccesoDenegadoException.class, () -> informes.buscarInformeFinalizado(token, ID));

        assertSame(realizada, solicitudes.buscarPorId(ID));
        assertEquals(previo, informes.buscarBorrador(MEDICO, ID).orElseThrow());
        assertTrue(informes.buscarInformeFinalizado(MEDICO, ID).isEmpty());
    }

    @ParameterizedTest(name = "CP-CU15-07 · Texto válido [{0}]")
    @ValueSource(strings = {"A", "Hallazgos revisados"})
    void finalizaElInformeYActualizaLaSolicitud(String contenido) {
        SolicitudPrueba realizada = realizarPrueba();
        informes.guardarBorrador(MEDICO, ID, contenido);
        assertTrue(informes.buscarInformeFinalizado(MEDICO, ID).isEmpty());

        InformePrueba finalizado = informes.finalizarInforme("otro-medico", ID);

        assertEquals(ID, finalizado.idSolicitud());
        assertEquals(contenido, finalizado.contenido());
        assertEquals(InformePrueba.Estado.FINALIZADO, finalizado.estado());
        assertEquals("M01", finalizado.idAutor());
        assertEquals("M02", finalizado.idFinalizador());
        assertEquals(FINALIZACION, finalizado.fechaFinalizacion());
        assertEquals(finalizado, informes.buscarInformeFinalizado(MEDICO, ID).orElseThrow());
        assertTrue(informes.buscarBorrador(MEDICO, ID).isEmpty());

        SolicitudPrueba actualizada = solicitudes.buscarPorId(ID);
        assertEquals(EstadoSolicitud.CON_INFORME, actualizada.getEstado());
        assertEquals(REALIZACION, actualizada.getFechaRealizacion());
        assertEquals(realizada.getFecha(), actualizada.getFecha());
        assertEquals(DNI, actualizada.getDniPaciente());
    }

    @ParameterizedTest(name = "CP-CU15-08 · Texto vacío o en blanco [{0}]")
    @EmptySource
    @ValueSource(strings = "   ")
    void rechazaFinalizarConTextoVacioOEnBlanco(String contenido) {
        SolicitudPrueba realizada = realizarPrueba();
        InformePrueba borrador = informes.guardarBorrador(MEDICO, ID, contenido);

        assertThrows(IllegalStateException.class, () -> informes.finalizarInforme(MEDICO, ID));

        assertEquals(borrador, informes.buscarBorrador(MEDICO, ID).orElseThrow());
        assertTrue(informes.buscarInformeFinalizado(MEDICO, ID).isEmpty());
        assertSame(realizada, solicitudes.buscarPorId(ID));
    }

    @Test
    @DisplayName("CP-CU15-09 · Finalización de una solicitud sin borrador")
    void rechazaFinalizarSinBorrador() {
        SolicitudPrueba realizada = realizarPrueba();

        assertThrows(IllegalStateException.class, () -> informes.finalizarInforme(MEDICO, ID));

        assertTrue(informes.buscarBorrador(MEDICO, ID).isEmpty());
        assertTrue(informes.buscarInformeFinalizado(MEDICO, ID).isEmpty());
        assertSame(realizada, solicitudes.buscarPorId(ID));
    }

    @Test
    @DisplayName("CP-CU15-10 · Segundo intento de finalización")
    void rechazaFinalizarPorSegundaVez() {
        realizarPrueba();
        informes.guardarBorrador(MEDICO, ID, "Texto inicial");
        InformePrueba finalizado = informes.finalizarInforme(MEDICO, ID);
        SolicitudPrueba conInforme = solicitudes.buscarPorId(ID);

        assertThrows(IllegalStateException.class, () -> informes.finalizarInforme("otro-medico", ID));

        assertEquals(finalizado, informes.buscarInformeFinalizado(MEDICO, ID).orElseThrow());
        assertSame(conInforme, solicitudes.buscarPorId(ID));
    }

    @Test
    @DisplayName("CP-CU15-10 · Intento de sustituir un informe finalizado por un borrador")
    void rechazaSobrescribirUnInformeFinalizadoConUnBorrador() {
        realizarPrueba();
        informes.guardarBorrador(MEDICO, ID, "Texto inicial");
        InformePrueba finalizado = informes.finalizarInforme(MEDICO, ID);
        SolicitudPrueba conInforme = solicitudes.buscarPorId(ID);

        assertThrows(IllegalStateException.class, () -> informes.guardarBorrador(MEDICO, ID, "Otro texto"));

        assertEquals(finalizado, informes.buscarInformeFinalizado(MEDICO, ID).orElseThrow());
        assertTrue(informes.buscarBorrador(MEDICO, ID).isEmpty());
        assertSame(conInforme, solicitudes.buscarPorId(ID));
    }

    private SolicitudPrueba realizarPrueba() {
        solicitudes.marcarCitada(ID);
        return solicitudes.registrarRealizacion(ID, REALIZACION);
    }
}
