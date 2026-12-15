package es.uclm.esi.iso2.citas;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.consulta.HuecosLibres;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public class HuecosLibresConCitas implements HuecosLibres {

    private final HuecosLibres origen;
    private final RegistroCitasEnMemoria registro;

    public HuecosLibresConCitas(
            HuecosLibres origen,
            RegistroCitasEnMemoria registro) {

        this.origen = Objects.requireNonNull(origen);
        this.registro = Objects.requireNonNull(registro);
    }

    @Override
    public List<Hueco> huecosLibres(
            String idMedico, LocalDate fecha) {

        List<Cita> citas = registro.listar();

        return origen.huecosLibres(idMedico, fecha)
                .stream()
                .filter(hueco -> citas.stream().noneMatch(cita ->
                        cita.hueco().id().equals(hueco.id())
                        || ValidadorHuecos.seSolapan(
                                cita.hueco(), hueco)))
                .toList();
    }
}