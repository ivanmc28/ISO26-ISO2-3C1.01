package configuracion;

import java.net.URI;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Pantalla JavaFX para la configuración de parámetros del sistema por el administrador (CU33).
 */
public class AplicacionConfiguracion extends Application {

    private static final URI URI_POR_DEFECTO = URI.create("http://127.0.0.1:8082/parametros");
    private final ClienteConfiguracion cliente;

    public AplicacionConfiguracion() {
        this(new ClienteConfiguracion(URI_POR_DEFECTO));
    }

    public AplicacionConfiguracion(ClienteConfiguracion cliente) {
        this.cliente = cliente;
    }

    @Override
    public void start(Stage stage) {
        Label lblEstado = new Label();
        lblEstado.setId("lblEstado");
        lblEstado.setWrapText(true);

        TabPane pestanas = new TabPane(
                crearTabTipoPrueba(lblEstado),
                crearTabProtocolo(lblEstado),
                crearTabHorario(lblEstado),
                crearTabPoliticaCitacion(lblEstado),
                crearTabPrioridad(lblEstado),
                crearTabHistorial(lblEstado));
        pestanas.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        VBox raiz = new VBox(10,
                new Label("Configuración de parámetros del sistema"),
                lblEstado,
                pestanas);
        raiz.setPadding(new Insets(16));
        VBox.setVgrow(pestanas, Priority.ALWAYS);

        stage.setTitle("Configuración de parámetros del sistema");
        stage.setScene(new Scene(raiz, 640, 520));
        stage.show();
    }

    private Tab crearTabTipoPrueba(Label lblEstado) {
        TextField txtCodigo = crearCampo("txtTipoCodigo", "Ej. TAC_CRANEAL");
        TextField txtModalidad = crearCampo("txtTipoModalidad", "Ej. TAC");
        TextField txtEquipo = crearCampo("txtTipoEquipo", "Ej. Sala TAC 1");
        TextField txtDuracion = crearCampo("txtTipoDuracion", "Ej. 20");
        TextField txtPreparacion = crearCampo("txtTipoPreparacion", "Ej. Ayuno 4 horas");
        CheckBox chkContraste = crearCheck("chkTipoContraste", "Requiere contraste");
        CheckBox chkConsentimiento = crearCheck("chkTipoConsentimiento", "Requiere consentimiento informado");
        CheckBox chkSeguimiento = crearCheck("chkTipoSeguimiento", "Permite seguimiento periódico");
        Button btnGuardar = crearBoton("btnGuardarTipoPrueba", "Guardar tipo de prueba");

        btnGuardar.setOnAction(e -> ejecutarPeticion(
                btnGuardar,
                lblEstado,
                () -> cliente.guardarTipoPrueba(
                        txtCodigo.getText(),
                        txtModalidad.getText(),
                        txtEquipo.getText(),
                        txtDuracion.getText(),
                        txtPreparacion.getText(),
                        chkContraste.isSelected(),
                        chkConsentimiento.isSelected(),
                        chkSeguimiento.isSelected()),
                null));

        GridPane grid = crearFormulario();
        agregarFila(grid, 0, "Código:", txtCodigo);
        agregarFila(grid, 1, "Modalidad:", txtModalidad);
        agregarFila(grid, 2, "Equipo/Sala:", txtEquipo);
        agregarFila(grid, 3, "Duración (min):", txtDuracion);
        agregarFila(grid, 4, "Preparación previa:", txtPreparacion);

        VBox contenido = new VBox(10, grid, chkContraste, chkConsentimiento, chkSeguimiento, btnGuardar);
        contenido.setPadding(new Insets(12));
        return new Tab("Tipos de prueba", contenido);
    }

    private Tab crearTabProtocolo(Label lblEstado) {
        TextField txtCodigo = crearCampo("txtProtCodigo", "Ej. PROT_CONTRASTE");
        TextField txtNombre = crearCampo("txtProtNombre", "Ej. Protocolo contraste yodado");
        TextField txtModalidad = crearCampo("txtProtModalidad", "Ej. TAC");
        TextField txtPasos = crearCampo("txtProtPasos", "Ej. Verificar función renal");
        CheckBox chkAyuno = crearCheck("chkProtAyuno", "Requiere ayuno previo");
        Button btnGuardar = crearBoton("btnGuardarProtocolo", "Guardar protocolo");

        btnGuardar.setOnAction(e -> ejecutarPeticion(
                btnGuardar,
                lblEstado,
                () -> cliente.guardarProtocolo(
                        txtCodigo.getText(),
                        txtNombre.getText(),
                        txtModalidad.getText(),
                        txtPasos.getText(),
                        chkAyuno.isSelected()),
                null));

        GridPane grid = crearFormulario();
        agregarFila(grid, 0, "Código:", txtCodigo);
        agregarFila(grid, 1, "Nombre:", txtNombre);
        agregarFila(grid, 2, "Modalidad:", txtModalidad);
        agregarFila(grid, 3, "Pasos:", txtPasos);

        VBox contenido = new VBox(10, grid, chkAyuno, btnGuardar);
        contenido.setPadding(new Insets(12));
        return new Tab("Protocolos", contenido);
    }

    private Tab crearTabHorario(Label lblEstado) {
        TextField txtCodigo = crearCampo("txtHorarioCodigo", "Ej. MANANA_RX");
        TextField txtDia = crearCampo("txtHorarioDia", "Ej. LUNES");
        TextField txtInicio = crearCampo("txtHorarioInicio", "Ej. 08:00");
        TextField txtFin = crearCampo("txtHorarioFin", "Ej. 14:00");
        TextField txtCapacidad = crearCampo("txtHorarioCapacidad", "Ej. 6");
        Button btnGuardar = crearBoton("btnGuardarHorario", "Guardar horario");

        btnGuardar.setOnAction(e -> ejecutarPeticion(
                btnGuardar,
                lblEstado,
                () -> cliente.guardarHorario(
                        txtCodigo.getText(),
                        txtDia.getText(),
                        txtInicio.getText(),
                        txtFin.getText(),
                        txtCapacidad.getText()),
                null));

        GridPane grid = crearFormulario();
        agregarFila(grid, 0, "Código:", txtCodigo);
        agregarFila(grid, 1, "Día de la semana:", txtDia);
        agregarFila(grid, 2, "Hora inicio (HH:mm):", txtInicio);
        agregarFila(grid, 3, "Hora fin (HH:mm):", txtFin);
        agregarFila(grid, 4, "Capacidad por franja:", txtCapacidad);

        VBox contenido = new VBox(10, grid, btnGuardar);
        contenido.setPadding(new Insets(12));
        return new Tab("Horarios", contenido);
    }

    private Tab crearTabPoliticaCitacion(Label lblEstado) {
        TextField txtCodigo = crearCampo("txtPolCodigo", "Ej. POL_GENERAL");
        TextField txtMinHoras = crearCampo("txtPolMinHoras", "Ej. 24");
        TextField txtMaxDias = crearCampo("txtPolMaxDias", "Ej. 90");
        TextField txtMaxReprog = crearCampo("txtPolMaxReprog", "Ej. 2");
        CheckBox chkAutocancel = crearCheck("chkPolAutocancel", "Permite autocancelación del paciente");
        Button btnGuardar = crearBoton("btnGuardarPolitica", "Guardar política");

        btnGuardar.setOnAction(e -> ejecutarPeticion(
                btnGuardar,
                lblEstado,
                () -> cliente.guardarPoliticaCitacion(
                        txtCodigo.getText(),
                        txtMinHoras.getText(),
                        txtMaxDias.getText(),
                        txtMaxReprog.getText(),
                        chkAutocancel.isSelected()),
                null));

        GridPane grid = crearFormulario();
        agregarFila(grid, 0, "Código:", txtCodigo);
        agregarFila(grid, 1, "Antelación mínima (h):", txtMinHoras);
        agregarFila(grid, 2, "Antelación máxima (días):", txtMaxDias);
        agregarFila(grid, 3, "Máx. reprogramaciones:", txtMaxReprog);

        VBox contenido = new VBox(10, grid, chkAutocancel, btnGuardar);
        contenido.setPadding(new Insets(12));
        return new Tab("Políticas de citación", contenido);
    }

    private Tab crearTabPrioridad(Label lblEstado) {
        TextField txtCodigo = crearCampo("txtPrioCodigo", "Ej. URGENTE");
        TextField txtNivel = crearCampo("txtPrioNivel", "Ej. 1");
        TextField txtPlazo = crearCampo("txtPrioPlazo", "Ej. 1");
        TextField txtDescripcion = crearCampo("txtPrioDescripcion", "Ej. Atención inmediata");
        Button btnGuardar = crearBoton("btnGuardarPrioridad", "Guardar prioridad");

        btnGuardar.setOnAction(e -> ejecutarPeticion(
                btnGuardar,
                lblEstado,
                () -> cliente.guardarPrioridad(
                        txtCodigo.getText(),
                        txtNivel.getText(),
                        txtPlazo.getText(),
                        txtDescripcion.getText()),
                null));

        GridPane grid = crearFormulario();
        agregarFila(grid, 0, "Código:", txtCodigo);
        agregarFila(grid, 1, "Nivel (1-5):", txtNivel);
        agregarFila(grid, 2, "Plazo máximo (días):", txtPlazo);
        agregarFila(grid, 3, "Descripción:", txtDescripcion);

        VBox contenido = new VBox(10, grid, btnGuardar);
        contenido.setPadding(new Insets(12));
        return new Tab("Prioridades", contenido);
    }

    private Tab crearTabHistorial(Label lblEstado) {
        Button btnParametros = crearBoton("btnConsultarParametros", "Consultar parámetros");
        Button btnHistorial = crearBoton("btnConsultarHistorial", "Consultar historial");
        TextArea txtResultado = new TextArea();
        txtResultado.setId("txtResultadoConsulta");
        txtResultado.setEditable(false);
        txtResultado.setWrapText(true);

        btnParametros.setOnAction(e -> ejecutarPeticion(
                btnParametros,
                lblEstado,
                cliente::consultarParametros,
                txtResultado::setText));

        btnHistorial.setOnAction(e -> ejecutarPeticion(
                btnHistorial,
                lblEstado,
                cliente::consultarHistorial,
                txtResultado::setText));

        HBox botones = new HBox(10, btnParametros, btnHistorial);
        VBox contenido = new VBox(10, botones, txtResultado);
        contenido.setPadding(new Insets(12));
        VBox.setVgrow(txtResultado, Priority.ALWAYS);
        return new Tab("Historial", contenido);
    }

    private void ejecutarPeticion(
            Button boton,
            Label lblEstado,
            Supplier<CompletableFuture<ClienteConfiguracion.ResultadoOperacion>> peticion,
            Consumer<String> alExito) {
        boton.setDisable(true);
        peticion.get().whenComplete((resultado, error) -> Platform.runLater(() -> {
            boton.setDisable(false);
            if (error != null) {
                lblEstado.setText("Error de conexión con el servidor");
                return;
            }
            if (alExito != null && resultado.esExito()) {
                alExito.accept(resultado.mensaje());
                lblEstado.setText("Consulta actualizada");
            } else {
                lblEstado.setText(resultado.mensaje());
            }
        }));
    }

    private static TextField crearCampo(String id, String prompt) {
        TextField campo = new TextField();
        campo.setId(id);
        campo.setPromptText(prompt);
        return campo;
    }

    private static CheckBox crearCheck(String id, String texto) {
        CheckBox check = new CheckBox(texto);
        check.setId(id);
        return check;
    }

    private static Button crearBoton(String id, String texto) {
        Button boton = new Button(texto);
        boton.setId(id);
        return boton;
    }

    private static GridPane crearFormulario() {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        return grid;
    }

    private static void agregarFila(GridPane grid, int fila, String etiqueta, Node control) {
        grid.addRow(fila, new Label(etiqueta), control);
    }

    @Override
    public void stop() {
        cliente.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
