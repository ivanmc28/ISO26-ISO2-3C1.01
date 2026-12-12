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

    @Test
    void reprogramacionAtomicaConAviso() {
        var servicios = new ServiciosCitas(pacientes, solicitudes, jornadas, huecos);
        long id = nuevaSolicitud().getId();
        var original = nuevoHueco("h1", 8, 9);
        var destino = nuevoHueco("h2", 14, 15);
        var ocupado = nuevoHueco("h3", 10, 12);
        var solapado = nuevoHueco("h4", 11, 13);
        var fuera = nuevoHueco("h5", 14, 16);
        var cita = servicios.asignacion().asignar(adm, id, original);
        servicios.asignacion().asignar(adm, nuevaSolicitud().getId(), ocupado);
        assertThrows(IllegalStateException.class, () -> servicios.reprogramar(adm, id, solapado));
        assertThrows(IllegalArgumentException.class, () -> servicios.reprogramar(adm, id, fuera));
        assertThrows(AccesoDenegadoException.class, () -> servicios.reprogramar(
                new UsuarioAutenticado("m1", "Doctor", Rol.MEDICO), id, destino));
        assertEquals(cita, servicios.registro().buscar(id).orElseThrow());
        assertTrue(servicios.registro().avisosDe(DNI).isEmpty());
        servicios.reprogramar(adm, id, destino);
        assertEquals(destino, servicios.registro().buscar(id).orElseThrow().hueco());
        assertEquals(java.util.List.of(original), servicios.consulta().consultarDisponibles(adm, "m1", FECHA));
        assertEquals(java.util.List.of(new RegistroCitasEnMemoria.AvisoCambio(id, original, destino)),
                servicios.registro().avisosDe(DNI));
    }

    @Test
    void reprogramaAOtraFechaSoloSiElDestinoExisteYEstaLibre() {
        var servicios = new ServiciosCitas(pacientes, solicitudes, jornadas, huecos);
        long id = nuevaSolicitud().getId();
        var original = nuevoHueco("h1", 10, 11);
        Cita cita = servicios.asignacion().asignar(adm, id, original);
        var diaSiguiente = FECHA.plusDays(1);
        var destino = new Hueco("h2", "m1", diaSiguiente, LocalTime.of(10, 0), LocalTime.of(11, 0));

        assertThrows(IllegalStateException.class, () -> servicios.reprogramar(adm, id, original));
        assertThrows(IllegalStateException.class, () -> servicios.reprogramar(adm, id, destino));
        jornadas.definir(adm, new Jornada("m1", diaSiguiente, LocalTime.of(8, 0), LocalTime.of(15, 0)));
        assertThrows(IllegalStateException.class, () -> servicios.reprogramar(adm, id, destino));
        assertEquals(cita, servicios.registro().buscar(id).orElseThrow());
        assertTrue(servicios.registro().avisosDe(DNI).isEmpty());

        huecos.agregar(destino);
        var nueva = servicios.reprogramar(adm, id, destino);
        assertSame(cita.solicitud(), nueva.solicitud());
        assertSame(cita.solicitud(), solicitudes.buscarPorId(id));
        assertEquals(java.util.List.of(original), servicios.consulta().consultarDisponibles(adm, "m1", FECHA));
        assertTrue(servicios.consulta().consultarDisponibles(adm, "m1", diaSiguiente).isEmpty());
        assertEquals(java.util.List.of(new RegistroCitasEnMemoria.AvisoCambio(id, original, destino)),
                servicios.registro().avisosDe(DNI));
        assertTrue(servicios.registro().avisosDe("87654321X").isEmpty());
    }

    @Test
    void cancelarDevuelveLaSolicitudAPendienteYConservaElMotivo() {
        var servicios = new ServiciosCitas(pacientes, solicitudes, jornadas, huecos);
        long id = nuevaSolicitud().getId();
        var hueco = nuevoHueco("h1", 10, 11);
        var cita = servicios.asignacion().asignar(adm, id, hueco);
        assertThrows(IllegalArgumentException.class, () -> servicios.cancelar(adm, id, " "));
        assertThrows(AccesoDenegadoException.class, () -> servicios.cancelar(
                new UsuarioAutenticado("m1", "Doctor", Rol.MEDICO), id, "Viaje"));
        assertEquals(cita, servicios.registro().buscar(id).orElseThrow());
        servicios.cancelar(adm, id, " Viaje ");
        assertThrows(IllegalStateException.class, () -> servicios.cancelar(adm, id, "Duplicada"));
        var pendiente = solicitudes.buscarPorId(id);
        assertEquals(EstadoSolicitud.PENDIENTE, pendiente.getEstado());
        assertEquals(cita.solicitud().getDniPaciente(), pendiente.getDniPaciente());
        assertEquals(cita.solicitud().getTipoPrueba(), pendiente.getTipoPrueba());
        assertEquals(cita.solicitud().getPrioridad(), pendiente.getPrioridad());
        assertEquals(cita.solicitud().getFecha(), pendiente.getFecha());
        assertTrue(servicios.registro().buscar(id).isEmpty());
        assertEquals(java.util.List.of(hueco), servicios.consulta().consultarDisponibles(adm, "m1", FECHA));
        assertEquals(java.util.List.of(new RegistroCitasEnMemoria.Cancelacion(cita, "Viaje")),
                servicios.registro().cancelaciones());
        var reasignada = servicios.asignacion().asignar(adm, id, hueco);
        servicios.cancelar(adm, id, "Enfermedad");
        assertEquals(java.util.List.of(new RegistroCitasEnMemoria.Cancelacion(cita, "Viaje"),
                new RegistroCitasEnMemoria.Cancelacion(reasignada, "Enfermedad")),
                servicios.registro().cancelaciones());
    }

    @Test
    void cancelarConsultaElEstadoVigenteAntesDeLiberarElHueco() {
        var servicios = new ServiciosCitas(pacientes, solicitudes, jornadas, huecos);
        long id = nuevaSolicitud().getId();
        var hueco = nuevoHueco("h1", 10, 11);
        var cita = servicios.asignacion().asignar(adm, id, hueco);
        var pendiente = solicitudes.devolverAPendiente(id);

        assertThrows(IllegalStateException.class, () -> servicios.cancelar(adm, id, "Viaje"));
        assertSame(pendiente, solicitudes.buscarPorId(id));
        assertSame(cita, servicios.registro().buscar(id).orElseThrow());
        assertTrue(servicios.consulta().consultarDisponibles(adm, "m1", FECHA).isEmpty());
        assertTrue(servicios.registro().cancelaciones().isEmpty());
    }

    @Test
    void cu14ComparteLaDisponibilidadDeTodaLaGestion() {
        var servicios = new ServiciosCitas(pacientes, solicitudes, jornadas, huecos);
        var gestion = servicios.gestionHuecos();
        var primero = new Hueco("h1", "m1", FECHA, LocalTime.of(8, 0), LocalTime.of(9, 0));
        var segundo = new Hueco("h2", "m1", FECHA, LocalTime.of(14, 0), LocalTime.of(15, 0));
        var fuera = new Hueco("h3", "m1", FECHA, LocalTime.of(15, 0), LocalTime.of(16, 0));
        assertThrows(IllegalArgumentException.class, () -> gestion.crear(adm, fuera, "Eco"));
        assertThrows(AccesoDenegadoException.class, () -> gestion.crear(
                new UsuarioAutenticado("m1", "Doctor", Rol.MEDICO), primero, "Eco"));
        gestion.crear(adm, primero, "Resonancia");
        gestion.crear(adm, segundo, "Resonancia");
        assertThrows(IllegalStateException.class, () -> gestion.crear(adm, primero, "Eco"));
        assertTrue(gestion.consultarPorTipo(adm, "Eco", FECHA).isEmpty());
        assertTrue(gestion.consultarPorTipo(adm, "Resonancia", FECHA.plusDays(1)).isEmpty());
        long id = nuevaSolicitud().getId();
        servicios.asignacion().asignar(adm, id, primero);
        assertThrows(IllegalStateException.class, () -> gestion.bloquear(adm, primero));
        assertEquals(java.util.List.of(segundo), servicios.consulta().consultarDisponibles(adm, "m1", FECHA));
        gestion.bloquear(adm, segundo);
        assertThrows(IllegalStateException.class, () -> servicios.reprogramar(adm, id, segundo));
        assertTrue(gestion.consultarPorTipo(adm, "Resonancia", FECHA).isEmpty());
        gestion.liberar(adm, segundo);
        servicios.reprogramar(adm, id, segundo);
        assertEquals(java.util.List.of(primero),
                servicios.consulta().consultarDisponiblesPorTipo(adm, "Resonancia", FECHA));
        servicios.cancelar(adm, id, "Viaje");
        assertEquals(java.util.List.of(primero, segundo), servicios.consulta().consultarDisponibles(adm, "m1", FECHA));
        assertEquals(java.util.List.of(primero, segundo),
                servicios.consulta().consultarDisponiblesPorTipo(adm, "Resonancia", FECHA));
    }

    @Test
    void cu14FiltraPorTipoYJornadaYSoloPermiteCitarEnElTipoCorrecto() {
        var servicios = new ServiciosCitas(pacientes, solicitudes, jornadas, huecos);
        var gestion = servicios.gestionHuecos();
        var consulta = servicios.consulta();
        var eco = new Hueco("eco", "m1", FECHA, LocalTime.of(9, 0), LocalTime.of(10, 0));
        var resonancia = new Hueco("res", "m1", FECHA, LocalTime.of(13, 0), LocalTime.of(14, 0));
        gestion.crear(adm, eco, "Eco");
        gestion.crear(adm, resonancia, " Resonancia ");
        long id = nuevaSolicitud().getId();

        assertEquals(java.util.List.of(eco), consulta.consultarDisponiblesPorTipo(adm, "Eco", FECHA));
        assertEquals(java.util.List.of(resonancia),
                consulta.consultarDisponiblesPorTipo(adm, " Resonancia ", FECHA));
        assertThrows(IllegalArgumentException.class, () -> consulta.consultarDisponiblesPorTipo(adm, " ", FECHA));
        assertThrows(IllegalArgumentException.class, () -> servicios.asignacion().asignar(adm, id, eco));
        assertEquals(EstadoSolicitud.PENDIENTE, solicitudes.buscarPorId(id).getEstado());
        var cita = servicios.asignacion().asignar(adm, id, resonancia);
        assertThrows(IllegalArgumentException.class, () -> servicios.reprogramar(adm, id, eco));
        assertSame(cita, servicios.registro().buscar(id).orElseThrow());

        var solapado = new Hueco("eco2", "m1", FECHA, LocalTime.of(8, 0), LocalTime.of(10, 0));
        gestion.crear(adm, solapado, "Eco");
        gestion.bloquear(adm, eco);
        assertTrue(consulta.consultarDisponiblesPorTipo(adm, "Eco", FECHA).isEmpty());
        gestion.liberar(adm, eco);
        assertEquals(java.util.List.of(solapado, eco), consulta.consultarDisponiblesPorTipo(adm, "Eco", FECHA));
        jornadas.definir(adm, new Jornada("m1", FECHA, LocalTime.of(9, 30), LocalTime.of(15, 0)));
        assertThrows(IllegalArgumentException.class, () -> gestion.bloquear(adm, eco));
        assertTrue(consulta.consultarDisponiblesPorTipo(adm, "Eco", FECHA).isEmpty());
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

    @Test
    void bajaDeOtroPacientePermiteAsignarAlActivo() {
        String otro = "87654321X";
        pacientes.darDeAlta(new Paciente(otro, "Luis", "Perez", 28, "600000002"));
        pacientes.darDeBaja(otro);
        var solicitud = nuevaSolicitud();
        var hueco = nuevoHueco("h1", 10, 11);
        var cita = asignador.asignar(adm, solicitud.getId(), hueco);
        assertEquals(cita, registro.buscar(solicitud.getId()).orElseThrow());
        assertTrue(new HuecosLibresConCitas(huecos, registro).huecosLibres("m1", FECHA).isEmpty());
    }

    @Test
    void conservaCitaPreviaYRechazaNuevaTrasLaBaja() {
        pacientes.modificar(DNI, new Paciente(DNI, "Ana", "Lopez", 31, "600000001"), "adm");
        var historial = pacientes.consultarCambios();
        SolicitudPrueba primera = nuevaSolicitud();
        Hueco primerHueco = nuevoHueco("h1", 10, 11);

        Cita citaAnterior = asignador.asignar(
                adm, primera.getId(), primerHueco);

        SolicitudPrueba segunda = nuevaSolicitud();
        Hueco segundoHueco = nuevoHueco("h2", 12, 13);

        pacientes.darDeBaja(DNI);

        assertThrows(IllegalStateException.class, () ->
                asignador.asignar(
                        adm, segunda.getId(), segundoHueco));

        assertEquals(EstadoSolicitud.CITADA,
                solicitudes.buscarPorId(primera.getId()).getEstado());

        assertEquals(EstadoSolicitud.PENDIENTE,
                solicitudes.buscarPorId(segunda.getId()).getEstado());

        assertEquals(citaAnterior,
                registro.buscar(primera.getId()).orElseThrow());

        assertTrue(registro.buscar(segunda.getId()).isEmpty());
        assertEquals(1, registro.listar().size());

        assertEquals(historial, pacientes.consultarCambios());
        assertEquals(java.util.List.of(segundoHueco),
                new HuecosLibresConCitas(huecos, registro).huecosLibres("m1", FECHA));
    }

    @Test
    void comparteOcupacionEntreAsignacionYConsulta() {
        SolicitudPrueba primera = nuevaSolicitud();

        Hueco ocupado = nuevoHueco("h1", 10, 11);
        Hueco solapado = nuevoHueco("h2", 10, 12);
        Hueco consecutivo = nuevoHueco("h3", 11, 12);

        HuecosLibresConCitas consulta =
                new HuecosLibresConCitas(huecos, registro);

        assertEquals(3, consulta.huecosLibres("m1", FECHA).size());

        asignador.asignar(adm, primera.getId(), ocupado);

        assertEquals(
                java.util.List.of(consecutivo),
                consulta.huecosLibres("m1", FECHA)
        );

        SolicitudPrueba segunda = nuevaSolicitud();

        assertThrows(IllegalStateException.class, () ->
                asignador.asignar(adm, segunda.getId(), solapado));

        assertEquals(
                EstadoSolicitud.PENDIENTE,
                solicitudes.buscarPorId(segunda.getId()).getEstado()
        );

        assertEquals(1, registro.listar().size());
    }

    @Test
    void laConsultaDeAgendasOcultaLasCitasAsignadas() {

        var consulta = new es.uclm.esi.iso2.agendas.consulta.ConsultaAgendasImpl(
                jornadas,
                new HuecosLibresConCitas(huecos, registro)
        );

        SolicitudPrueba solicitud = nuevaSolicitud();

        Hueco primero = nuevoHueco("h1", 10, 11);
        Hueco segundo = nuevoHueco("h2", 11, 12);

        assertEquals(
                java.util.List.of(primero, segundo),
                consulta.consultarDisponibles(adm, "m1", FECHA)
        );

        asignador.asignar(adm, solicitud.getId(), primero);

        assertEquals(
                java.util.List.of(segundo),
                consulta.consultarDisponibles(adm, "m1", FECHA)
        );

        assertEquals(
                EstadoSolicitud.CITADA,
                solicitudes.buscarPorId(solicitud.getId()).getEstado()
        );
    }

    @Test
    void retiraSoloLaEntradaVinculada() {
        var admision = new es.uclm.esi.iso2.integracion.admision.AdmisionSimulada();

        admision.registrar(adm,
                new es.uclm.esi.iso2.integracion.admision.DatosPaciente(
                        "p1", "Ana", DNI));

        var lista = new es.uclm.esi.iso2.agendas.listaespera.ListaEsperaEnMemoria(
                admision);

        lista.anadir(adm,
                new es.uclm.esi.iso2.agendas.listaespera.EntradaEspera(
                        "p1", "Resonancia",
                        es.uclm.esi.iso2.agendas.listaespera.Prioridad.URGENTE,
                        FECHA));

        lista.anadir(adm,
                new es.uclm.esi.iso2.agendas.listaespera.EntradaEspera(
                        "p1", "TAC",
                        es.uclm.esi.iso2.agendas.listaespera.Prioridad.ORDINARIO,
                        FECHA));

        var vinculos = new VinculosEspera(
                solicitudes, admision, lista);

        SolicitudPrueba solicitud = nuevaSolicitud();

        vinculos.vincular(
                adm, solicitud.getId(), "p1", "Resonancia");

        Hueco hueco = nuevoHueco("h1", 10, 11);

        Cita cita = asignador.asignarDesdeEspera(
                adm, solicitud.getId(), hueco, vinculos);

        assertEquals(hueco, cita.hueco());

        assertEquals(EstadoSolicitud.CITADA,
                solicitudes.buscarPorId(
                        solicitud.getId()).getEstado());

        assertEquals(1, lista.listar(adm).size());
        assertEquals("TAC", lista.listar(adm).get(0).idPrueba());

        assertTrue(vinculos.buscar(solicitud.getId()).isEmpty());
    }

    @Test
    void asignacionFallidaConservaLaEntrada() {
        var admision = new es.uclm.esi.iso2.integracion.admision.AdmisionSimulada();

        admision.registrar(adm,
                new es.uclm.esi.iso2.integracion.admision.DatosPaciente(
                        "p1", "Ana", DNI));

        var lista = new es.uclm.esi.iso2.agendas.listaespera.ListaEsperaEnMemoria(
                admision);

        lista.anadir(adm,
                new es.uclm.esi.iso2.agendas.listaespera.EntradaEspera(
                        "p1", "Resonancia",
                        es.uclm.esi.iso2.agendas.listaespera.Prioridad.URGENTE,
                        FECHA));

        var vinculos = new VinculosEspera(
                solicitudes, admision, lista);

        SolicitudPrueba solicitud = nuevaSolicitud();

        vinculos.vincular(
                adm, solicitud.getId(), "p1", "Resonancia");

        Hueco fueraDeJornada = nuevoHueco("h1", 14, 16);

        assertThrows(IllegalArgumentException.class, () ->
                asignador.asignarDesdeEspera(
                        adm, solicitud.getId(),
                        fueraDeJornada, vinculos));

        assertEquals(EstadoSolicitud.PENDIENTE,
                solicitudes.buscarPorId(
                        solicitud.getId()).getEstado());

        assertTrue(registro.listar().isEmpty());
        assertEquals(1, lista.listar(adm).size());
        assertEquals("Resonancia", lista.listar(adm).get(0).idPrueba());

        assertTrue(vinculos.buscar(solicitud.getId()).isPresent());
    }
}
