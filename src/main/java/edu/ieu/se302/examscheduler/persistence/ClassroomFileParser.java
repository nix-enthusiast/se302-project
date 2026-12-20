package edu.ieu.se302.examscheduler.persistence;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.util.Identifiers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public class ClassroomFileParser {
    private static final Pattern LOCATION = Pattern.compile("^([A-Za-z]+)(\\d)\\d+$");
    private static final Pattern LEGACY_LOCATION = Pattern.compile("^([A-Za-z]+)(\\d)(.*)$");

    /** Only undo the exact inference previously made for an ID that is now opaque. */
    static boolean obsoleteLocation(String id, String block, int floor) {
        if (id == null || LOCATION.matcher(id).matches()) return false;
        var previous = LEGACY_LOCATION.matcher(id);
        return previous.matches() && previous.group(1).equals(block)
                && Integer.parseInt(previous.group(2)) == floor;
    }

    public List<Classroom> parse(Path filePath) throws FileFormatException {
        if (filePath == null) throw new FileFormatException("<null>", 0, "File path is required.");
        List<Classroom> classrooms = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        try {
            List<String> lines = Files.readAllLines(filePath);
            if (!lines.isEmpty() && lines.getFirst().startsWith("\uFEFF")) {
                lines.set(0, lines.getFirst().substring(1));
            }
            boolean headerSkipped = false;
            for (int i = 0; i < lines.size(); i++) {
                String line = Identifiers.strip(lines.get(i));
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue;
                if (!headerSkipped) {
                    if (line.matches(".*[;:]\\s*[+-]?\\d+")) {
                        throw error(filePath, i + 1, "Missing classroom header (ID;Capacity).");
                    }
                    headerSkipped = true;
                    continue;
                }
                String[] fields = line.split("[;:]", -1);
                if (fields.length != 2) throw error(filePath, i + 1, "Expected ID;Capacity or ID:Capacity.");
                String id = Identifiers.strip(fields[0]);
                if (id.isEmpty()) throw error(filePath, i + 1, "Classroom ID cannot be empty.");
                if (!Identifiers.valid(id)) throw error(filePath, i + 1, "Invalid character in classroom ID.");
                int capacity;
                try { capacity = Integer.parseInt(Identifiers.strip(fields[1])); }
                catch (NumberFormatException ex) { throw error(filePath, i + 1, "Capacity must be an integer."); }
                if (capacity <= 0) throw error(filePath, i + 1, "Capacity must be greater than zero.");
                if (!seenIds.add(id)) throw error(filePath, i + 1, "Duplicate classroom ID: " + id);
                Classroom classroom = new Classroom(id, capacity);
                var location = LOCATION.matcher(id);
                if (location.matches()) {
                    classroom.setBuildingBlock(location.group(1));
                    classroom.setFloor(Integer.parseInt(location.group(2)));
                }
                classrooms.add(classroom);
            }
            if (classrooms.isEmpty()) throw error(filePath, 0, "No classroom records found.");
            return classrooms;
        } catch (IOException ex) {
            throw new FileFormatException(filePath.getFileName().toString(), 0, "Could not read file: " + ex.getMessage());
        }
    }

    private FileFormatException error(Path path, int line, String message) {
        return new FileFormatException(path.getFileName().toString(), line, message);
    }
}
