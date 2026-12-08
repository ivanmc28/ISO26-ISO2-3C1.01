package es.uclm.esi.iso2.solicitudes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.Period;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PrescripcionSeguimientosTest {
    private static final String DNI = "12345678Z";
    private static final String OTRO = "87654321X";
    private static final LocalDate INICIO = LocalDate.of(2027, 1, 15);
    private static final Period SEMESTRE = Period.ofMonths(6);

    private final Set<String> altas = new HashSet<>(Set.of(DNI, OTRO));
    private SolicitudPruebas solicitudes;
    private PrescripcionSeguimientos seguimientos;

    @BeforeEach
    void preparar() {
        solicitudes = new SolicitudPruebas(altas::contains);
        seguimientos = new PrescripcionSeguimientos(altas::contains, solicitudes);
    }

    private Seguimiento prescribir(String dni, LocalDate primera, Period periodo, int total) {
        return seguimientos.prescribir(dni, "TAC", "Nódulo", "Control", Prioridad.PREFERENTE, primera, periodo,
                total);
    }

    private Seguimiento hasta(LocalDate fin) {
        return seguimientos.prescribirHasta(DNI, "TAC", "Nódulo", "Control", Prioridad.PREFERENTE, INICIO, SEMESTRE,
                fin);
    }

    @Test
    @DisplayName("CP12-01 prescripción por número de revisiones")
    void prescripcionValida() {
        Seguimiento s = prescribir(" 12345678z ", INICIO, SEMESTRE, 3);

        assertEquals(DNI, s.dniPaciente());
        assertEquals(3, s.totalRevisiones());
        assertEquals(List.of(s), seguimientos.activosDe(DNI));
        assertEquals(INICIO, seguimientos.proximaRevision(s.id()).orElseThrow());
    }

    @Test
    @DisplayName("CP12-02 fin en la tercera revisión o un día antes")
    void finEnElLimiteDeUnaRevision() {
        assertEquals(3, hasta(INICIO.plusMonths(12)).totalRevisiones());
        assertEquals(2, hasta(INICIO.plusMonths(12).minusDays(1)).totalRevisiones());
    }

    @Test
    @DisplayName("CP12-03 fin en la primera revisión o antes")
    void finEnLaPrimeraRevision() {
        assertEquals(1, hasta(INICIO).totalRevisiones());
        assertThrows(IllegalArgumentException.class, () -> hasta(INICIO.minusDays(1)));
    }

    @Test
    @DisplayName("CP12-04 número de revisiones")
    void numeroDeRevisiones() {
        assertEquals(1, prescribir(DNI, INICIO, SEMESTRE, 1).totalRevisiones());
        assertThrows(IllegalArgumentException.class, () -> prescribir(DNI, INICIO, SEMESTRE, 0));
        assertThrows(IllegalArgumentException.class, () -> prescribir(DNI, INICIO, SEMESTRE, -1));
    }

    @Test
    @DisplayName("CP12-18 máximo de revisiones")
    void maximoDeRevisiones() {
        int max = PrescripcionSeguimientos.MAX_REVISIONES;
        assertEquals(max, prescribir(DNI, INICIO, Period.ofDays(1), max).totalRevisiones());
        assertThrows(IllegalArgumentException.class, () -> prescribir(DNI, INICIO, Period.ofDays(1), max + 1));
        assertThrows(IllegalArgumentException.class, () -> hasta(INICIO.plusYears(100)));
    }

    @Test
    @DisplayName("CP12-05 periodicidad positiva")
    void periodicidad() {
        assertEquals(Period.ofDays(1), prescribir(DNI, INICIO, Period.ofDays(1), 2).periodicidad());
        assertThrows(IllegalArgumentException.class, () -> prescribir(DNI, INICIO, null, 2));
        assertThrows(IllegalArgumentException.class, () -> prescribir(DNI, INICIO, Period.ZERO, 2));
        assertThrows(IllegalArgumentException.class, () -> prescribir(DNI, INICIO, Period.ofDays(-1), 2));
    }

    @Test
    @DisplayName("CP12-06 fechas obligatorias")
    void fechasObligatorias() {
        assertThrows(IllegalArgumentException.class, () -> prescribir(DNI, null, SEMESTRE, 2));
        assertThrows(IllegalArgumentException.class, () -> hasta(null));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    @DisplayName("CP12-07 datos clínicos obligatorios")
    void datosObligatorios(String vacio) {
        Prioridad p = Prioridad.URGENTE;
        assertThrows(IllegalArgumentException.class,
                () -> seguimientos.prescribir(vacio, "TAC", "I", "J", p, INICIO, SEMESTRE, 1));
        assertThrows(IllegalArgumentException.class,
                () -> seguimientos.prescribir(DNI, vacio, "I", "J", p, INICIO, SEMESTRE, 1));
        assertThrows(IllegalArgumentException.class,
                () -> seguimientos.prescribir(DNI, "TAC", vacio, "J", p, INICIO, SEMESTRE, 1));
        assertThrows(IllegalArgumentException.class,
                () -> seguimientos.prescribir(DNI, "TAC", "I", vacio, p, INICIO, SEMESTRE, 1));
        assertThrows(IllegalArgumentException.class,
                () -> seguimientos.prescribir(DNI, "TAC", "I", "J", null, INICIO, SEMESTRE, 1));
        assertTrue(seguimientos.activosDe(DNI).isEmpty());
    }

    @Test
    @DisplayName("CP12-08 paciente no dado de alta")
    void pacienteDesconocido() {
        assertThrows(IllegalStateException.class, () -> prescribir("00000000T", INICIO, SEMESTRE, 1));
        assertTrue(seguimientos.activosDe("00000000T").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new PrescripcionSeguimientos(null, solicitudes));
        assertThrows(IllegalArgumentException.class, () -> new PrescripcionSeguimientos(altas::contains, null));
    }

    @Test
    @DisplayName("CP12-09 y CP12-10 genera la necesidad al vencer, no antes")
    void generaAlVencer() {
        Seguimiento s = prescribir(DNI, INICIO, SEMESTRE, 3);

        assertTrue(seguimientos.generarNecesidades(INICIO.minusDays(1)).isEmpty());

        List<NecesidadCita> necesidades = seguimientos.generarNecesidades(INICIO);
        assertEquals(1, necesidades.size());
        NecesidadCita n = necesidades.get(0);
        assertEquals(s.id(), n.idSeguimiento());
        assertEquals(INICIO, n.fechaPrevista());
        assertEquals(EstadoSolicitud.PENDIENTE, n.solicitud().getEstado());
        assertEquals(DNI, n.solicitud().getDniPaciente());
        assertEquals("TAC", n.solicitud().getTipoPrueba());
        assertEquals(Prioridad.PREFERENTE, n.solicitud().getPrioridad());
        assertEquals(INICIO.plusMonths(6), seguimientos.proximaRevision(s.id()).orElseThrow());
    }

    @Test
    @DisplayName("CP12-11 no duplica revisiones")
    void sinDuplicados() {
        prescribir(DNI, INICIO, SEMESTRE, 3);
        seguimientos.generarNecesidades(INICIO);

        assertTrue(seguimientos.generarNecesidades(INICIO).isEmpty());
        assertEquals(1, solicitudes.solicitudesDe(DNI).size());
    }

    @Test
    @DisplayName("CP12-12 genera las atrasadas y termina")
    void revisionesAtrasadas() {
        Seguimiento s = prescribir(DNI, INICIO, SEMESTRE, 3);

        assertEquals(3, seguimientos.generarNecesidades(INICIO.plusYears(5)).size());
        assertTrue(seguimientos.activosDe(DNI).isEmpty());
        assertTrue(seguimientos.proximaRevision(s.id()).isEmpty());
    }

    @Test
    @DisplayName("CP12-13 finales de mes")
    void finDeMes() {
        LocalDate enero = LocalDate.of(2027, 1, 31);
        prescribir(DNI, enero, Period.ofMonths(1), 3);

        List<LocalDate> fechas = seguimientos.generarNecesidades(enero.plusYears(1)).stream()
                .map(NecesidadCita::fechaPrevista).toList();

        assertEquals(List.of(enero, LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31)), fechas);
    }

    @Test
    @DisplayName("CP12-14 omite a pacientes dados de baja")
    void pacienteDadoDeBaja() {
        prescribir(DNI, INICIO, SEMESTRE, 1);
        prescribir(OTRO, INICIO, SEMESTRE, 1);
        altas.remove(DNI);

        List<NecesidadCita> necesidades = seguimientos.generarNecesidades(INICIO);

        assertEquals(1, necesidades.size());
        assertEquals(OTRO, necesidades.get(0).solicitud().getDniPaciente());
        assertTrue(solicitudes.solicitudesDe(DNI).isEmpty());
    }

    @Test
    @DisplayName("CP12-15 fecha de consulta obligatoria")
    void fechaDeConsulta() {
        assertThrows(IllegalArgumentException.class, () -> seguimientos.generarNecesidades(null));
    }

    @Test
    @DisplayName("CP12-16 lista solo los del paciente")
    void listaPorPaciente() {
        Seguimiento a = prescribir(DNI, INICIO, SEMESTRE, 2);
        prescribir(OTRO, INICIO, SEMESTRE, 2);
        Seguimiento b = prescribir(DNI, INICIO, Period.ofYears(1), 2);

        assertEquals(List.of(a, b), seguimientos.activosDe(" 12345678z "));
    }

    @Test
    @DisplayName("CP12-17 consultas sin resultado")
    void sinResultados() {
        assertTrue(seguimientos.activosDe(null).isEmpty());
        assertTrue(seguimientos.activosDe(DNI).isEmpty());
        assertTrue(seguimientos.proximaRevision(99).isEmpty());
    }

    @Test
    @DisplayName("CP12-30 activos con su próxima revisión en una sola consulta")
    void activosConProxima() {
        Seguimiento a = prescribir(DNI, INICIO, SEMESTRE, 2);
        Seguimiento b = prescribir(DNI, INICIO.plusDays(10), SEMESTRE, 2);
        prescribir(OTRO, INICIO, SEMESTRE, 2);
        seguimientos.generarNecesidades(INICIO);

        assertEquals(List.of(new SeguimientoActivo(a, INICIO.plusMonths(6)),
                new SeguimientoActivo(b, INICIO.plusDays(10))), seguimientos.activosConProximaRevision(" 12345678z "));
        assertTrue(seguimientos.activosConProximaRevision(null).isEmpty());
    }

    @Test
    @DisplayName("CP12-31 el seguimiento terminado no aparece entre los activos")
    void terminadoNoApareceConProxima() {
        Seguimiento s = prescribir(DNI, INICIO, SEMESTRE, 1);
        assertEquals(1, seguimientos.activosConProximaRevision(DNI).size());

        seguimientos.generarNecesidades(INICIO);

        assertTrue(seguimientos.activosConProximaRevision(DNI).isEmpty());
        assertTrue(seguimientos.proximaRevision(s.id()).isEmpty());
    }
}
