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

    /** A12: returns long to avoid int overflow when any classroom capacity is very large. */
    public long totalCapacity() {
        long sum = 0;
        for (Classroom r : classrooms) sum += r.getCapacity();
        return sum;
    }

    public int totalEnrollments() {
        return courses.stream().mapToInt(Course::getEnrollmentCount).sum();
    }
}
