package edu.ieu.se302.examscheduler.persistence;

/**
 * Thrown when a data file cannot be parsed because its content does not
 * conform to the expected format.
 *
 * <p>Design Document: Sections 5.3, 6, 10 — Persistence Layer<br>
 * Owner: Fatih</p>
 */
public class FileFormatException extends Exception {

    private final String fileName;
    private final int lineNumber;

    /**
     * Creates a new FileFormatException.
     *
     * @param fileName   the name of the file that caused the error
     * @param lineNumber the 1-based line number where the error was detected
     * @param message    a human-readable description of the format violation
     */
    public FileFormatException(String fileName, int lineNumber, String message) {
        super(fileName + ", line " + lineNumber + ": " + message);
        this.fileName = fileName;
        this.lineNumber = lineNumber;
    }

    public String getFileName() {
        return fileName;
    }

    public int getLineNumber() {
        return lineNumber;
    }
}
