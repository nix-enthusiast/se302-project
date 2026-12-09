package edu.ieu.se302.examscheduler.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a student who is enrolled in one or more courses.
 *
 * <p>Design Document: Section 5.1 — Domain Model<br>
 * Owner: Fatih</p>
 */
public class Student {

    private final String studentId;
    private List<Course> enrolledCourses;

    /**
     * Creates a new Student with the given identifier.
     *
     * @param studentId unique student identifier
     */
    public Student(String studentId) {
        this.studentId = studentId;
        this.enrolledCourses = new ArrayList<>();
    }

    // -------------------------------------------------------------------------
    // Getters
    // -------------------------------------------------------------------------

    public String getStudentId() {
        return studentId;
    }

    public List<Course> getEnrolledCourses() {
        return enrolledCourses;
    }

    // -------------------------------------------------------------------------
    // Mutations
    // -------------------------------------------------------------------------

    /**
     * Adds a course to this student's enrolment list.
     *
     * @param c the course to add
     */
    public void addCourse(Course c) {
        throw new UnsupportedOperationException("TODO");
    }

    // -------------------------------------------------------------------------
    // Object overrides (stubs — will be based on studentId)
    // -------------------------------------------------------------------------

    @Override
    public boolean equals(Object obj) {
        throw new UnsupportedOperationException("TODO");
    }

    @Override
    public int hashCode() {
        throw new UnsupportedOperationException("TODO");
    }
}
