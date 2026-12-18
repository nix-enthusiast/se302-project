package edu.ieu.se302.examscheduler.ui;

import javafx.fxml.FXML;
import javafx.scene.web.WebView;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * JavaFX controller for the HelpController view.
 *
 * <p>Design Document: Sections 5.4, 8 — UI Layer<br>
 * Owner: Sepehr</p>
 */
public class HelpController {

    @FXML private WebView webView;

    @FXML
    private void initialize() {
        Path helpIndex = Paths.get(System.getProperty("user.dir"), "docs", "help", "index.html");
        if (Files.exists(helpIndex)) {
            webView.getEngine().load(helpIndex.toUri().toString());
        } else {
            webView.getEngine().loadContent(
                    "<html><body><p>Help file not found at: " + helpIndex + "</p></body></html>");
        }
    }
}
