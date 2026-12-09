package edu.ieu.se302.examscheduler.util;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Utility class providing standard filesystem paths used by AESS.
 *
 * <p>Owner: Deniz</p>
 */
public final class AppPaths {

    private AppPaths() {
        // utility class
    }

    /**
     * Returns the user's Documents folder ({@code user.home/Documents}).
     */
    public static Path defaultDocuments() {
        return Paths.get(System.getProperty("user.home"), "Documents");
    }

    /**
     * Returns the application-data folder.
     * Uses {@code %LOCALAPPDATA%\AESS} on Windows; falls back to
     * {@code user.home/AESS} when {@code LOCALAPPDATA} is not set.
     */
    public static Path appData() {
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            return Paths.get(localAppData, "AESS");
        }
        return Paths.get(System.getProperty("user.home"), "AESS");
    }
}
