package es.uclm.esi.iso2.agendas.consulta;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class HuecosLibresSimulado implements HuecosLibres {
    private final List<Hueco> huecos = new ArrayList<>();

    public void agregar(Hueco hueco) {
        huecos.add(Objects.requireNonNull(hueco, "hueco"));
    }

    @Override
    public List<Hueco> huecosLibres(String idMedico, LocalDate fecha) {
        return huecos.stream()
                .filter(h -> h.idMedico().equals(idMedico) && h.fecha().equals(fecha))
                .toList();
    }
}