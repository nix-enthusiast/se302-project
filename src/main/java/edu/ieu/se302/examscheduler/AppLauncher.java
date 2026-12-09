package edu.ieu.se302.examscheduler;

import javafx.application.Application;

/**
 * Main entry point for AESS when packaged as a plain JAR (e.g. with jpackage).
 *
 * <p>This class intentionally does <em>not</em> extend {@link Application} so that
 * the application can be started from a plain JAR without the JavaFX launcher
 * requirement that the main class must extend {@link Application}.</p>
 *
 * <p>Owner: Sepehr (Design Document 5.4)</p>
 */
public final class AppLauncher {

    private AppLauncher() {
        // utility class
    }

    public static void main(String[] args) {
        Application.launch(AessApp.class, args);
    }
}
