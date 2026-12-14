package es.uclm.esi.iso2.citas.paciente;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.agendas.comun.Hueco;
import es.uclm.esi.iso2.citas.Cita;
import es.uclm.esi.iso2.integracion.sso.AccesoDenegadoException;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.solicitudes.EstadoSolicitud;
import es.uclm.esi.iso2.solicitudes.Prioridad;
import es.uclm.esi.iso2.solicitudes.SolicitudPrueba;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class GestorCitasPacienteTest {
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 12, 10, 0);
    private final UsuarioAutenticado paciente = new UsuarioAutenticado("12345678Z", "Ana", Rol.PACIENTE);
    private final UsuarioAutenticado admin = new UsuarioAutenticado("a1", "Admin", Rol.ADMINISTRATIVO);
    private final List<Cita> citas = new ArrayList<>();
    private GestorCitasPaciente gestor;

    @BeforeEach
    void preparar() {
        citas.add(cita(1, "12345678Z", AHORA.plusDays(5)));
        citas.add(cita(2, "12345678Z", AHORA.plusDays(1)));
        citas.add(cita(3, "00000000T", AHORA.plusDays(2)));
        citas.add(cita(4, "12345678Z", AHORA));
        gestor = new GestorCitasPaciente(() -> citas,
                Clock.fixed(AHORA.toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
    }

    private static Cita cita(long id, String dni, LocalDateTime cuando) {
        return new Cita(new SolicitudPrueba(id, "m1", dni, "TAC", "i", "j", Prioridad.ORDINARIO,
                EstadoSolicitud.CITADA, AHORA), new Hueco("h" + id, "m1", cuando.toLocalDate(),
                cuando.toLocalTime(), cuando.toLocalTime().plusMinutes(30)));
    }

    @Test
    @DisplayName("CU01-P01 solo las citas propias y futuras, ordenadas")
    void consulta() {
        assertEquals(List.of(2L, 1L),
                gestor.consultar(paciente).stream().map(CitaPaciente::idSolicitud).toList());
    }

    @Test
    @DisplayName("CU01-P02 otro rol o sin usuario no puede consultar")
    void sinPermiso() {
        assertThrows(AccesoDenegadoException.class, () -> gestor.consultar(admin));
        assertThrows(AccesoDenegadoException.class, () -> gestor.consultar(null));
    }

    @Test
    @DisplayName("CU02-P01 confirmar una vez")
    void confirmar() {
        gestor.confirmar(paciente, 2);
        assertTrue(gestor.consultar(paciente).get(0).confirmada());
        assertThrows(IllegalStateException.class, () -> gestor.confirmar(paciente, 2));
    }

    @ParameterizedTest
    @ValueSource(longs = {3, 4, 99})
    @DisplayName("CU02-P02 cita ajena, pasada o inexistente")
    void citaNoDisponible(long id) {
        assertThrows(NoSuchElementException.class, () -> gestor.confirmar(paciente, id));
    }

    @Test
    @DisplayName("CU03-P01 y CU04-P01 las peticiones quedan para Admisión")
    void peticiones() {
        gestor.solicitarCambio(paciente, 1, " Trabajo ");
        gestor.solicitarCancelacion(paciente, 2, "Viaje");
        assertEquals(2, gestor.peticionesPendientes(admin).size());
        assertTrue(gestor.peticionesPendientes(admin).contains(
                new Peticion(1, "12345678Z", Peticion.Tipo.CAMBIO, "Trabajo")));
        assertTrue(gestor.consultar(paciente).get(0).cancelacionSolicitada());
        assertTrue(gestor.consultar(paciente).get(1).cambioSolicitado());
        assertThrows(IllegalStateException.class, () -> gestor.solicitarCambio(paciente, 1, "otra vez"));
        assertThrows(IllegalStateException.class, () -> gestor.confirmar(paciente, 2));
        assertThrows(AccesoDenegadoException.class, () -> gestor.peticionesPendientes(paciente));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("CU03-P02 y CU04-P02 el motivo es obligatorio")
    void sinMotivo(String motivo) {
        assertThrows(IllegalArgumentException.class, () -> gestor.solicitarCambio(paciente, 1, motivo));
        assertThrows(IllegalArgumentException.class, () -> gestor.solicitarCancelacion(paciente, 1, motivo));
    }

    @Test
    @DisplayName("CU02-P03 al reprogramar se pierden confirmación y peticiones")
    void reprogramada() {
        gestor.confirmar(paciente, 1);
        gestor.solicitarCambio(paciente, 1, "Trabajo");
        citas.set(0, cita(1, "12345678Z", AHORA.plusDays(9)));
        CitaPaciente nueva = gestor.consultar(paciente).get(1);
        assertFalse(nueva.confirmada());
        assertFalse(nueva.cambioSolicitado());
        assertTrue(gestor.peticionesPendientes(admin).isEmpty());
    }
}
