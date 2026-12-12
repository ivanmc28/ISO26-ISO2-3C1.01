package es.uclm.esi.iso2.informes.consulta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.informes.InformePrueba;
import es.uclm.esi.iso2.integracion.ris.ImagenEstudio;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Pruebas del resultado de la consulta de CU16 (diseño en la wiki, «Informes de pruebas»). */
class InformeConImagenesTest {

    private static final long ID_SOLICITUD = 1;
    private static final Instant FINALIZACION = Instant.parse("2026-12-08T09:00:00Z");

    private static InformePrueba finalizado(long idSolicitud) {
        return new InformePrueba(idSolicitud, "Sin hallazgos patológicos", "med-1", "med-1", FINALIZACION);
    }

    private static ImagenEstudio imagen(String idPrueba, int numero) {
        return new ImagenEstudio(idPrueba, "RX", "pacs://estudios/" + idPrueba + "/" + numero);
    }

    private static List<ImagenEstudio> imagenesDeLaPrueba(int cantidad) {
        return IntStream.rangeClosed(1, cantidad)
                .mapToObj(n -> imagen(String.valueOf(ID_SOLICITUD), n))
                .toList();
    }

    @ParameterizedTest(name = "CP-CU16-01/02 · informe finalizado con {0} imágenes")
    @ValueSource(ints = {0, 1, 3})
    void conservaElInformeYSusImagenesEnOrden(int cantidad) {
        InformePrueba informe = finalizado(ID_SOLICITUD);
        List<ImagenEstudio> imagenes = imagenesDeLaPrueba(cantidad);

        InformeConImagenes resultado = new InformeConImagenes(informe, imagenes);

        assertSame(informe, resultado.informe());
        assertEquals(imagenes, resultado.imagenes());
        assertEquals(cantidad, resultado.imagenes().size());
    }

    @ParameterizedTest(name = "CP-CU16-04 · rechaza una imagen de la prueba \"{0}\"")
    @ValueSource(strings = {"11", "01", "2", " 1"})
    void rechazaImagenesDeOtraPrueba(String otraPrueba) {
        InformePrueba informe = finalizado(ID_SOLICITUD);
        List<ImagenEstudio> imagenes = List.of(imagen("1", 1), imagen(otraPrueba, 2));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> new InformeConImagenes(informe, imagenes));

        assertEquals("La imagen no pertenece a la prueba 1", error.getMessage());
    }

    @Test
    @DisplayName("CP-CU16-05 · rechaza un informe en borrador")
    void rechazaUnBorrador() {
        InformePrueba borrador = new InformePrueba(ID_SOLICITUD, "Texto provisional", "med-1");
        List<ImagenEstudio> imagenes = imagenesDeLaPrueba(1);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> new InformeConImagenes(borrador, imagenes));

        assertEquals("Solo se puede consultar un informe finalizado", error.getMessage());
    }

    @Test
    @DisplayName("CP-CU16-13 · la lista devuelta no se puede modificar")
    void laListaDevueltaEsInmutable() {
        InformeConImagenes resultado = new InformeConImagenes(finalizado(ID_SOLICITUD), imagenesDeLaPrueba(1));
        List<ImagenEstudio> imagenes = resultado.imagenes();
        ImagenEstudio otra = imagen("1", 2);

        assertThrows(UnsupportedOperationException.class, () -> imagenes.add(otra));
        assertEquals(imagenesDeLaPrueba(1), resultado.imagenes());
    }

    @Test
    @DisplayName("CP-CU16-13 · cambiar la lista original no altera el resultado")
    void copiaLaListaRecibida() {
        List<ImagenEstudio> original = new ArrayList<>(imagenesDeLaPrueba(1));
        InformeConImagenes resultado = new InformeConImagenes(finalizado(ID_SOLICITUD), original);

        original.add(imagen("1", 2));
        original.add(imagen("99", 3));

        assertEquals(imagenesDeLaPrueba(1), resultado.imagenes());
    }

    @Test
    @DisplayName("Conjetura de errores · datos obligatorios")
    void exigeInformeEImagenes() {
        InformePrueba informe = finalizado(ID_SOLICITUD);
        List<ImagenEstudio> conNulo = Arrays.asList(imagen("1", 1), null);

        assertThrows(NullPointerException.class, () -> new InformeConImagenes(null, List.of()));
        assertThrows(NullPointerException.class, () -> new InformeConImagenes(informe, null));
        assertThrows(NullPointerException.class, () -> new InformeConImagenes(informe, conNulo));
    }
}
