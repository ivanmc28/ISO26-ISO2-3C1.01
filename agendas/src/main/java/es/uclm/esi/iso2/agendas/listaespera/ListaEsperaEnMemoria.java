package es.uclm.esi.iso2.agendas.listaespera;

import es.uclm.esi.iso2.agendas.comun.Permisos;
import es.uclm.esi.iso2.integracion.admision.ServicioAdmision;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class ListaEsperaEnMemoria implements ServicioListaEspera {
    private final ServicioAdmision admision;
    private final List<EntradaEspera> entradas = new ArrayList<>();

    public ListaEsperaEnMemoria(ServicioAdmision admision) {
        this.admision = Objects.requireNonNull(admision, "admision");
    }

    private boolean existe(String idPaciente, String idPrueba) {
        return entradas.stream()
                .anyMatch(e -> e.idPaciente().equals(idPaciente) && e.idPrueba().equals(idPrueba));
    }

    @Override
    public synchronized void anadir(UsuarioAutenticado solicitante, EntradaEspera entrada) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        if (entrada == null) {
            throw new IllegalArgumentException("Entrada nula");
        }
        if (admision.buscar(solicitante, entrada.idPaciente()).isEmpty()) {
            throw new IllegalArgumentException("Paciente no registrado");
        }
        if (existe(entrada.idPaciente(), entrada.idPrueba())) {
            throw new IllegalStateException("El paciente ya está en la lista de espera de esa prueba");
        }
        entradas.add(entrada);
    }

    @Override
    public synchronized boolean retirar(UsuarioAutenticado solicitante, String idPaciente, String idPrueba) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        if (idPaciente == null || idPaciente.isBlank() || idPrueba == null || idPrueba.isBlank()) {
            throw new IllegalArgumentException("Identificadores vacíos");
        }
        return entradas.removeIf(e -> e.idPaciente().equals(idPaciente) && e.idPrueba().equals(idPrueba));
    }

    @Override
    public synchronized List<EntradaEspera> listar(UsuarioAutenticado solicitante) {
        Permisos.exigir(solicitante, Rol.ADMINISTRATIVO);
        return entradas.stream()
                .sorted(Comparator.comparing(EntradaEspera::prioridad)
                        .thenComparing(EntradaEspera::fechaSolicitud)
                        .thenComparing(EntradaEspera::idPaciente)
                        .thenComparing(EntradaEspera::idPrueba))
                .toList();
    }
}