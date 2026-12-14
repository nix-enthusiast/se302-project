package edu.ieu.se302.examscheduler.model;

import java.util.ArrayList;
import java.util.List;

public class Student {

    private final String studentId;
    private List<Course> enrolledCourses;

    public Student(String studentId) {
        this.studentId = studentId;
        this.enrolledCourses = new ArrayList<>();
    }

    public String getStudentId() {
        return studentId;
    }

    public List<Course> getEnrolledCourses() {
        return enrolledCourses;
    }

    public void addCourse(Course c) {
        if (c == null) throw new IllegalArgumentException("Course cannot be null.");
        if (!enrolledCourses.contains(c)) enrolledCourses.add(c);
        if (!c.getEnrolledStudents().contains(this)) c.addStudent(this);
    }


    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof Student other)) return false;
        return java.util.Objects.equals(studentId, other.studentId);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hashCode(studentId);
    }
}
