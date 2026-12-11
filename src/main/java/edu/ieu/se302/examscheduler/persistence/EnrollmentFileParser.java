package edu.ieu.se302.examscheduler.persistence;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Student;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class EnrollmentFileParser {
    private static final Pattern QUOTED_ID = Pattern.compile("['\\\"]([^'\\\"]+)['\\\"]");

    public List<Course> parse(Path filePath, Set<String> validStudents, Set<String> validCourses)
            throws FileFormatException {
        if (filePath == null) throw new FileFormatException("<null>", 0, "File path is required.");
        if (validStudents == null || validCourses == null)
            throw new FileFormatException(filePath.getFileName().toString(), 0, "Reference lists are required.");
        List<Course> courses = new ArrayList<>();
        Set<String> seenCourses = new HashSet<>();
        try {
            List<String> lines = Files.readAllLines(filePath);
            int i = 0;
            while (i < lines.size()) {
                String courseCode = lines.get(i).trim();
                int courseLine = i + 1;
                i++;
                if (courseCode.isEmpty() || courseCode.startsWith("#") || courseCode.startsWith("//")) continue;
                if (!validCourses.isEmpty() && !validCourses.contains(courseCode))
                    throw error(filePath, courseLine, "Unknown course code: " + courseCode);
                if (!seenCourses.add(courseCode)) throw error(filePath, courseLine, "Duplicate course entry: " + courseCode);
                while (i < lines.size() && lines.get(i).trim().isEmpty()) i++;
                if (i >= lines.size()) throw error(filePath, courseLine, "Missing student list for course " + courseCode);
                String studentLine = lines.get(i).trim();
                int studentLineNumber = i + 1;
                i++;
                if (!studentLine.startsWith("[") || !studentLine.endsWith("]"))
                    throw error(filePath, studentLineNumber, "Expected a bracketed student ID list.");
                Course course = new Course(courseCode);
                String content = studentLine.substring(1, studentLine.length() - 1).trim();
                Set<String> listed = new HashSet<>();
                if (content.isEmpty()) {
                    throw error(filePath, studentLineNumber, "Course " + courseCode + " has no enrolled students.");
                }
                if (!content.isEmpty()) {
                    String[] tokens = content.split(",", -1);
                    for (String token : tokens) {
                        String studentId = token.trim();
                        if ((studentId.startsWith("'") && studentId.endsWith("'"))
                                || (studentId.startsWith("\"") && studentId.endsWith("\""))) {
                            studentId = studentId.substring(1, studentId.length() - 1).trim();
                        }
                        if (studentId.isEmpty()) throw error(filePath, studentLineNumber, "Student ID cannot be empty.");
                        if (!validStudents.isEmpty() && !validStudents.contains(studentId))
                            throw error(filePath, studentLineNumber, "Unknown student ID: " + studentId);
                        if (!listed.add(studentId)) throw error(filePath, studentLineNumber, "Duplicate student ID: " + studentId);
                        course.addStudent(new Student(studentId));
                    }
                }
                courses.add(course);
            }
            return courses;
        } catch (IOException ex) {
            throw new FileFormatException(filePath.getFileName().toString(), 0, "Could not read file: " + ex.getMessage());
        }
    }

    private FileFormatException error(Path path, int line, String message) {
        return new FileFormatException(path.getFileName().toString(), line, message);
    }
}
