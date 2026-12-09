package edu.ieu.se302.examscheduler;

import edu.ieu.se302.examscheduler.util.Messages;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Objects;

/**
 * JavaFX {@link Application} subclass for AESS.
 * Loads the main FXML layout, applies the stylesheet and shows the primary stage.
 *
 * <p>Owner: Sepehr (Design Document 5.4, 8)</p>
 */
public class AessApp extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {
        Parent root = FXMLLoader.load(
                Objects.requireNonNull(getClass().getResource("/ui/view/MainView.fxml")));

        Scene scene = new Scene(root);
        scene.getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("/ui/css/aess.css")).toExternalForm());

        primaryStage.setTitle(Messages.APP_TITLE);
        primaryStage.setScene(scene);
        primaryStage.show();
    }
}
