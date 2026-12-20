package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.persistence.ClassroomFileParser;
import edu.ieu.se302.examscheduler.persistence.EnrollmentFileParser;
import edu.ieu.se302.examscheduler.persistence.FileFormatException;
import edu.ieu.se302.examscheduler.persistence.ReferenceListParser;
import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Student;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DataImporter {

    private final ClassroomFileParser classroomParser;
    private final EnrollmentFileParser enrollmentParser;
    private final ReferenceListParser referenceListParser;

    public DataImporter(ClassroomFileParser cp,
                        EnrollmentFileParser ep,
                        ReferenceListParser rp) {
        this.classroomParser = cp;
        this.enrollmentParser = ep;
        this.referenceListParser = rp;
    }

    public ImportedData importFiles(ImportRequest request, ImportedData current)
            throws FileFormatException {
        if (request == null) throw new FileFormatException("<request>", 0, "Import request is required.");

        Path classroomPath = choose(request.classroomFile(), current == null ? null : current.classroomFile());
        Path enrollmentPath = choose(request.enrollmentFile(), current == null ? null : current.enrollmentFile());
        Path studentListPath = choose(request.studentListFile(), current == null ? null : current.studentListFile());
        Path courseListPath = choose(request.courseListFile(), current == null ? null : current.courseListFile());

        if (classroomPath == null || enrollmentPath == null) {
            throw new FileFormatException("<import>", 0, "Classroom and enrolment files are required for the first import.");
        }

        List<Classroom> classrooms = classroomParser.parse(classroomPath);
        Set<String> studentIds = studentListPath == null ? Set.of() : referenceListParser.parseIds(studentListPath);
        Set<String> courseCodes = courseListPath == null ? Set.of() : referenceListParser.parseIds(courseListPath);
        List<Course> courses = enrollmentParser.parse(enrollmentPath, studentIds, courseCodes);
        if (courses.isEmpty()) {
            throw new FileFormatException(enrollmentPath.getFileName().toString(), 0,
                    "Enrollment file contains no courses (empty or comments only).");
        }
        Map<String, Integer> priorities = courseListPath == null
                ? Map.of() : referenceListParser.parsePriorities(courseListPath);
        for (Course course : courses) {
            Integer priority = priorities.get(course.getCourseCode());
            if (priority != null) course.setPriority(priority);
        }

        Map<String, Student> studentsById = new LinkedHashMap<>();
        for (Course course : courses) {
            if (course.getEnrollmentCount() == 0) {
                throw new FileFormatException(enrollmentPath.getFileName().toString(), 0,
                        "Course " + course.getCourseCode() + " has no enrolled students.");
            }
            List<Student> canonicalStudents = new ArrayList<>();
            for (Student parsedStudent : course.getEnrolledStudents()) {
                Student canonical = studentsById.computeIfAbsent(parsedStudent.getStudentId(), Student::new);
                canonicalStudents.add(canonical);
                canonical.addCourse(course);
            }
            course.getEnrolledStudents().clear();
            course.getEnrolledStudents().addAll(canonicalStudents);
        }

        if (studentIds.isEmpty()) studentIds = Set.copyOf(studentsById.keySet());
        if (courseCodes.isEmpty()) {
            java.util.LinkedHashSet<String> inferredCodes = new java.util.LinkedHashSet<>();
            for (Course course : courses) inferredCodes.add(course.getCourseCode());
            courseCodes = Set.copyOf(inferredCodes);
        }
        return new ImportedData(classrooms, courses, new ArrayList<>(studentsById.values()),
                studentIds, courseCodes, classroomPath, enrollmentPath, studentListPath, courseListPath);
    }
    private Path choose(Path requested, Path previous) {
        return requested != null ? requested : previous;
    }

}
