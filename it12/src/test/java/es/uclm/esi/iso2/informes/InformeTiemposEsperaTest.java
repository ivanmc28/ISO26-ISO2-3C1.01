package es.uclm.esi.iso2.informes;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class InformeTiemposEsperaTest {
    private static LocalDate d(int dia) {
        return LocalDate.of(2026, 11, dia);
    }

    private final FuenteEsperas fuente = () -> List.of(
            new SolicitudEspera("1", "RM", d(2), d(6)),
            new SolicitudEspera("2", "RM", d(3), d(13)),
            new SolicitudEspera("3", "TAC", d(4), d(5)),
            new SolicitudEspera("4", "RM", d(5), null),
            new SolicitudEspera("5", "RM", d(25), d(26)));
    private final InformeTiemposEspera informe = new InformeTiemposEspera(fuente);

    @Test
    void medioYMaximoPorTipo() {
        ResultadoEsperas r = informe.generar(d(1), d(10), "rm");
        assertEquals(3, r.solicitudes());
        assertEquals(2, r.conCita());
        assertEquals(7.0, r.medioDias());
        assertEquals(10, r.maximoDias());
        assertEquals("rm", r.tipoPrueba());
    }

    @Test
    void todosLosTiposSiNoSeIndica() {
        assertEquals(4, informe.generar(d(1), d(10), null).solicitudes());
        assertNull(informe.generar(d(1), d(10), "  ").tipoPrueba());
    }

    @Test
    void periodoSinSolicitudesDaCeros() {
        ResultadoEsperas r = informe.generar(d(15), d(20), null);
        assertEquals(0, r.solicitudes());
        assertEquals(0.0, r.medioDias());
        assertEquals(0, r.maximoDias());
    }

    @Test
    void periodoInvalido() {
        assertThrows(IllegalArgumentException.class, () -> informe.generar(null, d(2), null));
        assertThrows(IllegalArgumentException.class, () -> informe.generar(d(2), null, null));
        assertThrows(IllegalArgumentException.class, () -> informe.generar(d(5), d(2), null));
        assertThrows(IllegalArgumentException.class, () -> new InformeTiemposEspera(null));
    }

    @Test
    void exportaCsv() {
        String csv = informe.exportarCsv(informe.generar(d(1), d(10), "RM"));
        assertEquals("desde,hasta,tipoPrueba,solicitudes,conCita,medioDias,maximoDias\n"
                + "2026-11-01,2026-11-10,RM,3,2,7.00,10" + System.lineSeparator(), csv);
        assertTrue(informe.exportarCsv(informe.generar(d(1), d(10), null)).contains(",TODOS,"));
        assertThrows(IllegalArgumentException.class, () -> informe.exportarCsv(null));
    }

    @Test
    void validaSolicitud() {
        assertThrows(IllegalArgumentException.class, () -> new SolicitudEspera(" ", "RM", d(1), null));
        assertThrows(IllegalArgumentException.class, () -> new SolicitudEspera("1", null, d(1), null));
        assertThrows(IllegalArgumentException.class, () -> new SolicitudEspera("1", "RM", null, null));
        assertThrows(IllegalArgumentException.class, () -> new SolicitudEspera("1", "RM", d(5), d(4)));
        assertEquals(-1, new SolicitudEspera("1", "RM", d(5), null).diasEspera());
    }
}
