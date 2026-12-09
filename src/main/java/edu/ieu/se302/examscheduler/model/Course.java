package edu.ieu.se302.examscheduler.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents an academic course that must be scheduled for an exam.
 *
 * <p>Design Document: Section 5.1 — Domain Model<br>
 * Owner: Fatih</p>
 */
public class Course {

    private final String courseCode;
    private List<Student> enrolledStudents;
    /** Optional scheduling priority (OFR2). */
    private int priority;

    /**
     * Creates a new Course with the given course code.
     *
     * @param courseCode unique course code (e.g. "SE302")
     */
    public Course(String courseCode) {
        this.courseCode = courseCode;
        this.enrolledStudents = new ArrayList<>();
    }

    // -------------------------------------------------------------------------
    // Getters / setters
    // -------------------------------------------------------------------------

    public String getCourseCode() {
        return courseCode;
    }

    public List<Student> getEnrolledStudents() {
        return enrolledStudents;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    // -------------------------------------------------------------------------
    // Computed
    // -------------------------------------------------------------------------

    /**
     * Returns the number of students enrolled in this course.
     */
    public int getEnrollmentCount() {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Adds a student to this course's enrolment list.
     *
     * @param s the student to add
     */
    public void addStudent(Student s) {
        throw new UnsupportedOperationException("TODO");
    }
}
