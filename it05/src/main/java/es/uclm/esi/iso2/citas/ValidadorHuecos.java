package es.uclm.esi.iso2.citas;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import java.util.Objects;

public final class ValidadorHuecos {

    private ValidadorHuecos() {
    }

    public static boolean dentroDeJornada(Hueco hueco, Jornada jornada) {
        Objects.requireNonNull(hueco);
        Objects.requireNonNull(jornada);

        return hueco.idMedico().equals(jornada.idMedico())
                && hueco.fecha().equals(jornada.fecha())
                && !hueco.inicio().isBefore(jornada.inicio())
                && !hueco.fin().isAfter(jornada.fin());
    }

    public static boolean seSolapan(Hueco primero, Hueco segundo) {
        Objects.requireNonNull(primero);
        Objects.requireNonNull(segundo);

        return primero.idMedico().equals(segundo.idMedico())
                && primero.fecha().equals(segundo.fecha())
                && primero.inicio().isBefore(segundo.fin())
                && segundo.inicio().isBefore(primero.fin());
    }
}