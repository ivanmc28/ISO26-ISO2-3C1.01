package es.uclm.esi.iso2.informes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.citas.RegistroCitasEnMemoria;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Prueba de integración de CU31 (issue #91): solicitudes registradas en {@link SolicitudPruebas}, citas
 * asignadas en {@link RegistroCitasEnMemoria} e informe calculado con {@link FuenteEsperasRegistros}.
 * Los registros R1–R6 y los casos están en {@code docs/pruebas/CU31.md}.
 */
class InformeTiemposEsperaRegistrosTest {
    private static final LocalDate DESDE = LocalDate.of(2027, 1, 10);
    private static final LocalDate HASTA = LocalDate.of(2027, 1, 12);
    private static final String DNI = "12345678Z";

    /** Reloj que devuelve el instante fijado antes de cada solicitud. */
    private static final class RelojAjustable extends Clock {
        private Instant ahora = Instant.EPOCH;

        void fijar(LocalDateTime momento) {
            ahora = momento.toInstant(ZoneOffset.UTC);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }

    private final RelojAjustable reloj = new RelojAjustable();
    private SolicitudPruebas solicitudes;
    private RegistroCitasEnMemoria citas;
    private InformeTiemposEspera informe;
    private long r4;
    private int huecos;

    @BeforeEach
    void registrar() {
        solicitudes = new SolicitudPruebas(DNI::equals, reloj);
        citas = new RegistroCitasEnMemoria();
        solicitar("TAC", LocalDateTime.of(2027, 1, 9, 10, 0), LocalDate.of(2027, 1, 30));   // R1
        solicitar("TAC", LocalDateTime.of(2027, 1, 10, 0, 0), LocalDate.of(2027, 1, 14));   // R2
        solicitar("Resonancia", LocalDateTime.of(2027, 1, 11, 10, 0), LocalDate.of(2027, 1, 21)); // R3
        r4 = solicitar("TAC", LocalDateTime.of(2027, 1, 11, 10, 0), null);                 // R4
        solicitar("TAC", LocalDateTime.of(2027, 1, 12, 23, 59), LocalDate.of(2027, 1, 12)); // R5
        solicitar("TAC", LocalDateTime.of(2027, 1, 13, 0, 0), LocalDate.of(2027, 1, 20));   // R6
        informe = new InformeTiemposEspera(new FuenteEsperasRegistros(solicitudes, citas));
    }

    /** Registra una solicitud en la fecha indicada y, si {@code fechaCita} no es nula, le asigna cita. */
    private long solicitar(String tipo, LocalDateTime cuando, LocalDate fechaCita) {
        reloj.fijar(cuando);
        long id = solicitudes.solicitar(DNI, tipo, "Indicación", "Justificación", Prioridad.ORDINARIO).getId();
        if (fechaCita != null) {
            citar(id, fechaCita);
        }
        return id;
    }

    private void citar(long id, LocalDate fecha) {
        String medico = "med-" + (++huecos);
        Hueco hueco = new Hueco("H-" + huecos, medico, fecha, LocalTime.of(9, 0), LocalTime.of(9, 30));
        citas.asignarDesdeSolicitud(solicitudes, id, hueco,
                new Jornada(medico, fecha, LocalTime.of(8, 0), LocalTime.of(15, 0)), List.of(hueco));
    }

    @ParameterizedTest(name = "{0}: tipo ''{1}'' → {2} solicitudes, {3} con cita, media {4}, máximo {5}")
    @CsvSource(delimiter = '|', value = {
        "CP31-36 | ''         | 4 | 3 | 4.6667 | 10",
        "CP31-37 | TAC        | 3 | 2 | 2.0    | 4",
        "CP31-38 | resonancia | 1 | 1 | 10.0   | 10"})
    void filtraPorPeriodoYTipo(String id, String tipo, int total, int conCita, double medio, long maximo) {
        ResultadoEsperas r = informe.generar(DESDE, HASTA, tipo);

        assertEquals(total, r.solicitudes(), id);
        assertEquals(conCita, r.conCita(), id);
        assertEquals(medio, r.medioDias(), 0.0001, id);
        assertEquals(maximo, r.maximoDias(), id);
    }

    @Test
    @DisplayName("CP31-39 y CP31-40 la solicitud sin cita cuenta como solicitud; la cita del mismo día, como espera 0")
    void solicitudSinCitaYEsperaCero() {
        List<SolicitudEspera> tac = new FuenteEsperasRegistros(solicitudes, citas).solicitudes().stream()
                .filter(s -> s.tipoPrueba().equals("TAC")).toList();
        SolicitudEspera sinCita = tac.stream().filter(s -> s.id().equals(String.valueOf(r4))).findFirst()
                .orElseThrow();
        ResultadoEsperas r = informe.generar(DESDE, HASTA, "TAC");

        assertEquals(LocalDate.of(2027, 1, 11), sinCita.fechaSolicitud());
        assertNull(sinCita.fechaCita());
        assertEquals(3, r.solicitudes());
        assertEquals(2, r.conCita());
        assertEquals(2.0, r.medioDias(), 0.0001);
    }

    @Test
    @DisplayName("CP31-41 una cita asignada después se refleja en el siguiente informe")
    void leeLosRegistrosActuales() {
        informe.generar(DESDE, HASTA, "TAC");

        citar(r4, LocalDate.of(2027, 1, 31));
        ResultadoEsperas r = informe.generar(DESDE, HASTA, "TAC");

        assertEquals(3, r.solicitudes());
        assertEquals(3, r.conCita());
        assertEquals(8.0, r.medioDias(), 0.0001);
        assertEquals(20, r.maximoDias());
    }

    @Test
    @DisplayName("CP31-42 exporta a CSV el informe calculado con los registros")
    void exportaCsv() {
        List<String> lineas = informe.exportarCsv(informe.generar(DESDE, HASTA, null)).lines().toList();

        assertEquals(List.of("desde,hasta,tipoPrueba,solicitudes,conCita,medioDias,maximoDias",
                "2027-01-10,2027-01-12,TODOS,4,3,4.67,10"), lineas);
    }

    @Test
    @DisplayName("CP31-43 y CP31-44 la ruta del personal administrativo usa los registros de la aplicación")
    void rutaUsaLosRegistros() throws Exception {
        SsoSimulado sso = new SsoSimulado();
        sso.registrar("adm", new UsuarioAutenticado("adm-01", "Administrativo", Rol.ADMINISTRATIVO));
        HttpServer servidor = ServidorInformes.iniciar(0, new InformeOcupacion(List::of), informe,
                new InformeCancelaciones(List::of), sso);
        try (HttpClient http = HttpClient.newHttpClient()) {
            String base = "http://127.0.0.1:" + servidor.getAddress().getPort()
                    + "/informes/esperas?desde=2027-01-10&hasta=2027-01-12";

            HttpResponse<String> csv = http.send(HttpRequest.newBuilder(URI.create(base + "&tipo=TAC&formato=csv"))
                    .header("Authorization", "Bearer adm").build(), HttpResponse.BodyHandlers.ofString());
            HttpResponse<String> texto = http.send(HttpRequest.newBuilder(URI.create(base))
                    .header("Authorization", "Bearer adm").build(), HttpResponse.BodyHandlers.ofString());

            assertEquals(200, csv.statusCode());
            assertTrue(csv.headers().firstValue("Content-Type").orElse("").startsWith("text/csv"));
            assertEquals("attachment; filename=\"tiempos-espera.csv\"",
                    csv.headers().firstValue("Content-Disposition").orElse(""));
            assertEquals("2027-01-10,2027-01-12,TAC,3,2,2.00,4", csv.body().lines().toList().get(1));
            assertEquals(200, texto.statusCode());
            assertEquals("solicitudes=4&conCita=3&medio=4.67&maximo=10", texto.body());
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    @DisplayName("CP31-45 sin registros el informe no tiene solicitudes")
    void sinRegistros() {
        FuenteEsperas vacia = new FuenteEsperasRegistros(new SolicitudPruebas(DNI::equals),
                new RegistroCitasEnMemoria());
        ResultadoEsperas r = new InformeTiemposEspera(vacia).generar(DESDE, HASTA, null);

        assertTrue(vacia.solicitudes().isEmpty());
        assertEquals(0, r.solicitudes());
        assertEquals(0, r.conCita());
        assertEquals(0.0, r.medioDias());
        assertEquals(0, r.maximoDias());
    }

    @Test
    @DisplayName("CP31-46 los dos registros son obligatorios")
    void registrosObligatorios() {
        RegistroCitasEnMemoria registro = new RegistroCitasEnMemoria();

        IllegalArgumentException sinSolicitudes = assertThrows(IllegalArgumentException.class,
                () -> new FuenteEsperasRegistros(null, registro));
        IllegalArgumentException sinCitas = assertThrows(IllegalArgumentException.class,
                () -> new FuenteEsperasRegistros(solicitudes, null));

        assertEquals("El registro de solicitudes es obligatorio", sinSolicitudes.getMessage());
        assertEquals("El registro de citas es obligatorio", sinCitas.getMessage());
    }
}
