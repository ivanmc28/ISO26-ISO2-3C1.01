package informes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AplicacionInformesOcupacionTest {
    private static final List<ClienteInformesOcupacion.Fila> FILAS = List.of(
            new ClienteInformesOcupacion.Fila("TAC sala 1", 4, 3, "75,00 %"),
            new ClienteInformesOcupacion.Fila("Ecografía", 2, 0, "0,00 %"));

    @TempDir
    Path carpeta;

    private Stage ventana;
    private AplicacionInformesOcupacion aplicacion;
    private ClienteControlado cliente;
    private volatile File fichero;

    @BeforeAll
    static void iniciarJavaFx() throws Exception {
        SoporteJavaFx.iniciar();
    }

    @BeforeEach
    void abrir() throws Exception {
        fichero = carpeta.resolve("ocupacion.csv").toFile();
        SoporteJavaFx.ejecutar(() -> {
            cliente = new ClienteControlado();
            aplicacion = new AplicacionInformesOcupacion(cliente, stage -> fichero);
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
    @DisplayName("CP30-29 propone el mes en curso y no deja exportar sin informe")
    void periodoInicial() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            LocalDate hoy = LocalDate.now();
            assertEquals(hoy.withDayOfMonth(1), fecha("desde").getValue());
            assertEquals(hoy, fecha("hasta").getValue());
            assertTrue(boton("exportar").isDisabled());
        });
    }

    @Test
    @DisplayName("CP30-30 genera el informe del periodo elegido y lo muestra en la tabla")
    void generaElInforme() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            elegirPeriodo();
            boton("generar").fire();

            assertTrue(boton("generar").isDisabled());
            assertEquals("Generando…", resultado());
            assertEquals(List.of("2027-01-10/2027-01-11"), cliente.periodos);
        });
        cliente.informe.complete(new ClienteInformesOcupacion.Informe(200, "Agendas: 2", FILAS));

        SoporteJavaFx.ejecutar(() -> {
            assertEquals("Agendas: 2", resultado());
            assertEquals(FILAS, tabla().getItems());
            assertEquals(4, tabla().getColumns().size());
            assertEquals("75,00 %", tabla().getColumns().get(3).getCellData(0));
            assertFalse(boton("generar").isDisabled());
            assertFalse(boton("exportar").isDisabled());
        });
    }

    @Test
    @DisplayName("CP30-31 comprueba el periodo antes de llamar al servidor")
    void periodoNoValido() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            fecha("desde").setValue(LocalDate.of(2027, 1, 12));
            fecha("hasta").setValue(LocalDate.of(2027, 1, 11));
            boton("generar").fire();
            assertEquals("La fecha inicial no puede ser posterior a la final", resultado());

            fecha("desde").setValue(null);
            boton("generar").fire();
            assertEquals("Elige las dos fechas del periodo", resultado());
            assertTrue(cliente.periodos.isEmpty());
        });
        assertNull(AplicacionInformesOcupacion.comprobarPeriodo(LocalDate.MIN, LocalDate.MIN));
    }

    @Test
    @DisplayName("CP30-32 muestra el error del servidor, el informe vacío y el fallo de conexión")
    void errores() throws Exception {
        SoporteJavaFx.ejecutar(() -> boton("generar").fire());
        cliente.informe.complete(new ClienteInformesOcupacion.Informe(403,
                "Solo el personal administrativo puede generar informes de ocupación", List.of()));
        SoporteJavaFx.ejecutar(() -> {
            assertEquals("Solo el personal administrativo puede generar informes de ocupación", resultado());
            assertTrue(boton("exportar").isDisabled());
        });

        cliente.informe = new CompletableFuture<>();
        SoporteJavaFx.ejecutar(() -> boton("generar").fire());
        cliente.informe.complete(new ClienteInformesOcupacion.Informe(200, "No hay agendas en el periodo", List.of()));
        SoporteJavaFx.ejecutar(() -> assertTrue(boton("exportar").isDisabled()));

        cliente.informe = new CompletableFuture<>();
        SoporteJavaFx.ejecutar(() -> boton("generar").fire());
        cliente.informe.completeExceptionally(new IOException("sin conexión"));
        SoporteJavaFx.ejecutar(() -> {
            assertEquals("No se pudo conectar con el servidor", resultado());
            assertFalse(boton("generar").isDisabled());
        });
    }

    @Test
    @DisplayName("CP30-33 exporta el CSV del periodo al fichero elegido")
    void exportaCsv() throws Exception {
        generarInforme();
        String csv = "id;nombre;franjas;ocupadas;porcentaje\nTAC-1;TAC sala 1;4;3;75.00\n";

        SoporteJavaFx.ejecutar(() -> {
            boton("exportar").fire();
            assertEquals("Exportando…", resultado());
            assertEquals(List.of("2027-01-10/2027-01-11"), cliente.exportaciones);
        });
        cliente.csv.complete(new ClienteInformesOcupacion.Csv(200, csv));

        SoporteJavaFx.ejecutar(() -> assertEquals("Informe guardado en ocupacion.csv", resultado()));
        assertEquals(csv, Files.readString(fichero.toPath(), StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("CP30-34 cancelar, error del servidor, fallo al guardar y cambio de periodo al exportar")
    void erroresAlExportar() throws Exception {
        generarInforme();

        fichero = null;
        SoporteJavaFx.ejecutar(() -> {
            boton("exportar").fire();
            assertEquals("Agendas: 2", resultado());
            assertTrue(cliente.exportaciones.isEmpty());
        });

        fichero = carpeta.toFile();
        SoporteJavaFx.ejecutar(() -> boton("exportar").fire());
        cliente.csv.complete(new ClienteInformesOcupacion.Csv(200, "x"));
        SoporteJavaFx.ejecutar(() -> assertEquals("No se pudo guardar el fichero", resultado()));

        cliente.csv = new CompletableFuture<>();
        SoporteJavaFx.ejecutar(() -> boton("exportar").fire());
        cliente.csv.complete(new ClienteInformesOcupacion.Csv(401, "Token no válido"));
        SoporteJavaFx.ejecutar(() -> assertEquals("Token no válido", resultado()));

        cliente.csv = new CompletableFuture<>();
        SoporteJavaFx.ejecutar(() -> boton("exportar").fire());
        cliente.csv.completeExceptionally(new IOException("sin conexión"));
        SoporteJavaFx.ejecutar(() -> {
            assertEquals("No se pudo conectar con el servidor", resultado());
            assertFalse(boton("exportar").isDisabled());
            fecha("hasta").setValue(LocalDate.of(2027, 1, 31));
            assertTrue(boton("exportar").isDisabled());
        });
    }

    private void generarInforme() throws Exception {
        SoporteJavaFx.ejecutar(() -> {
            elegirPeriodo();
            boton("generar").fire();
        });
        cliente.informe.complete(new ClienteInformesOcupacion.Informe(200, "Agendas: 2", FILAS));
        SoporteJavaFx.ejecutar(() -> assertFalse(boton("exportar").isDisabled()));
    }

    private void elegirPeriodo() {
        fecha("desde").setValue(LocalDate.of(2027, 1, 10));
        fecha("hasta").setValue(LocalDate.of(2027, 1, 11));
    }

    private <T> T nodo(String id, Class<T> tipo) {
        return tipo.cast(ventana.getScene().lookup("#" + id));
    }

    private DatePicker fecha(String id) {
        return nodo(id, DatePicker.class);
    }

    private Button boton(String id) {
        return nodo(id, Button.class);
    }

    @SuppressWarnings("unchecked")
    private TableView<ClienteInformesOcupacion.Fila> tabla() {
        return nodo("tabla", TableView.class);
    }

    private String resultado() {
        return nodo("resultado", Label.class).getText();
    }

    private static class ClienteControlado extends ClienteInformesOcupacion {
        private volatile CompletableFuture<Informe> informe = new CompletableFuture<>();
        private volatile CompletableFuture<Csv> csv = new CompletableFuture<>();
        private final List<String> periodos = new ArrayList<>();
        private final List<String> exportaciones = new ArrayList<>();

        ClienteControlado() {
            super(URI.create("http://127.0.0.1:8085/informes/ocupacion"), "administrativo");
        }

        @Override
        public CompletableFuture<Informe> generar(LocalDate desde, LocalDate hasta) {
            periodos.add(desde + "/" + hasta);
            return informe;
        }

        @Override
        public CompletableFuture<Csv> exportarCsv(LocalDate desde, LocalDate hasta) {
            exportaciones.add(desde + "/" + hasta);
            return csv;
        }
    }
}
