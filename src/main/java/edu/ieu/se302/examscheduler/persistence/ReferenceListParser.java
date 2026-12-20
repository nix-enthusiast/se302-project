package edu.ieu.se302.examscheduler.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

public class ReferenceListParser {
    public Set<String> parseIds(Path filePath) throws FileFormatException {
        if (filePath == null) throw new FileFormatException("<null>", 0, "File path is required.");
        Set<String> ids = new LinkedHashSet<>();
        try {
            var lines = Files.readAllLines(filePath);
            boolean headerSkipped = false;
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i).trim();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue;
                if (!headerSkipped) { headerSkipped = true; continue; }
                String[] fields = line.split(";", -1);
                if (fields.length > 2 || fields[0].trim().isEmpty()) {
                    throw new FileFormatException(filePath.getFileName().toString(), i + 1,
                            "Expected one identifier, optionally followed by a priority.");
                }
                if (fields.length == 2) {
                    try { Integer.parseInt(fields[1].trim()); }
                    catch (NumberFormatException ex) {
                        throw new FileFormatException(filePath.getFileName().toString(), i + 1,
                                "Priority must be an integer.");
                    }
                }
                String id = fields[0].trim();
                if (!ids.add(id)) {
                    throw new FileFormatException(filePath.getFileName().toString(), i + 1,
                            "Duplicate identifier '" + id + "'.");
                }
            }
            if (ids.isEmpty()) throw new FileFormatException(filePath.getFileName().toString(), 0,
                    "No identifiers found.");
            return ids;
        } catch (IOException ex) {
            throw new FileFormatException(filePath.getFileName().toString(), 0,
                    "Could not read file: " + ex.getMessage());
        }
    }

    /** Reads optional course priorities from CourseCode;Priority records. */
    public java.util.Map<String, Integer> parsePriorities(Path filePath) throws FileFormatException {
        if (filePath == null) throw new FileFormatException("<null>", 0, "File path is required.");
        java.util.Map<String, Integer> priorities = new java.util.LinkedHashMap<>();
        try {
            var lines = Files.readAllLines(filePath);
            boolean headerSkipped = false;
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i).trim();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue;
                if (!headerSkipped) { headerSkipped = true; continue; }
                String[] fields = line.split(";", -1);
                if (fields.length == 2 && !fields[1].trim().isEmpty()) {
                    try {
                        String id = fields[0].trim();
                        if (priorities.containsKey(id)) {
                            throw new FileFormatException(filePath.getFileName().toString(), i + 1,
                                    "Duplicate course code '" + id + "' in priority list.");
                        }
                        priorities.put(id, Integer.parseInt(fields[1].trim()));
                    } catch (NumberFormatException ex) {
                        throw new FileFormatException(filePath.getFileName().toString(), i + 1,
                                "Priority must be an integer.");
                    }
                }
            }
            return priorities;
        } catch (IOException ex) {
            throw new FileFormatException(filePath.getFileName().toString(), 0,
                    "Could not read file: " + ex.getMessage());
        }
    }
}
