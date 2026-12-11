package configuracion;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class GestorParametrosSistemaTest {

    private static final Instant INSTANTE_FIJO = Instant.parse("2026-11-16T10:00:00Z");
    private GestorParametrosSistema gestor;

    @BeforeEach
    void setup() {
        gestor = new GestorParametrosSistema(Clock.fixed(INSTANTE_FIJO, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("Configura las cinco categorías válidas y genera instantánea y auditoría")
    void configuraTodasLasCategoriasValidas() {
        // Preparar
        TipoPrueba tipo = new TipoPrueba("tac_craneal", "tac", "Sala TAC 1", 20, "Ayuno 4h", true, true, false);
        Protocolo protocolo = new Protocolo("prot_contraste", "Contraste yodado", "tac", "Verificar creatinina", true);
        Horario horario = new Horario("manana_rx", "Miércoles", LocalTime.of(8, 0), LocalTime.of(14, 0), 8);
        PoliticaCitacion politica = new PoliticaCitacion("pol_general", 24, 90, 2, true);
        PrioridadParametro prioridad = new PrioridadParametro("urgente", 1, 1, "Atención inmediata");

        // Ejecutar
        gestor.configurarTipoPrueba(tipo, "admin-01");
        gestor.configurarProtocolo(protocolo, "admin-01");
        gestor.configurarHorario(horario, "admin-02");
        gestor.configurarPoliticaCitacion(politica, "admin-02");
        gestor.configurarPrioridad(prioridad, "admin-01");

        InstantaneaParametros instantanea = gestor.obtenerInstantaneaActual();
        List<CambioParametro> historial = gestor.consultarHistorialCambios();

        // Comprobar
        assertAll(
                () -> assertEquals(5L, instantanea.version()),
                () -> assertEquals("TAC_CRANEAL", instantanea.tiposPrueba().get("TAC_CRANEAL").codigo()),
                () -> assertEquals("MIERCOLES", instantanea.horarios().get("MANANA_RX").diaSemana()),
                () -> assertEquals(1, instantanea.protocolos().size()),
                () -> assertEquals(1, instantanea.politicasCitacion().size()),
                () -> assertEquals(1, instantanea.prioridades().size()),
                () -> assertEquals(5, historial.size()),
                () -> assertNull(historial.get(0).valorAnterior()),
                () -> assertEquals("admin-01", historial.get(0).idUsuario()),
                () -> assertEquals("admin-02", historial.get(2).idUsuario()),
                () -> assertEquals(INSTANTE_FIJO, historial.get(0).fechaHora()));
    }

    @Test
    @DisplayName("Los cambios afectan solo a lo creado a partir de ese momento y conservan historial")
    void cambiosNoSonRetroactivosSobreInstantaneasPrevias() {
        // Preparar
        gestor.configurarTipoPrueba(
                new TipoPrueba("RX_TORAX", "RX", "Sala 1", 15, null, false, false, false),
                "admin-01");
        gestor.configurarPrioridad(
                new PrioridadParametro("PREFERENTE", 2, 7, "Plazo preferente"),
                "admin-01");
        InstantaneaParametros instantaneaAnterior = gestor.obtenerInstantaneaActual();

        // Ejecutar
        gestor.configurarTipoPrueba(
                new TipoPrueba("RX_TORAX", "RX", "Sala 2", 30, "Retirar objetos metálicos", false, true, true),
                "admin-02");
        gestor.configurarPrioridad(
                new PrioridadParametro("PREFERENTE", 2, 5, "Plazo preferente reducido"),
                "admin-02");
        InstantaneaParametros instantaneaNueva = gestor.obtenerInstantaneaActual();
        List<CambioParametro> historial = gestor.consultarHistorialCambios();

        // Comprobar
        assertAll(
                () -> assertEquals(2L, instantaneaAnterior.version()),
                () -> assertEquals(15, instantaneaAnterior.tiposPrueba().get("RX_TORAX").duracionMinutos()),
                () -> assertEquals("Sin preparación", instantaneaAnterior.tiposPrueba().get("RX_TORAX").preparacionPrevia()),
                () -> assertEquals(7, instantaneaAnterior.prioridades().get("PREFERENTE").plazoMaximoDias()),
                () -> assertEquals(4L, instantaneaNueva.version()),
                () -> assertEquals(30, instantaneaNueva.tiposPrueba().get("RX_TORAX").duracionMinutos()),
                () -> assertEquals(5, instantaneaNueva.prioridades().get("PREFERENTE").plazoMaximoDias()),
                () -> assertEquals(4, historial.size()),
                () -> assertNotNull(historial.get(2).valorAnterior()),
                () -> assertEquals("admin-02", historial.get(2).idUsuario()),
                () -> assertEquals(CategoriaParametro.TIPO_PRUEBA, historial.get(2).categoria()),
                () -> assertEquals("RX_TORAX", historial.get(2).clave()));
    }

    @Test
    @DisplayName("Las instantáneas y el historial consultados son inmutables")
    void instantaneaEHistorialSonInmutables() {
        // Preparar
        gestor.configurarPrioridad(new PrioridadParametro("ORDINARIO", 5, 30, "Normal"), "admin-01");
        InstantaneaParametros instantanea = gestor.obtenerInstantaneaActual();
        List<CambioParametro> historial = gestor.consultarHistorialCambios();

        // Ejecutar y comprobar
        assertAll(
                () -> assertThrows(UnsupportedOperationException.class, () -> instantanea.prioridades().clear()),
                () -> assertThrows(UnsupportedOperationException.class, () -> historial.clear()));
    }

    @ParameterizedTest(name = "Duración válida en límite: {0} minutos")
    @ValueSource(ints = { 1, 480 })
    @DisplayName("Acepta los valores límite válidos para duración de tipo de prueba")
    void aceptaLimitesDuracionTipoPrueba(int duracion) {
        TipoPrueba tipo = new TipoPrueba("ECO_ABD", "US", "Sala Eco 1", duracion, "", false, false, true);
        assertEquals(duracion, tipo.duracionMinutos());
    }

    @ParameterizedTest(name = "Duración inválida: {0} minutos")
    @ValueSource(ints = { 0, -1, 481 })
    @DisplayName("Rechaza duraciones fuera de rango antes de guardar")
    void rechazaDuracionFueraDeRango(int duracion) {
        assertThrows(
                IllegalArgumentException.class,
                () -> new TipoPrueba("ECO_ABD", "US", "Sala Eco 1", duracion, "", false, false, false));
    }

    @ParameterizedTest(name = "TipoPrueba inválido: codigo={0}, modalidad={1}, sala={2}")
    @CsvSource({
        ", RX, Sala 1, El código del tipo de prueba es obligatorio",
        "' ', RX, Sala 1, El código del tipo de prueba es obligatorio",
        "RX_TORAX, , Sala 1, La modalidad es obligatoria",
        "RX_TORAX, RX, , El equipo o sala es obligatorio"
    })
    @DisplayName("Rechaza textos obligatorios ausentes en TipoPrueba")
    void rechazaTextosInvalidosTipoPrueba(String codigo, String modalidad, String sala, String esperado) {
        IllegalArgumentException e = assertThrows(
                IllegalArgumentException.class,
                () -> new TipoPrueba(codigo, modalidad, sala, 15, "", false, false, false));
        assertEquals(esperado, e.getMessage());
    }

    @Test
    @DisplayName("Rechaza horarios con franja invertida, día inválido o capacidad fuera de rango")
    void rechazaHorariosInvalidos() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new Horario("H1", "LUNES", LocalTime.of(10, 0), LocalTime.of(10, 0), 5)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new Horario("H1", "LUNES", LocalTime.of(12, 0), LocalTime.of(9, 0), 5)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new Horario("H1", "FESTIVO", LocalTime.of(8, 0), LocalTime.of(12, 0), 5)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new Horario("H1", "Sábado", null, LocalTime.of(12, 0), 5)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new Horario("H1", "Sábado", LocalTime.of(8, 0), null, 5)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new Horario("H1", "VIERNES", LocalTime.of(8, 0), LocalTime.of(12, 0), 0)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new Horario("H1", "VIERNES", LocalTime.of(8, 0), LocalTime.of(12, 0), 101)));
    }

    @Test
    @DisplayName("Rechaza políticas de citación incoherentes o fuera de límites")
    void rechazaPoliticasInvalidas() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> new PoliticaCitacion("P1", -1, 10, 1, true)),
                () -> assertThrows(IllegalArgumentException.class, () -> new PoliticaCitacion("P1", 0, 0, 1, true)),
                () -> assertThrows(IllegalArgumentException.class, () -> new PoliticaCitacion("P1", 48, 1, 1, true)),
                () -> assertThrows(IllegalArgumentException.class, () -> new PoliticaCitacion("P1", 0, 30, -1, false)),
                () -> assertThrows(IllegalArgumentException.class, () -> new PoliticaCitacion("P1", 0, 30, 21, false)));
    }

    @Test
    @DisplayName("Rechaza prioridades y protocolos inválidos")
    void rechazaPrioridadesYProtocolosInvalidos() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> new PrioridadParametro("P", 0, 1, "Desc")),
                () -> assertThrows(IllegalArgumentException.class, () -> new PrioridadParametro("P", 6, 1, "Desc")),
                () -> assertThrows(IllegalArgumentException.class, () -> new PrioridadParametro("P", 1, -1, "Desc")),
                () -> assertThrows(IllegalArgumentException.class, () -> new PrioridadParametro("P", 1, 366, "Desc")),
                () -> assertThrows(IllegalArgumentException.class, () -> new PrioridadParametro("P", 1, 1, " ")),
                () -> assertThrows(IllegalArgumentException.class, () -> new Protocolo("PR", " ", "RX", "Pasos", false)),
                () -> assertThrows(IllegalArgumentException.class, () -> new Protocolo("PR", "Nom", "RX", " ", false)));
    }

    @Test
    @DisplayName("Si la validación o el usuario fallan no se altera la configuración ni el historial")
    void errorAntesDeGuardarConservaEstado() {
        // Preparar
        gestor.configurarPrioridad(new PrioridadParametro("ORDINARIO", 5, 30, "Estándar"), "admin-01");

        // Ejecutar y comprobar
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> gestor.configurarPrioridad(new PrioridadParametro("URGENTE", 1, 1, "Urg"), " ")),
                () -> assertThrows(IllegalArgumentException.class, () -> gestor.configurarTipoPrueba(null, "admin-01")),
                () -> assertThrows(IllegalArgumentException.class, () -> gestor.configurarProtocolo(null, "admin-01")),
                () -> assertThrows(IllegalArgumentException.class, () -> gestor.configurarHorario(null, "admin-01")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> gestor.configurarPoliticaCitacion(null, "admin-01")),
                () -> assertThrows(IllegalArgumentException.class, () -> gestor.configurarPrioridad(null, "admin-01")),
                () -> assertEquals(1L, gestor.obtenerInstantaneaActual().version()),
                () -> assertEquals(1, gestor.consultarHistorialCambios().size()));
    }

    @Test
    @DisplayName("Si falla el reloj del servidor no se guarda ningún parámetro ni cambio")
    void falloDeRelojConservaEstado() {
        // Preparar
        Clock relojConFallo = new Clock() {
            @Override
            public java.time.ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                throw new IllegalStateException("Reloj no disponible");
            }
        };
        GestorParametrosSistema gestorConFallo = new GestorParametrosSistema(relojConFallo);

        // Ejecutar y comprobar
        assertThrows(IllegalStateException.class,
                () -> gestorConFallo.configurarPrioridad(new PrioridadParametro("URGENTE", 1, 1, "Urg"), "admin-01"));
        assertTrue(gestorConFallo.consultarHistorialCambios().isEmpty());
    }
}
