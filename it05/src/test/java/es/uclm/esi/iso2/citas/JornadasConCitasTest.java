package es.uclm.esi.iso2.citas;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.agendas.consulta.HuecosLibresSimulado;
import es.uclm.esi.iso2.agendas.jornadas.Jornada;
import es.uclm.esi.iso2.agendas.jornadas.JornadasEnMemoria;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pacientes.Paciente;
import pacientes.RegistroPacientes;

/** Issue #86 · CU26 con las citas reales del registro de it05 (D-020). */
class JornadasConCitasTest {
    private static final LocalDate DIA = LocalDate.of(2026, 12, 10);
    private final UsuarioAutenticado adm = new UsuarioAutenticado("a1", "Admisión", Rol.ADMINISTRATIVO);
    private final Jornada manana = new Jornada("m1", DIA, LocalTime.of(8, 0), LocalTime.of(15, 0));
    private final Hueco diezAOnce = hueco("h1", 10, 11);
    private final Hueco treceACatorce = hueco("h2", 13, 14);

    private RegistroCitasEnMemoria registro;
    private JornadasEnMemoria jornadas;
    private ServiciosCitas servicios;
    private long idSolicitud;

    private static Hueco hueco(String id, int inicio, int fin) {
        return new Hueco(id, "m1", DIA, LocalTime.of(inicio, 0), LocalTime.of(fin, 0));
    }

    private static Jornada jornada(int inicio, int fin) {
        return new Jornada("m1", DIA, LocalTime.of(inicio, 0), LocalTime.of(fin, 0));
    }

    @BeforeEach
    void preparar() {
        RegistroPacientes pacientes = new RegistroPacientes();
        pacientes.darDeAlta(new Paciente("12345678Z", "Ana", "López", 30, "600000001"));
        SolicitudPruebas solicitudes = new SolicitudPruebas(pacientes::puedePedirCitas);
        idSolicitud = solicitudes.solicitar("12345678Z", "Resonancia", "Indicación", "Justificación",
                Prioridad.ORDINARIO).getId();
        HuecosLibresSimulado huecos = new HuecosLibresSimulado();
        huecos.agregar(diezAOnce);
        huecos.agregar(treceACatorce);
        registro = new RegistroCitasEnMemoria();
        jornadas = new JornadasEnMemoria(registro);
        jornadas.definir(adm, manana);
        servicios = new ServiciosCitas(pacientes, solicitudes, jornadas, huecos, registro);
        servicios.asignacion().asignar(adm, idSolicitud, diezAOnce);
    }

    @Test
    @DisplayName("CP86-19 con una cita asignada se rechaza el cambio que la deja fuera y se acepta el que la contiene")
    void cp86_19CambioDeJornadaConCitaAsignada() {
        Jornada tarde = jornada(12, 15);
        Jornada ajustada = jornada(10, 11);

        assertThrows(IllegalStateException.class, () -> jornadas.definir(adm, tarde));
        assertEquals(manana, jornadas.consultar(adm, "m1", DIA).orElseThrow());
        assertEquals(diezAOnce, registro.buscar(idSolicitud).orElseThrow().hueco());

        jornadas.definir(adm, ajustada);
        assertEquals(ajustada, jornadas.consultar(adm, "m1", DIA).orElseThrow());
    }

    @Test
    @DisplayName("CP86-20 no se elimina la jornada con cita activa, pero sí tras cancelarla")
    void cp86_20EliminarConCitaYTrasCancelar() {
        assertThrows(IllegalStateException.class, () -> jornadas.eliminar(adm, "m1", DIA));
        assertEquals(manana, jornadas.consultar(adm, "m1", DIA).orElseThrow());

        servicios.cancelar(adm, idSolicitud, "Paciente no puede acudir");

        assertTrue(jornadas.eliminar(adm, "m1", DIA));
        assertTrue(jornadas.consultar(adm, "m1", DIA).isEmpty());
    }

    @Test
    @DisplayName("CP86-21 tras reprogramar se comprueba el hueco nuevo, no el anterior")
    void cp86_21SeUsaElHuecoReprogramado() {
        servicios.reprogramar(adm, idSolicitud, treceACatorce);
        Jornada soloManana = jornada(8, 12);
        Jornada soloTarde = jornada(12, 15);

        assertThrows(IllegalStateException.class, () -> jornadas.definir(adm, soloManana));
        assertEquals(manana, jornadas.consultar(adm, "m1", DIA).orElseThrow());

        jornadas.definir(adm, soloTarde);
        assertEquals(soloTarde, jornadas.consultar(adm, "m1", DIA).orElseThrow());
    }

    @Test
    @DisplayName("CP86-22 el registro devuelve solo las citas del médico y el día pedidos")
    void cp86_22CitasActivasPorMedicoYDia() {
        assertEquals(List.of(diezAOnce), registro.de("m1", DIA));
        assertTrue(registro.de("m2", DIA).isEmpty());
        assertTrue(registro.de("m1", DIA.plusDays(1)).isEmpty());
    }

    @Test
    @DisplayName("CP86-23 la comprobación de jornadas se hace bajo el bloqueo del registro de citas")
    void cp86_23ComprobacionBajoElBloqueoDelRegistro() {
        boolean bloqueado = registro.conCitas("m1", DIA, activas -> Thread.holdsLock(registro));

        assertTrue(bloqueado);
        assertFalse(Thread.holdsLock(registro));
    }

    @Test
    @DisplayName("CP86-24 el registro compartido es obligatorio")
    void cp86_24RegistroObligatorio() {
        RegistroPacientes pacientes = new RegistroPacientes();
        SolicitudPruebas solicitudes = new SolicitudPruebas(pacientes::puedePedirCitas);
        HuecosLibresSimulado huecos = new HuecosLibresSimulado();

        assertThrows(NullPointerException.class,
                () -> new ServiciosCitas(pacientes, solicitudes, jornadas, huecos, (RegistroCitasEnMemoria) null));
    }
}
