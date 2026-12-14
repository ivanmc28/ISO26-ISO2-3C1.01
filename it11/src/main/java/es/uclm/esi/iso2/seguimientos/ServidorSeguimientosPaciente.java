package es.uclm.esi.iso2.seguimientos;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.integracion.sso.Rol;
import es.uclm.esi.iso2.integracion.sso.SsoSimulado;
import es.uclm.esi.iso2.integracion.sso.UsuarioAutenticado;
import es.uclm.esi.iso2.paciente.IdentidadPaciente;
import es.uclm.esi.iso2.paciente.ServidorConsultaPaciente;
import es.uclm.esi.iso2.solicitudes.PrescripcionSeguimientos;
import es.uclm.esi.iso2.solicitudes.ServidorSeguimientos;
import es.uclm.esi.iso2.solicitudes.SolicitudPruebas;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.StringJoiner;
import java.util.stream.Collectors;

public final class ServidorSeguimientosPaciente {
    private static final String RUTA = "/mis-seguimientos";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private ServidorSeguimientosPaciente() { }

    public static void registrar(HttpServer servidor, ConsultaSeguimientos consulta) {
        ServidorConsultaPaciente.registrar(servidor, RUTA, token -> {
            var seguimientos = consulta.consultar(token);
            if (seguimientos.isEmpty()) {
                return "No hay seguimientos activos.";
            }
            return seguimientos.stream().map(ServidorSeguimientosPaciente::describir)
                    .collect(Collectors.joining("\n\n"));
        });
    }

    private static String describir(Seguimiento seguimiento) {
        String detalle = seguimiento.tipoPrueba().replaceAll("\\R", " ")
                + " · Cada " + periodicidad(seguimiento.periodicidad())
                + " · Próxima revisión " + FECHA.format(seguimiento.proximaFecha());
        if (seguimiento.revisiones().size() == 1) {
            return detalle;
        }
        return detalle + "\nRevisiones posteriores: " + seguimiento.revisiones().stream().skip(1)
                .map(FECHA::format).collect(Collectors.joining(", "));
    }

    private static String periodicidad(Period periodo) {
        var partes = new StringJoiner(", ");
        agregarUnidad(partes, periodo.getYears(), "año", "años");
        agregarUnidad(partes, periodo.getMonths(), "mes", "meses");
        agregarUnidad(partes, periodo.getDays(), "día", "días");
        return partes.toString();
    }

    private static void agregarUnidad(StringJoiner partes, int cantidad, String singular, String plural) {
        if (cantidad > 0) {
            partes.add(cantidad + " " + (cantidad == 1 ? singular : plural));
        }
    }

    public static void main(String[] args) throws IOException {
        var dnis = Map.of("paciente-01", "12345678Z");
        var sso = new SsoSimulado();
        sso.registrar("medico-demo", new UsuarioAutenticado("medico-01", "Médico", Rol.MEDICO));
        sso.registrar("paciente-demo", new UsuarioAutenticado("paciente-01", "Paciente", Rol.PACIENTE));
        var solicitudes = new SolicitudPruebas(dnis::containsValue);
        var prescripcion = new PrescripcionSeguimientos(dnis::containsValue, solicitudes);
        var consulta = new ConsultaSeguimientos(new IdentidadPaciente(sso, dnis::get), prescripcion);
        var reloj = Clock.systemDefaultZone();
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 8088), 0);
        ServidorSeguimientos.registrar(servidor, prescripcion, sso, reloj);
        registrar(servidor, consulta);
        servidor.start();
        ServidorSeguimientos.programarGeneracion(prescripcion, reloj);
    }
}
