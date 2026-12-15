package es.uclm.esi.iso2.agendas.listaespera;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EntradaEsperaTest {
    private static final LocalDate DIA = LocalDate.of(2026, 12, 1);

    @Test
    void entradaValida() {
        assertEquals(Prioridad.URGENTE, new EntradaEspera("p1", "t1", Prioridad.URGENTE, DIA).prioridad());
    }

    @Test
    void noAdmiteNulos() {
        assertThrows(NullPointerException.class, () -> new EntradaEspera(null, "t1", Prioridad.URGENTE, DIA));
        assertThrows(NullPointerException.class, () -> new EntradaEspera("p1", null, Prioridad.URGENTE, DIA));
        assertThrows(NullPointerException.class, () -> new EntradaEspera("p1", "t1", null, DIA));
        assertThrows(NullPointerException.class, () -> new EntradaEspera("p1", "t1", Prioridad.URGENTE, null));
    }

    @ParameterizedTest(name = "CP86-15 solicitud 2026-12-01, consulta {0}: {1} días")
    @CsvSource({
        "2026-12-01, 0",
        "2026-12-02, 1",
        "2026-12-31, 30",
        "2027-01-05, 35"
    })
    void cp86_15DiasDeEspera(LocalDate consulta, long dias) {
        EntradaEspera entrada = new EntradaEspera("p1", "t1", Prioridad.ORDINARIO, DIA);

        assertEquals(dias, entrada.diasEspera(consulta));
    }

    @Test
    void cp86_16FechaDeConsultaAnteriorONula() {
        EntradaEspera entrada = new EntradaEspera("p1", "t1", Prioridad.ORDINARIO, DIA);

        assertThrows(IllegalArgumentException.class, () -> entrada.diasEspera(DIA.minusDays(1)));
        assertThrows(IllegalArgumentException.class, () -> entrada.diasEspera(null));
    }

    @Test
    void cp86_16EntradaConEsperaNoAdmiteDiasNegativosNiEntradaNula() {
        EntradaEspera entrada = new EntradaEspera("p1", "t1", Prioridad.ORDINARIO, DIA);

        assertThrows(IllegalArgumentException.class, () -> new EntradaConEspera(entrada, -1));
        assertThrows(NullPointerException.class, () -> new EntradaConEspera(null, 0));
    }
}
