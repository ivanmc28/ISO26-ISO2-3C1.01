package es.uclm.esi.iso2.citas;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.consulta.HuecosLibresSimulado;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.agendas.jornadas.JornadasEnMemoria;
import es.uclm.esi.iso2.agendas.listaespera.EntradaEspera;
import es.uclm.esi.iso2.agendas.listaespera.ListaEsperaEnMemoria;
import es.uclm.esi.iso2.integracion.admision.AdmisionSimulada;
import es.uclm.esi.iso2.integracion.admision.DatosPaciente;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import pacientes.Paciente;
import pacientes.RegistroPacientes;

import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class ServiciosCitasListaEsperaTest {

    @Test
    void asignacionNormalRetiraSoloLaEntradaCorrespondiente() {
        var usuario = new UsuarioAutenticado(
                "a1", "Admision", Rol.ADMINISTRATIVO);

        var pacientes = new RegistroPacientes();
        pacientes.darDeAlta(new Paciente(
                "12345678Z", "Ana", "Lopez", 30, "600000001"));

        var solicitudes = new SolicitudPruebas(
                pacientes::puedePedirCitas);

        var solicitud = solicitudes.solicitar(
                "12345678Z", "Resonancia",
                "Indicacion", "Justificacion",
                es.uclm.esi.iso2.solicitudes.Prioridad.values()[0]);

        var admision = new AdmisionSimulada();
        admision.registrar(usuario, new DatosPaciente(
                "p1", "Ana", "12345678Z"));

        var lista = new ListaEsperaEnMemoria(admision) {
            @Override
            public synchronized boolean retirar(UsuarioAutenticado solicitante, String paciente, String prueba) {
                return fail("La asignación debe usar la retirada coordinada");
            }
        };
        var fecha = LocalDate.of(2026, 12, 10);

        lista.anadir(usuario, new EntradaEspera(
                "p1", "Resonancia",
                es.uclm.esi.iso2.agendas.listaespera.Prioridad.URGENTE,
                fecha));

        lista.anadir(usuario, new EntradaEspera(
                "p1", "TAC",
                es.uclm.esi.iso2.agendas.listaespera.Prioridad.ORDINARIO,
                fecha));

        var jornadas = new JornadasEnMemoria();
        jornadas.definir(usuario, new Jornada(
                "m1", fecha,
                LocalTime.of(8, 0), LocalTime.of(15, 0)));

        var huecos = new HuecosLibresSimulado();
        var hueco = new Hueco(
                "h1", "m1", fecha,
                LocalTime.of(10, 0), LocalTime.of(11, 0));
        huecos.agregar(hueco);

        var servicios = ServiciosCitas.conListaEspera(
                pacientes, solicitudes, jornadas,
                huecos, admision, lista);

        assertThrows(IllegalStateException.class, () ->
                servicios.asignacion().asignar(
                        usuario, solicitud.getId(), hueco));

        assertEquals(EstadoSolicitud.PENDIENTE,
                solicitudes.buscarPorId(solicitud.getId()).getEstado());

        assertEquals(2, lista.listar(usuario).size());
        assertTrue(servicios.registro().listar().isEmpty());
        servicios.vinculosEspera().vincular(
                usuario, solicitud.getId(), "p1", "Resonancia");

        var huecoInexistente = new Hueco("inexistente", "m1", fecha,
                LocalTime.of(11, 0), LocalTime.of(12, 0));
        assertThrows(IllegalStateException.class, () -> servicios.asignacion().asignar(
                usuario, solicitud.getId(), huecoInexistente));
        assertTrue(servicios.registro().listar().isEmpty());
        assertEquals(2, lista.listar(usuario).size());
        assertTrue(servicios.vinculosEspera().buscar(solicitud.getId()).isPresent());
        assertEquals(EstadoSolicitud.PENDIENTE, solicitudes.buscarPorId(solicitud.getId()).getEstado());

        servicios.cambiarPrioridad(usuario, solicitud.getId(),
                es.uclm.esi.iso2.solicitudes.Prioridad.PREFERENTE);
        servicios.asignacion().asignar(usuario, solicitud.getId(), hueco);

        assertEquals(EstadoSolicitud.CITADA,
                solicitudes.buscarPorId(solicitud.getId()).getEstado());

        assertEquals(1, servicios.registro().listar().size());

        assertEquals(1, lista.listar(usuario).size());
        assertEquals("TAC", lista.listar(usuario).get(0).idPrueba());
        assertEquals(usuario.id(), solicitudes.historialPrioridad(usuario, solicitud.getId()).getFirst().idUsuario());

        assertTrue(servicios.vinculosEspera()
                .buscar(solicitud.getId()).isEmpty());

        assertTrue(servicios.consulta()
                .consultarDisponibles(usuario, "m1", fecha).isEmpty());
    }

    // CP99-04: regresion del issue #99 con dos solicitudes y dos entradas del mismo paciente.
    @Test
    void vinculoCruzadoNoRetiraLaEntradaDeOtraSolicitud() {
        var usuario = new UsuarioAutenticado(
                "a1", "Admision", Rol.ADMINISTRATIVO);

        var pacientes = new RegistroPacientes();
        pacientes.darDeAlta(new Paciente(
                "12345678Z", "Ana", "Lopez", 30, "600000001"));

        var solicitudes = new SolicitudPruebas(
                pacientes::puedePedirCitas);
        var prioridad = es.uclm.esi.iso2.solicitudes.Prioridad.values()[0];
        var solicitudA = solicitudes.solicitar(
                "12345678Z", "Resonancia", "Indicacion", "Justificacion", prioridad);
        var solicitudB = solicitudes.solicitar(
                "12345678Z", "TAC", "Indicacion", "Justificacion", prioridad);

        var admision = new AdmisionSimulada();
        admision.registrar(usuario, new DatosPaciente(
                "p1", "Ana", "12345678Z"));

        // Misma instancia para la gestion de CU27 y para la composicion de CU23.
        var lista = new ListaEsperaEnMemoria(admision);
        var fecha = LocalDate.of(2026, 12, 10);
        lista.anadir(usuario, new EntradaEspera(
                "p1", "Resonancia",
                es.uclm.esi.iso2.agendas.listaespera.Prioridad.URGENTE, fecha));
        lista.anadir(usuario, new EntradaEspera(
                "p1", "TAC",
                es.uclm.esi.iso2.agendas.listaespera.Prioridad.ORDINARIO, fecha));

        var jornadas = new JornadasEnMemoria();
        jornadas.definir(usuario, new Jornada(
                "m1", fecha, LocalTime.of(8, 0), LocalTime.of(15, 0)));
        var huecos = new HuecosLibresSimulado();
        var hueco = new Hueco(
                "h1", "m1", fecha, LocalTime.of(10, 0), LocalTime.of(11, 0));
        huecos.agregar(hueco);

        var servicios = ServiciosCitas.conListaEspera(
                pacientes, solicitudes, jornadas, huecos, admision, lista);
        var vinculos = servicios.vinculosEspera();

        assertThrows(IllegalArgumentException.class, () ->
                vinculos.vincular(usuario, solicitudA.getId(), "p1", "TAC"));

        assertTrue(vinculos.buscar(solicitudA.getId()).isEmpty());
        assertEquals(EstadoSolicitud.PENDIENTE,
                solicitudes.buscarPorId(solicitudA.getId()).getEstado());
        assertEquals(EstadoSolicitud.PENDIENTE,
                solicitudes.buscarPorId(solicitudB.getId()).getEstado());
        assertEquals(java.util.List.of(hueco),
                servicios.consulta().consultarDisponibles(usuario, "m1", fecha));
        assertTrue(servicios.registro().listar().isEmpty());
        assertEquals(2, lista.listar(usuario).size());

        vinculos.vincular(usuario, solicitudA.getId(), "p1", "Resonancia");
        servicios.asignacion().asignar(usuario, solicitudA.getId(), hueco);

        assertEquals(EstadoSolicitud.CITADA,
                solicitudes.buscarPorId(solicitudA.getId()).getEstado());
        assertEquals(EstadoSolicitud.PENDIENTE,
                solicitudes.buscarPorId(solicitudB.getId()).getEstado());
        assertEquals(1, lista.listar(usuario).size());
        assertEquals("TAC", lista.listar(usuario).get(0).idPrueba());
        assertTrue(vinculos.buscar(solicitudA.getId()).isEmpty());

        // B conserva su entrada y puede vincularse con ella.
        assertEquals("TAC", vinculos.vincular(
                usuario, solicitudB.getId(), "p1", "TAC").idPrueba());
    }
}
