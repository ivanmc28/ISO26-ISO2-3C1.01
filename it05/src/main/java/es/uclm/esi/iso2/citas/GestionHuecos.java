package es.uclm.esi.iso2.citas;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.comun.Permisos;
import es.uclm.esi.iso2.agendas.consulta.HuecosLibres;
import es.uclm.esi.iso2.agendas.jornadas.ServicioJornadas;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class GestionHuecos implements HuecosLibres {
    private record Entrada(Hueco hueco, String tipo) {}

    private final Map<String, Entrada> entradas = new HashMap<>();
    private final Set<String> bloqueados = new HashSet<>();
    private final ServicioJornadas jornadas;
    private final RegistroCitasEnMemoria citas;
    private final HuecosLibres origen;

    GestionHuecos(ServicioJornadas jornadas, RegistroCitasEnMemoria citas, HuecosLibres origen) {
        this.jornadas = jornadas;
        this.citas = citas;
        this.origen = origen;
    }

    public void crear(UsuarioAutenticado usuario, Hueco hueco, String tipo) {
        Permisos.exigir(usuario, Rol.ADMINISTRATIVO);
        if (tipo == null || tipo.isBlank()) {
            throw new IllegalArgumentException("Tipo de prueba obligatorio");
        }
        synchronized (citas) {
            var jornada = jornadas.consultar(usuario, hueco.idMedico(), hueco.fecha())
                    .orElseThrow(() -> new IllegalStateException("Jornada inexistente"));
            if (!ValidadorHuecos.dentroDeJornada(hueco, jornada)) {
                throw new IllegalArgumentException("Hueco fuera de la jornada");
            }
            if (origen.huecosLibres(hueco.idMedico(), hueco.fecha()).stream()
                    .anyMatch(h -> h.id().equals(hueco.id()))
                    || entradas.putIfAbsent(hueco.id(), new Entrada(hueco, tipo.strip())) != null) {
                throw new IllegalStateException("Identificador de hueco duplicado");
            }
        }
    }

    public void bloquear(UsuarioAutenticado usuario, Hueco hueco) {
        Permisos.exigir(usuario, Rol.ADMINISTRATIVO);
        synchronized (citas) {
            if (!huecosLibres(hueco.idMedico(), hueco.fecha()).contains(hueco)) {
                throw new IllegalStateException("El hueco no está libre");
            }
            bloqueados.add(hueco.id());
        }
    }

    public void liberar(UsuarioAutenticado usuario, Hueco hueco) {
        Permisos.exigir(usuario, Rol.ADMINISTRATIVO);
        synchronized (citas) {
            if (!catalogo(hueco.idMedico(), hueco.fecha()).contains(hueco)
                    || !bloqueados.remove(hueco.id())) {
                throw new IllegalStateException("El hueco no estaba bloqueado");
            }
        }
    }

    private boolean ocupado(Hueco hueco) {
        return citas.listar().stream().map(Cita::hueco).anyMatch(
                h -> h.id().equals(hueco.id()) || ValidadorHuecos.seSolapan(h, hueco));
    }

    private List<Hueco> catalogo(String medico, LocalDate fecha) {
        var resultado = new java.util.ArrayList<>(origen.huecosLibres(medico, fecha));
        entradas.values().stream().map(Entrada::hueco)
                .filter(h -> h.idMedico().equals(medico) && h.fecha().equals(fecha))
                .forEach(resultado::add);
        return resultado;
    }

    @Override
    public List<Hueco> huecosLibres(String medico, LocalDate fecha) {
        synchronized (citas) {
            return sinBloqueos(medico, fecha).stream().filter(h -> !ocupado(h)).toList();
        }
    }

    List<Hueco> sinBloqueos(String medico, LocalDate fecha) {
        synchronized (citas) {
            var todos = catalogo(medico, fecha);
            var bloqueos = todos.stream().filter(h -> bloqueados.contains(h.id())).toList();
            return todos.stream().filter(h -> bloqueos.stream().noneMatch(
                    otro -> ValidadorHuecos.seSolapan(h, otro))).toList();
        }
    }

    public List<Hueco> consultarPorTipo(UsuarioAutenticado usuario, String tipo, LocalDate fecha) {
        Permisos.exigir(usuario, Rol.ADMINISTRATIVO, Rol.MEDICO);
        synchronized (citas) {
            return entradas.values().stream().filter(e -> e.tipo().equals(tipo))
                    .map(Entrada::hueco).filter(h -> h.fecha().equals(fecha))
                    .filter(h -> jornadas.consultar(usuario, h.idMedico(), fecha)
                            .filter(j -> ValidadorHuecos.dentroDeJornada(h, j)).isPresent())
                    .filter(h -> huecosLibres(h.idMedico(), fecha).contains(h))
                    .sorted(Comparator.comparing(Hueco::inicio).thenComparing(Hueco::id)).toList();
        }
    }
}
