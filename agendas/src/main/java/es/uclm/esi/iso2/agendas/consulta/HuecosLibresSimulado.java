package es.uclm.esi.iso2.agendas.consulta;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class HuecosLibresSimulado implements HuecosLibres {
    private final List<Hueco> huecos = new ArrayList<>();
    private final Map<Hueco, String> tipos = new HashMap<>();

    public void agregar(Hueco hueco) {
        huecos.add(Objects.requireNonNull(hueco, "hueco"));
    }

    /** Registra un hueco reservado para un tipo de prueba (CU14). */
    public void agregar(Hueco hueco, String tipoPrueba) {
        Objects.requireNonNull(hueco, "hueco");
        if (tipoPrueba == null || tipoPrueba.isBlank()) {
            throw new IllegalArgumentException("Tipo de prueba obligatorio");
        }
        huecos.add(hueco);
        tipos.put(hueco, tipoPrueba.strip());
    }

    @Override
    public List<Hueco> huecosLibres(String idMedico, LocalDate fecha) {
        return huecos.stream()
                .filter(h -> h.idMedico().equals(idMedico) && h.fecha().equals(fecha))
                .toList();
    }

    @Override
    public List<Hueco> huecosLibresPorTipo(String tipoPrueba, LocalDate fecha) {
        return huecos.stream()
                .filter(h -> h.fecha().equals(fecha) && Objects.equals(tipos.get(h), tipoPrueba))
                .toList();
    }
}
