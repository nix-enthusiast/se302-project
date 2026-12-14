package edu.ieu.se302.examscheduler.persistence;

public class FileFormatException extends Exception {

    private static final long serialVersionUID = 1L;
    private final String fileName;
    private final int lineNumber;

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
