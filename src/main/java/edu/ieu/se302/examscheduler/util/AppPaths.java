package edu.ieu.se302.examscheduler.util;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Utility class providing standard filesystem paths used by AESS.
 *
 * <p>All {@code *Folder()} methods create the directory on the filesystem when
 * it does not yet exist. The home directory and the LOCALAPPDATA value can be
 * overridden via package-private fields; this is used only by unit tests (via
 * a JUnit {@code @TempDir}) so that tests never write outside the temp folder.</p>
 *
 * <p>Owner: Deniz</p>
 */
public final class AppPaths {

    // -------------------------------------------------------------------------
    // Test-only overrides (package-private so AppPathsTest can set them)
    // -------------------------------------------------------------------------

    /** When non-null, replaces {@code System.getProperty("user.home")} during tests. */
    static Path homeDirOverride = null;

    /** When non-null, replaces {@code System.getenv("LOCALAPPDATA")} during tests. */
    static String localAppDataOverride = null;

    private AppPaths() {
        // utility class
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private static Path homeDir() {
        return homeDirOverride != null
                ? homeDirOverride
                : Paths.get(System.getProperty("user.home"));
    }

    private static String localAppData() {
        if (localAppDataOverride != null) {
            return localAppDataOverride.isBlank() ? null : localAppDataOverride;
        }
        String env = System.getenv("LOCALAPPDATA");
        return (env != null && !env.isBlank()) ? env : null;
    }

    // -------------------------------------------------------------------------
    // Public path methods (kept from original skeleton)
    // -------------------------------------------------------------------------

    /**
     * Returns the user's Documents folder ({@code user.home/Documents}).
     */
    public static Path defaultDocuments() {
        return homeDir().resolve("Documents");
    }

    /**
     * Returns the application-data folder.
     * Uses {@code %LOCALAPPDATA%\AESS} on Windows; falls back to
     * {@code user.home/AESS} when {@code LOCALAPPDATA} is not set.
     */
    public static Path appData() {
        String lad = localAppData();
        return lad != null ? Paths.get(lad, "AESS") : homeDir().resolve("AESS");
    }

    // -------------------------------------------------------------------------
    // Folder-creation methods
    // -------------------------------------------------------------------------

    /**
     * Returns the default save/export folder ({@code ~/Documents/AESS}),
     * creating it if it does not exist.
     *
     * <p>Falls back to {@code ~/AESS} when the {@code Documents} folder
     * does not exist (e.g. on headless CI runners).</p>
     *
     * @return the save folder path (always exists after this call)
     */
    public static Path saveFolder() {
        Path documents = homeDir().resolve("Documents");
        Path base = Files.exists(documents) ? documents : homeDir();
        Path folder = base.resolve("AESS");
        return createDirectories(folder);
    }

    /**
     * Returns the log folder ({@code %LOCALAPPDATA%\AESS\logs} on Windows;
     * {@code ~/.aess/logs} on other platforms or when LOCALAPPDATA is not set),
     * creating it if it does not exist.
     *
     * @return the log folder path (always exists after this call)
     */
    public static Path logFolder() {
        String lad = localAppData();
        Path folder = lad != null
                ? Paths.get(lad, "AESS", "logs")
                : homeDir().resolve(".aess").resolve("logs");
        return createDirectories(folder);
    }

    // -------------------------------------------------------------------------
    // Internal
    // -------------------------------------------------------------------------

    private static Path createDirectories(Path dir) {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create directory: " + dir, e);
        }
        return dir;
    }
}
