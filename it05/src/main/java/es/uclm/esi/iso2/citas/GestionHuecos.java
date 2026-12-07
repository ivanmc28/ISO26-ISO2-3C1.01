package es.uclm.esi.iso2.citas;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.comun.Permisos;
import es.uclm.esi.iso2.agendas.consulta.HuecosLibres;
import es.uclm.esi.iso2.agendas.jornadas.ServicioJornadas;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import java.time.LocalDate;
import es.uclm.esi.iso2.agendas.consulta.ConsultaAgendasImpl;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class GestionHuecos implements HuecosLibres {
    private record Entrada(Hueco hueco, String tipo) {}

    private final Map<String, Entrada> entradas = new HashMap<>();
    private final Set<Hueco> bloqueados = new HashSet<>();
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
            comprobarJornada(usuario, hueco);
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
            comprobarJornada(usuario, hueco);
            if (!huecosLibres(hueco.idMedico(), hueco.fecha()).contains(hueco)) {
                throw new IllegalStateException("El hueco no está libre");
            }
            bloqueados.add(hueco);
        }
    }

    public void liberar(UsuarioAutenticado usuario, Hueco hueco) {
        Permisos.exigir(usuario, Rol.ADMINISTRATIVO);
        synchronized (citas) {
            if (!bloqueados.remove(hueco)) {
                throw new IllegalStateException("El hueco no estaba bloqueado");
            }
        }
    }

    private void comprobarJornada(UsuarioAutenticado usuario, Hueco hueco) {
        var jornada = jornadas.consultar(usuario, hueco.idMedico(), hueco.fecha())
                .orElseThrow(() -> new IllegalStateException("Jornada inexistente"));
        if (!ValidadorHuecos.dentroDeJornada(hueco, jornada)) {
            throw new IllegalArgumentException("Hueco fuera de la jornada");
        }
    }

    private boolean ocupado(Hueco hueco) {
        return citas.listar().stream().map(Cita::hueco).anyMatch(
                h -> h.id().equals(hueco.id()) || ValidadorHuecos.seSolapan(h, hueco));
    }

    private List<Hueco> catalogo(String medico, LocalDate fecha) {
        var resultado = new ArrayList<>(origen.huecosLibres(medico, fecha));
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
            return catalogo(medico, fecha).stream().filter(h -> !bloqueado(h)).toList();
        }
    }

    private boolean bloqueado(Hueco hueco) {
        return bloqueados.stream().anyMatch(otro -> ValidadorHuecos.seSolapan(hueco, otro));
    }

    void comprobarTipo(Hueco hueco, String tipo) {
        synchronized (citas) {
            Entrada entrada = entradas.get(hueco.id());
            if (entrada != null && entrada.hueco().equals(hueco) && !entrada.tipo().equals(tipo)) {
                throw new IllegalArgumentException("El hueco es para otro tipo de prueba");
            }
        }
    }

    @Override
    public List<Hueco> huecosLibresPorTipo(String tipo, LocalDate fecha) {
        synchronized (citas) {
            return entradas.values().stream().filter(e -> e.tipo().equals(tipo))
                    .map(Entrada::hueco).filter(h -> h.fecha().equals(fecha))
                    .filter(h -> !bloqueado(h) && !ocupado(h))
                    .toList();
        }
    }

    public List<Hueco> consultarPorTipo(UsuarioAutenticado usuario, String tipo, LocalDate fecha) {
        return new ConsultaAgendasImpl(jornadas, this).consultarDisponiblesPorTipo(usuario, tipo, fecha);
    }
}
