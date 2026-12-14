package edu.ieu.se302.examscheduler.model;

import java.util.ArrayList;
import java.util.List;

public class Exam {

    private Course course;
    private final TimeSlot timeSlot;
    private List<ExamAssignment> assignments;

    public Exam(Course course, TimeSlot timeSlot) {
        this.course = course;
        this.timeSlot = timeSlot;
        this.assignments = new ArrayList<>();
    }

    public Course getCourse() {
        return course;
    }

    public void setCourse(Course course) {
        this.course = course;
    }

    public TimeSlot getTimeSlot() {
        return timeSlot;
    }

    public List<ExamAssignment> getAssignments() {
        return assignments;
    }

    public void addAssignment(ExamAssignment ea) {
        if (ea == null) throw new IllegalArgumentException("ExamAssignment cannot be null.");
        assignments.add(ea);
    }

    public int getTotalAssignedSeats() {
        return assignments.stream().mapToInt(ExamAssignment::getAssignedCount).sum();
    }
}
