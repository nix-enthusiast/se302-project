package edu.ieu.se302.examscheduler.model;

import java.util.ArrayList;
import java.util.List;

public class Course {

    private final String courseCode;
    private List<Student> enrolledStudents;
    /** optional scheduling priority (OFR2). */
    private int priority;

    public Course(String courseCode) {
        this.courseCode = courseCode;
        this.enrolledStudents = new ArrayList<>();
    }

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

    public int getEnrollmentCount() {
        return enrolledStudents.size();
    }

    public void addStudent(Student s) {
        if (s == null) throw new IllegalArgumentException("Student cannot be null.");
        if (!enrolledStudents.contains(s)) enrolledStudents.add(s);
        if (!s.getEnrolledCourses().contains(this)) s.addCourse(this);
    }
}
