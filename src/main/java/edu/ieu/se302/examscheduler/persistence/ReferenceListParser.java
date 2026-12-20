package edu.ieu.se302.examscheduler.persistence;

import edu.ieu.se302.examscheduler.util.Identifiers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public class ReferenceListParser {
    public Set<String> parseIds(Path filePath) throws FileFormatException {
        return parseCourses(filePath).keySet();
    }

    public Set<String> parseStudentIds(Path filePath) throws FileFormatException {
        return parse(filePath, false).keySet();
    }

    public Map<String, Integer> parsePriorities(Path filePath) throws FileFormatException {
        var priorities = parseCourses(filePath);
        priorities.values().removeIf(java.util.Objects::isNull);
        return priorities;
    }

    /** Null means this valid course has no specified priority. */
    public Map<String, Integer> parseCourses(Path filePath) throws FileFormatException {
        return parse(filePath, true);
    }

    private Map<String, Integer> parse(Path filePath, boolean allowPriority) throws FileFormatException {
        if (filePath == null) throw new FileFormatException("<null>", 0, "File path is required.");
        var ids = new LinkedHashMap<String, Integer>();
        try {
            var lines = Files.readAllLines(filePath);
            if (!lines.isEmpty() && lines.getFirst().startsWith("\uFEFF")) {
                lines.set(0, lines.getFirst().substring(1));
            }
            boolean headerSkipped = false;
            for (int i = 0; i < lines.size(); i++) {
                String line = Identifiers.strip(lines.get(i));
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue;
                if (!headerSkipped) {
                    if (line.matches(".*;\\s*[+-]?\\d+")) {
                        throw new FileFormatException(filePath.getFileName().toString(), i + 1, "Missing list header.");
                    }
                    headerSkipped = true;
                    continue;
                }
                String[] fields = line.split(";", -1);
                if (fields.length > 2 || Identifiers.strip(fields[0]).isEmpty()) {
                    throw new FileFormatException(filePath.getFileName().toString(), i + 1,
                            "Expected one identifier, optionally followed by a priority.");
                }
                Integer priority = null;
                if (fields.length == 2) {
                    if (!allowPriority) throw new FileFormatException(filePath.getFileName().toString(), i + 1,
                            "Expected a student identifier without a priority.");
                    try { priority = Integer.parseInt(Identifiers.strip(fields[1])); }
                    catch (NumberFormatException ex) {
                        throw new FileFormatException(filePath.getFileName().toString(), i + 1,
                                "Priority must be an integer.");
                    }
                }
                String id = Identifiers.strip(fields[0]);
                if (!Identifiers.valid(id)) {
                    throw new FileFormatException(filePath.getFileName().toString(), i + 1, "Invalid character in identifier.");
                }
                if (ids.containsKey(id)) {
                    throw new FileFormatException(filePath.getFileName().toString(), i + 1,
                            "Duplicate identifier '" + id + "'.");
                }
                ids.put(id, priority);
            }
            if (ids.isEmpty()) throw new FileFormatException(filePath.getFileName().toString(), 0,
                    "No identifiers found.");
            return ids;
        } catch (IOException ex) {
            throw new FileFormatException(filePath.getFileName().toString(), 0,
                    "Could not read file: " + ex.getMessage());
        }
    }
}
