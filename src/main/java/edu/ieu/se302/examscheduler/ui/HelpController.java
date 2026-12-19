package edu.ieu.se302.examscheduler.ui;

import javafx.concurrent.Worker;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.web.WebView;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Load the installed HTML directly so relative CSS, links and images retain their base URL. */
public class HelpController {
    @FXML private WebView manual;
    @FXML private Label message;

    @FXML
    private void initialize() {
        manual.setContextMenuEnabled(false);
        var engine = manual.getEngine();
        engine.setCreatePopupHandler(features -> null);
        engine.getLoadWorker().stateProperty().addListener((obs, old, state) -> {
            if (state == Worker.State.SUCCEEDED) {
                // WebKit on Windows may render source line breaks as boxes in running text.
                // Preserve the manual's preformatted input examples and relative resource URLs.
                engine.executeScript("""
                        document.querySelectorAll('p, li, td, .callout').forEach(element => {
                            for (const node of element.childNodes) {
                                if (node.nodeType === Node.TEXT_NODE)
                                    node.nodeValue = node.nodeValue.replace(/[\\r\\n]+/g, ' ');
                            }
                        });
                        """);
                message.setVisible(false);
                manual.setVisible(true);
            } else if (state == Worker.State.FAILED) {
                problem("Could not open the offline manual. Check the Help files and reload.");
            }
        });
        reload();
    }

    @FXML
    private void reload() {
        try {
            Path code = Path.of(HelpController.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path page = locate(code, System.getProperty("jpackage.app-path"));
            if (page == null) {
                problem("Offline Help is missing. Check docs/help/index.html and help.css, then reload.");
                return;
            }
            problem("Opening offline Help…");
            manual.getEngine().load(page.toUri().toASCIIString());
        } catch (URISyntaxException | RuntimeException ex) {
            problem("Cannot read the offline Help folder. Check the installation and reload.");
        }
    }

    static Path locate(Path code, String launcher) {
        List<Path> roots = new ArrayList<>();
        if (launcher != null && !launcher.isBlank()) roots.add(Path.of(launcher).getParent());
        Path directory = Files.isDirectory(code) ? code : code.getParent();
        // jpackage app/*.jar, Maven target/classes and target/dist/*.jar.
        for (int level = 0; level <= 2 && directory != null; level++) {
            roots.add(directory);
            directory = directory.getParent();
        }
        for (Path root : roots) {
            if (root == null) continue;
            Path page = root.resolve("docs/help/index.html");
            if (Files.isRegularFile(page) && Files.isRegularFile(page.resolveSibling("help.css"))) return page;
        }
        return null;
    }

    private void problem(String detail) {
        manual.setVisible(false);
        message.setText(detail);
        message.setVisible(true);
    }

    @FXML
    private void close() {
        manual.getScene().getWindow().hide();
    }
}
