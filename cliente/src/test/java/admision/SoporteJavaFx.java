package admision;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;

public final class SoporteJavaFx {
    private static boolean iniciado;

    private SoporteJavaFx() {
    }

    public static synchronized void iniciar() throws Exception {
        if (iniciado) {
            return;
        }
        System.setProperty("glass.platform", "Monocle");
        System.setProperty("monocle.platform", "Headless");
        System.setProperty("prism.order", "sw");
        CompletableFuture<Void> inicio = new CompletableFuture<>();
        Platform.startup(() -> {
            Platform.setImplicitExit(false);
            inicio.complete(null);
        });
        inicio.get(10, TimeUnit.SECONDS);
        iniciado = true;
    }

    public static void ejecutar(Runnable accion) throws Exception {
        FutureTask<Void> tarea = new FutureTask<>(accion, null);
        Platform.runLater(tarea);
        tarea.get(5, TimeUnit.SECONDS);
    }
}
