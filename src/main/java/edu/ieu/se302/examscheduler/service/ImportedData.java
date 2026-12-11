package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Student;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

public record ImportedData(
        List<Classroom> classrooms,
        List<Course> courses,
        List<Student> students,
        Set<String> validStudentIds,
        Set<String> validCourseCodes,
        Path classroomFile,
        Path enrollmentFile,
        Path studentListFile,
        Path courseListFile) {

    public int totalCapacity() {
        return classrooms.stream().mapToInt(Classroom::getCapacity).sum();
    }

    public int totalEnrollments() {
        return courses.stream().mapToInt(Course::getEnrollmentCount).sum();
    }
}
