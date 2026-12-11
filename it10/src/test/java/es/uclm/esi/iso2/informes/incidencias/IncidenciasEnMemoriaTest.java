package es.uclm.esi.iso2.informes.incidencias;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Pruebas del almacén de incidencias de CU18 (bloque 1 del diseño en la wiki). */
class IncidenciasEnMemoriaTest {

    private IncidenciasEnMemoria almacen;

    @BeforeEach
    void prepararAlmacen() {
        almacen = new IncidenciasEnMemoria();
    }

    @Test
    @DisplayName("CP18-01 · Una prueba sin incidencias devuelve una lista vacía")
    void pruebaSinIncidencias() {
        List<IncidenciaPrueba> incidencias = almacen.listarPorSolicitud(1);

        assertTrue(incidencias.isEmpty());
    }

    @Test
    @DisplayName("CP18-02 · Las incidencias se devuelven en orden de registro")
    void ordenDeRegistro() {
        IncidenciaPrueba primera = new IncidenciaPrueba(1, "Paciente se mueve", "med-1");
        IncidenciaPrueba segunda = new IncidenciaPrueba(1, "Reacción al contraste", "med-2");
        IncidenciaPrueba tercera = new IncidenciaPrueba(1, "Se repite la serie", "med-1");

        almacen.guardar(primera);
        almacen.guardar(segunda);
        almacen.guardar(tercera);

        assertEquals(List.of(primera, segunda, tercera), almacen.listarPorSolicitud(1));
    }

    @Test
    @DisplayName("CP18-03 · Cada prueba recibe solo sus incidencias")
    void aislamientoEntrePruebas() {
        IncidenciaPrueba deLa1 = new IncidenciaPrueba(1, "Incidencia A", "med-1");
        IncidenciaPrueba deLa2 = new IncidenciaPrueba(2, "Incidencia B", "med-1");
        IncidenciaPrueba otraDeLa1 = new IncidenciaPrueba(1, "Incidencia C", "med-1");

        almacen.guardar(deLa1);
        almacen.guardar(deLa2);
        almacen.guardar(otraDeLa1);

        assertEquals(List.of(deLa1, otraDeLa1), almacen.listarPorSolicitud(1));
        assertEquals(List.of(deLa2), almacen.listarPorSolicitud(2));
    }

    @Test
    @DisplayName("CP18-04 · La lista devuelta no se puede modificar ni altera el almacén")
    void listaInmutable() {
        IncidenciaPrueba guardada = new IncidenciaPrueba(1, "Paciente se mueve", "med-1");
        almacen.guardar(guardada);
        List<IncidenciaPrueba> incidencias = almacen.listarPorSolicitud(1);
        IncidenciaPrueba intrusa = new IncidenciaPrueba(1, "Intrusa", "med-9");

        assertThrows(UnsupportedOperationException.class, () -> incidencias.add(intrusa));
        assertEquals(List.of(guardada), almacen.listarPorSolicitud(1));
    }

    @Test
    @DisplayName("CP18-05 · Dos incidencias iguales se conservan las dos")
    void incidenciasRepetidas() {
        IncidenciaPrueba incidencia = new IncidenciaPrueba(1, "Paciente se mueve", "med-1");

        almacen.guardar(incidencia);
        almacen.guardar(incidencia);

        assertEquals(List.of(incidencia, incidencia), almacen.listarPorSolicitud(1));
    }
}
