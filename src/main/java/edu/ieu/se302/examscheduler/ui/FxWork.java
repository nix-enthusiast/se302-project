package edu.ieu.se302.examscheduler.ui;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletionException;

/** Keep the event loop responsive while preventing edits to the inputs of a pending operation. */
final class FxWork {
    private FxWork() {}

    static <T> T run(Window owner, String message, Callable<T> operation) {
        Task<T> task = new Task<>() {
            @Override protected T call() throws Exception {
                return operation.call();
            }
        };
        if (owner == null) {
            // An FXML controller can import before its scene is attached to a window.
            task.setOnSucceeded(event -> Platform.exitNestedEventLoop(task, null));
            task.setOnFailed(event -> Platform.exitNestedEventLoop(task, null));
            Thread.startVirtualThread(task);
            Platform.enterNestedEventLoop(task);
        } else {
            showProgress(owner, message, task);
        }
        Throwable failure = task.getException();
        if (failure instanceof RuntimeException runtime) throw runtime;
        if (failure != null) throw new CompletionException(failure);
        return task.getValue();
    }

    private static void showProgress(Window owner, String message, Task<?> task) {
        Stage progress = new Stage();
        progress.initModality(Modality.APPLICATION_MODAL);
        progress.initOwner(owner);
        progress.setTitle("AESS");
        progress.setResizable(false);
        progress.setOnCloseRequest(event -> event.consume());
        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setPrefSize(28, 28);
        HBox body = new HBox(16, spinner, new Label(message));
        body.setPadding(new Insets(24));
        body.setAlignment(Pos.CENTER_LEFT);
        Scene scene = new Scene(body);
        scene.getStylesheets().addAll(owner.getScene().getStylesheets());
        progress.setScene(scene);

        task.setOnSucceeded(event -> progress.hide());
        task.setOnFailed(event -> progress.hide());
        Thread.startVirtualThread(task);
        progress.showAndWait();
    }
}
