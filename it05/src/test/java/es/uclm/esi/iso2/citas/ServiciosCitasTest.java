package es.uclm.esi.iso2.citas;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.consulta.HuecosLibresSimulado;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.agendas.jornadas.JornadasEnMemoria;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.*;
import pacientes.Paciente;
import pacientes.RegistroPacientes;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class ServiciosCitasTest {

    @Test
    void asignacionYConsultaCompartenRegistro() {
        var adm = new UsuarioAutenticado(
                "a1", "Admision", Rol.ADMINISTRATIVO);

        var pacientes = new RegistroPacientes();
        pacientes.darDeAlta(new Paciente(
                "12345678Z", "Ana", "Lopez", 30, "600000001"));

        var solicitudes = new SolicitudPruebas(
                pacientes::puedePedirCitas);

        var solicitud = solicitudes.solicitar(
                "12345678Z", "Resonancia",
                "Indicacion", "Justificacion",
                Prioridad.values()[0]);

        var fecha = LocalDate.of(2026, 12, 10);

        var jornadas = new JornadasEnMemoria();
        jornadas.definir(adm, new Jornada(
                "m1", fecha,
                LocalTime.of(8, 0), LocalTime.of(15, 0)));

        var huecos = new HuecosLibresSimulado();

        var primero = new Hueco(
                "h1", "m1", fecha,
                LocalTime.of(10, 0), LocalTime.of(11, 0));

        var segundo = new Hueco(
                "h2", "m1", fecha,
                LocalTime.of(11, 0), LocalTime.of(12, 0));

        huecos.agregar(primero);
        huecos.agregar(segundo);

        var servicios = new ServiciosCitas(
                pacientes, solicitudes, jornadas, huecos);

        assertEquals(
                List.of(primero, segundo),
                servicios.consulta()
                        .consultarDisponibles(adm, "m1", fecha));

        servicios.asignacion().asignar(
                adm, solicitud.getId(), primero);

        assertEquals(
                List.of(segundo),
                servicios.consulta()
                        .consultarDisponibles(adm, "m1", fecha));

        assertEquals(EstadoSolicitud.CITADA,
                solicitudes.buscarPorId(
                        solicitud.getId()).getEstado());

        assertEquals(1, servicios.registro().listar().size());
    }
}