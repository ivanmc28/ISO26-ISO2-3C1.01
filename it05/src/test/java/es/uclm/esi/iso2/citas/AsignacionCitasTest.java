package es.uclm.esi.iso2.citas;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.consulta.HuecosLibresSimulado;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.agendas.jornadas.JornadasEnMemoria;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import pacientes.Paciente;
import pacientes.RegistroPacientes;

import java.time.LocalDate;
import java.time.LocalTime;

class AsignacionCitasTest {

    private static final String DNI = "12345678Z";
    private static final LocalDate FECHA =
            LocalDate.of(2026, 12, 10);

    private final UsuarioAutenticado adm =
            new UsuarioAutenticado(
                    "a1", "Admision", Rol.ADMINISTRATIVO);

    private RegistroPacientes pacientes;
    private SolicitudPruebas solicitudes;
    private JornadasEnMemoria jornadas;
    private HuecosLibresSimulado huecos;
    private RegistroCitasEnMemoria registro;
    private AsignacionCitas asignador;

    @BeforeEach
    void preparar() {
        pacientes = new RegistroPacientes();

        pacientes.darDeAlta(
                new Paciente(DNI, "Ana", "Lopez", 30, "600000001"));

        solicitudes = new SolicitudPruebas(
                pacientes::puedePedirCitas);

        jornadas = new JornadasEnMemoria();

        jornadas.definir(adm, new Jornada(
                "m1", FECHA,
                LocalTime.of(8, 0),
                LocalTime.of(15, 0)));

        huecos = new HuecosLibresSimulado();
        registro = new RegistroCitasEnMemoria();

        asignador = new AsignacionCitas(
                pacientes, solicitudes, jornadas,
                huecos, registro);
    }

    private SolicitudPrueba nuevaSolicitud() {
        return solicitudes.solicitar(
                DNI,
                "Resonancia",
                "Dolor persistente",
                "Prueba necesaria",
                Prioridad.values()[0]);
    }

    private Hueco nuevoHueco(
            String id, int inicio, int fin) {

        Hueco hueco = new Hueco(
                id, "m1", FECHA,
                LocalTime.of(inicio, 0),
                LocalTime.of(fin, 0));

        huecos.agregar(hueco);
        return hueco;
    }

    @Test
    void asignaCitaAPacienteActivo() {
        SolicitudPrueba solicitud = nuevaSolicitud();
        Hueco hueco = nuevoHueco("h1", 10, 11);

        Cita cita = asignador.asignar(
                adm, solicitud.getId(), hueco);

        assertEquals(hueco, cita.hueco());

        assertEquals(EstadoSolicitud.CITADA,
                solicitudes.buscarPorId(
                        solicitud.getId()).getEstado());

        assertTrue(registro.buscar(
                solicitud.getId()).isPresent());

        assertEquals(1, registro.listar().size());
    }

    @Test
    void rechazaPacienteDeBajaSinModificarDatos() {
        SolicitudPrueba solicitud = nuevaSolicitud();
        Hueco hueco = nuevoHueco("h1", 10, 11);

        pacientes.darDeBaja(DNI);

        assertThrows(IllegalStateException.class, () ->
                asignador.asignar(
                        adm, solicitud.getId(), hueco));

        assertEquals(EstadoSolicitud.PENDIENTE,
                solicitudes.buscarPorId(
                        solicitud.getId()).getEstado());

        assertTrue(registro.listar().isEmpty());
    }

    @Test
    void impideAsignarElMismoHuecoDosVeces() {
        SolicitudPrueba primera = nuevaSolicitud();
        SolicitudPrueba segunda = nuevaSolicitud();
        Hueco hueco = nuevoHueco("h1", 10, 11);

        asignador.asignar(adm, primera.getId(), hueco);

        assertThrows(IllegalStateException.class, () ->
                asignador.asignar(
                        adm, segunda.getId(), hueco));

        assertEquals(EstadoSolicitud.PENDIENTE,
                solicitudes.buscarPorId(
                        segunda.getId()).getEstado());

        assertEquals(1, registro.listar().size());
    }

    @Test
    void rechazaHuecoFueraDeJornada() {
        SolicitudPrueba solicitud = nuevaSolicitud();
        Hueco hueco = nuevoHueco("h1", 14, 16);

        assertThrows(IllegalArgumentException.class, () ->
                asignador.asignar(
                        adm, solicitud.getId(), hueco));

        assertEquals(EstadoSolicitud.PENDIENTE,
                solicitudes.buscarPorId(
                        solicitud.getId()).getEstado());

        assertTrue(registro.listar().isEmpty());
    }

    @Test
    void impideAsignacionPorUnMedico() {
        UsuarioAutenticado medico =
                new UsuarioAutenticado(
                        "m1", "Doctor", Rol.MEDICO);

        SolicitudPrueba solicitud = nuevaSolicitud();
        Hueco hueco = nuevoHueco("h1", 10, 11);

        assertThrows(AccesoDenegadoException.class, () ->
                asignador.asignar(
                        medico, solicitud.getId(), hueco));

        assertEquals(EstadoSolicitud.PENDIENTE,
                solicitudes.buscarPorId(
                        solicitud.getId()).getEstado());

        assertTrue(registro.listar().isEmpty());
    }
}