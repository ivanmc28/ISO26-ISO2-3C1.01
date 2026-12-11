package es.uclm.esi.iso2.informes;

import java.time.Instant;

public record CorreccionInforme(InformePrueba versionAnterior, String contenidoNuevo,
        String idMedico, Instant fechaCorreccion, String motivo) {
}
