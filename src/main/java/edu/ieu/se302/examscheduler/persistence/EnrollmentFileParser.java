package edu.ieu.se302.examscheduler.persistence;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.util.Identifiers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class EnrollmentFileParser {

    public List<Course> parse(Path filePath, Set<String> validStudents, Set<String> validCourses)
            throws FileFormatException {
        if (filePath == null) throw new FileFormatException("<null>", 0, "File path is required.");
        if (validStudents == null || validCourses == null)
            throw new FileFormatException(filePath.getFileName().toString(), 0, "Reference lists are required.");
        List<Course> courses = new ArrayList<>();
        Set<String> seenCourses = new HashSet<>();
        try {
            List<String> lines = Files.readAllLines(filePath);
            if (!lines.isEmpty() && lines.getFirst().startsWith("\uFEFF")) {
                lines.set(0, lines.getFirst().substring(1));
            }
            int i = 0;
            while (i < lines.size()) {
                String courseCode = Identifiers.strip(lines.get(i));
                int courseLine = i + 1;
                i++;
                if (courseCode.isEmpty() || courseCode.startsWith("#") || courseCode.startsWith("//")) continue;
                if (!Identifiers.valid(courseCode) || courseCode.matches(".*[\\[\\]\";].*")) {
                    throw error(filePath, courseLine, "Invalid course identifier.");
                }
                if (!validCourses.isEmpty() && !validCourses.contains(courseCode))
                    throw error(filePath, courseLine, "Unknown course code: " + courseCode);
                if (!seenCourses.add(courseCode)) throw error(filePath, courseLine, "Duplicate course entry: " + courseCode);
                while (i < lines.size() && Identifiers.strip(lines.get(i)).isEmpty()) i++;
                if (i >= lines.size()) throw error(filePath, courseLine, "Missing student list for course " + courseCode);
                String studentLine = Identifiers.strip(lines.get(i));
                int studentLineNumber = i + 1;
                i++;
                if (!studentLine.startsWith("[") || !studentLine.endsWith("]"))
                    throw error(filePath, studentLineNumber, "Expected a bracketed student ID list.");
                Course course = new Course(courseCode);
                String content = Identifiers.strip(studentLine.substring(1, studentLine.length() - 1));
                Set<String> listed = new HashSet<>();
                if (content.isEmpty()) {
                    throw error(filePath, studentLineNumber, "Course " + courseCode + " has no enrolled students.");
                }
                // A04: reject stray brackets inside the content
                if (content.contains("[") || content.contains("]")) {
                    throw error(filePath, studentLineNumber,
                            "Student ID list contains a stray bracket character '[' or ']'.");
                }
                String[] tokens = content.split(",", -1);
                for (String token : tokens) {
                    String studentId = Identifiers.strip(token);
                    // A04: detect and reject lone or unmatched quote characters
                    boolean startsQuote = studentId.startsWith("'") || studentId.startsWith("\"");
                    boolean endsQuote   = studentId.endsWith("'")   || studentId.endsWith("\"");
                    if (startsQuote || endsQuote) {
                        if (studentId.length() < 2) {
                            // A04: lone quote (e.g. a single ' or ")
                            throw error(filePath, studentLineNumber,
                                    "Student ID list contains a lone quote character: '" + studentId + "'.");
                        }
                        if (!startsQuote || !endsQuote || studentId.charAt(0) != studentId.charAt(studentId.length() - 1)) {
                            // A04: unmatched quote (starts but does not end with same quote, or vice versa)
                            throw error(filePath, studentLineNumber,
                                    "Unmatched quote in student ID token: '" + Identifiers.strip(token) + "'.");
                        }
                        studentId = Identifiers.strip(studentId.substring(1, studentId.length() - 1));
                    }
                    if (studentId.contains("'") || studentId.contains("\"")) {
                        throw error(filePath, studentLineNumber, "Unexpected quote inside a student ID.");
                    }
                    if (studentId.isEmpty()) throw error(filePath, studentLineNumber, "Student ID cannot be empty.");
                    if (!Identifiers.valid(studentId)) {
                        throw error(filePath, studentLineNumber, "Invalid whitespace or invisible character in student ID.");
                    }
                    if (!validStudents.isEmpty() && !validStudents.contains(studentId))
                        throw error(filePath, studentLineNumber, "Unknown student ID: " + studentId);
                    if (!listed.add(studentId)) throw error(filePath, studentLineNumber, "Duplicate student ID: " + studentId);
                    course.addStudent(new Student(studentId));
                }
                courses.add(course);
            }
            if (courses.isEmpty()) throw error(filePath, 0, "Enrollment file contains no courses (empty or comments only).");
            return courses;
        } catch (IOException ex) {
            throw new FileFormatException(filePath.getFileName().toString(), 0, "Could not read file: " + ex.getMessage());
        }
    }

    private FileFormatException error(Path path, int line, String message) {
        return new FileFormatException(path.getFileName().toString(), line, message);
    }
}
