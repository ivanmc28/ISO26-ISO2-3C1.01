package es.uclm.esi.iso2.historial;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.paciente.IdentidadPaciente;
import es.uclm.esi.iso2.paciente.ServidorConsultaPaciente;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.stream.Collectors;

public final class ServidorHistorial {
    private static final String RUTA = "/mi-historial";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss 'UTC'")
            .withZone(ZoneOffset.UTC);

    private ServidorHistorial() { }

    public static void registrar(HttpServer servidor, HistorialPruebas historial) {
        ServidorConsultaPaciente.registrar(servidor, RUTA, token -> {
            var pruebas = historial.consultar(token);
            if (pruebas.isEmpty()) {
                return "No hay pruebas realizadas en tu historial.";
            }
            return pruebas.stream()
                    .map(p -> p.tipoPrueba().replaceAll("\\R", " ") + " · " + (p.fechaRealizacion() == null
                            ? "Fecha de realización no disponible" : FECHA.format(p.fechaRealizacion())))
                    .collect(Collectors.joining("\n"));
        });
    }

    public static void main(String[] args) throws IOException {
        var dnis = Map.of("paciente-01", "12345678Z");
        var sso = new SsoSimulado();
        sso.registrar("paciente-demo", new UsuarioAutenticado("paciente-01", "Paciente", Rol.PACIENTE));
        var historial = new HistorialPruebas(new IdentidadPaciente(sso, dnis::get),
                new SolicitudPruebas(dnis::containsValue));
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 8091), 0);
        registrar(servidor, historial);
        servidor.start();
    }
}
