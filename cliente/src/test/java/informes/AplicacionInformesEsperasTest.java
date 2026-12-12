package informes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import admision.SoporteJavaFx;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AplicacionInformesEsperasTest {
    private static final ClienteInformesEsperas.Tiempos TIEMPOS = new ClienteInformesEsperas.Tiempos(3, 2, "7,50", 10);

    @TempDir
    Path carpeta;

    private Stage ventana;
    private AplicacionInformesEsperas aplicacion;
    private ClienteControlado cliente;
    private volatile File fichero;

    @BeforeAll
    static void iniciarJavaFx() throws Exception {
        SoporteJavaFx.iniciar();
    }

    @BeforeEach
    void abrir() throws Exception {
        fichero = carpeta.resolve("esperas.csv").toFile();
        SoporteJavaFx.ejecutar(() -> {
            cliente = new ClienteControlado();
            aplicacion = new AplicacionInformesEsperas(cliente, stage -> fichero);
            ventana = new Stage();
            aplicacion.start(ventana);
        });
    }

    @AfterEach
    void cerrar() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            ventana.close();
            aplicacion.stop();
        });
    }

    @Test
    @DisplayName("CP31-30 propone el mes en curso, todos los tipos y no deja exportar sin informe")
    void periodoInicial() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            LocalDate hoy = LocalDate.now();
            assertEquals(hoy.withDayOfMonth(1), fecha("desde").getValue());
            assertEquals(hoy, fecha("hasta").getValue());
            assertEquals("", tipo().getText());
            assertTrue(boton("exportar").isDisabled());
            assertEquals("—", texto("medio"));
        });
    }

    @Test
    @DisplayName("CP31-31 genera el informe del periodo y tipo elegidos y muestra los tiempos")
    void generaElInforme() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            elegirPeriodo();
            tipo().setText("TAC");
            boton("generar").fire();

            assertTrue(boton("generar").isDisabled());
            assertEquals("Generando…", texto("resultado"));
            assertEquals(List.of("2027-01-10/2027-01-11/TAC"), cliente.consultas);
        });
        cliente.informe.complete(new ClienteInformesEsperas.Informe(200, "Solicitudes: 3", TIEMPOS));

        SoporteJavaFx.ejecutar(() -> {
            assertEquals("Solicitudes: 3", texto("resultado"));
            assertEquals("3", texto("solicitudes"));
            assertEquals("2", texto("conCita"));
            assertEquals("7,50", texto("medio"));
            assertEquals("10", texto("maximo"));
            assertFalse(boton("generar").isDisabled());
            assertFalse(boton("exportar").isDisabled());
            tipo().setText("Resonancia");
            assertTrue(boton("exportar").isDisabled());
        });
    }

    @Test
    @DisplayName("CP31-32 sin solicitudes con cita no muestra media ni máximo")
    void sinCitas() throws Exception {
        SoporteJavaFx.ejecutar(() -> boton("generar").fire());
        cliente.informe.complete(new ClienteInformesEsperas.Informe(200, "Solicitudes: 1",
                new ClienteInformesEsperas.Tiempos(1, 0, "0,00", 0)));
        SoporteJavaFx.ejecutar(() -> {
            assertEquals("1", texto("solicitudes"));
            assertEquals("0", texto("conCita"));
            assertEquals("—", texto("medio"));
            assertEquals("—", texto("maximo"));
        });
    }

    @Test
    @DisplayName("CP31-33 comprueba el periodo antes de llamar al servidor")
    void periodoNoValido() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            fecha("desde").setValue(LocalDate.of(2027, 1, 12));
            fecha("hasta").setValue(LocalDate.of(2027, 1, 11));
            boton("generar").fire();
            assertEquals("La fecha inicial no puede ser posterior a la final", texto("resultado"));

            fecha("hasta").setValue(null);
            boton("generar").fire();
            assertEquals("Elige las dos fechas del periodo", texto("resultado"));
            assertTrue(cliente.consultas.isEmpty());
        });
    }

    @Test
    @DisplayName("CP31-34 muestra el error del servidor y el fallo de conexión")
    void errores() throws Exception {
        SoporteJavaFx.ejecutar(() -> boton("generar").fire());
        cliente.informe.complete(new ClienteInformesEsperas.Informe(403,
                "Solo el personal administrativo puede generar informes de tiempos de espera", null));
        SoporteJavaFx.ejecutar(() -> {
            assertEquals("Solo el personal administrativo puede generar informes de tiempos de espera",
                    texto("resultado"));
            assertEquals("—", texto("solicitudes"));
            assertTrue(boton("exportar").isDisabled());
        });

        cliente.informe = new CompletableFuture<>();
        SoporteJavaFx.ejecutar(() -> boton("generar").fire());
        cliente.informe.completeExceptionally(new IOException("sin conexión"));
        SoporteJavaFx.ejecutar(() -> {
            assertEquals("No se pudo conectar con el servidor", texto("resultado"));
            assertFalse(boton("generar").isDisabled());
        });
    }

    @Test
    @DisplayName("CP31-35 exporta el CSV al fichero elegido; cancelar, error del servidor y fallo al guardar")
    void exportaCsv() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            elegirPeriodo();
            boton("generar").fire();
        });
        cliente.informe.complete(new ClienteInformesEsperas.Informe(200, "Solicitudes: 3", TIEMPOS));
        String csv = "desde,hasta,tipoPrueba,solicitudes,conCita,medioDias,maximoDias\n"
                + "2027-01-10,2027-01-11,TODOS,3,2,7.50,10\n";

        SoporteJavaFx.ejecutar(() -> {
            boton("exportar").fire();
            assertEquals("Exportando…", texto("resultado"));
            assertEquals(List.of("2027-01-10/2027-01-11/"), cliente.exportaciones);
        });
        cliente.csv.complete(new ClienteInformesEsperas.Csv(200, csv));
        SoporteJavaFx.ejecutar(() -> assertEquals("Informe guardado en esperas.csv", texto("resultado")));
        assertEquals(csv, Files.readString(fichero.toPath(), StandardCharsets.UTF_8));

        fichero = null;
        SoporteJavaFx.ejecutar(() -> boton("exportar").fire());
        assertEquals(1, cliente.exportaciones.size());

        fichero = carpeta.toFile();
        cliente.csv = new CompletableFuture<>();
        SoporteJavaFx.ejecutar(() -> boton("exportar").fire());
        cliente.csv.complete(new ClienteInformesEsperas.Csv(200, "x"));
        SoporteJavaFx.ejecutar(() -> assertEquals("No se pudo guardar el fichero", texto("resultado")));

        cliente.csv = new CompletableFuture<>();
        SoporteJavaFx.ejecutar(() -> boton("exportar").fire());
        cliente.csv.complete(new ClienteInformesEsperas.Csv(401, "Token no válido"));
        SoporteJavaFx.ejecutar(() -> assertEquals("Token no válido", texto("resultado")));

        cliente.csv = new CompletableFuture<>();
        SoporteJavaFx.ejecutar(() -> boton("exportar").fire());
        cliente.csv.completeExceptionally(new IOException("sin conexión"));
        SoporteJavaFx.ejecutar(() -> {
            assertEquals("No se pudo conectar con el servidor", texto("resultado"));
            assertFalse(boton("exportar").isDisabled());
        });
    }

    private void elegirPeriodo() {
        fecha("desde").setValue(LocalDate.of(2027, 1, 10));
        fecha("hasta").setValue(LocalDate.of(2027, 1, 11));
    }

    private <T> T nodo(String id, Class<T> clase) {
        return clase.cast(ventana.getScene().lookup("#" + id));
    }

    private DatePicker fecha(String id) {
        return nodo(id, DatePicker.class);
    }

    private TextField tipo() {
        return nodo("tipo", TextField.class);
    }

    private Button boton(String id) {
        return nodo(id, Button.class);
    }

    private String texto(String id) {
        return nodo(id, Label.class).getText();
    }

    private static class ClienteControlado extends ClienteInformesEsperas {
        private volatile CompletableFuture<Informe> informe = new CompletableFuture<>();
        private volatile CompletableFuture<Csv> csv = new CompletableFuture<>();
        private final List<String> consultas = new ArrayList<>();
        private final List<String> exportaciones = new ArrayList<>();

        ClienteControlado() {
            super(URI.create("http://127.0.0.1:8085/informes/esperas"), "administrativo");
        }

        @Override
        public CompletableFuture<Informe> generar(LocalDate desde, LocalDate hasta, String tipo) {
            consultas.add(desde + "/" + hasta + "/" + tipo);
            return informe;
        }

        @Override
        public CompletableFuture<Csv> exportarCsv(LocalDate desde, LocalDate hasta, String tipo) {
            exportaciones.add(desde + "/" + hasta + "/" + tipo);
            return csv;
        }
    }
}
