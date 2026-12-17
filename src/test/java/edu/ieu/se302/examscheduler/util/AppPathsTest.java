package edu.ieu.se302.examscheduler.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link AppPaths}.
 *
 * <p>All tests use {@code @TempDir} and the package-private override fields so
 * that nothing is written outside the temporary directory.</p>
 */
class AppPathsTest {

    @TempDir
    Path tempDir;

    /** Reset overrides after every test so other tests are not affected. */
    @AfterEach
    void resetOverrides() {
        AppPaths.homeDirOverride = null;
        AppPaths.localAppDataOverride = null;
    }

    // -------------------------------------------------------------------------
    // saveFolder
    // -------------------------------------------------------------------------

    @Test
    void saveFolderUnderDocumentsWhenDocumentsExists() throws Exception {
        // Create a "Documents" subfolder inside tempDir to simulate a normal home
        Path fakeHome = tempDir.resolve("home");
        Files.createDirectories(fakeHome.resolve("Documents"));
        AppPaths.homeDirOverride = fakeHome;

        Path save = AppPaths.saveFolder();

        assertEquals(fakeHome.resolve("Documents").resolve("AESS"), save);
        assertTrue(Files.isDirectory(save));
    }

    @Test
    void saveFolderFallsBackToHomeWhenDocumentsMissing() throws Exception {
        Path fakeHome = tempDir.resolve("home-no-docs");
        Files.createDirectories(fakeHome); // no Documents sub-folder
        AppPaths.homeDirOverride = fakeHome;

        Path save = AppPaths.saveFolder();

        assertEquals(fakeHome.resolve("AESS"), save);
        assertTrue(Files.isDirectory(save));
    }

    @Test
    void saveFolderCreatesDirectoryIfAbsent() throws Exception {
        Path fakeHome = tempDir.resolve("home2");
        Files.createDirectories(fakeHome.resolve("Documents"));
        AppPaths.homeDirOverride = fakeHome;

        Path save = AppPaths.saveFolder();
        assertTrue(Files.isDirectory(save));
    }

    // -------------------------------------------------------------------------
    // logFolder
    // -------------------------------------------------------------------------

    @Test
    void logFolderUnderLocalAppDataWhenSet() throws Exception {
        Path fakeLocalAppData = tempDir.resolve("AppData");
        Files.createDirectories(fakeLocalAppData);
        AppPaths.localAppDataOverride = fakeLocalAppData.toString();
        AppPaths.homeDirOverride = tempDir.resolve("unused-home");

        Path log = AppPaths.logFolder();

        assertEquals(fakeLocalAppData.resolve("AESS").resolve("logs"), log);
        assertTrue(Files.isDirectory(log));
    }

    @Test
    void logFolderFallsBackToDotAessWhenLocalAppDataNotSet() throws Exception {
        Path fakeHome = tempDir.resolve("home3");
        Files.createDirectories(fakeHome);
        AppPaths.homeDirOverride = fakeHome;
        AppPaths.localAppDataOverride = ""; // blank → treated as not set

        Path log = AppPaths.logFolder();

        assertEquals(fakeHome.resolve(".aess").resolve("logs"), log);
        assertTrue(Files.isDirectory(log));
    }

    @Test
    void logFolderCreatesDirectoryIfAbsent() throws Exception {
        Path fakeHome = tempDir.resolve("home4");
        Files.createDirectories(fakeHome);
        AppPaths.homeDirOverride = fakeHome;
        AppPaths.localAppDataOverride = "";

        Path log = AppPaths.logFolder();
        assertTrue(Files.isDirectory(log));
    }

    // -------------------------------------------------------------------------
    // defaultDocuments and appData
    // -------------------------------------------------------------------------

    @Test
    void defaultDocumentsUsesHomeDir() {
        AppPaths.homeDirOverride = tempDir;
        assertEquals(tempDir.resolve("Documents"), AppPaths.defaultDocuments());
    }

    @Test
    void appDataUsesLocalAppDataWhenSet() {
        AppPaths.localAppDataOverride = tempDir.toString();
        assertEquals(tempDir.resolve("AESS"), AppPaths.appData());
    }

    @Test
    void appDataFallsBackToHomeWhenNotSet() {
        AppPaths.homeDirOverride = tempDir;
        AppPaths.localAppDataOverride = "";
        assertEquals(tempDir.resolve("AESS"), AppPaths.appData());
    }
}
